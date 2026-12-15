// modules/staticsites.bicep  (deployed to rg-egm-<stage>)
param crmName string
param storefrontName string
param domain string
param zoneResourceGroup string
param location string = 'eastasia'   // Static Web Apps isn't offered in Australia East (checklist 9.1)

resource crm 'Microsoft.Web/staticSites@2023-12-01' = {
  name: crmName
  location: location
  sku: { name: 'Free', tier: 'Free' }
  properties: {}   // no repository: files are uploaded with the deployment token
}

resource storefront 'Microsoft.Web/staticSites@2023-12-01' = {
  name: storefrontName
  location: location
  sku: { name: 'Free', tier: 'Free' }
  properties: {}
}

module crmDns 'dns.bicep' = {
  scope: resourceGroup(zoneResourceGroup)
  name: 'dns-${crmName}'
  params: {
    zoneName: domain
    cnameRecords: [ { name: 'crm', target: crm.properties.defaultHostname } ]
  }
}

resource crmDomain 'Microsoft.Web/staticSites/customDomains@2023-12-01' = {
  parent: crm
  name: 'crm.${domain}'
  properties: { validationMethod: 'cname-delegation' }
  dependsOn: [ crmDns ]
}

output crmHostname string = crm.properties.defaultHostname
output storefrontHostname string = storefront.properties.defaultHostname
