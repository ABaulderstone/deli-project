// modules/email.bicep  (deployed to rg-egm-prod)
param stage string
param domain string
param linkEmailDomain bool
param apexTxtValues array
param zoneResourceGroup string
// From addresses on the domain: main.bicep passes noreply (app mail, enquiry notifications) and
// enquiries (replies from the CRM, so customers' answers reach the shop's inbox)
param senderUsernames array = [ 'noreply' ]
param dmarcValue string = 'v=DMARC1; p=none'  // tighten to p=quarantine once mail is flowing cleanly

resource emailService 'Microsoft.Communication/emailServices@2023-04-01' = {
  name: 'egm-${stage}-email'
  location: 'global'
  properties: { dataLocation: 'Australia' }
}

resource emailDomain 'Microsoft.Communication/emailServices/domains@2023-04-01' = {
  parent: emailService
  name: domain
  location: 'global'
  properties: {
    domainManagement: 'CustomerManaged'
    userEngagementTracking: 'Disabled'
  }
}

resource senders 'Microsoft.Communication/emailServices/domains/senderUsernames@2023-04-01' = [for username in senderUsernames: {
  parent: emailDomain
  name: username
  properties: { username: username, displayName: 'European Grocery Market' }
}]

resource acs 'Microsoft.Communication/communicationServices@2023-04-01' = {
  name: 'egm-${stage}-acs'
  location: 'global'
  properties: {
    dataLocation: 'Australia'
    linkedDomains: linkEmailDomain ? [ emailDomain.id ] : []
  }
}

var records = emailDomain.properties.verificationRecords   // Domain, SPF, DKIM, DKIM2

module emailDns 'dns.bicep' = {
  scope: resourceGroup(zoneResourceGroup)
  name: 'dns-email-${stage}'
  params: {
    zoneName: domain
    cnameRecords: [
      { name: records.DKIM.name, target: records.DKIM.value }
      { name: records.DKIM2.name, target: records.DKIM2.value }
    ]
    txtRecords: [
      // Every TXT value at the apex, in one list: anything left out is deleted on deploy
      { name: '@', values: concat([ records.Domain.value, records.SPF.value ], apexTxtValues) }
      { name: '_dmarc', values: [ dmarcValue ] }
    ]
  }
}

output acsName string = acs.name
