// modules/containerapp.bicep  (deployed to rg-egm-<stage>)
param location string
param stage string
param domain string
param environmentName string
param logAnalyticsName string
param deployApi bool
param bindApiCertificate bool
param certificateName string
param registryServer string
param image string
param identityId string
param identityClientId string
param vaultUri string
param sqlServerFqdn string
param sqlDatabaseName string
param storageAccountName string
param seedUsers bool
param bootstrapMaintainerEmail string
param mailFrom string   // a sender configured on the ACS domain (main.bicep's mailSenderUsername)
param enquiryRepliesEnabled bool   // replying from the CRM: only where the stage sends email
param enquiryReplyFrom string      // the ACS sender for those replies (enquiries@<domain>)
param enquiryReplySignature string = ''   // '' = the API's default
param siteRebuildEnabled bool
param siteRebuildRepository string
param githubAppId string
param githubAppInstallationId string
param zoneResourceGroup string

var apiHost = 'api.${domain}'

// ---- 1. Logs and environment ----
resource logs 'Microsoft.OperationalInsights/workspaces@2023-09-01' = {
  name: logAnalyticsName
  location: location
  properties: {
    sku: { name: 'PerGB2018' }
    retentionInDays: 30
  }
}

resource env 'Microsoft.App/managedEnvironments@2024-03-01' = {
  name: environmentName
  location: location
  properties: {
    appLogsConfiguration: {
      destination: 'log-analytics'
      logAnalyticsConfiguration: {
        customerId: logs.properties.customerId
        sharedKey: logs.listKeys().primarySharedKey
      }
    }
    // Can't change after creation. Match: az containerapp env show -g rg-egm-staging -n egm-staging-env --query properties.workloadProfiles
    // If that's null, delete this line and the app's workloadProfileName.
    workloadProfiles: [ { name: 'Consumption', workloadProfileType: 'Consumption' } ]
  }
}

// ---- 2. DNS for api.<domain> ----
module apiDns 'dns.bicep' = if (deployApi) {
  scope: resourceGroup(zoneResourceGroup)
  name: 'dns-api-${stage}'
  params: {
    zoneName: domain
    cnameRecords: [ { name: 'api', target: 'api.${env.properties.defaultDomain}' } ]
    txtRecords: [ { name: 'asuid.api', values: [ env.properties.customDomainConfiguration.customDomainVerificationId ] } ]
  }
}

// ---- 3. The app ----
// Secret names in the app; each reads <stage>-<name> from the vault (1.2).
// Same order as the live app, so what-if compares like with like.
var secretNames = concat(
  [ 'db-password', 'jwt-secret', 'mfa-key' ],
  seedUsers ? [ 'seed-password' ] : [],
  [ 'mail-username', 'mail-password' ]
)
// The storefront rebuild's GitHub App key: one App serves both stages, so one shared vault secret
// (not stage-prefixed). Set by hand: docs/deployment.md, "Storefront rebuilds".
var sharedSecrets = siteRebuildEnabled ? [ { name: 'github-app-key', vaultName: 'github-app-private-key' } ] : []

var stageSecretRefs = [for s in secretNames: {
  name: s
  keyVaultUrl: '${vaultUri}secrets/${stage}-${s}'
  identity: identityId
}]
var sharedSecretRefs = [for s in sharedSecrets: {
  name: s.name
  keyVaultUrl: '${vaultUri}secrets/${s.vaultName}'
  identity: identityId
}]

