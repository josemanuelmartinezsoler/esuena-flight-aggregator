import type { IngestionSummary, ProviderStatus } from '../api/types';
import { displayProviderName } from '../format/providerNames';
import { SHORT_LABEL_BY_OUTCOME, TONE_BY_OUTCOME, normalizeOutcome } from './ingestionOutcomeLabels';
import {
  SHORT_LABEL_BY_PROVIDER_STATUS,
  TONE_BY_PROVIDER_STATUS,
  normalizeProviderStatus,
} from './providerStatusLabels';
import { StatusPill } from './StatusPill';

interface SystemStatusSummaryProps {
  latestIngestion: IngestionSummary | null;
  isIngestionRunning: boolean;
}

export function SystemStatusSummary({ latestIngestion, isIngestionRunning }: SystemStatusSummaryProps) {
  return (
    <>
      <span className="visually-hidden">Provider status: </span>
      <span className="system-status__overview">
        <GlobalStatus latestIngestion={latestIngestion} isIngestionRunning={isIngestionRunning} />
        {latestIngestion !== null && (
          <span className="system-status__providers">{latestIngestion.providers.map(renderProviderDot)}</span>
        )}
      </span>
      <ChevronIcon />
    </>
  );
}

function GlobalStatus({ latestIngestion, isIngestionRunning }: SystemStatusSummaryProps) {
  if (isIngestionRunning) {
    return (
      <span className="system-status__running">
        <span className="spinner" aria-hidden="true" />
        Refreshing…
      </span>
    );
  }
  if (latestIngestion === null) {
    return <StatusPill tone="neutral" label="No ingestions yet" />;
  }
  const outcome = normalizeOutcome(latestIngestion.outcome);
  return <StatusPill tone={TONE_BY_OUTCOME[outcome]} label={SHORT_LABEL_BY_OUTCOME[outcome]} />;
}

function renderProviderDot(providerStatus: ProviderStatus) {
  const providerName = displayProviderName(providerStatus.provider);
  const status = normalizeProviderStatus(providerStatus.status);
  const statusLabel = SHORT_LABEL_BY_PROVIDER_STATUS[status];
  return (
    <span className="system-status__provider" key={providerStatus.provider} title={`${providerName}: ${statusLabel}`}>
      <span className={`tone-dot tone-dot--${TONE_BY_PROVIDER_STATUS[status]}`} aria-hidden="true" />
      {providerName}
      <span className="visually-hidden">: {statusLabel}</span>
    </span>
  );
}

function ChevronIcon() {
  return (
    <svg className="system-status__chevron" viewBox="0 0 16 16" aria-hidden="true">
      <path d="M4 6l4 4 4-4" />
    </svg>
  );
}
