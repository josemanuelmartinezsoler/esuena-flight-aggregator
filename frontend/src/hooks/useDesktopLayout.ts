import { useEffect, useState } from 'react';

const DESKTOP_LAYOUT_QUERY = '(min-width: 961px)';

export function isDesktopViewport(): boolean {
  return window.matchMedia(DESKTOP_LAYOUT_QUERY).matches;
}

export function useDesktopLayout(): boolean {
  const [isDesktop, setIsDesktop] = useState<boolean>(isDesktopViewport);

  useEffect(followViewportChanges, []);

  function followViewportChanges(): () => void {
    const desktopMediaQuery = window.matchMedia(DESKTOP_LAYOUT_QUERY);

    function handleViewportChange(event: MediaQueryListEvent): void {
      setIsDesktop(event.matches);
    }

    function stopFollowingViewportChanges(): void {
      desktopMediaQuery.removeEventListener('change', handleViewportChange);
    }

    desktopMediaQuery.addEventListener('change', handleViewportChange);
    return stopFollowingViewportChanges;
  }

  return isDesktop;
}
