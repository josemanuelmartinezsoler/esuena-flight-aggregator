import type { LiveConnectionState } from '../hooks/useLiveIngestionStatus';
import { BrandLogo } from './BrandLogo';
import { IngestionTriggerButton } from './IngestionTriggerButton';
import { LiveConnectionIndicator } from './LiveConnectionIndicator';

interface AppHeaderProps {
  connectionState: LiveConnectionState;
  isIngestionRunning: boolean;
  onRunIngestion: () => void;
}

export function AppHeader({ connectionState, isIngestionRunning, onRunIngestion }: AppHeaderProps) {
  return (
    <header className="top-bar">
      <div className="page-container top-bar__inner">
        <BrandLogo />
        <div className="top-bar__actions">
          <LiveConnectionIndicator connectionState={connectionState} />
          <IngestionTriggerButton isRunning={isIngestionRunning} onRunIngestion={onRunIngestion} />
        </div>
      </div>
    </header>
  );
}
