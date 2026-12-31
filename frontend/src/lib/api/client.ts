/**
 * Browser-side API client.
 *
 * The browser only ever talks to its own origin: every path here is relative,
 * and the Next.js proxy (src/proxy.ts) forwards it to the API with the origin
 * secret. There is no `NEXT_PUBLIC_` API URL and no CORS anywhere
 * (SDS 5.5, decision 5).
 *
 * Components never call `fetch` directly — they go through a client in this
 * folder.
 */

/** Every versioned endpoint lives under this prefix (NFR-16). */
export const API_V1 = "/api/v1";

/** The API reports failures as RFC 7807 problem details. */
export interface ProblemDetail {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
}

export class ApiError extends Error {
  readonly status: number;
  readonly problem: ProblemDetail | null;

  constructor(status: number, problem: ProblemDetail | null) {
    super(problem?.detail ?? problem?.title ?? `Request failed with status ${status}`);
    this.name = "ApiError";
    this.status = status;
    this.problem = problem;
  }
}

/**
 * Sends a request to the API through the proxy.
 *
 * @param path a path on this origin, starting with `/api/`
 */
export async function apiFetch<T>(path: string, init: RequestInit = {}): Promise<T> {
  const headers = new Headers(init.headers);
  headers.set("Accept", "application/json");
  if (init.body !== undefined && !headers.has("Content-Type")) {
    headers.set("Content-Type", "application/json");
  }

  const response = await fetch(path, {
    ...init,
    headers,
    // Personal data is never cached, by the browser or by the proxy.
    cache: "no-store",
    credentials: "same-origin",
  });

  if (!response.ok) {
    throw new ApiError(response.status, await readProblem(response));
  }
  if (response.status === 204) {
    return undefined as T;
  }
  return (await response.json()) as T;
}

async function readProblem(response: Response): Promise<ProblemDetail | null> {
  try {
    return (await response.json()) as ProblemDetail;
  } catch {
    return null;
  }
}
