// prod.bicepparam
using 'main.bicep'

param stage = 'prod'
param domain = '<shop domain>'
param location = 'australiaeast'
param suffix = '7k2p'
param imageTag = '<the exact tag tested on staging>'
param seedUsers = false
param emailEnabled = true
param linkEmailDomain = false            // true after 6.4 verifies the domain
param bindApiCertificate = false         // true on the third pass (6.6)
param bootstrapMaintainerEmail = '<your support address>'  // clear after first sign-in (6.7)
param apexTxtValues = []                 // add the storefront token in 6.7
// Automatic storefront rebuild (docs/deployment.md, "Storefront rebuilds"). The same GitHub App,
// installation and vault secret (github-app-private-key) as staging; prod dispatches on main.
param siteRebuildEnabled = true
param githubAppId = '6226403'
param githubAppInstallationId = '193100686'
param alertEmails = [ '<your email>' ]
param sharedLockName = '<same as staging>'
param sqlAdminPassword = az.getSecret('f9fb7d88-d6c4-4aff-8f09-d6007d4cf73a', 'rg-egm-shared', 'kv-egm-7k2p', 'prod-sql-admin-password')
param imageRepository = 'deli-api'
