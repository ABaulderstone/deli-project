// bootstrap/github-infra.bicep: deployed ONCE by hand, by a subscription Owner, before the
// "Deploy infra" workflow can run. It creates the identity that workflow signs in as.
//
//   az deployment sub create -l australiaeast -n github-infra \
//     -f infra/bootstrap/github-infra.bicep
//
// githubSubjectPrefix is the repo's OIDC subject prefix (immutable ids, so a rename doesn't break it):
//   gh api repos/<owner>/<repo>/actions/oidc/customization/sub --jq .sub_claim_prefix
//
// Then set the output clientId as AZURE_CLIENT_ID on the repo's `infra` GitHub environment.
//
// The identity is Owner of the subscription (main.bicep creates resource groups, role
// assignments and locks), so the `infra` environment must require a reviewer and only accept
// the develop and main branches. Deleting this identity (or its federated credential) cuts
// GitHub off at once; re-running this file restores it.
targetScope = 'subscription'

param githubSubjectPrefix string = 'repo:ABaulderstone@46916203/deli-project@1359742535'
param location string = 'australiaeast'
param sharedRgName string = 'rg-egm-shared'

var owner = '8e3af657-a8ff-443c-a75c-2fe8c4bcb635'

resource sharedRg 'Microsoft.Resources/resourceGroups@2024-03-01' existing = {
  name: sharedRgName
}

module identity 'github-infra-identity.bicep' = {
  scope: sharedRg
  name: 'github-infra-identity'
  params: { location: location, githubSubjectPrefix: githubSubjectPrefix }
}

resource ownerRole 'Microsoft.Authorization/roleAssignments@2022-04-01' = {
  name: guid(subscription().id, 'github-infra', owner)
  properties: {
    roleDefinitionId: subscriptionResourceId('Microsoft.Authorization/roleDefinitions', owner)
    principalId: identity.outputs.principalId
    principalType: 'ServicePrincipal'
  }
}

output clientId string = identity.outputs.clientId
