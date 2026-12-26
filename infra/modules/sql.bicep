// modules/sql.bicep  (deployed to rg-egm-<stage>)
param location string
param serverName string
param databaseName string
@secure()
param adminPassword string
@allowed([ 'AutoPause', 'BillOverUsage' ])
param freeLimitExhaustionBehavior string
// Minutes idle before the database pauses (15 is the shortest). Each wake costs at least this long
// at minCapacity, so it decides how far the free allowance stretches.
@minValue(15)
param autoPauseDelayMinutes int = 60

resource server 'Microsoft.Sql/servers@2023-08-01-preview' = {
  name: serverName
  location: location
  properties: {
    administratorLogin: 'sqladmin'
    administratorLoginPassword: adminPassword
    minimalTlsVersion: '1.2'
    publicNetworkAccess: 'Enabled'
  }
}

// 0.0.0.0–0.0.0.0 = "allow Azure services". Your own machine gets a rule by hand (4.2).
resource allowAzure 'Microsoft.Sql/servers/firewallRules@2023-08-01-preview' = {
  parent: server
  name: 'AllowAzureServices'
  properties: { startIpAddress: '0.0.0.0', endIpAddress: '0.0.0.0' }
}

resource db 'Microsoft.Sql/servers/databases@2023-08-01-preview' = {
  parent: server
  name: databaseName
  location: location
  sku: { name: 'GP_S_Gen5', tier: 'GeneralPurpose', family: 'Gen5', capacity: 2 }
  properties: {
    useFreeLimit: true
    freeLimitExhaustionBehavior: freeLimitExhaustionBehavior
    autoPauseDelay: autoPauseDelayMinutes
    minCapacity: json('0.5')
    maxSizeBytes: 34359738368            // 32 GB, the free offer's limit
    requestedBackupStorageRedundancy: 'Local'
  }
}

output serverFqdn string = server.properties.fullyQualifiedDomainName
