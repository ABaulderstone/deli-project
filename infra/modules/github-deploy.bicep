// modules/github-deploy.bicep  (deployed to rg-egm-<stage>)
// The identity the deploy workflows sign in as (OIDC: no secret is stored in GitHub).
// Only jobs running in the repo's GitHub environment named <stage> can use it, and that environment
// only accepts its own branch (develop for staging, main for prod; set in the repo's settings).
param location string
param name string
param githubSubjectPrefix string // e.g. repo:owner@id/repo@id (main.bicep)
param githubEnvironment string // the GitHub environment, named after the stage

var contributor = 'b24988ac-6180-42a0-ab88-20f7382dd24c'

resource deployIdentity 'Microsoft.ManagedIdentity/userAssignedIdentities@2023-01-31' = {
  name: name
  location: location
}

resource github 'Microsoft.ManagedIdentity/userAssignedIdentities/federatedIdentityCredentials@2023-01-31' = {
  parent: deployIdentity
  name: 'github-${githubEnvironment}'
  properties: {
    issuer: 'https://token.actions.githubusercontent.com'
    subject: '${githubSubjectPrefix}:environment:${githubEnvironment}'
    audiences: [ 'api://AzureADTokenExchange' ]
  }
}

// Contributor on this stage's group only: update the container app, read the Static Web Apps'
// deployment tokens. It can't touch the other stage, role assignments or locks.
resource deployer 'Microsoft.Authorization/roleAssignments@2022-04-01' = {
  name: guid(resourceGroup().id, deployIdentity.id, contributor)
  properties: {
    roleDefinitionId: subscriptionResourceId('Microsoft.Authorization/roleDefinitions', contributor)
    principalId: deployIdentity.properties.principalId
    principalType: 'ServicePrincipal'
  }
}

output principalId string = deployIdentity.properties.principalId
output clientId string = deployIdentity.properties.clientId // the GitHub environment's AZURE_CLIENT_ID
