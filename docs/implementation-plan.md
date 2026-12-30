# ZunZun ToDo — Implementation Plan

**Goal:** version 1.0 as specified in the [Design Specification](design-specification.md): built and tested locally, then deployed for free (Vercel, Google Cloud Run, Neon, Cloudflare R2 — data in the EU).
**Pace:** no schedule. Work happens whenever there is time, in short or long sessions. Progress is measured by finished tasks and milestones, not by dates.
**Approach:** vertical slices — each feature goes backend → frontend → verified locally before the next one starts. Tasks are done in order; each milestone ends with something that works end to end.

---

## Working Rules

- **One task at a time.** Finish a task (its *Done when* is met) before starting the next. A task may take one session or several.
- **One GitHub issue per task**, assigned to its milestone; one branch, one pull request with `Closes #n`. Merge only on green CI.
- **Tag each milestone** when its last task is merged (`git tag m1-setup`).
- **End every work session**, however short, with a commit, a push, and two lines in [`dev-log.md`](dev-log.md): what was done, what is next. Unfinished work may be pushed to the feature branch as a `wip` commit.
- **Getting too big? Cut scope, not quality.** Use the cut list at the end; never skip tests for authorization.
- **With Claude Code:** start by asking it to read the latest dev-log entry and the current task in this plan; request one deliverable at a time and read everything it generates before committing.

---

## Milestones

| Milestone | Tag | Tasks | Result |
|---|---|---|---|
| M1 — Setup | `m1-setup` | T1 | Backend and frontend run locally and talk to each other through the proxy |
| M2 — Sign-in | `m2-auth` | T2, T3 | Password and Google sign-in work end to end |
| M3 — Projects and calendar | `m3-calendar` | T4, T5, T6, T7 | Projects, tasks, and calendar records work |
| M4 — Core loop | `m4-core` | T8 | **Charts complete — the core of the product works (most important)** |
| M5 — Social | `m5-social` | T9, T10, T11 | Profiles, follow, feed, reactions, and comments |
| M6 — Release | `v1.0.0` | T12, T13, T14 | **Production release** |

---

## M1 — Setup → `m1-setup`

*Backend and frontend run locally and talk to each other through the proxy.*

### T1 — Project setup, local environment, and CI

**Backend**
- Create the repository; commit the documentation, `CLAUDE.md`, and skills first
- Create the Maven backend with Spring Initializr in `backend/`: Java 25, Spring Boot **4.1.x** (latest stable patch; 4.1.1 at the time of writing), group and package `com.zunzuntodo`, Jar, YAML configuration ([ADR 0001](adr/0001-spring-boot-4.md))
  — dependencies: Spring Web, Spring Data JPA, Spring Security, OAuth2 Client, OAuth2 Resource Server, Validation, Actuator, PostgreSQL Driver, Flyway Migration, Testcontainers
  — Boot 4 uses modular starters (`spring-boot-starter-webmvc`, `spring-boot-starter-flyway`, `spring-boot-starter-security-oauth2-client`, …) and matching `-test` starters; keep the names Initializr generates. Check that `flyway-database-postgresql` and `testcontainers-postgresql` are present. The Maven Wrapper is included
- Add MapStruct and springdoc-openapi **3.x** (the line built for Boot 4) to `pom.xml`
- `docker-compose.yml` with PostgreSQL 17 (UTF-8); `application.yml` + `application-local.yml`; `.env.example`
- Flyway `V1__users_and_auth.sql` (users, oauth_accounts, refresh_tokens)
- Actuator under the API path (`management.endpoints.web.base-path=/api/actuator`), so health is `/api/actuator/health` and passes through the same proxy as the API; it is public
- Origin-secret filter: requests without a matching `X-Origin-Secret` header are rejected (except `/api/actuator/health`); the local value lives in `.env`
- **No CORS configuration** — the browser always reaches the API through the Next.js proxy on the same origin (SDS §5.5, decision 5)
- `AbstractIntegrationTest` (Testcontainers, `@ServiceConnection`) with one passing test
- GitHub Actions: backend CI (`./mvnw -B verify` with Temurin 25) on pull requests and on `main`

**Frontend**
- `create-next-app` (App Router, TypeScript, Tailwind, ESLint) in `frontend/`
- Theme tokens in `globals.css`, M PLUS Rounded 1c font, `lib/api/` client skeleton using relative paths (`/api/v1/...`)
- **Proxy in Next.js middleware** (`proxy.ts` / `middleware.ts`): `/api/*`, `/oauth2/*`, `/login/oauth2/*` are rewritten to `API_ORIGIN` (`http://localhost:8080` locally) with the `X-Origin-Secret` header; `.env.local.example` lists `API_ORIGIN` and `ORIGIN_SECRET`
- Home page calls `/api/actuator/health` through the proxy and shows the status
- GitHub Actions: frontend CI (typecheck, lint, build)

