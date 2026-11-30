import { useState } from 'react';
import type { ReactNode, SyntheticEvent } from 'react';
import type { IngestionSummary } from '../api/types';
import { useDesktopLayout } from '../hooks/useDesktopLayout';
import { SystemStatusSummary } from './SystemStatusSummary';

interface SystemStatusDisclosureProps {
  latestIngestion: IngestionSummary | null;
  isIngestionRunning: boolean;
  children: ReactNode;
}

export function SystemStatusDisclosure({ latestIngestion, isIngestionRunning, children }: SystemStatusDisclosureProps) {
  const isDesktop = useDesktopLayout();
  const [isOpenOnMobile, setIsOpenOnMobile] = useState(false);
  const isOpen = isDesktop || isOpenOnMobile;

  function rememberMobileOpenState(event: SyntheticEvent<HTMLDetailsElement>): void {
    if (!isDesktop) {
      setIsOpenOnMobile(event.currentTarget.open);
    }
  }

  return (
    <details className="system-status" open={isOpen} onToggle={rememberMobileOpenState}>
      <summary className="system-status__summary">
        <SystemStatusSummary latestIngestion={latestIngestion} isIngestionRunning={isIngestionRunning} />
      </summary>
      <div className="system-status__panels">{children}</div>
    </details>
  );
}
