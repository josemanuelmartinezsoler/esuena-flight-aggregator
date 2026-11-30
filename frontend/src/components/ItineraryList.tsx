import type { Itinerary } from '../api/types';
import { formatCount } from '../format/numberFormat';
import { useInfiniteScrollSentinel } from '../hooks/useInfiniteScrollSentinel';
import { EmptyResults } from './EmptyResults';
import { ItineraryCard } from './ItineraryCard';
import { ResultsLoader } from './ResultsLoader';
import { SearchErrorNotice } from './SearchErrorNotice';

interface ItineraryListProps {
  itineraries: Itinerary[];
  isLoading: boolean;
  hasMorePages: boolean;
  errorMessage: string | null;
  onLoadNextPage: () => void;
  onRetry: () => void;
}

export function ItineraryList(props: ItineraryListProps) {
  const { itineraries, isLoading, hasMorePages, errorMessage, onLoadNextPage, onRetry } = props;
  const canLoadMore = hasMorePages && !isLoading && errorMessage === null;
  const sentinelRef = useInfiniteScrollSentinel(onLoadNextPage, canLoadMore);

  const hasFinishedWithoutResults = itineraries.length === 0 && !isLoading && !hasMorePages && errorMessage === null;
  const hasReachedTheEnd = itineraries.length > 0 && !hasMorePages && !isLoading;
  const isLoadingFirstPage = isLoading && itineraries.length === 0;

  return (
    <section className="itinerary-list" aria-labelledby="itinerary-list-title" aria-busy={isLoading}>
      <header className="itinerary-list__header">
        <h2 id="itinerary-list-title" className="section-title">
          Flights
        </h2>
        <p className="itinerary-list__summary">{describeLoadedItineraries(itineraries.length)}</p>
      </header>

      <div className="itinerary-list__cards">{itineraries.map(renderItineraryCard)}</div>

      {hasFinishedWithoutResults && <EmptyResults />}
      {isLoading && <ResultsLoader showPlaceholderCards={isLoadingFirstPage} />}
      {errorMessage !== null && <SearchErrorNotice errorMessage={errorMessage} onRetry={onRetry} />}
      {hasReachedTheEnd && <p className="itinerary-list__end">No more results</p>}

      <div ref={sentinelRef} className="itinerary-list__sentinel" aria-hidden="true" />
    </section>
  );
}

function renderItineraryCard(itinerary: Itinerary) {
  return <ItineraryCard key={itinerary.id} itinerary={itinerary} />;
}

function describeLoadedItineraries(loadedCount: number): string {
  const orderAndTimezone = 'cheapest to most expensive · times in UTC';
  if (loadedCount === 0) {
    return `Sorted ${orderAndTimezone}`;
  }
  const countLabel = loadedCount === 1 ? '1 flight loaded' : `${formatCount(loadedCount)} flights loaded`;
  return `${countLabel} · ${orderAndTimezone}`;
}
