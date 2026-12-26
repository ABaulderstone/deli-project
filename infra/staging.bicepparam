// staging.bicepparam
using 'main.bicep'

param stage = 'staging'
param domain = 'egmstaging.dev'
param location = 'australiaeast'
param suffix = '7k2p'
param imageTag = '3307fa8'
param seedUsers = true
// Database (Azure SQL free offer): pause after 15 idle minutes, the shortest, so each wake (a CRM
// session, a nightly build) costs a quarter of what 60 did. December 2026's allowance ran out on
// the 25th; until 2027-01-01 staging bills past it instead of pausing for the rest of the month.
// REMOVE the BillOverUsage line in January 2027 (back to pausing when the allowance runs out).
param sqlAutoPauseDelayMinutes = 15
param sqlFreeLimitExhaustionBehavior = 'BillOverUsage'
param emailEnabled = false
param bindApiCertificate = true
// Automatic storefront rebuild (docs/deployment.md, "Storefront rebuilds"); the App's key is the
// vault secret github-app-private-key
param siteRebuildEnabled = true
param githubAppId = '6226403'
param githubAppInstallationId = '193100686'
param alertEmails = [ 'alex.baulderstone@gmail.com' ]
param sqlAdminPassword = az.getSecret('f9fb7d88-d6c4-4aff-8f09-d6007d4cf73a', 'rg-egm-shared', 'kv-egm-7k2p', 'staging-sql-admin-password')

// Enquiries from the storefront's contact form (docs/deployment.md, "Enquiries"). Staging has no
// email (emailEnabled = false), so enquiries are queued for the CRM without a notification. The
// Turnstile secret is the vault secret staging-turnstile-secret; its site key is the staging
// environment's TURNSTILE_SITE_KEY variable in GitHub.
param enquiriesEnabled = true
param enquiryQueueSasExpiry = '2028-12-01T00:00:00Z' // the function's queue SAS: renew before then
param turnstileSecretKey = az.getSecret('f9fb7d88-d6c4-4aff-8f09-d6007d4cf73a', 'rg-egm-shared', 'kv-egm-7k2p', 'staging-turnstile-secret')

// Only for the what-if against the hand-built staging (Step 2); delete these after the teardown
param logAnalyticsName = 'workspace-rgegmstagingqzJu'
param apiCertificateName = 'mc-egm-staging-en-api-egmstaging-d-0232'
param sharedLockName = 'keep-shared'
param imageRepository = 'deli-api'
