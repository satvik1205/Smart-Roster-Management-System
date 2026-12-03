import { useEffect, useState } from 'react';

/**
 * Returns a value that only updates after the caller stops changing it for
 * `delay` milliseconds. Use it to keep large list filtering off the keystroke
 * path while the input stays fully responsive.
 */
export function useDebounce<T>(value: T, delay = 250): T {
  const [debounced, setDebounced] = useState(value);

  useEffect(() => {
    const timeout = window.setTimeout(() => setDebounced(value), delay);
    return () => window.clearTimeout(timeout);
  }, [value, delay]);

  return debounced;
}
