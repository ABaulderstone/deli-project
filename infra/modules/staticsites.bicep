// modules/staticsites.bicep  (deployed to rg-egm-<stage>)
param crmName string
param storefrontName string
param domain string
param zoneResourceGroup string
param location string = 'eastasia'   // Static Web Apps isn't offered in Australia East (checklist 9.1)

// The storefront's contact-form function (storefront/api). Off until Turnstile and the
// notification address are set up (docs/deployment.md, "Enquiries"); without these app settings
// the function answers 503 and the form says to call.
param enquiriesEnabled bool = false
@secure()
param enquiryQueueUrl string = ''
@secure()
param turnstileSecretKey string = ''
param enquiryNotifyTo string = ''
param enquiryMailFrom string = ''
param enquirySmtpHost string = ''         // smtp.azurecomm.net where email is set up; empty = no email
param enquirySmtpUsername string = ''
@secure()
param enquirySmtpPassword string = ''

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

// The whole set: a deploy replaces whatever was there, so set them here, never in the portal
resource storefrontSettings 'Microsoft.Web/staticSites/config@2023-12-01' = if (enquiriesEnabled) {
  parent: storefront
  name: 'appsettings'
  properties: union(
    {
      ENQUIRY_QUEUE_URL: enquiryQueueUrl
      TURNSTILE_SECRET_KEY: turnstileSecretKey
    },
    empty(enquirySmtpHost) ? {} : {
      SMTP_HOST: enquirySmtpHost
      SMTP_PORT: '587'
      SMTP_USERNAME: enquirySmtpUsername
      SMTP_PASSWORD: enquirySmtpPassword
      MAIL_FROM: enquiryMailFrom
      ENQUIRY_NOTIFY_TO: enquiryNotifyTo
    }
  )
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
