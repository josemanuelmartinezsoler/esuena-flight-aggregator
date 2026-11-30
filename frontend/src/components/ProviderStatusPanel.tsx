import type { IngestionSummary, ProviderStatus } from '../api/types';
import { formatDateTimeUtc } from '../format/dateTimeFormat';
import {
  EXPLANATION_BY_OUTCOME,
  SHORT_LABEL_BY_OUTCOME,
  TONE_BY_OUTCOME,
  normalizeOutcome,
} from './ingestionOutcomeLabels';
import { ProviderStatusCard } from './ProviderStatusCard';
import { StatusPill } from './StatusPill';

interface ProviderStatusPanelProps {
  latestIngestion: IngestionSummary | null;
}

export function ProviderStatusPanel({ latestIngestion }: ProviderStatusPanelProps) {
  return (
    <section className="panel" aria-labelledby="provider-panel-title">
      <header className="panel__header">
        <h2 id="provider-panel-title" className="panel__title">
          Providers
        </h2>
        {latestIngestion !== null && <LatestOutcomePill ingestion={latestIngestion} />}
      </header>
      {latestIngestion === null ? <NoIngestionYet /> : <LatestIngestionDetails ingestion={latestIngestion} />}
    </section>
  );
}

function NoIngestionYet() {
  return (
    <p className="panel__hint">
      No ingestion has been recorded yet. Press "Refresh" in the top bar to run one.
    </p>
  );
}

function LatestOutcomePill({ ingestion }: { ingestion: IngestionSummary }) {
  const outcome = normalizeOutcome(ingestion.outcome);
  return <StatusPill tone={TONE_BY_OUTCOME[outcome]} label={SHORT_LABEL_BY_OUTCOME[outcome]} />;
}

function LatestIngestionDetails({ ingestion }: { ingestion: IngestionSummary }) {
  const outcome = normalizeOutcome(ingestion.outcome);
  return (
    <>
      <p className="panel__meta">Latest ingestion · {formatDateTimeUtc(ingestion.finishedAt)}</p>
      <p className="panel__hint">{EXPLANATION_BY_OUTCOME[outcome]}</p>
      <ul className="provider-list">{ingestion.providers.map(renderProviderCard)}</ul>
    </>
  );
}

function renderProviderCard(providerStatus: ProviderStatus) {
  return <ProviderStatusCard key={providerStatus.provider} providerStatus={providerStatus} />;
}
