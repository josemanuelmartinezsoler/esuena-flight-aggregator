import { useState } from 'react';
import { EMPTY_SEARCH_FILTERS } from './api/types';
import type { SearchFilters } from './api/types';
import { AppHeader } from './components/AppHeader';
import { AppFooter } from './components/AppFooter';
import { HeroIntro } from './components/HeroIntro';
import { IngestionPanel } from './components/IngestionPanel';
import { ItineraryList } from './components/ItineraryList';
import { NewFlightsBanner } from './components/NewFlightsBanner';
import { ProviderStatusPanel } from './components/ProviderStatusPanel';
import { SearchFiltersForm } from './components/SearchFiltersForm';
import { SystemStatusDisclosure } from './components/SystemStatusDisclosure';
import { useIngestionTrigger } from './hooks/useIngestionTrigger';
import { useItinerarySearch } from './hooks/useItinerarySearch';
import { useLiveIngestionStatus } from './hooks/useLiveIngestionStatus';

export function App() {
  const [appliedFilters, setAppliedFilters] = useState<SearchFilters>(EMPTY_SEARCH_FILTERS);
  const itinerarySearch = useItinerarySearch(appliedFilters);
  const liveIngestionStatus = useLiveIngestionStatus();
  const ingestionTrigger = useIngestionTrigger();

  function refreshResultsWithNewFlights(): void {
    liveIngestionStatus.acknowledgeNewItineraries();
    itinerarySearch.restartSearch();
  }

  async function runManualIngestion(): Promise<void> {
    const report = await ingestionTrigger.runIngestionNow();
    if (report !== null) {
      liveIngestionStatus.rememberIngestion(report);
    }
  }

  function handleRunIngestionClick(): void {
    void runManualIngestion();
  }

  return (
    <div className="app">
      <AppHeader
        connectionState={liveIngestionStatus.connectionState}
        isIngestionRunning={ingestionTrigger.isRunning}
        onRunIngestion={handleRunIngestionClick}
      />

      <section className="hero" aria-labelledby="hero-headline">
        <div className="page-container">
          <HeroIntro headlineId="hero-headline" />
          <SearchFiltersForm appliedFilters={appliedFilters} onApplyFilters={setAppliedFilters} />
        </div>
      </section>

      <main className="workspace">
        <div className="page-container workspace__grid">
          <aside className="workspace__aside" aria-label="System status">
            <SystemStatusDisclosure
              latestIngestion={liveIngestionStatus.latestIngestion}
              isIngestionRunning={ingestionTrigger.isRunning}
            >
              <ProviderStatusPanel latestIngestion={liveIngestionStatus.latestIngestion} />
              <IngestionPanel
                isRunning={ingestionTrigger.isRunning}
                lastReport={ingestionTrigger.lastReport}
                errorMessage={ingestionTrigger.errorMessage}
              />
            </SystemStatusDisclosure>
          </aside>

          <div className="workspace__results">
            <NewFlightsBanner
              newItineraries={liveIngestionStatus.newItinerariesSinceLastRefresh}
              onRefresh={refreshResultsWithNewFlights}
              onDismiss={liveIngestionStatus.acknowledgeNewItineraries}
            />
            <ItineraryList
              itineraries={itinerarySearch.itineraries}
              isLoading={itinerarySearch.isLoading}
              hasMorePages={itinerarySearch.hasMorePages}
              errorMessage={itinerarySearch.errorMessage}
              onLoadNextPage={itinerarySearch.loadNextPage}
              onRetry={itinerarySearch.restartSearch}
            />
          </div>
        </div>
      </main>

      <AppFooter />
    </div>
  );
}
