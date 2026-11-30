import { postWithoutBody } from './httpClient';
import type { IngestionReport } from './types';

export function triggerIngestion(): Promise<IngestionReport> {
  return postWithoutBody<IngestionReport>('/api/ingestions');
}
