import type { ProviderFetchStatus, ProviderStatus } from '../api/types';
import { formatExactMilliseconds, formatMilliseconds } from '../format/dateTimeFormat';
import { formatCount } from '../format/numberFormat';
import type { StatusTone } from './StatusPill';

export const TONE_BY_PROVIDER_STATUS: Record<ProviderFetchStatus, StatusTone> = {
  OK: 'positive',
  TIMEOUT: 'warning',
  FAILED: 'negative',
  CIRCUIT_OPEN: 'negative',
  UNKNOWN: 'neutral',
};

export const SHORT_LABEL_BY_PROVIDER_STATUS: Record<ProviderFetchStatus, string> = {
  OK: 'OK',
  TIMEOUT: 'Timed out',
  FAILED: 'Provider error',
  CIRCUIT_OPEN: 'Circuit open',
  UNKNOWN: 'Unknown status',
};

export function normalizeProviderStatus(status: string): ProviderFetchStatus {
  if (status === 'OK' || status === 'TIMEOUT' || status === 'FAILED' || status === 'CIRCUIT_OPEN') {
    return status;
  }
  return 'UNKNOWN';
}

export function describeProviderStatus(providerStatus: ProviderStatus): string {
  const status = normalizeProviderStatus(providerStatus.status);
  if (status === 'OK') {
    return `OK · ${describeItineraryCount(providerStatus.itineraryCount)} · ${formatMilliseconds(providerStatus.durationMs)}`;
  }
  if (status === 'TIMEOUT') {
    return `Timed out (${formatExactMilliseconds(providerStatus.durationMs)})`;
  }
  return SHORT_LABEL_BY_PROVIDER_STATUS[status];
}

function describeItineraryCount(itineraryCount: number): string {
  if (itineraryCount === 1) {
    return '1 itinerary';
  }
  return `${formatCount(itineraryCount)} itineraries`;
}