**Done when:** `docker compose up -d`, `./mvnw spring-boot:run`, and `npm run dev` work; the browser shows the API as UP through the proxy; both CI workflows pass on a pull request.

---

## M2 — Sign-in → `m2-auth`

*Password and Google sign-in work end to end.*

### T2 — Password authentication (backend)

- `GlobalExceptionHandler` (RFC 7807) and domain exceptions
- `POST /auth/register` (bcrypt cost 12, handle and password rules, time zone from the browser validated as an IANA zone), `POST /auth/login`
- JWT access tokens (HS256, 15 min) via `NimbusJwtEncoder`; resource-server configuration validates them
- Refresh tokens: opaque, SHA-256 hashed, rotated on every use, family revoked on reuse; host-only `HttpOnly; Secure; SameSite=Lax` cookie on `/api/v1/auth` (no `Domain` attribute)
- `POST /auth/refresh` with `Origin` allowlist check; `POST /auth/logout`
- `GET /users/me`
- Bucket4j rate limit on register and login, keyed by the client IP from `X-Forwarded-For` (trusted because of the origin secret)
- Integration tests: register → login → `/users/me`; rotation; reuse detection; 401 without token; rate limit; rejection without the origin secret

**Done when:** the full flow works with `curl`, and `./mvnw verify` is green.

### T3 — Google sign-in, UI shell, and About page

**Backend**
- `oauth2Login` with Google, **stateless**: the authorization request is stored in a short-lived encrypted cookie (custom `AuthorizationRequestRepository`), and the redirect URI comes from `APP_PUBLIC_URL`
- Success handler finds or creates the user by `(GOOGLE, sub)`, refuses emails that already have a password account, sets the refresh cookie, and redirects to `/auth/callback`
- `PATCH /users/me` for choosing a handle

**Frontend**
- UI components: Button, Card, Input, Chip, Avatar
- Sign-in and sign-up pages with "Continue with Google"
- `/auth/callback` (calls refresh) and choose-handle page
- In-memory access token, refresh-on-401 in the API client, auth context, protected `(app)` routes
- "Waking up the server…" message when an API request takes longer than 3 seconds
- App shell: desktop top bar and mobile bottom bar (§8.2 of the SDS)
- **About page** with the zun-zun explanation

**Done when:** a new user can sign up with a password **and** with Google (choosing a handle), sign out, and sign back in; About is reachable signed out.

---

## M3 — Projects and calendar → `m3-calendar`

*Projects, tasks, and calendar records work.*

### T4 — Projects and tasks — backend

