import { useEffect, useState } from 'react';
import { subscribeToIngestionEvents } from '../api/ingestionEventsStream';
import { fetchLatestIngestionSummary } from '../api/providersApi';
import type { IngestionSummary } from '../api/types';

export type LiveConnectionState = 'connecting' | 'live' | 'reconnecting';

export interface LiveIngestionStatus {
  latestIngestion: IngestionSummary | null;
  newItinerariesSinceLastRefresh: number;
  connectionState: LiveConnectionState;
  acknowledgeNewItineraries: () => void;
  rememberIngestion: (summary: IngestionSummary) => void;
}

export function useLiveIngestionStatus(): LiveIngestionStatus {
  const [latestIngestion, setLatestIngestion] = useState<IngestionSummary | null>(null);
  const [newItinerariesSinceLastRefresh, setNewItinerariesSinceLastRefresh] = useState(0);
  const [connectionState, setConnectionState] = useState<LiveConnectionState>('connecting');

  useEffect(listenToIngestionEventsWhileMounted, []);

  function listenToIngestionEventsWhileMounted(): () => void {
    let isMounted = true;

    async function refreshStatusFromApi(): Promise<void> {
      try {
        const summary = await fetchLatestIngestionSummary();
        if (isMounted && summary !== null) {
          rememberIngestion(summary);
        }
      } catch (error) {
        console.warn('Could not read the provider status', error);
      }
    }

    function handleConnectionOpened(): void {
      setConnectionState('live');
      void refreshStatusFromApi();
    }

    function handleConnectionLost(): void {
      setConnectionState('reconnecting');
    }

    function handleIngestionCompleted(summary: IngestionSummary): void {
      rememberIngestion(summary);
      addToNewItinerariesCounter(summary.itinerariesStored);
    }

    function stopListening(): void {
      isMounted = false;
      closeStream();
    }

    void refreshStatusFromApi();
    const closeStream = subscribeToIngestionEvents({
      onIngestionCompleted: handleIngestionCompleted,
      onConnectionOpened: handleConnectionOpened,
      onConnectionLost: handleConnectionLost,
    });
    return stopListening;
  }

  function rememberIngestion(candidate: IngestionSummary): void {
    setLatestIngestion(function keepMostRecent(current) {
      return pickMostRecentIngestion(current, candidate);
    });
  }

  function addToNewItinerariesCounter(storedItineraries: number): void {
    setNewItinerariesSinceLastRefresh(function addStored(currentCount) {
      return currentCount + storedItineraries;
    });
  }

  function acknowledgeNewItineraries(): void {
    setNewItinerariesSinceLastRefresh(0);
  }

  return {
    latestIngestion,
    newItinerariesSinceLastRefresh,
    connectionState,
    acknowledgeNewItineraries,
    rememberIngestion,
  };
}

function pickMostRecentIngestion(current: IngestionSummary | null, candidate: IngestionSummary): IngestionSummary {
  if (current === null) {
    return candidate;
  }
  const currentFinishedAt = Date.parse(current.finishedAt);
  const candidateFinishedAt = Date.parse(candidate.finishedAt);
  if (candidateFinishedAt >= currentFinishedAt) {
    return candidate;
  }
  return current;
}
