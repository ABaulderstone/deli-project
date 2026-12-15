// modules/identity.bicep  (deployed to rg-egm-<stage>)
param location string
param name string

resource apiIdentity 'Microsoft.ManagedIdentity/userAssignedIdentities@2023-01-31' = {
  name: name
  location: location
}

output id string = apiIdentity.id
output principalId string = apiIdentity.properties.principalId
output clientId string = apiIdentity.properties.clientId   // becomes AZURE_CLIENT_ID
