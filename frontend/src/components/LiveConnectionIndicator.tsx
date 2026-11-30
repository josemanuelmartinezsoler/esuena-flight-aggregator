import type { LiveConnectionState } from '../hooks/useLiveIngestionStatus';

interface LiveConnectionIndicatorProps {
  connectionState: LiveConnectionState;
}

const LABEL_BY_CONNECTION_STATE: Record<LiveConnectionState, string> = {
  connecting: 'Connecting…',
  live: 'Live',
  reconnecting: 'Reconnecting…',
};

export function LiveConnectionIndicator({ connectionState }: LiveConnectionIndicatorProps) {
  return (
    <span className={`live-indicator live-indicator--${connectionState}`} role="status">
      <span className="live-indicator__dot" aria-hidden="true" />
      <span className="live-indicator__label">{LABEL_BY_CONNECTION_STATE[connectionState]}</span>
    </span>
  );
}
