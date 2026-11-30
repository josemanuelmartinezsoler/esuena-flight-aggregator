import type { IngestionOutcome } from '../api/types';
import type { StatusTone } from './StatusPill';

export const SHORT_LABEL_BY_OUTCOME: Record<IngestionOutcome, string> = {
  COMPLETE: 'Ingestion complete',
  PARTIAL: 'Ingestion partial',
  FAILED: 'Ingestion failed',
  UNKNOWN: 'Unknown status',
};

export const EXPLANATION_BY_OUTCOME: Record<IngestionOutcome, string> = {
  COMPLETE: 'All providers answered.',
  PARTIAL: 'Partial ingestion: some providers did not answer. Results from the rest are shown.',
  FAILED: 'No provider answered. The flights from the previous ingestion are kept.',
  UNKNOWN: 'The service returned a result this version does not recognize.',
};

export const TONE_BY_OUTCOME: Record<IngestionOutcome, StatusTone> = {
  COMPLETE: 'positive',
  PARTIAL: 'warning',
  FAILED: 'negative',
  UNKNOWN: 'neutral',
};

export function normalizeOutcome(outcome: string): IngestionOutcome {
  if (outcome === 'COMPLETE' || outcome === 'PARTIAL' || outcome === 'FAILED') {
    return outcome;
  }
  return 'UNKNOWN';
}
