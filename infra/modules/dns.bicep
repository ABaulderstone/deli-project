// modules/dns.bicep  (deployed to rg-egm-shared)
param zoneName string
param cnameRecords array = []   // [ { name: 'crm', target: 'x.azurestaticapps.net' } ]
param txtRecords array = []     // [ { name: '@', values: [ 'v=spf1 ...', 'ms-domain-verification=...' ] } ]
param ttl int = 3600

resource zone 'Microsoft.Network/dnsZones@2018-05-01' existing = {
  name: zoneName
}

resource cnames 'Microsoft.Network/dnsZones/CNAME@2018-05-01' = [for r in cnameRecords: {
  parent: zone
  name: r.name
  properties: {
    TTL: ttl
    CNAMERecord: { cname: r.target }
  }
}]

resource txts 'Microsoft.Network/dnsZones/TXT@2018-05-01' = [for r in txtRecords: {
  parent: zone
  name: r.name
  properties: {
    TTL: ttl
    TXTRecords: map(r.values, v => { value: [ v ] })
  }
}]
