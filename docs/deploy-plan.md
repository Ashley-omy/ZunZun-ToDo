# ZunZun ToDo — Deployment Plan (Milestone M6, tasks T13–T14)

**Prerequisite:** tasks T1–T12 of the [implementation plan](implementation-plan.md) are complete — every feature works locally and all tests are green.
**Goal:** a public, free (€0 per month) deployment with all personal data in the EU, reachable from anywhere, including Japan.

> **Security note:** this document is public. Use placeholders such as `<project-id>`, `<account-id>`, and `<service-url>`.
> Never record real IDs, connection strings, secrets, or keys here.

---

## Topology

| Component | Service (free tier) | Location |
|---|---|---|
| Web app and API proxy | Vercel Hobby — `https://zunzuntodo.vercel.app` | Global edge; functions in `cdg1` (Paris) |
| API | Google Cloud Run | `europe-west1` (Belgium) |
| Database | Neon (PostgreSQL 17) | `aws-eu-central-1` (Frankfurt) |
| Profile images | Cloudflare R2 | Bucket with the `eu` jurisdiction |
| Secrets | Google Secret Manager · Vercel environment variables | — |

```
Browser ──► zunzuntodo.vercel.app ──┬─► pages (Vercel edge)
                                    └─► /api/*, /oauth2/*, /login/oauth2/*
                                          │  + X-Origin-Secret
                                          ▼
                                   Cloud Run (Spring Boot) ──► Neon (PostgreSQL)
                                                            └─► R2 (images)
```

The browser only sees `zunzuntodo.vercel.app`, so the refresh cookie is first-party and no CORS or custom domain is needed (SDS §5.5, decision 5). The `.vercel.app` name depends on availability when the Vercel project is created; use whatever name you get everywhere this plan says `zunzuntodo.vercel.app`.

## Principles

1. **Stay inside the free tiers on purpose.** One API instance at most, small memory, scale to zero, and a billing budget alert before anything is created.
2. **Verify one layer at a time.** Database reachable → container healthy → proxy works → sign-in works.
3. **No secrets in code, images, or this document.**
4. **Everything is configuration.** Service URLs, regions, and keys come from environment variables, so a later move (for example to Asia) needs no code changes.

---

## T13 — Cloud Services

### 1. Accounts and cost guard

- **Google Cloud:** create a project and a billing account (a card is required even within the free tier). Create a **budget alert** (for example €5) before anything else. A budget alert notifies; it does not stop spending — the one-instance cap in step 6 is what limits usage.
- **Neon**, **Cloudflare**, and **Vercel** (Hobby) accounts. Neon's free plan needs no card.

### 2. Database — Neon

- Create a project in **AWS Europe (Frankfurt), `aws-eu-central-1`**, PostgreSQL 17. A project's region cannot be changed later.
- Copy the **direct** (non-pooled) connection details; require TLS (`sslmode=require`).
- `application-prod.yml` (values from environment variables):
  - `spring.datasource.url=jdbc:postgresql://<host>/<db>?sslmode=require`
  - HikariCP: `maximum-pool-size: 5`, `minimum-idle: 0`, `idle-timeout: 60000` — the pool empties when idle, so Neon can suspend the database
- Flyway runs on application start-up and creates the schema.

### 3. Images — Cloudflare R2

- Create a private bucket `zunzuntodo-images` with the **EU jurisdiction**.
- Create an R2 API token limited to **Object Read & Write** on that bucket.
- `S3ImageStorage` uses the AWS SDK v2 S3 client with:
  - endpoint `https://<account-id>.eu.r2.cloudflarestorage.com` (the EU-jurisdiction endpoint), region `auto`, path-style access
  - presigned GET URLs (for example 1 hour) for avatars in responses
- Verify locally against the real bucket with a temporary profile before deploying.

### 4. Container image

- Production `Dockerfile` (multi-stage):
  - build stage `eclipse-temurin:25-jdk` running `./mvnw -B package -DskipTests`
  - runtime stage `eclipse-temurin:25-jre`, non-root user, `EXPOSE 8080`
  - JVM flags for a small container, e.g. `-XX:MaxRAMPercentage=75 -XX:TieredStopAtLevel=1` (faster start-up)
- Create an **Artifact Registry** Docker repository in `europe-west1` and push the image.

### 5. Secrets — Google Secret Manager

Create one secret each for: database URL, user, and password · JWT signing key · Google OAuth client secret · R2 access key ID and secret · **origin secret** (a long random string shared with Vercel).
Grant the Cloud Run service account `roles/secretmanager.secretAccessor` on these secrets only.

### 6. API — Cloud Run

Deploy with these settings (shown as `gcloud run deploy` options):

| Setting | Value | Why |
|---|---|---|
| Region | `europe-west1` | Lower-price region in the EU |
| Billing | request-based (CPU only during requests) | Idle time costs nothing |
| Min / max instances | `0` / `1` | Scale to zero; caps the bill; keeps in-memory rate limits correct |
| CPU / memory | `1` vCPU / `1Gi` | Enough for Spring Boot |
| Startup CPU boost | on | Shorter cold starts at no extra cost |
| Concurrency | `80` | One instance serves all expected traffic |
| Ingress / auth | all / allow unauthenticated | Vercel must reach it; the origin-secret filter protects it |
| Secrets | mounted as environment variables from Secret Manager | |
| Environment | `SPRING_PROFILES_ACTIVE=prod`, `APP_PUBLIC_URL=https://zunzuntodo.vercel.app` | |

