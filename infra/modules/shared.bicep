// modules/shared.bicep  (deployed to rg-egm-shared)
param location string
param keyVaultName string
param registryName string

resource vault 'Microsoft.KeyVault/vaults@2023-07-01' = {
  name: keyVaultName
  location: location
  properties: {
    tenantId: subscription().tenantId
    sku: { family: 'A', name: 'standard' }
    enableRbacAuthorization: true        // roles, not access policies (1.3)
    enabledForTemplateDeployment: true   // lets az.getSecret() read it (1.2)
    enableSoftDelete: true
    softDeleteRetentionInDays: 90        // fixed at creation: copy the live value
    // enablePurgeProtection: true       // add only if the live vault has it; it can't be turned off
  }
}

resource registry 'Microsoft.ContainerRegistry/registries@2023-07-01' = {
  name: registryName
  location: location
  sku: { name: 'Basic' }
  properties: { adminUserEnabled: false }
}

output vaultUri string = vault.properties.vaultUri               // ends in '/'
output registryLoginServer string = registry.properties.loginServer
