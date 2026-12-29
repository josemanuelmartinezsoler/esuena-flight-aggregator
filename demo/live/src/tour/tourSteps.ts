import type { AppDriver } from './appDriver';
import type { CaptionBar } from './captionBar';
import type { TourClock } from './tourClock';
import type { AppRectangle, TourStage } from './tourStage';

export interface TourContext {
  clock: TourClock;
  stage: TourStage;
  app: AppDriver;
  captions: CaptionBar;
}

export interface TourStep {
  name: string;
  plannedMs: number;
  run: (context: TourContext) => Promise<void>;
}

const RESULTS_TIMEOUT_MS = 4_000;
// Far enough down for both sticky side panels (providers and manual ingestion) to fit on screen.
const STATUS_PANELS_SCROLL_Y = 420;
const INGESTION_TIMEOUT_MS = 6_000;

export const TOUR_STEPS: TourStep[] = [
  { name: 'intro', plannedMs: 4_000, run: introduceTheDashboard },
  { name: 'ordering', plannedMs: 5_200, run: showResultsOrderedByPrice },
  { name: 'filters', plannedMs: 11_000, run: searchWithFilters },
  { name: 'next-page', plannedMs: 6_400, run: loadTheNextPage },
  { name: 'providers', plannedMs: 5_200, run: showProviderStatus },
  { name: 'ingestion', plannedMs: 16_500, run: runAnIngestionAndReceiveLiveUpdates },
  { name: 'outro', plannedMs: 3_000, run: handOverTheDashboard },
];

async function introduceTheDashboard({ clock, stage, app, captions }: TourContext): Promise<void> {
  void captions.showCaption('E-sueña aggregates flight itineraries from three providers into one live search.');
  await stage.focusAndPoint(null, app.rectangleOf(app.require('.hero-intro__subtitle')), 1_300);
  await clock.wait(2_800);
}

async function showResultsOrderedByPrice({ clock, stage, app, captions }: TourContext): Promise<void> {
  void captions.showCaption('Results are ordered by final price, cheapest first. The 5% OTA markup is included.');
  const firstCards = app.itineraryCards().slice(0, 3);
  const prices = pricesOf(firstCards);
  const areaToFrame = app.rectangleAround([app.require('.itinerary-list__header'), ...firstCards]);
  await stage.focusAndPoint(areaToFrame, rectangleOfFirst(app, prices), 1_100);
  await clock.wait(1_500);
  const secondPrice = prices[1];
  if (secondPrice !== undefined) {
    await stage.pointAt(app.rectangleOf(secondPrice), 550);
  }
  await clock.wait(900);
}

async function searchWithFilters({ clock, stage, app, captions }: TourContext): Promise<void> {
  void captions.showCaption('Filter by origin, destination, maximum price and airline.');
  const originInput = app.require('#origin') as HTMLInputElement;
  const routeFields = app.require('.search-filters__route');
  await stage.focusAndPoint(app.rectangleOf(routeFields), app.rectangleOf(originInput), 1_000);
  await stage.showClick();
  await app.typeInto(originInput, 'MAD');

  await clock.waitUntil(function suggestionIsShown() {
    return app.find('#origin-suggestions [role="option"]') !== null;
  }, 1_200);
  const madridSuggestion = app.find('#origin-suggestions [role="option"]');
  if (madridSuggestion !== null) {
    await stage.pointAt(app.rectangleOf(madridSuggestion), 420);
    await stage.showClick();
    app.pressMouseOn(madridSuggestion);
  }

  const maxPriceInput = app.require('.search-filters__price input') as HTMLInputElement;
  await stage.focusAndPoint(app.rectangleOf(app.require('.search-filters')), app.rectangleOf(maxPriceInput), 800);
  await stage.showClick();
  await app.typeInto(maxPriceInput, '150');

  const searchButton = app.require('.search-filters button[type="submit"]');
  await stage.pointAt(app.rectangleOf(searchButton), 450);
  await stage.showClick();
  app.click(searchButton);
  await clock.wait(120);
  await clock.waitUntil(function resultsAreBack() {
    return app.isSearchIdle() && app.itineraryCards().length > 0;
  }, RESULTS_TIMEOUT_MS);

  void captions.showCaption('Only flights from Madrid at 150 € or less, still cheapest first.');
  const firstCards = app.itineraryCards().slice(0, 3);
  const areaToFrame = app.rectangleAround([app.require('.itinerary-list__header'), ...firstCards]);
  await stage.focusAndPoint(areaToFrame, rectangleOfFirst(app, firstCards.slice(0, 1)), 900);
  await clock.wait(1_300);
}

