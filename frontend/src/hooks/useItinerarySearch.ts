import { useEffect, useRef, useState } from 'react';
import { isAbortError } from '../api/httpClient';
import { searchItineraries } from '../api/itinerariesApi';
import type { Itinerary, SearchFilters, SearchPage } from '../api/types';

export interface ItinerarySearchState {
  itineraries: Itinerary[];
  isLoading: boolean;
  hasMorePages: boolean;
  errorMessage: string | null;
}

export interface ItinerarySearch extends ItinerarySearchState {
  loadNextPage: () => void;
  restartSearch: () => void;
}

interface SearchProgress {
  filters: SearchFilters;
  itineraries: Itinerary[];
  seenItineraryIds: Set<number>;
  nextCursor: string | null;
  hasMorePages: boolean;
  requestInFlight: AbortController | null;
  errorMessage: string | null;
}

export function useItinerarySearch(filters: SearchFilters): ItinerarySearch {
  const progressRef = useRef<SearchProgress>(createFreshProgress(filters));
  const [searchState, setSearchState] = useState<ItinerarySearchState>(snapshotOf(progressRef.current));
  const [restartCounter, setRestartCounter] = useState(0);

  useEffect(startFromFirstPage, [filters, restartCounter]);

  function startFromFirstPage(): () => void {
    cancelRequestInFlight(progressRef.current);
    progressRef.current = createFreshProgress(filters);
    void fetchNextPage();
    return cancelCurrentRequestOnCleanup;
  }

  function cancelCurrentRequestOnCleanup(): void {
    cancelRequestInFlight(progressRef.current);
  }

  async function fetchNextPage(): Promise<void> {
    const progress = progressRef.current;
    const requestController = new AbortController();
    progress.requestInFlight = requestController;
    progress.errorMessage = null;
    publishProgress();

    try {
      const page = await searchItineraries(progress.filters, progress.nextCursor, requestController.signal);
      appendPageToProgress(progress, page);
    } catch (error) {
      if (isAbortError(error)) {
        return;
      }
      progress.errorMessage = describeSearchError(error);
    } finally {
      if (progress.requestInFlight === requestController) {
        progress.requestInFlight = null;
      }
    }
    if (progressRef.current === progress) {
      publishProgress();
    }
  }

  function loadNextPage(): void {
    const progress = progressRef.current;
    const isAlreadyLoading = progress.requestInFlight !== null;
    if (isAlreadyLoading || !progress.hasMorePages || progress.errorMessage !== null) {
      return;
    }
    void fetchNextPage();
  }

  function restartSearch(): void {
    setRestartCounter(restartCounter + 1);
  }

  function publishProgress(): void {
    setSearchState(snapshotOf(progressRef.current));
  }

  return {
    itineraries: searchState.itineraries,
    isLoading: searchState.isLoading,
    hasMorePages: searchState.hasMorePages,
    errorMessage: searchState.errorMessage,
    loadNextPage,
    restartSearch,
  };
}

function createFreshProgress(filters: SearchFilters): SearchProgress {
  return {
    filters,
    itineraries: [],
    seenItineraryIds: new Set<number>(),
    nextCursor: null,
    hasMorePages: true,
    requestInFlight: null,
    errorMessage: null,
  };
}

function snapshotOf(progress: SearchProgress): ItinerarySearchState {
  return {
    itineraries: progress.itineraries,
    isLoading: progress.requestInFlight !== null,
    hasMorePages: progress.hasMorePages,
    errorMessage: progress.errorMessage,
  };
}

function cancelRequestInFlight(progress: SearchProgress): void {
  if (progress.requestInFlight !== null) {
    progress.requestInFlight.abort();
    progress.requestInFlight = null;
  }
}

function appendPageToProgress(progress: SearchProgress, page: SearchPage): void {
  const combinedItineraries = progress.itineraries.slice();
  for (const itinerary of page.items) {
    if (!progress.seenItineraryIds.has(itinerary.id)) {
      progress.seenItineraryIds.add(itinerary.id);
      combinedItineraries.push(itinerary);
    }
  }
  progress.itineraries = combinedItineraries;
  progress.nextCursor = page.nextCursor;
  progress.hasMorePages = page.nextCursor !== null;
}

function describeSearchError(error: unknown): string {
  if (error instanceof Error) {
    return error.message;
  }
  return 'Unknown error searching flights';
}
