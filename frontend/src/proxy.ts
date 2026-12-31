import { NextResponse, type NextRequest } from "next/server";

/**
 * Same-origin proxy to the Spring Boot API.
 *
 * The browser only ever talks to this origin; requests to the API paths are
 * rewritten to `API_ORIGIN` with the shared `X-Origin-Secret` header, which is
 * what makes the API reachable through this app only (SDS 5.5, decisions 5 and
 * 11). Because the API answers on the same origin as the pages, the refresh
 * cookie is first-party and no CORS configuration exists anywhere.
 *
 * `API_ORIGIN` and `ORIGIN_SECRET` are server-side only — never
 * `NEXT_PUBLIC_`, never imported into a client component.
 */
const ORIGIN_SECRET_HEADER = "X-Origin-Secret";

export default function proxy(request: NextRequest) {
  const apiOrigin = process.env.API_ORIGIN;
  const originSecret = process.env.ORIGIN_SECRET;

  if (!apiOrigin || !originSecret) {
    console.error("API_ORIGIN and ORIGIN_SECRET must be set; copy .env.local.example to .env.local.");
    return new NextResponse(null, { status: 500 });
  }

  const target = new URL(request.nextUrl.pathname + request.nextUrl.search, apiOrigin);

  const headers = new Headers(request.headers);
  headers.set(ORIGIN_SECRET_HEADER, originSecret);

  return NextResponse.rewrite(target, { request: { headers } });
}

export const config = {
  matcher: ["/api/:path*", "/oauth2/:path*", "/login/oauth2/:path*"],
};
