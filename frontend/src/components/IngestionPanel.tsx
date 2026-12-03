import type { IngestionReport } from '../api/types';
import { formatMilliseconds } from '../format/dateTimeFormat';
import { formatCount } from '../format/numberFormat';
import { displayProviderName } from '../format/providerNames';
import { EXPLANATION_BY_OUTCOME, SHORT_LABEL_BY_OUTCOME, TONE_BY_OUTCOME, normalizeOutcome } from './ingestionOutcomeLabels';
import { StatusPill } from './StatusPill';

interface IngestionPanelProps {
  isRunning: boolean;
  lastReport: IngestionReport | null;
  errorMessage: string | null;
}

export function IngestionPanel({ isRunning, lastReport, errorMessage }: IngestionPanelProps) {
  const hasNothingToShow = !isRunning && lastReport === null && errorMessage === null;
  const canShowReport = lastReport !== null && !isRunning;
  return (
    <section className="panel" aria-labelledby="ingestion-panel-title" aria-live="polite">
      <header className="panel__header">
        <h2 id="ingestion-panel-title" className="panel__title">
          Manual ingestion
        </h2>
        {canShowReport && <ReportOutcomePill report={lastReport} />}
      </header>

      {hasNothingToShow && (
        <p className="panel__hint">
          Ingestion runs automatically on a schedule. To run it now, press "Refresh" in the
          top bar.
        </p>
      )}
      {isRunning && <IngestionInProgress />}
      {errorMessage !== null && <IngestionErrorNotice errorMessage={errorMessage} />}
      {canShowReport && <IngestionReportSummary report={lastReport} />}
    </section>
  );
}

function IngestionInProgress() {
  return (
    <p className="ingestion-progress">
      <span className="spinner" aria-hidden="true" />
      Refreshing providers…
    </p>
  );
}

function IngestionErrorNotice({ errorMessage }: { errorMessage: string }) {
  return (
    <div className="notice notice--error" role="alert">
      <p className="notice__title">Could not run the ingestion</p>
      <p className="notice__text">{errorMessage}</p>
    </div>
  );
}

function ReportOutcomePill({ report }: { report: IngestionReport }) {
  const outcome = normalizeOutcome(report.outcome);
  return <StatusPill tone={TONE_BY_OUTCOME[outcome]} label={SHORT_LABEL_BY_OUTCOME[outcome]} />;
}

function IngestionReportSummary({ report }: { report: IngestionReport }) {
  const outcome = normalizeOutcome(report.outcome);
  return (
    <>
      <p className="panel__meta">
        Duration {formatMilliseconds(report.durationMs)} · OTA markup {formatMarkupByProvider(report.markupPercentageByProvider)}
      </p>
      <p className="panel__hint">{EXPLANATION_BY_OUTCOME[outcome]}</p>
      <dl className="stat-grid">
        <IngestionStat label="Received" value={report.itinerariesReceived} />
        <IngestionStat label="Discarded" value={report.itinerariesRejected} />
        <IngestionStat label="Unique" value={report.uniqueItineraries} />
        <IngestionStat label="Saved" value={report.itinerariesStored} />
      </dl>
    </>
  );
}

function formatMarkupByProvider(markupPercentageByProvider: Record<string, number>): string {
  const markupTexts: string[] = [];
  for (const providerCode of Object.keys(markupPercentageByProvider)) {
    const providerName = displayProviderName(providerCode);
    markupTexts.push(`${providerName} ${markupPercentageByProvider[providerCode]} %`);
  }
  return markupTexts.join(' · ');
}

function IngestionStat({ label, value }: { label: string; value: number }) {
  return (
    <div className="stat-grid__item">
      <dt className="stat-grid__label">{label}</dt>
      <dd className="stat-grid__value">{formatCount(value)}</dd>
    </div>
  );
}
