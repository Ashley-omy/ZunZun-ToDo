# Development Log

Short notes written at the end of every work session.
Plan: [implementation-plan.md](implementation-plan.md)

Keep entries technical — no personal information, account IDs, or secrets.

<!--
## YYYY-MM-DD — T1
- Done:
- Stuck on:
- Next:
-->

## 2026-12-31 — T1

- **Done:** Backend and frontend run locally and talk to each other through the proxy.
  - Backend: `docker-compose.yml` (PostgreSQL 17, UTF-8), `application.yml` + `application-local.yml`,
    `.env.example`, Flyway `V1__users_and_auth.sql` (users, oauth_accounts, refresh_tokens),
    Actuator under `/api/actuator` (health public), `OriginSecretFilter` + deny-by-default `SecurityConfig`
    (stateless, no CORS, 401 entry point), `ZunZunToDoProperties`, feature packages created.
    `AbstractIntegrationTest` (Testcontainers + `@ServiceConnection`, real HTTP via `RestTestClient`,
    helpers `api()` / `apiWithoutOriginSecret()`); 5 integration tests green under `./mvnw verify`.
  - Frontend: `create-next-app` (Next 16, App Router, TS, Tailwind 4), goldenrod theme tokens in
    `globals.css`, M PLUS Rounded 1c font, `lib/api/` (`client.ts`, `health.ts`, server-only `server.ts`),
    `src/proxy.ts` rewriting `/api/*`, `/oauth2/*`, `/login/oauth2/*` to `API_ORIGIN` with `X-Origin-Secret`,
    `.env.local.example`, landing page with an API-status island (incl. the "waking up" notice).
  - CI: `.github/workflows/backend-ci.yml` (Temurin 25, `./mvnw -B verify`) and `frontend-ci.yml`
    (typecheck, lint, build).
  - Verified locally: `/api/actuator/health` → `UP` both directly and through the proxy;
    `/api/v1/*` → **403** without the origin secret, **401** with it; Flyway V1 applied.
- **Stuck on:** nothing blocking. Two notes:
  - The local database container publishes host port **5433** (not 5432), because a natively installed
    PostgreSQL commonly owns 5432 on a developer machine. Inside the container and in production the
    port is the usual 5432.
  - `next/font` occasionally times out fetching M PLUS Rounded 1c subsets in `next dev`; production
    builds fetch it without trouble.
  - Both workflows failed on their first run and needed a clean-checkout fix: Git on Windows recorded
    `backend/mvnw` as mode 100644, so the Linux runner refused to run it (`git update-index --chmod=+x`),
    and `npm run typecheck` now runs `next typegen` first because `LayoutProps` is generated into
    `.next/types`, which does not exist before a build.
- **Next:** T2 — password authentication (backend): `GlobalExceptionHandler` (RFC 7807) and domain
  exceptions, `POST /auth/register` and `/auth/login`, JWT access tokens, rotating refresh tokens,
  `GET /users/me`, Bucket4j rate limiting, and the integration tests listed in the plan.
