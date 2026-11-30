interface IngestionTriggerButtonProps {
  isRunning: boolean;
  onRunIngestion: () => void;
}

export function IngestionTriggerButton({ isRunning, onRunIngestion }: IngestionTriggerButtonProps) {
  return (
    <button className="button button--secondary button--small" type="button" onClick={onRunIngestion} disabled={isRunning}>
      {isRunning ? <span className="spinner" aria-hidden="true" /> : <RefreshIcon />}
      {isRunning ? 'Refreshing…' : 'Refresh'}
    </button>
  );
}

function RefreshIcon() {
  return (
    <svg className="button__icon" viewBox="0 0 16 16" aria-hidden="true">
      <path d="M13.5 8a5.5 5.5 0 0 1-9.6 3.7" />
      <path d="M2.5 8a5.5 5.5 0 0 1 9.6-3.7" />
      <path d="M12.5 1.5v3h-3" />
      <path d="M3.5 14.5v-3h3" />
    </svg>
  );
}
