import type { IngestionSummary } from './types';

const INGESTION_COMPLETED_EVENT = 'ingestion-completed';

export interface IngestionEventsHandlers {
  onIngestionCompleted: (summary: IngestionSummary) => void;
  onConnectionOpened: () => void;
  onConnectionLost: () => void;
}

export function subscribeToIngestionEvents(handlers: IngestionEventsHandlers): () => void {
  const eventSource = new EventSource('/api/events');

  function handleIngestionCompleted(event: MessageEvent<string>): void {
    const summary = parseIngestionSummary(event.data);
    if (summary !== null) {
      handlers.onIngestionCompleted(summary);
    }
  }

  function closeConnection(): void {
    eventSource.removeEventListener(INGESTION_COMPLETED_EVENT, handleIngestionCompleted);
    eventSource.close();
  }

  eventSource.addEventListener(INGESTION_COMPLETED_EVENT, handleIngestionCompleted);
  eventSource.onopen = handlers.onConnectionOpened;
  eventSource.onerror = handlers.onConnectionLost;
  return closeConnection;
}

function parseIngestionSummary(rawData: string): IngestionSummary | null {
  try {
    return JSON.parse(rawData) as IngestionSummary;
  } catch {
    console.warn('SSE notice with a JSON we do not understand, ignoring it', rawData);
    return null;
  }
}