async function loadTheNextPage({ clock, stage, app, captions }: TourContext): Promise<void> {
  void captions.showCaption('Scrolling loads the next page through keyset pagination and an opaque cursor.');
  const cardsBeforeScrolling = app.itineraryCards().length;
  await stage.focusAndPoint(null, null, 700);
  const lastCard = app.itineraryCards()[cardsBeforeScrolling - 1];
  if (lastCard !== undefined) {
    const lastCardTopInDocument = app.currentScrollY() + app.rectangleOf(lastCard).top;
    await app.scrollTo(lastCardTopInDocument - 420, 1_700);
  }
  await clock.waitUntil(function nextPageArrived() {
    return app.itineraryCards().length > cardsBeforeScrolling;
  }, RESULTS_TIMEOUT_MS);
  await app.scrollTo(app.currentScrollY() + 520, 900);
  const firstCardOfTheNextPage = app.itineraryCards()[cardsBeforeScrolling];
  if (firstCardOfTheNextPage !== undefined) {
    await stage.pointAt(app.rectangleOf(firstCardOfTheNextPage.querySelector('[data-testid="itinerary-price"]') ?? firstCardOfTheNextPage), 600);
  }
  await clock.wait(1_100);
}

async function showProviderStatus({ clock, stage, app, captions }: TourContext): Promise<void> {
  void captions.showCaption('Each provider reports its own status, so one slow provider never blocks the rest.');
  await app.scrollTo(STATUS_PANELS_SCROLL_Y, 900);
  const providerPanel = panelTitled(app, '#provider-panel-title');
  const providerRows = providerPanel.querySelectorAll('[data-testid="provider-status-row"]');
  const firstRow = providerRows[0] ?? providerPanel;
  await stage.focusAndPoint(app.rectangleOf(providerPanel), app.rectangleOf(firstRow), 1_000);
  const lastRow = providerRows[providerRows.length - 1];
  if (lastRow !== undefined) {
    await stage.pointAt(app.rectangleOf(lastRow), 900);
  }
  await clock.wait(1_500);
}

async function runAnIngestionAndReceiveLiveUpdates({ clock, stage, app, captions }: TourContext): Promise<void> {
  void captions.showCaption('A manual ingestion queries all three providers in parallel.');
  const refreshButton = app.require('.top-bar__actions button');
  const topRightCorner: AppRectangle = { left: 900, top: 0, width: 540, height: 330 };
  await stage.focusAndPoint(topRightCorner, app.rectangleOf(refreshButton), 1_000);
  await stage.showClick();
  app.click(refreshButton);

  const ingestionPanel = panelTitled(app, '#ingestion-panel-title');
  await stage.focusAndPoint(app.rectangleOf(ingestionPanel), null, 800);
  await clock.waitUntil(function reportIsShown() {
    return app.find('.stat-grid') !== null;
  }, INGESTION_TIMEOUT_MS);

  void captions.showCaption('The report counts itineraries received, discarded as invalid, unique and saved.');
  const statGrid = app.require('.stat-grid');
  await stage.focusAndPoint(app.rectangleOf(ingestionPanel), app.rectangleOf(statGrid), 700);
  await clock.wait(1_900);

  void captions.showCaption('Gamma timed out, so the run is partial. The results from Alpha and Beta are stored.');
  const providerPanel = panelTitled(app, '#provider-panel-title');
  const areaToFrame = app.rectangleAround([providerPanel, app.require('.stat-grid')]);
  await stage.focusAndPoint(areaToFrame, app.rectangleOf(app.require('.stat-grid')), 900);
  await clock.wait(1_200);
  await clock.waitUntil(function bannerIsShown() {
    return app.find('.new-flights-banner') !== null;
  }, INGESTION_TIMEOUT_MS);
  await clock.wait(500);

  void captions.showCaption('A server-sent event announces the new flights. One click refreshes the list.');
  const banner = app.require('.new-flights-banner');
  const refreshResultsButton = app.findButtonByText('Refresh results') ?? app.require('.new-flights-banner .button--primary');
  await stage.focusAndPoint(app.rectangleOf(banner), app.rectangleOf(refreshResultsButton), 1_000);
  await stage.showClick();
  app.click(refreshResultsButton);
  await clock.wait(150);
  await clock.waitUntil(function refreshedResultsAreBack() {
    return app.isSearchIdle() && app.itineraryCards().length > 0;
  }, RESULTS_TIMEOUT_MS);
  const firstCards = app.itineraryCards().slice(0, 3);
  void captions.showCaption('The cheaper flights from this ingestion now lead the list.');
  await stage.focusAndPoint(app.rectangleAround(firstCards), rectangleOfFirst(app, pricesOf(firstCards)), 900);
  await clock.wait(1_500);
}

async function handOverTheDashboard({ clock, stage, captions }: TourContext): Promise<void> {
  void captions.showCaption('That is the whole flow. The dashboard is now yours to explore.');
  await stage.focusAndPoint(null, null, 1_000);
  await clock.wait(2_000);
}

function pricesOf(cards: HTMLElement[]): HTMLElement[] {
  const prices: HTMLElement[] = [];
  for (const card of cards) {
    const price = card.querySelector<HTMLElement>('[data-testid="itinerary-price"]');
    if (price !== null) {
      prices.push(price);
    }
  }
  return prices;
}

function rectangleOfFirst(app: AppDriver, elements: HTMLElement[]): AppRectangle | null {
  const firstElement = elements[0];
  if (firstElement === undefined) {
    return null;
  }
  return app.rectangleOf(firstElement);
}

function panelTitled(app: AppDriver, titleSelector: string): HTMLElement {
  const panel = app.require(titleSelector).closest<HTMLElement>('.panel');
  if (panel === null) {
    throw new Error(`No panel around ${titleSelector}`);
  }
  return panel;
}
