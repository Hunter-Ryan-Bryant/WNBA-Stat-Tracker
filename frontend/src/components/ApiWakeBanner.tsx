import { useIsFetching } from '@tanstack/react-query';
import { useEffect, useState } from 'react';

/** How long a request may take before we explain the wait. */
export const SLOW_REQUEST_MS = 4000;

/**
 * The demo API runs on a free host that sleeps when idle; the first request after a quiet spell
 * wakes it, which takes a few minutes. Rather than an unexplained spinner, say so.
 */
export function ApiWakeBanner() {
  const busy = useIsFetching() > 0;
  // Mounting the notice per busy period restarts its timer each time.
  return busy ? <SlowNotice /> : null;
}

function SlowNotice() {
  const [visible, setVisible] = useState(false);
  useEffect(() => {
    const timer = setTimeout(() => setVisible(true), SLOW_REQUEST_MS);
    return () => clearTimeout(timer);
  }, []);
  if (!visible) {
    return null;
  }
  return (
    <div role="status" className="border-b border-line bg-accent-soft px-4 py-2 text-center text-sm">
      Waking up the stats API… The free host sleeps when idle, so the first load can take a couple of minutes.
    </div>
  );
}
