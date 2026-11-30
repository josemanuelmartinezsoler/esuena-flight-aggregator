import { useEffect, useRef } from 'react';
import type { RefObject } from 'react';

const PRELOAD_DISTANCE = '400px';

export function useInfiniteScrollSentinel(
  onSentinelVisible: () => void,
  isEnabled: boolean,
): RefObject<HTMLDivElement | null> {
  const sentinelRef = useRef<HTMLDivElement | null>(null);
  const latestCallbackRef = useRef(onSentinelVisible);
  latestCallbackRef.current = onSentinelVisible;

  useEffect(watchSentinelWhileEnabled, [isEnabled]);

  function watchSentinelWhileEnabled(): (() => void) | undefined {
    const sentinel = sentinelRef.current;
    if (!isEnabled || sentinel === null) {
      return undefined;
    }
    const observer = new IntersectionObserver(notifyIfSentinelIsVisible, { rootMargin: PRELOAD_DISTANCE });
    observer.observe(sentinel);

    function stopWatching(): void {
      observer.disconnect();
    }
    return stopWatching;
  }

  function notifyIfSentinelIsVisible(entries: IntersectionObserverEntry[]): void {
    for (const entry of entries) {
      if (entry.isIntersecting) {
        latestCallbackRef.current();
        return;
      }
    }
  }

  return sentinelRef;
}
