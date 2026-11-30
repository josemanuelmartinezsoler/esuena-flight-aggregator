import { getJson } from './httpClient';
import type { SearchFilters, SearchPage } from './types';

export const ITINERARIES_PER_PAGE = 30;

export function searchItineraries(
  filters: SearchFilters,
  pageCursor: string | null,
  abortSignal: AbortSignal,
): Promise<SearchPage> {
  const queryString = buildSearchQueryString(filters, pageCursor);
  return getJson<SearchPage>(`/api/itineraries?${queryString}`, abortSignal);
}

function buildSearchQueryString(filters: SearchFilters, pageCursor: string | null): string {
  const query = new URLSearchParams();
  addParameterIfFilled(query, 'origin', filters.origin);
  addParameterIfFilled(query, 'destination', filters.destination);
  addParameterIfFilled(query, 'maxPrice', filters.maxPrice);
  addParameterIfFilled(query, 'carrier', filters.carrier);
  query.set('limit', String(ITINERARIES_PER_PAGE));
  if (pageCursor !== null) {
    query.set('cursor', pageCursor);
  }
  return query.toString();
}

function addParameterIfFilled(query: URLSearchParams, parameterName: string, rawValue: string): void {
  const trimmedValue = rawValue.trim();
  if (trimmedValue !== '') {
    query.set(parameterName, trimmedValue);
  }
}
