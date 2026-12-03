import { useEffect, useState } from 'react';
import { SERVER_WAKE_EVENT, type ServerWakeDetail } from '../api/apiClient';

/**
 * Render cold starts can take up to a minute on Render's free tier. When a
 * request is still pending after five seconds the API client raises this event
 * so the user sees a deliberate explanation instead of a frozen screen.
 */
export function ServerWakeToast() {
  const [visible, setVisible] = useState(false);

  useEffect(() => {
    function handleWake(event: Event) {
      const detail = (event as CustomEvent<ServerWakeDetail>).detail;
      setVisible(Boolean(detail?.active));
    }

    window.addEventListener(SERVER_WAKE_EVENT, handleWake);
    return () => window.removeEventListener(SERVER_WAKE_EVENT, handleWake);
  }, []);

  if (!visible) {
    return null;
  }

  return (
    <div
      role="status"
      aria-live="polite"
      className="animate-rise fixed bottom-5 right-5 z-[60] max-w-sm border border-teal/30 bg-paper-card px-4 py-3 shadow-panel"
    >
      <p className="eyebrow text-teal-deep">Server waking</p>
      <p className="mt-1 text-sm leading-5 text-ink-soft">
        Waking up the server, please wait up to 50 seconds...
      </p>
      <p className="mt-1 font-mono text-[9px] uppercase tracking-[0.14em] text-ink-muted">
        The first request after a quiet period can be slow.
      </p>
    </div>
  );
}
