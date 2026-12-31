"use client";

import { useCallback, useEffect, useState } from "react";

import { getHealth } from "@/lib/api/health";

/** The API sleeps when idle; a slow answer means it is starting up. */
const WAKING_UP_AFTER_MS = 3000;

type State = "loading" | "up" | "down";

export function ApiStatus() {
  const [state, setState] = useState<State>("loading");
  const [wakingUp, setWakingUp] = useState(false);
  const [attempt, setAttempt] = useState(0);

  const retry = useCallback(() => {
    setState("loading");
    setWakingUp(false);
    setAttempt((previous) => previous + 1);
  }, []);

  useEffect(() => {
    let cancelled = false;

    const notice = setTimeout(() => {
      if (!cancelled) {
        setWakingUp(true);
      }
    }, WAKING_UP_AFTER_MS);

    getHealth()
      .then((health) => {
        if (!cancelled) {
          setState(health.status === "UP" ? "up" : "down");
        }
      })
      .catch(() => {
        if (!cancelled) {
          setState("down");
        }
      })
      .finally(() => {
        clearTimeout(notice);
        if (!cancelled) {
          setWakingUp(false);
        }
      });

    return () => {
      cancelled = true;
      clearTimeout(notice);
    };
  }, [attempt]);

  if (state === "loading") {
    return (
      <div className="space-y-2" aria-live="polite">
        <div className="h-5 w-40 animate-pulse rounded-full bg-yamabuki-50" />
        <p className="text-sm text-muted">
          {wakingUp ? "Waking up the server — this can take a few seconds" : "Checking the API…"}
        </p>
      </div>
    );
  }

  if (state === "down") {
    return (
      <div className="space-y-3" aria-live="polite">
        <p className="text-base font-medium text-ink">Couldn&apos;t reach the API just now.</p>
        <p className="text-sm text-muted">
          Start the database with <code>docker compose up -d</code> and the API with{" "}
          <code>./mvnw spring-boot:run</code>.
        </p>
        <button
          type="button"
          onClick={retry}
          className="rounded-xl border border-line bg-white px-5 py-2.5 font-medium text-ink transition hover:bg-yamabuki-50"
        >
          Try again
        </button>
      </div>
    );
  }

  return (
    <p className="flex items-center gap-2 text-base text-ink" aria-live="polite">
      <span aria-hidden="true" className="size-2.5 rounded-full bg-yamabuki-500" />
      The API is awake and answering through the proxy.
    </p>
  );
}
