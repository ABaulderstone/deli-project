// staging.bicepparam
using 'main.bicep'

param stage = 'staging'
param domain = 'egmstaging.dev'
param location = 'australiaeast'
param suffix = '7k2p'
param imageTag = '3307fa8'
param seedUsers = true
param emailEnabled = false
param bindApiCertificate = true
// Automatic storefront rebuild (docs/deployment.md, "Storefront rebuilds"); the App's key is the
// vault secret github-app-private-key
param siteRebuildEnabled = true
param githubAppId = '6226403'
param githubAppInstallationId = '193100686'
param alertEmails = [ 'alex.baulderstone@gmail.com' ]
param sqlAdminPassword = az.getSecret('f9fb7d88-d6c4-4aff-8f09-d6007d4cf73a', 'rg-egm-shared', 'kv-egm-7k2p', 'staging-sql-admin-password')

// Only for the what-if against the hand-built staging (Step 2); delete these after the teardown
param logAnalyticsName = 'workspace-rgegmstagingqzJu'
param apiCertificateName = 'mc-egm-staging-en-api-egmstaging-d-0232'
param sharedLockName = 'keep-shared'
param imageRepository = 'deli-api'
