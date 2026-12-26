targetScope = 'subscription'

@allowed(['staging', 'prod'])
param stage string
param domain string
param location string = 'australiaeast'
param suffix string
param imageRepository string   // the repository pushed to in checklist 6.2
param imageTag string

// Pass flags (Step 4): deployApi=false on the first pass, bindApiCertificate=true from the third
param deployApi bool = true
param bindApiCertificate bool = true

param seedUsers bool = false
param emailEnabled bool = false
param linkEmailDomain bool = false        // true once the email domain is verified (6.4)
param bootstrapMaintainerEmail string = ''

// Automatic storefront rebuild (docs/deployment.md, "Storefront rebuilds"): on once the GitHub App
// exists and its key is in the vault as github-app-private-key
param siteRebuildEnabled bool = false
param githubAppId string = ''
param githubAppInstallationId string = ''
param apexTxtValues array = []            // storefront apex token(s), once Azure has issued them

// Azure SQL free offer. Each wake costs at least the auto-pause delay at 0.5 vCore, out of 100k
// vCore-seconds a month; with 60 minutes, staging used up December's allowance by the 25th.
param sqlAutoPauseDelayMinutes int = 60
// The signature under replies sent from the CRM (may contain \n); '' = the API's default (the shop name)
param enquiryReplySignature string = ''
// What happens when the month's allowance runs out: '' = the default (prod bills, staging pauses
// until the next month); set 'BillOverUsage' or 'AutoPause' to override it for a stage.
@allowed([ '', 'AutoPause', 'BillOverUsage' ])
param sqlFreeLimitExhaustionBehavior string = ''

// Enquiries from the storefront's contact form (docs/deployment.md, "Enquiries"): on once the
// Turnstile widget exists and its secret is in the vault as <stage>-turnstile-secret
param enquiriesEnabled bool = false
param enquiryQueueSasExpiry string = ''   // e.g. '2028-12-01T00:00:00Z'; renew before then
param enquiryNotifyTo string = ''         // who gets the email, e.g. enquiries@<domain>
@secure()
param turnstileSecretKey string = ''
// The function's own ACS SMTP username (separate from the API's): only where email is set up
param enquirySmtpUsername string = ''
@secure()
param enquirySmtpPassword string = ''

@secure()
param sqlAdminPassword string

// GitHub's OIDC subject prefix for this repo. It uses immutable ids (owner@id/repo@id), so renaming
// the repo or account doesn't break sign-in: gh api repos/<owner>/<repo>/actions/oidc/customization/sub
param githubSubjectPrefix string = 'repo:ABaulderstone@46916203/deli-project@1359742535'
param githubRepository string = 'ABaulderstone/deli-project' // owner/name, for the storefront rebuild's API calls

param alertEmails array
param budgetStartDate string = '2026-12-01T00:00:00Z' // first of a month, in the format Azure stores, so what-if stays quiet
param budgetEndDate string = '2036-12-01T00:00:00Z'   // Azure's default (start + 10 years); dateTimeAdd(P10Y) misses leap days

// Names the CLI chose for the hand-built staging. They only matter for the what-if in Step 2.
param logAnalyticsName string = 'log-egm-${stage}'
param apiCertificateName string = 'mc-api-${stage}'
param sharedLockName string = 'lock-egm-shared' // az lock list -g rg-egm-shared --query "[].name"

