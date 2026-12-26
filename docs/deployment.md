# Deployment: branches, workflows and one-time setup

How code gets from a feature branch to staging and production, and the settings in Azure and GitHub that make it work. The infrastructure itself is `infra/main.bicep` (one deployment per stage, parameters in `infra/<stage>.bicepparam`).

## Branches

| Branch | What it is | Deploys to |
|--------|------------|------------|
| `feature/*`, `refactor/*` | Work in progress, branched from `develop` | nowhere (PR checks only) |
| `develop` | The integration branch: everything merged and waiting for release | **staging**, on every merge |
| `main` | What's live | **prod**, on every merge |
| `hotfix/*` | An urgent prod fix, branched from `main` | nowhere (PR checks only) |

- **Day to day:** branch from `develop`, PR into `develop`. Merging deploys staging.
- **Release:** when staging looks right, open a PR from `develop` into `main` (title "Release: …", listing what's in it). Merging deploys prod. Prod gets the **same backend image** staging ran: images are tagged with the hash of `backend/`'s tree, which a merge doesn't change, so the prod deploy finds the image and only points the container app at it.
- **Hotfix:** branch from `main`, PR into `main` (deploys prod), then PR `main` into `develop` straight away so the fix isn't lost by the next release.
- `develop` and `main` only change through PRs. The maintainer merges every PR.

## Workflows

| Workflow | Trigger | Does |
|----------|---------|------|
| `backend-tests.yml`, `crm-tests.yml`, `storefront-tests.yml` | PRs into `develop` or `main`, pushes to either (path-filtered) | the test suites; on `main` pushes only, the README's test badges |
| `infra-check.yml` | PRs touching `infra/` | builds the Bicep and parameter files, rejects placeholders |
| `deploy-backend.yml` | push to `develop`/`main` touching `backend/`, or by hand | builds and pushes the image to ACR (unless that tree's image already exists), `az containerapp update`, waits for `GET /auth/csrf` → 204 through the cold start |
| `deploy-crm.yml` | push touching `crm/`, or by hand | `npm run build` with `VITE_API_URL=https://api.<domain>`, uploads `crm/dist` to the CRM Static Web App |
| `deploy-storefront.yml` | push touching `storefront/`, by hand, **nightly** (00:05 AEST), and **from the API** about 5 minutes after a catalogue change (see "Storefront rebuilds") | builds from the stage's own `GET /public/catalog` (with `SITE_DOMAIN`), uploads to the storefront Static Web App. Staging gets `X-Robots-Tag: noindex` and a disallow-all `robots.txt` |
| `deploy-infra.yml` | by hand only, `what-if` or `deploy` | `az deployment sub what-if` / `create` with `infra/<stage>.bicepparam`, keeping the image that's running |

The branch picks the stage everywhere: a run on `develop` deploys staging, a run on `main` deploys prod. To redeploy by hand, run the workflow from the Actions tab on that branch. The nightly storefront build starts one run per branch for the same reason (`gh workflow run … --ref develop`, then `--ref main`).

Prod deploys are skipped until the repo variable `PROD_DEPLOYS_ENABLED` is `true`, so merges into `main` don't fail while prod doesn't exist.

### How the workflows sign in to Azure

OIDC, with no secrets stored in GitHub. Each GitHub environment has a user-assigned managed identity in Azure whose federated credential trusts `<subject prefix>:environment:<name>`. The repo uses GitHub's immutable subjects, so the prefix is `repo:<owner>@<owner id>/<repo>@<repo id>` (`githubSubjectPrefix` in the templates; read it with `gh api repos/<owner>/<repo>/actions/oidc/customization/sub`), and renaming the repo or account doesn't break sign-in. Only a job running in that environment can get a token, and each environment only accepts its own branch.

| GitHub environment | Branches allowed | Azure identity | Can do |
|--------------------|------------------|----------------|--------|
| `staging` | `develop` | `id-egm-github-staging` (`rg-egm-staging`, from `main.bicep`) | Contributor on `rg-egm-staging`, AcrPush on the shared registry |
| `prod` | `main` | `id-egm-github-prod` (`rg-egm-prod`, from `main.bicep`) | Contributor on `rg-egm-prod`, AcrPush on the shared registry |
| `infra` | `develop`, `main` | `id-egm-github-infra` (`rg-egm-shared`, from `infra/bootstrap/github-infra.bicep`) | **Owner** of the subscription, so **required reviewer** |

The Static Web Apps' deployment tokens are read with `az staticwebapp secrets list` during each deploy, so they aren't stored in GitHub either. Resetting one in the portal needs no change here.

## One-time setup

In this order. The first two need a subscription Owner at a terminal (`az login`).

1. **Bootstrap the infra identity:**
   ```bash
   az deployment sub create -l australiaeast -n github-infra \
     -f infra/bootstrap/github-infra.bicep
   ```
   Note the `clientId` output.
2. **Deploy staging's Bicep once more** (as you have been, or through step 5 below once the `infra` environment exists), so `id-egm-github-staging` exists. Its client id is the `githubDeployClientId` output.
3. **GitHub repo variables** (Settings → Secrets and variables → Actions → Variables): `AZURE_TENANT_ID`, `AZURE_SUBSCRIPTION_ID`, `AZURE_SUFFIX` (the `suffix` in the `.bicepparam`, e.g. `7k2p`). Leave `PROD_DEPLOYS_ENABLED` unset until prod exists.
4. **GitHub environments** (Settings → Environments). For each, set *Deployment branches and tags* → *Selected branches* as in the table above, and its variables:
   - `staging`: `AZURE_CLIENT_ID` (staging's `githubDeployClientId`), `SITE_DOMAIN` (staging's domain)
   - `prod`: the same for prod, once it exists. Optionally a required reviewer, so the release PR's merge waits for one more click before going live.
   - `infra`: `AZURE_CLIENT_ID` (the bootstrap's `clientId`), and **Required reviewers: the maintainer**.
5. **Create `develop`** from `main` and make it the **default branch** (Settings → General), so new PRs target it.
6. **Protect `develop` and `main`** (Settings → Rules → Rulesets): require a pull request before merging, block force pushes and deletion. Don't add the path-filtered test workflows as *required* checks: a check that doesn't run (a CRM-only PR has no backend run) would block the merge forever.
7. Run **Deploy backend**, **Deploy CRM** and **Deploy storefront** by hand on `develop` once, to check staging end to end.

### When prod is ready

1. Fill in `infra/prod.bicepparam` and run **Deploy infra** on `main` (`what-if`, then `deploy`), following the pass flags in it.
2. Set the `prod` environment's `AZURE_CLIENT_ID` and `SITE_DOMAIN`.
3. Set the repo variable `PROD_DEPLOYS_ENABLED=true`, then run the three app deploys by hand on `main`.

## Storefront rebuilds

The storefront is static, so a change made in the CRM (a product, category, variant, image, the opening hours or the banner) reaches the website when "Deploy storefront" next runs. The API starts that run itself, about 5 minutes after the last change.

```mermaid
sequenceDiagram
    participant CRM
    participant API
    participant GitHub as GitHub Actions
    CRM->>API: save (e.g. PUT /shop/hours)
    API->>API: commit, then SiteChangedEvent
    API->>GitHub: workflow_dispatch on develop/main (delay_minutes 5)
    Note over GitHub: debounce job waits 5 min
    CRM->>API: another save 2 min later
    API->>GitHub: workflow_dispatch again
    Note over GitHub: the first run's wait is cancelled, a new 5 min wait starts
    GitHub->>API: GET /public/catalog (build), then upload to Static Web Apps
```

- **In the API** (`backend/.../siterebuild`): catalogue writes call `SiteChanges.changed(...)` inside their transaction, and `SiteRebuildListener` dispatches after the commit, on its own thread. A rolled-back write starts nothing, and staff never wait on GitHub. A change within 60 s of the last dispatch sends nothing more, because that dispatch's build starts later and includes it. Failures are logged as warnings, and the nightly build is the backstop.
- **In the workflow:** the `debounce` job sleeps `delay_minutes` in a concurrency group that cancels the previous waiting run, so a burst of edits makes one build, and the cancelled runs show in the Actions history as cancelled. A run's name says what changed ("Rebuild: opening hours changed"), never which item: the Actions history is public.
- **The stage comes from the branch:** the staging API dispatches on `develop`, prod on `main` (`SITE_REBUILD_REF`, set by Bicep).

### Seeing it, and "Publish changes now"

The CRM's **Site details** page starts with a **Website** card: when the site was last published (the last successful "Deploy to …" job), when the last build was asked for, and whether changes are waiting ("publishing at about 4:25 pm") or being published. The API reads this from GitHub (`GET /site/build`, cached 10 s), so it needs nothing stored.

**Publish changes now** (`POST /site/build`) dispatches the workflow with `delay_minutes: 0`. Every dispatched run passes through the `debounce` job, so this run cancels one that's still waiting and goes straight to "Deploy to …"; if a deploy is already running, it queues behind it. Its run is named "Rebuild: published from the CRM". If GitHub refuses, staff see a message saying changes still go live on their own.

The status depends on the workflow's job names ("Wait for more changes", "Deploy to …"): renaming a job means changing `SiteBuildStatus` too.

### Setting it up (once, then per stage)

The API signs in as a **GitHub App**: not tied to a personal account, and its key doesn't expire.

1. **Create the App** (GitHub → Settings → Developer settings → GitHub Apps → New):
   - name, e.g. "<shop> storefront rebuild"; homepage: the repo
   - **Webhook: off**
   - Repository permissions: **Actions: Read and write** (Metadata: Read-only comes with it). Nothing else.
   - "Only on this account"
2. **Install it** on the repo only (the App's page → Install App → Only select repositories). The installation id is the number at the end of the installation's settings URL (`.../installations/<id>`). The App id is on the App's General page.
3. **Generate a private key** (General → Private keys). GitHub downloads a PKCS#1 file, which the JDK can't read, so convert it and store it:
   ```bash
   openssl pkcs8 -topk8 -nocrypt -in ~/Downloads/<app>.private-key.pem -out github-app.pkcs8.pem
   az keyvault secret set --vault-name kv-egm-<suffix> -n github-app-private-key -f github-app.pkcs8.pem
   rm github-app.pkcs8.pem ~/Downloads/<app>.private-key.pem
   ```
   One App and one secret serve both stages (the secret isn't stage-prefixed).
4. **Turn it on for a stage:** in `infra/<stage>.bicepparam` set `siteRebuildEnabled = true`, `githubAppId` and `githubAppInstallationId` (neither is secret), then run **Deploy infra** on that stage's branch (`what-if`, then `deploy`). The container app gets the `SITE_REBUILD_*` and `GITHUB_APP_*` variables and the key from the vault. With the flag on and a value missing, the API refuses to start, naming it. Both parameter files already have it on, so prod gets it with its first deploy.
5. **Check:** change the hours in the CRM. A "Rebuild: opening hours changed" run appears with "Wait for more changes" running, and about 5 minutes later "Deploy to staging" runs.

To rotate the key: generate a new one, convert it, `az keyvault secret set` again, then `az containerapp revision restart` (or wait up to 30 minutes), then delete the old key on GitHub. At handover, transfer the App to the new owner (App settings → Advanced) or create a new one and repeat steps 1 to 4.

## Enquiries

The storefront's contact form posts to **its own function** (`storefront/api`, a Static Web Apps managed function at `/api/enquiries`), never to the API: a customer can't wait through a cold start. The function checks Cloudflare Turnstile, puts the enquiry on the **`enquiries` Storage queue** and emails the shop (Reply-To: the customer). The API moves queued enquiries into its database when staff look (the CRM's Enquiries list or the dashboard), so an enquiry never wakes the API or the database.

```mermaid
sequenceDiagram
    participant Browser
    participant Fn as Storefront function
    participant Q as Storage queue
    participant Mail as ACS (SMTP)
    participant API
    Browser->>Fn: POST /api/enquiries (+ Turnstile token)
    Fn->>Fn: honeypot, fields, Turnstile
    Fn->>Q: add message (never expires)
    Fn->>Mail: email the shop
    Fn-->>Browser: 202
    Note over API: later, when staff open the CRM
    API->>Q: receive, save, delete
```

- **Deploys:** "Deploy storefront" builds the function (`npm ci`, `npm run build`, `npm prune --omit=dev`) and uploads it with the site (`api_location`). The runtime is `platform.apiRuntime` in `storefront/public/staticwebapp.config.json` (`node:22`; confirmed on staging 2026-12-26: the upload log says "Functions Runtime: ~4, node version: 22").
- **Settings** are the storefront's app settings, owned by the Bicep (`infra/modules/staticsites.bicep`). A deploy replaces the whole set, so never edit them in the portal. Managed functions have no managed identity, so the function gets `ENQUIRY_QUEUE_URL`: the queue URL with an **account SAS that can only add messages** (made by `infra/modules/storage.bicep`). If it leaks, nothing can be read with it.
- **Without its settings** (`enquiriesEnabled = false`) the function answers 503 and the form tells customers to call. **Without `TURNSTILE_SITE_KEY`** in the GitHub environment, the built form isn't connected at all and says so.
- **Without email** (staging has `emailEnabled = false`), enquiries are still queued, with no email sent.
- **The API's side** needs nothing per stage beyond Deploy infra: Bicep creates both queues, gives the API's identity "Storage Queue Data Message Processor" on `enquiries` and "Message Sender" on `enquiries-poison`, and sets `STORAGE_QUEUE_ENDPOINT`. An API deployed before that runs with enquiries off (a WARN at startup) and picks up everything waiting once Deploy infra has run.
- **Replying from the CRM** (`POST /enquiries/{id}/replies`) sends as **`enquiries@<domain>`**, a second ACS sender username that Bicep adds next to `noreply` (`main.bicep`'s `enquirySenderUsername`). It's on only where `emailEnabled` (infra sets `ENQUIRY_REPLIES_ENABLED`), so staging's CRM offers just "Reply by email". Customers' answers go to `enquiries@`, which therefore needs a mail host (a mailbox or a forwarder) on prod. The signature under replies is `enquiryReplySignature` in the `.bicepparam` (`\n` for new lines; empty = the shop's name).
- **The poison queue** holds messages the API couldn't read or save (it logs each message id and why). Look at them in the portal's Storage browser; they never expire.

### Setting it up (per stage)

1. **Turnstile** (free, in the Cloudflare account): Turnstile → Add widget, mode "Managed", hostnames: the stage's site domain (staging and prod can share one widget, or use one each). Then:
   - the **site key** goes in the GitHub environment as variable `TURNSTILE_SITE_KEY` (public: it's in the page);
   - the **secret key** goes in the vault: `az keyvault secret set --vault-name kv-egm-<suffix> -n <stage>-turnstile-secret --value '<secret>'`.
2. **Email (wherever `emailEnabled` is true):** give the function its own ACS SMTP username, set up the same way as the API's (an Entra app registration with a client secret, allowed to send through the Communication Services resource, plus an SMTP username on it), but separate, so either can be revoked alone. Store the client secret as `<stage>-enquiry-mail-password`. It expires (24 months at most), so put the date on the rotation calendar.
3. **In `infra/<stage>.bicepparam`** add:
   ```bicep
   param enquiriesEnabled = true
   param enquiryQueueSasExpiry = '2028-12-01T00:00:00Z' // a fixed date, so what-if stays quiet
   param enquiryNotifyTo = 'enquiries@<domain>'
   param turnstileSecretKey = az.getSecret('<subscription id>', 'rg-egm-shared', 'kv-egm-<suffix>', '<stage>-turnstile-secret')
   // only where email is set up (step 2):
   param enquirySmtpUsername = '<ACS SMTP username>'
   param enquirySmtpPassword = az.getSecret('<subscription id>', 'rg-egm-shared', 'kv-egm-<suffix>', '<stage>-enquiry-mail-password')
   ```
   Then run **Deploy infra** (`what-if`, then `deploy`), then **Deploy storefront** so the page is built with the site key.
4. **Check:** send the form on the stage's site. The page says it's sent, the email arrives (where set up), and the message shows in the storage account's `enquiries` queue (Storage browser in the portal) until the API picks it up.

**Renewing the SAS:** before `enquiryQueueSasExpiry`, set a later date and run Deploy infra. Rotating the storage account's **key1** also revokes it; Deploy infra makes a new one.

## Things to know

- **`imageTag` in the `.bicepparam` is only for the first deploy.** Afterwards "Deploy backend" owns the image, and "Deploy infra" passes the running image's tag so a Bicep change never rolls the API back. Running `az deployment sub create` by hand does roll it back, unless you add `-p imageTag=<the running tag>`.
- **Deploy backend and Deploy infra take turns** per branch (concurrency group `deploy-api-<branch>`), because both write the container app. GitHub keeps only one *pending* run per group, so if one shows as cancelled while another was queued, run it again.
- **"Deploy infra" keeps the latest ready revision's image**, not the newest revision's: if a backend deploy's revision never became ready, infra won't move traffic onto it (it warns instead).
- **A revision that failed to activate stays failed.** Restarting it doesn't help, and re-running "Deploy backend" with the same image makes no new revision (the template hasn't changed), so its smoke check waits on the stuck one. Start a fresh revision of the same image instead: `az containerapp update -g rg-egm-<stage> -n api --image <registry>/deli-api:<tag> --revision-suffix <new-suffix>`.
- **Staging's database runs on the Azure SQL free offer.** When the month's 100k vCore-seconds run out, staging pauses until the 1st (prod bills instead), and every API revision then fails its startup probe waiting for a connection (logs stop at "HikariPool-1 - Starting…"). Check with `az sql db show -g rg-egm-staging -s <server> -n egm --query status` and the `free_amount_remaining` metric. Staging pauses after 15 idle minutes (`sqlAutoPauseDelayMinutes`), because each wake costs at least that; with 60 the December 2026 allowance ran out on the 25th. `sqlFreeLimitExhaustionBehavior = 'BillOverUsage'` in a `.bicepparam` keeps it running past the allowance (billed).
- **Tests aren't re-run before a deploy.** The deploy trusts the PR's checks. A direct push to `develop` or `main` (which the rulesets block) would deploy untested code.
- **The nightly build wakes staging's API and database** once a day (a minute or two of compute). If staging's costs matter more than its freshness, drop `develop` from the `nightly` job.
- GitHub turns off scheduled workflows in a public repo after **60 days without activity**. A quiet spell can stop the nightly build. Re-enable it from the Actions tab.
- **Handover:** the GitHub identities belong to the subscription. In a new subscription, run the bootstrap and `main.bicep` again, then update the client ids in GitHub.
