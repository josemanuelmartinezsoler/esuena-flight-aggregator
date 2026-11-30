import { getJson } from './httpClient';
import type { IngestionSummary, ProvidersStatusResponse } from './types';

export async function fetchLatestIngestionSummary(): Promise<IngestionSummary | null> {
  const response = await getJson<ProvidersStatusResponse>('/api/providers/status');
  return response.lastIngestion;
}