The origin-secret filter in Spring rejects every request without a matching `X-Origin-Secret` header (timing-safe comparison), except `/api/actuator/health`.

**Done when:**
- `https://<service-url>/api/actuator/health` returns UP (Flyway has migrated Neon — check the logs)
- `https://<service-url>/api/v1/users/me` **without** the secret header is rejected
- After about 20 idle minutes, the next request starts the instance again; note the cold-start time

---

## T14 — Release

### 7. Vercel and the proxy

- Import the repository into Vercel with **Root Directory `frontend/`**; function region `cdg1`.
- Environment variables (server-side only, never `NEXT_PUBLIC_`): `API_ORIGIN=https://<service-url>`, `ORIGIN_SECRET=<same value as in Secret Manager>`.
- The proxy lives in Next.js middleware (`proxy.ts` in recent Next.js versions, `middleware.ts` in older ones): for `/api/:path*`, `/oauth2/:path*`, and `/login/oauth2/:path*` it rewrites the request to `API_ORIGIN` and adds `X-Origin-Secret` to the forwarded request headers. The same middleware already guards the signed-in routes, and the same code proxies to `http://localhost:8080` in development.
  (Vercel's guide *Restricting your origin to Vercel traffic* describes an equivalent `vercel.json` setup.)
- Server Components that fetch public profiles call `API_ORIGIN` directly with the same header.
- The API keeps Spring Security's default `Cache-Control: no-store` on every response, so Vercel never caches personal data.

**Done when:** on the production URL, sign-up with a password works, the refresh cookie appears for `zunzuntodo.vercel.app` (DevTools → Application → Cookies), and a reload keeps you signed in.

### 8. Google sign-in

- In Google Cloud Console → OAuth client: add the authorized redirect URI `https://zunzuntodo.vercel.app/login/oauth2/code/google`.
- Publish the OAuth consent screen. Only basic scopes (`openid`, `email`, `profile`) are requested.
- Google sign-in works on the production URL only; preview deployments use password sign-in.

### 9. Automated deployment

- `deploy-backend.yml` (GitHub Actions): on push to `main` touching `backend/**` → `./mvnw -B verify` → build image → push to Artifact Registry → deploy the new revision to Cloud Run.
- Authenticate with **Workload Identity Federation** (`google-github-actions/auth`) and a service account limited to Artifact Registry writer and Cloud Run deployer — no long-lived JSON keys in GitHub.
- The frontend deploys through Vercel's Git integration.

### 10. Release check

- Full walkthrough on the production URL: password and Google sign-in, project, calendar record, both charts, follow a second account, complete a public project, react, comment, upload an avatar, delete a test account.
- Measure the cold start after an idle period; the "waking up" message must appear and the request must succeed.
- Check from outside Europe if possible (a VPN endpoint in Japan, or ask a friend): pages load quickly from the edge; API calls are slower but work.
- Load demo data; put the production URL in the README and the repository's About box.
- Check usage dashboards (Cloud Run, Neon, R2, Vercel) and the billing report.

**Done when:** everything above passes → tag `v1.0.0`.

---

## Free-Tier Limits to Watch

Numbers as published in December 2026 — check the providers' pages before relying on them.

| Service | Free allowance (per month) | Expected use |
|---|---|---|
| Cloud Run (request-based billing) | 180,000 vCPU-seconds · 360,000 GiB-seconds · 2 million requests | Far below |
| Neon Free | 100 CU-hours per project · 1 GB storage; suspends after 5 idle minutes | Far below |
| Cloudflare R2 | 10 GB storage · 1 million writes · 10 million reads; no egress fees | Far below |
| Vercel Hobby | 1 million edge requests · 100 GB data transfer; **non-commercial use only** | Far below |

- [ ] Budget alert created before any resource
- [ ] Cloud Run `max-instances = 1`
- [ ] HikariCP drains idle connections
- [ ] No unused images piling up in Artifact Registry (add a cleanup policy)

---

## Later: Serving Users in Japan

The deployment already works from Japan: pages come from a nearby Vercel edge, and only API calls travel to Europe (adding noticeable but acceptable latency). When Japanese users become a real audience:

1. Add Japanese UI translations (a separate feature; v1.0 is English only).
2. Decide where data should live. Neon cannot move a project between regions, so moving the database closer to Asia means a dump-and-restore migration; Cloud Run and R2 only need new configuration.
3. Data transfers between the EU and Japan are covered by their mutual adequacy decisions, but update the privacy policy to say where data is stored.

## After Release

Rename this document to `docs/deployment.md` and rewrite it as a runbook: how the system is deployed today, how to redeploy, roll back a Cloud Run revision, rotate the origin secret and other keys, and restore the database from a Neon branch.
