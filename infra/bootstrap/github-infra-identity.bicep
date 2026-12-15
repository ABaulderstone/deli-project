// bootstrap/github-infra-identity.bicep  (deployed to rg-egm-shared by github-infra.bicep)
param location string
param githubSubjectPrefix string

resource infraIdentity 'Microsoft.ManagedIdentity/userAssignedIdentities@2023-01-31' = {
  name: 'id-egm-github-infra'
  location: location
}

resource github 'Microsoft.ManagedIdentity/userAssignedIdentities/federatedIdentityCredentials@2023-01-31' = {
  parent: infraIdentity
  name: 'github-infra'
  properties: {
    issuer: 'https://token.actions.githubusercontent.com'
    subject: '${githubSubjectPrefix}:environment:infra'
    audiences: [ 'api://AzureADTokenExchange' ]
  }
}

output principalId string = infraIdentity.properties.principalId
output clientId string = infraIdentity.properties.clientId
