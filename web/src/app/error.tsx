'use client';

export default function ErrorScreen({ reset }: { error: Error; reset: () => void }) {
  return (
    <main className="notice">
      <h1>This screen could not be loaded</h1>
      <p>
        FarmSight may be restarting, or too many requests were sent. Please try again in a minute.
      </p>
      <button type="button" className="button" onClick={reset}>
        Try again
      </button>
    </main>
  );
}
