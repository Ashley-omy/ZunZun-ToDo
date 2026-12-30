# ADR 0002 — Free-Tier Hosting Behind a Same-Origin Proxy

- **Status:** Accepted
- **Date:** 2026-12-30
- **Supersedes:** the AWS deployment (ECS Fargate, ALB, RDS, S3) in SDS v1.0

## Context

The first deployment plan put the backend on AWS: ECS Fargate behind an Application Load Balancer, RDS, and S3.
The load balancer is billed for every hour it runs, even with no traffic, and RDS and NAT add more fixed cost.
For a portfolio that is idle most of the time, that is tens of dollars a month for almost no use.

The refresh-token cookie also needs the web app and the API on the same site, which meant buying a domain.

## Decision

- **API:** Google Cloud Run in `europe-west1`, scaling to zero, at most one instance, startup CPU boost.
- **Database:** Neon (serverless PostgreSQL) in Frankfurt.
- **Images:** Cloudflare R2 with the EU jurisdiction, through the existing S3 API code.
- **Web app and proxy:** Vercel Hobby. Next.js middleware forwards `/api/*`, `/oauth2/*`, and `/login/oauth2/*` to
  Cloud Run and adds a secret header; the API rejects requests without it.

The browser sees one origin (`zunzuntodo.vercel.app`), so cookies are first-party, there is no CORS
configuration, and no domain has to be bought.

## Consequences

- Hosting costs €0 per month within the free tiers; a billing budget alert and the one-instance cap guard against surprises.
- The first request after an idle period waits for Spring Boot to start (roughly 5–15 seconds). The UI shows a
  "waking up" message.
- The API must be stateless: no HTTP sessions (the Google sign-in request is kept in a short-lived cookie) and no local files.
- The OAuth redirect URI is set by configuration (`APP_PUBLIC_URL`) because requests arrive through a proxy.
- Vercel Hobby is for non-commercial use only; any monetization requires a paid plan.
- All data stays in the EU. Serving users in Japan later needs only configuration for the API and images, but
  moving the database requires a migration because a Neon project cannot change region.
- Every part is replaceable: the API is a standard container, the database is PostgreSQL, and storage uses the S3 API.