// Copied from the live staging app (checklist 7.3), in the same order.
// Both environments run the 'prod' Spring profile; staging differs only by the seed variables.
var envVars = concat(
  [
    { name: 'SPRING_PROFILES_ACTIVE', value: 'prod' }
    { name: 'SITE_DOMAIN', value: domain }
    { name: 'AZURE_CLIENT_ID', value: identityClientId }
    { name: 'DB_HOST', value: sqlServerFqdn }
    { name: 'DB_NAME', value: sqlDatabaseName }
    { name: 'DB_USERNAME', value: 'egm_app' }
    { name: 'DB_PASSWORD', secretRef: 'db-password' }
    { name: 'JWT_SECRET', secretRef: 'jwt-secret' }
    { name: 'MFA_ENCRYPTION_KEY', secretRef: 'mfa-key' }
  ],
  seedUsers ? [
    { name: 'SEED_USERS_ENABLED', value: 'true' }
    { name: 'SEED_USERS_PASSWORD', secretRef: 'seed-password' }
  ] : [],
  [
    { name: 'MAIL_SMTP_USERNAME', secretRef: 'mail-username' }
    { name: 'MAIL_SMTP_PASSWORD', secretRef: 'mail-password' }
    { name: 'MAIL_FROM', value: mailFrom }
    { name: 'ENQUIRY_REPLIES_ENABLED', value: string(enquiryRepliesEnabled) }
    { name: 'ENQUIRY_REPLY_FROM', value: enquiryReplyFrom }
    { name: 'STORAGE_BLOB_ENDPOINT', value: 'https://${storageAccountName}.blob.${environment().suffixes.storage}' }
    { name: 'STORAGE_QUEUE_ENDPOINT', value: 'https://${storageAccountName}.queue.${environment().suffixes.storage}' }
  ],
  // The signature under replies sent from the CRM; left out to use the API's default
  empty(enquiryReplySignature) ? [] : [
    { name: 'ENQUIRY_REPLY_SIGNATURE', value: enquiryReplySignature }
  ],
  // Prod's first start only (6.6). Check the name against the backend's config before prod.
  empty(bootstrapMaintainerEmail) ? [] : [
    { name: 'BOOTSTRAP_MAINTAINER_EMAIL', value: bootstrapMaintainerEmail }
  ],
  // After a catalogue change the API dispatches the storefront workflow on this stage's branch
  siteRebuildEnabled ? [
    { name: 'SITE_REBUILD_ENABLED', value: 'true' }
    { name: 'SITE_REBUILD_REPOSITORY', value: siteRebuildRepository }
    { name: 'SITE_REBUILD_REF', value: stage == 'prod' ? 'main' : 'develop' }
    { name: 'GITHUB_APP_ID', value: githubAppId }
    { name: 'GITHUB_APP_INSTALLATION_ID', value: githubAppInstallationId }
    { name: 'GITHUB_APP_PRIVATE_KEY', secretRef: 'github-app-key' }
  ] : []
)

resource app 'Microsoft.App/containerApps@2024-03-01' = if (deployApi) {
  name: 'api'
  location: location
  identity: {
    type: 'UserAssigned'
    userAssignedIdentities: { '${identityId}': {} }
  }
  properties: {
    environmentId: env.id
    workloadProfileName: 'Consumption'
    configuration: {
      activeRevisionsMode: 'Single'
      ingress: {
        external: true
        targetPort: 8080
        transport: 'auto'
        allowInsecure: false
        customDomains: [
          {
            name: apiHost
            bindingType: bindApiCertificate ? 'SniEnabled' : 'Disabled'
            certificateId: bindApiCertificate ? '${env.id}/managedCertificates/${certificateName}' : null
          }
        ]
      }
      registries: [ { server: registryServer, identity: identityId } ]
      secrets: concat(stageSecretRefs, sharedSecretRefs)
    }
    template: {
      containers: [
        {
          name: 'api'
          image: image
          resources: { cpu: json('0.5'), memory: '1Gi' }
          env: envVars
        }
      ]
      scale: { minReplicas: 0, maxReplicas: 1 }
    }
  }
  dependsOn: [ apiDns ]
}

// ---- 4. Managed certificate for api.<domain> ----
resource cert 'Microsoft.App/managedEnvironments/managedCertificates@2024-03-01' = if (deployApi) {
  parent: env
  name: certificateName
  location: location
  properties: {
    subjectName: apiHost
    domainControlValidation: 'CNAME'
  }
  dependsOn: [ app ]
}

output defaultDomain string = env.properties.defaultDomain