- Flyway `V2__projects_and_tasks.sql`
- Project CRUD, `complete`, `reopen`; completion rate in responses
- Task CRUD and reordering
- Ownership checks (404 for other users' projects); `@Version` optimistic locking
- Tests: ownership, completion rate, complete/reopen rules

**Done when:** all project and task endpoints work and are covered by integration tests.

### T5 — Projects and tasks — frontend

- Projects page: Active / Completed tabs, cards with 🌐/🔒 and completion bar, create dialog
- Project detail: edit, visibility toggle, task list with add/rename/delete/reorder, "Mark project complete" / "Reopen"
- Task checkbox wired to a placeholder (connected to completion records in T7)
- Loading, error, and empty states

**Done when:** projects and tasks can be managed entirely through the UI.

### T6 — Progress records — backend

- Flyway `V3__progress_logs.sql` (including `uq_logs_one_completion_per_task`)
- `ProgressLogService`: create, edit, delete; completion records set the task to Done and back
- `PUT` / `DELETE /tasks/{id}/completion` go through the same service
- `GET /logs?from=&to=` (max 62 days); future dates rejected using the user's time zone and an injected `Clock`
- Tests: completion consistency, 409 on second completion, 422 on future dates and invalid minutes, owner-only access

**Done when:** records and task status always agree, proven by tests.

### T7 — Calendar — frontend

- Month grid with `date-fns`, Monday first, ‹ › and **Today**
- Today highlighted (filled goldenrod circle), selected date ring, record dots and completion checks, future dates disabled
- Day panel / bottom sheet: records grouped by project, total time, edit and delete
- Add-record form: project → task → Completed / Worked on → optional time → optional note
- Project-page checkbox now records a completion for today; "Zun!" bounce on completion

**Done when:** a day's progress can be recorded, edited, and deleted from the calendar, and the project page reflects completions immediately.

---

## M4 — Core loop → `m4-core`

*Charts complete — the core of the product works (most important).*

### T8 — Progress charts

**Backend**
- `GET /stats/progress` — metric `MINUTES` / `COMPLETED_TASKS`, period `WEEK` (Monday–Sunday) / `MONTH`, optional `projectId`, zero-filled days, total
- Tests: week and month boundaries (including leap-year February), zero days, project scope, completion-only counting

**Frontend**
- Progress page: scope, metric, and period controls with ‹ › navigation and period label
- Bar chart for all projects, line chart for one project; hours with one decimal or integer counts; total above the chart; empty state

**Done when:** a new user can sign up, create a project, record progress on the calendar, and see it in both charts. **The core of the product is complete.**

---

## M5 — Social → `m5-social`

*Profiles, follow, feed, reactions, and comments.*

### T9 — Profiles, images, hashtags, and people search

- Flyway `V4__hashtags.sql`
- `PATCH /users/me` (name, bio, time zone), `PUT/DELETE /users/me/avatar` with content validation, `PUT /users/me/hashtags`
- `ImageStorage` interface with a local-file implementation (the S3-API implementation for Cloudflare R2 comes in T13); presigned or local URLs in responses
- `GET /users/search?q=&hashtag=`
- Settings page: profile fields, image upload with preview, hashtag editor
- People page: search box, hashtag chips, result cards
- Hashtags in any script: NFKC normalization, lowercase, `#` stripped (e.g. `#勉強`, `#Ｊａｖａ` → `java`)
- Tests: upload validation (non-image, over 2 MB), hashtag normalization (including Japanese and full-width input) and limit

**Done when:** a user can set an image and hashtags and find others by hashtag.

### T10 — Follow, public profiles, and feed

- Flyway `V5__social.sql` (follows, reactions, comments)
- Follow / unfollow, followers and following lists
- `GET /users/{handle}` and `/users/{handle}/projects` (public active projects and achievements)
- `GET /feed?cursor=` — followed users' public completed projects, newest first
- Public profile page `/u/[handle]` as a Server Component with a Follow button
- Home page: "Today" summary and the feed
- Visibility tests: private and reopened projects never appear on profiles or in feeds

**Done when:** with two accounts, completing a public project shows it on the other account's home screen and on the owner's profile.

### T11 — Reactions and comments

- Reactions `PUT/DELETE /projects/{id}/reactions/{emoji}`; counts and "mine" in achievement responses
- Comments: create, edit (author), delete (author or achievement owner); 404 for non-achievements
- Reaction bar and comment thread on achievement cards (home and profile)
- Tests: permissions for edit/delete, 404 for private or reopened projects

**Done when:** two accounts can react to and discuss an achievement, and the owner can remove a comment.

---

## M6 — Release → `v1.0.0`

*Production release.*

### T12 — Hardening

- `DELETE /users/me` (cascades, removes the image) and the delete-account flow in Settings
- Fill test gaps; run a full manual walkthrough on desktop and at 360 px wide
- Loading, error, and empty states everywhere; keyboard navigation; contrast check
- Demo seed script (`scripts/`) with a few users, projects, records, and an achievement
- README: screenshots of the calendar, charts, and feed

**Done when:** no known defects; `./mvnw verify` and frontend CI are green.

### T13 — Cloud services (Neon, R2, Cloud Run)

Details: [`deploy-plan.md`](deploy-plan.md).

- Google Cloud project with a **budget alert first**; Neon, Cloudflare, and Vercel accounts
- Neon project in Frankfurt; `application-prod.yml` with a small HikariCP pool that drains when idle
- Cloudflare R2 bucket with the EU jurisdiction; `S3ImageStorage` pointed at R2
- Production Dockerfile; image in Artifact Registry (`europe-west1`)
- Secrets in Google Secret Manager
- Cloud Run service: `europe-west1`, min 0 / max 1 instance, startup CPU boost; Flyway migrates Neon on start-up

**Done when:** the Cloud Run health URL returns UP, and API requests without the origin secret are rejected.

### T14 — Proxy in production, Google sign-in, CI/CD, and release

- Vercel project (Root Directory `frontend/`), `API_ORIGIN` and `ORIGIN_SECRET` as server-side environment variables
- Google OAuth production redirect URI `https://zunzuntodo.vercel.app/login/oauth2/code/google`; consent screen published
- GitHub Actions deployment to Cloud Run with Workload Identity Federation
- Full walkthrough on the production URL, including a cold start; check from outside Europe if possible
- Demo data; production URL in the README and the repository's About box

**Done when:** the production site works from sign-up to an achievement with comments.

---

## Cut List

If the schedule slips, cut in this order — never cut authorization or its tests.

| Order | Cut | Effect |
|---|---|---|
| 1 | Task reordering | Tasks keep creation order |
| 2 | Comment editing | Authors delete and re-post instead |
| 3 | People search by name | Search by hashtag only |
| 4 | "Waking up" message | Users see the normal loading skeleton during cold starts |
| 5 | Automated Cloud Run deployment | Deploy with a documented manual `gcloud run deploy` command |

---