var isProd = stage == 'prod'
// The one From address for app email: ACS only sends from sender usernames configured on its
// domain (email.bicep), so the API (MAIL_FROM) and the enquiry function use this same one. They
// drifted once: the API defaulted to no-reply@ while ACS had noreply.
var mailSenderUsername = 'noreply'
var mailFrom = '${mailSenderUsername}@${domain}'
// Replies to enquiries sent from the CRM come from here, so the customer's answer lands in the
// shop's enquiries@ inbox (which needs a mail host: see the prod runsheet)
var enquirySenderUsername = 'enquiries'
var names = {
  rg: 'rg-egm-${stage}'
  sharedRg: 'rg-egm-shared'
  keyVault: 'kv-egm-${suffix}'
  registry: 'egmacr${suffix}'
  identity: 'deli-${stage}-api-id'   // the one name that keeps the deli prefix
  githubIdentity: 'id-egm-github-${stage}'
  sqlServer: 'egm-${stage}-sql-${suffix}'
  sqlDatabase: 'egm'
  storage: 'egm${stage}${suffix}'
  environment: 'egm-${stage}-env'
  crmSite: 'egm-${stage}-crm'
  storefrontSite: 'egm-${stage}-storefront'
}

// ---- Resource groups ----
resource rg 'Microsoft.Resources/resourceGroups@2024-03-01' = {
  name: names.rg
  location: location
}

// Adopts the hand-made group. Its location must match: az group show -n rg-egm-shared --query location
resource sharedRg 'Microsoft.Resources/resourceGroups@2024-03-01' = {
  name: names.sharedRg
  location: location
}

// ---- Budget on the environment's group: $25 staging, $50 prod, alerts at 40% and 100% ----
resource budget 'Microsoft.Consumption/budgets@2023-11-01' = {
  name: 'budget-${names.rg}'
  properties: {
    category: 'Cost'
    amount: isProd ? 50 : 25
    timeGrain: 'Monthly'
    timePeriod: { startDate: budgetStartDate, endDate: budgetEndDate }
    filter: {
      dimensions: { name: 'ResourceGroupName', operator: 'In', values: [ names.rg ] }
    }
    notifications: {
      actual40: { enabled: true, operator: 'GreaterThanOrEqualTo', threshold: 40, thresholdType: 'Actual', contactEmails: alertEmails }
      actual100: { enabled: true, operator: 'GreaterThanOrEqualTo', threshold: 100, thresholdType: 'Actual', contactEmails: alertEmails }
    }
  }
  dependsOn: [ rg ]
}

// ---- Locks: rg-egm-shared always, the environment's group on prod only ----
module sharedLock 'modules/lock.bicep' = {
  scope: sharedRg
  name: 'lock-shared-${stage}'
  params: { lockName: sharedLockName }
}

module envLock 'modules/lock.bicep' = if (isProd) {
  scope: rg
  name: 'lock-${stage}'
  params: { lockName: 'lock-${names.rg}' }
}

// ---- Shared: key vault and registry ----
module shared 'modules/shared.bicep' = {
  scope: sharedRg
  name: 'shared-${stage}'
  params: {
    location: location
    keyVaultName: names.keyVault
    registryName: names.registry
  }
}

// ---- Identity and its roles on the shared resources ----
module identity 'modules/identity.bicep' = {
  scope: rg
  name: 'identity-${stage}'
  params: { location: location, name: names.identity }
}

module rolesShared 'modules/roles-shared.bicep' = {
  scope: sharedRg
  name: 'roles-shared-${stage}'
  params: {
    keyVaultName: names.keyVault
    registryName: names.registry
    principalId: identity.outputs.principalId
  }
  dependsOn: [ shared ]
}

// ---- GitHub Actions: the deploy workflows' identity (OIDC) ----
module githubDeploy 'modules/github-deploy.bicep' = {
  scope: rg
  name: 'github-deploy-${stage}'
  params: {
    location: location
    name: names.githubIdentity
    githubSubjectPrefix: githubSubjectPrefix
    githubEnvironment: stage
  }
}

module rolesGithubShared 'modules/roles-github-shared.bicep' = {
  scope: sharedRg
  name: 'roles-github-shared-${stage}'
  params: {
    registryName: names.registry
    principalId: githubDeploy.outputs.principalId
  }
  dependsOn: [ shared ]
}

