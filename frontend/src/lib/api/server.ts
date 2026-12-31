import "server-only";

/**
 * Server-side API client, for Server Components such as the public profile
 * page. It calls the API directly instead of going through the proxy, so it
 * adds the origin secret itself.
 *
 * `API_ORIGIN` and `ORIGIN_SECRET` are server-only environment variables.
 * Never prefix them with `NEXT_PUBLIC_`, and never import this file from a
 * client component.
 */
import { ApiError, type ProblemDetail } from "./client";

const ORIGIN_SECRET_HEADER = "X-Origin-Secret";

export async function serverFetch<T>(path: string, init: RequestInit = {}): Promise<T> {
  const apiOrigin = requireEnv("API_ORIGIN");
  const originSecret = requireEnv("ORIGIN_SECRET");

  const headers = new Headers(init.headers);
  headers.set("Accept", "application/json");
  headers.set(ORIGIN_SECRET_HEADER, originSecret);

  const response = await fetch(new URL(path, apiOrigin), {
    ...init,
    headers,
    cache: "no-store",
  });

  if (!response.ok) {
    let problem: ProblemDetail | null = null;
    try {
      problem = (await response.json()) as ProblemDetail;
    } catch {
      problem = null;
    }
    throw new ApiError(response.status, problem);
  }
  if (response.status === 204) {
    return undefined as T;
  }
  return (await response.json()) as T;
}

function requireEnv(name: string): string {
  const value = process.env[name];
  if (!value) {
    throw new Error(`${name} is not set. Copy .env.local.example to .env.local.`);
  }
  return value;
}
