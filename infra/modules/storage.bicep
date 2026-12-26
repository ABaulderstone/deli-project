// modules/storage.bicep  (deployed to rg-egm-<stage>)
param location string
param name string
param corsOrigin string
param principalId string
@description('When the storefront function\'s add-only queue SAS expires (ISO date). A fixed date, so what-if stays quiet; renew it before then (docs/deployment.md, "Enquiries")')
param enquiryQueueSasExpiry string = ''

var blobDataContributor = 'ba92f5b4-2d11-453d-a403-e96b0029c9fe'
var queueMessageProcessor = '8a0f0c08-91a1-4084-bc3d-661d67233fed' // peek, receive, delete
var queueMessageSender = 'c6a89b2d-59bc-44d0-9896-0f6e12d7b80a'    // add

resource account 'Microsoft.Storage/storageAccounts@2023-05-01' = {
  name: name
  location: location
  kind: 'StorageV2'
  sku: { name: 'Standard_LRS' }
  properties: {
    accessTier: 'Hot'
    allowBlobPublicAccess: true          // needed for product-images
    minimumTlsVersion: 'TLS1_2'
    supportsHttpsTrafficOnly: true
  }
}

resource blobs 'Microsoft.Storage/storageAccounts/blobServices@2023-05-01' = {
  parent: account
  name: 'default'
  properties: {
    cors: {
      corsRules: [
        {
          // The CRM uploads straight to blob storage with a SAS link.
          // Check methods/headers against: az storage cors list --account-name <name> --services b
          allowedOrigins: [ corsOrigin ]
          allowedMethods: [ 'PUT', 'OPTIONS' ]
          allowedHeaders: [ '*' ]
          exposedHeaders: [ '*' ]
          maxAgeInSeconds: 3600
        }
      ]
    }
  }
}

resource productImages 'Microsoft.Storage/storageAccounts/blobServices/containers@2023-05-01' = {
  parent: blobs
  name: 'product-images'
  properties: { publicAccess: 'Blob' }
}

resource uploads 'Microsoft.Storage/storageAccounts/blobServices/containers@2023-05-01' = {
  parent: blobs
  name: 'uploads'
  properties: { publicAccess: 'None' }
}

resource lifecycle 'Microsoft.Storage/storageAccounts/managementPolicies@2023-05-01' = {
  parent: account
  name: 'default'
  properties: {
    policy: {
      rules: [
        {
          name: 'expire-uploads'
          enabled: true
          type: 'Lifecycle'
          definition: {
            filters: { blobTypes: [ 'blockBlob' ], prefixMatch: [ 'uploads/' ] }
            actions: { baseBlob: { delete: { daysAfterModificationGreaterThan: 1 } } }
          }
        }
      ]
    }
  }
}

// ---- Enquiries from the storefront's contact form ----
// The storefront's function adds messages; the API moves them into its database when staff look.
resource queues 'Microsoft.Storage/storageAccounts/queueServices@2023-05-01' = {
  parent: account
  name: 'default'
}

resource enquiries 'Microsoft.Storage/storageAccounts/queueServices/queues@2023-05-01' = {
  parent: queues
  name: 'enquiries'
}

// where the API moves a message it can't read, after several tries
resource enquiriesPoison 'Microsoft.Storage/storageAccounts/queueServices/queues@2023-05-01' = {
  parent: queues
  name: 'enquiries-poison'
}

// Static Web Apps' managed functions have no managed identity, so the function gets a SAS: queue
// service, objects only, **add** only, HTTPS only. It can't read, peek or delete anything. (An
// account SAS: ARM's service SAS doesn't cover queues. It's signed with the account key, so
// rotating key1 revokes it too.)
var enquiryQueueSas = empty(enquiryQueueSasExpiry) ? '' : account.listAccountSas('2023-05-01', {
  signedServices: 'q'
  signedResourceTypes: 'o'
  signedPermission: 'a'
  signedProtocol: 'https'
  signedExpiry: enquiryQueueSasExpiry
  keyToSign: 'key1'
}).accountSasToken

resource blobRole 'Microsoft.Authorization/roleAssignments@2022-04-01' = {
  scope: account
  name: guid(account.id, principalId, blobDataContributor)
  properties: {
    roleDefinitionId: subscriptionResourceId('Microsoft.Authorization/roleDefinitions', blobDataContributor)
    principalId: principalId
    principalType: 'ServicePrincipal'
  }
}

// The API drains the enquiries queue when staff look (enquiry/EnquiryInbox), and moves a message it
// can't read to the poison queue: read/delete on one, add on the other, nothing more.
resource enquiriesRole 'Microsoft.Authorization/roleAssignments@2022-04-01' = {
  scope: enquiries
  name: guid(enquiries.id, principalId, queueMessageProcessor)
  properties: {
    roleDefinitionId: subscriptionResourceId('Microsoft.Authorization/roleDefinitions', queueMessageProcessor)
    principalId: principalId
    principalType: 'ServicePrincipal'
  }
}

resource enquiriesPoisonRole 'Microsoft.Authorization/roleAssignments@2022-04-01' = {
  scope: enquiriesPoison
  name: guid(enquiriesPoison.id, principalId, queueMessageSender)
  properties: {
    roleDefinitionId: subscriptionResourceId('Microsoft.Authorization/roleDefinitions', queueMessageSender)
    principalId: principalId
    principalType: 'ServicePrincipal'
  }
}

output blobEndpoint string = account.properties.primaryEndpoints.blob
output queueEndpoint string = account.properties.primaryEndpoints.queue
#disable-next-line outputs-should-not-contain-secrets // passed straight to the storefront's app settings
output enquiryQueueUrl string = empty(enquiryQueueSas) ? '' : '${account.properties.primaryEndpoints.queue}${enquiries.name}?${enquiryQueueSas}'

