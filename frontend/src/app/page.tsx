import { ApiStatus } from "@/components/ApiStatus";

export default function HomePage() {
  return (
    <main className="mx-auto flex w-full max-w-2xl flex-1 flex-col justify-center gap-8 px-5 py-16">
      <header className="space-y-3">
        <h1 className="text-2xl font-bold text-ink">ずんずんToDo</h1>
        <p className="text-base text-muted">Keep moving forward, zun-zun.</p>
      </header>

      <section className="rounded-2xl border border-line bg-white p-6 shadow-sm">
        <h2 className="text-sm font-bold tracking-wide text-muted uppercase">Local setup</h2>
        <div className="mt-4">
          <ApiStatus />
        </div>
      </section>

      <p className="text-sm text-muted">
        Sign-in, projects, the calendar, and the charts arrive with the next milestones.
      </p>
    </main>
  );
}
