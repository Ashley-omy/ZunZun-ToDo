import { apiFetch } from "./client";

export interface HealthStatus {
  /** "UP" while the API is awake. */
  status: string;
}

/**
 * Actuator sits under the API path, so the status check passes through the
 * same proxy as the rest of the API and needs no origin secret (NFR-14).
 */
export function getHealth(): Promise<HealthStatus> {
  return apiFetch<HealthStatus>("/api/actuator/health");
}