// ---- Data ----
module sql 'modules/sql.bicep' = {
  scope: rg
  name: 'sql-${stage}'
  params: {
    location: location
    serverName: names.sqlServer
    databaseName: names.sqlDatabase
    adminPassword: sqlAdminPassword
    freeLimitExhaustionBehavior: sqlFreeLimitExhaustionBehavior == 'BillOverUsage' || (empty(sqlFreeLimitExhaustionBehavior) && isProd) ? 'BillOverUsage' : 'AutoPause'
    autoPauseDelayMinutes: sqlAutoPauseDelayMinutes
  }
}

module storage 'modules/storage.bicep' = {
  scope: rg
  name: 'storage-${stage}'
  params: {
    location: location
    name: names.storage
    corsOrigin: 'https://crm.${domain}'
    principalId: identity.outputs.principalId
    enquiryQueueSasExpiry: enquiriesEnabled ? enquiryQueueSasExpiry : ''
  }
}

// ---- Front ends ----
module staticSites 'modules/staticsites.bicep' = {
  scope: rg
  name: 'staticsites-${stage}'
  params: {
    crmName: names.crmSite
    storefrontName: names.storefrontSite
    domain: domain
    zoneResourceGroup: names.sharedRg
    enquiriesEnabled: enquiriesEnabled
    enquiryQueueUrl: storage.outputs.enquiryQueueUrl
    turnstileSecretKey: turnstileSecretKey
    enquiryNotifyTo: enquiryNotifyTo
    enquiryMailFrom: mailFrom
    enquirySmtpHost: emailEnabled && !empty(enquirySmtpUsername) ? 'smtp.azurecomm.net' : ''
    enquirySmtpUsername: enquirySmtpUsername
    enquirySmtpPassword: enquirySmtpPassword
  }
}

// ---- API ----
module containerApp 'modules/containerapp.bicep' = {
  scope: rg
  name: 'containerapp-${stage}'
  params: {
    location: location
    stage: stage
    domain: domain
    environmentName: names.environment
    logAnalyticsName: logAnalyticsName
    deployApi: deployApi
    bindApiCertificate: bindApiCertificate
    certificateName: apiCertificateName
    registryServer: shared.outputs.registryLoginServer
    image: '${shared.outputs.registryLoginServer}/${imageRepository}:${imageTag}'
    identityId: identity.outputs.id
    identityClientId: identity.outputs.clientId
    vaultUri: shared.outputs.vaultUri
    sqlServerFqdn: sql.outputs.serverFqdn
    sqlDatabaseName: names.sqlDatabase
    storageAccountName: names.storage
    mailFrom: mailFrom
    enquiryRepliesEnabled: emailEnabled
    enquiryReplyFrom: '${enquirySenderUsername}@${domain}'
    enquiryReplySignature: enquiryReplySignature
    seedUsers: seedUsers
    bootstrapMaintainerEmail: bootstrapMaintainerEmail
    siteRebuildEnabled: siteRebuildEnabled
    siteRebuildRepository: githubRepository
    githubAppId: githubAppId
    githubAppInstallationId: githubAppInstallationId
    zoneResourceGroup: names.sharedRg
  }
  // The app pulls its image and reads its secrets as the identity on first start
  dependsOn: [ rolesShared, storage ]
}

// ---- Email (prod) ----
module email 'modules/email.bicep' = if (emailEnabled) {
  scope: rg
  name: 'email-${stage}'
  params: {
    stage: stage
    domain: domain
    linkEmailDomain: linkEmailDomain
    senderUsernames: [ mailSenderUsername, enquirySenderUsername ]
    apexTxtValues: apexTxtValues
    zoneResourceGroup: names.sharedRg
  }
}

output apiFqdn string = 'api.${domain}'
output environmentDefaultDomain string = containerApp.outputs.defaultDomain
output githubDeployClientId string = githubDeploy.outputs.clientId // AZURE_CLIENT_ID on the GitHub environment
