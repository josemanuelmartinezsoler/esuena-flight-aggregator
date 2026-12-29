import type {
  IngestionReport,
  IngestionSummary,
  Itinerary,
  ProviderStatus,
  SearchPage,
} from '../../../../frontend/src/api/types';
import { SampleCatalog } from './sampleCatalog';

// In-page stand-in for search-service and ingestion-service, so the real, unmodified dashboard can
// run as a static page (for example inside a portfolio iframe). It keeps the real API contracts:
// keyset pagination ordered by (finalPrice, id) with an opaque Base64 cursor, the provider status
// endpoint, POST /api/ingestions and the "ingestion-completed" Server-Sent Event.

const CATALOG_SEED = 20_260_101;
const INITIAL_ITINERARY_COUNT = 900;
const ITINERARIES_ADDED_BY_AN_INGESTION = 84;
const PRICE_DISCOUNT_OF_NEW_ITINERARIES = 0.45;
const SEARCH_LATENCY_MS = 260;
const INGESTION_LATENCY_MS = 1_400;
const EVENT_DELAY_AFTER_INGESTION_MS = 700;
const MAXIMUM_PAGE_SIZE = 200;
const INGESTION_COMPLETED_EVENT = 'ingestion-completed';

const catalog = new SampleCatalog(CATALOG_SEED);
catalog.addRandomItineraries(INITIAL_ITINERARY_COUNT, 0);
let latestIngestion: IngestionSummary = createInitialIngestionSummary();
let isIngestionRunning = false;
const openEventStreams: SampleEventSource[] = [];
const browserFetch = window.fetch.bind(window);

export function installSampleBackend(): void {
  window.fetch = sampleFetch;
  window.EventSource = SampleEventSource as unknown as typeof EventSource;
}

async function sampleFetch(input: RequestInfo | URL, init?: RequestInit): Promise<Response> {
  const url = new URL(readRequestUrl(input), window.location.href);
  const method = (init?.method ?? 'GET').toUpperCase();
  if (!url.pathname.startsWith('/api/')) {
    return browserFetch(input, init);
  }
  if (method === 'GET' && url.pathname === '/api/itineraries') {
    await waitWithAbort(SEARCH_LATENCY_MS, init?.signal ?? null);
    return answerSearch(url.searchParams);
  }
  if (method === 'GET' && url.pathname === '/api/providers/status') {
    return jsonResponse(200, { lastIngestion: latestIngestion });
  }
  if (method === 'POST' && url.pathname === '/api/ingestions') {
    return answerIngestion();
  }
  return problemResponse(404, 'Not found', 'This sample backend does not serve ' + url.pathname);
}

function readRequestUrl(input: RequestInfo | URL): string {
  if (typeof input === 'string') {
    return input;
  }
  if (input instanceof URL) {
    return input.href;
  }
  return input.url;
}

function answerSearch(query: URLSearchParams): Response {
  const limit = Number(query.get('limit') ?? '20');
  if (!Number.isInteger(limit) || limit < 1 || limit > MAXIMUM_PAGE_SIZE) {
    return problemResponse(400, 'Invalid search', "'limit' must be between 1 and " + MAXIMUM_PAGE_SIZE);
  }
  const matchingItineraries = findMatchingItineraries(query);
  const startIndex = findIndexAfterCursor(matchingItineraries, query.get('cursor'));
  const pageItems = matchingItineraries.slice(startIndex, startIndex + limit);
  const hasNextPage = startIndex + limit < matchingItineraries.length;
  const lastItemOfPage = pageItems[pageItems.length - 1];
  let nextCursor: string | null = null;
  if (hasNextPage && lastItemOfPage !== undefined) {
    nextCursor = encodeCursor(lastItemOfPage);
  }
  const page: SearchPage = { items: pageItems, nextCursor, count: pageItems.length };
  return jsonResponse(200, page);
}

function findMatchingItineraries(query: URLSearchParams): Itinerary[] {
  const origin = (query.get('origin') ?? '').toUpperCase();
  const destination = (query.get('destination') ?? '').toUpperCase();
  const carrier = (query.get('carrier') ?? '').toUpperCase();
  const maxPriceText = query.get('maxPrice') ?? '';
  const maxPrice = maxPriceText === '' ? Number.POSITIVE_INFINITY : Number(maxPriceText);

  const matchingItineraries: Itinerary[] = [];
  for (const itinerary of catalog.allItineraries()) {
    const matchesOrigin = origin === '' || itinerary.origin === origin;
    const matchesDestination = destination === '' || itinerary.destination === destination;
    const matchesCarrier = carrier === '' || itinerary.carrier === carrier;
    const matchesPrice = itinerary.finalPrice <= maxPrice;
    if (matchesOrigin && matchesDestination && matchesCarrier && matchesPrice) {
      matchingItineraries.push(itinerary);
    }
  }
  matchingItineraries.sort(compareByPriceThenId);
  return matchingItineraries;
}

function compareByPriceThenId(first: Itinerary, second: Itinerary): number {
  if (first.finalPrice !== second.finalPrice) {
    return first.finalPrice - second.finalPrice;
  }
  return first.id - second.id;
}

// Same keyset rule as search-service: continue strictly after (lastFinalPrice, lastId).
function findIndexAfterCursor(sortedItineraries: Itinerary[], encodedCursor: string | null): number {
  if (encodedCursor === null || encodedCursor === '') {
    return 0;
  }
  const [priceText, idText] = atob(encodedCursor.replace(/-/g, '+').replace(/_/g, '/')).split('|');
  const lastFinalPrice = Number(priceText);
  const lastId = Number(idText);
  for (let index = 0; index < sortedItineraries.length; index++) {
    const itinerary = sortedItineraries[index];
    if (itinerary === undefined) {
      continue;
    }
    const isAfterCursor =
      itinerary.finalPrice > lastFinalPrice || (itinerary.finalPrice === lastFinalPrice && itinerary.id > lastId);
    if (isAfterCursor) {
      return index;
    }
  }
  return sortedItineraries.length;
}

function encodeCursor(lastItinerary: Itinerary): string {
  const plainCursor = lastItinerary.finalPrice.toFixed(2) + '|' + String(lastItinerary.id);
  return btoa(plainCursor).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}

async function answerIngestion(): Promise<Response> {
  if (isIngestionRunning) {
    return problemResponse(409, 'Ingestion in progress', 'An ingestion is already running');
  }
  isIngestionRunning = true;
  const startedAt = new Date();
  await waitWithAbort(INGESTION_LATENCY_MS, null);
  const storedItineraries = catalog.addRandomItineraries(
    ITINERARIES_ADDED_BY_AN_INGESTION,
    PRICE_DISCOUNT_OF_NEW_ITINERARIES,
  );
  const report = createManualIngestionReport(startedAt, new Date(), storedItineraries);
  latestIngestion = report;
  isIngestionRunning = false;
  window.setTimeout(announceIngestionToEveryStream, EVENT_DELAY_AFTER_INGESTION_MS);
  return jsonResponse(200, report);
}

function announceIngestionToEveryStream(): void {
  const eventData = JSON.stringify(latestIngestion);
  for (const eventStream of openEventStreams) {
    eventStream.deliver(INGESTION_COMPLETED_EVENT, eventData);
  }
}

// One slow provider on purpose: the dashboard shows a partial ingestion that still stores results.
function createManualIngestionReport(startedAt: Date, finishedAt: Date, storedItineraries: number): IngestionReport {
  const providers: ProviderStatus[] = [
    { provider: 'ALPHA', status: 'OK', itineraryCount: 5_000, durationMs: 1_240, failureDetail: null },
    { provider: 'BETA', status: 'OK', itineraryCount: 5_000, durationMs: 2_310, failureDetail: null },
    { provider: 'GAMMA', status: 'TIMEOUT', itineraryCount: 0, durationMs: 3_000, failureDetail: 'No answer in 3000 ms' },
  ];
  return {
    ingestionId: 'sample-' + String(finishedAt.getTime()),
    trigger: 'MANUAL',
    startedAt: startedAt.toISOString(),
    finishedAt: finishedAt.toISOString(),
    durationMs: 3_120,
    outcome: 'PARTIAL',
    providers,
    itinerariesReceived: 10_000,
    itinerariesRejected: 412,
    rejectionsByReason: { DEAD_LEG: 268, CONNECTION_TOO_SHORT: 144 },
    uniqueItineraries: 9_204,
    itinerariesStored: storedItineraries,
    markupPercentage: 5,
  };
}

function createInitialIngestionSummary(): IngestionSummary {
  const finishedAt = new Date(Date.now() - 4 * 60_000);
  const startedAt = new Date(finishedAt.getTime() - 2_870);
  return {
    ingestionId: 'sample-initial',
    startedAt: startedAt.toISOString(),
    finishedAt: finishedAt.toISOString(),
    outcome: 'COMPLETE',
    itinerariesReceived: 15_000,
    itinerariesRejected: 603,
    uniqueItineraries: 13_871,
    itinerariesStored: INITIAL_ITINERARY_COUNT,
    providers: [
      { provider: 'ALPHA', status: 'OK', itineraryCount: 5_000, durationMs: 1_180, failureDetail: null },
      { provider: 'BETA', status: 'OK', itineraryCount: 5_000, durationMs: 2_640, failureDetail: null },
      { provider: 'GAMMA', status: 'OK', itineraryCount: 5_000, durationMs: 870, failureDetail: null },
    ],
  };
}

function waitWithAbort(milliseconds: number, abortSignal: AbortSignal | null): Promise<void> {
  return new Promise(function waitOrAbort(resolve, reject) {
    const timer = window.setTimeout(resolve, milliseconds);
    if (abortSignal === null) {
      return;
    }
    function rejectAsAborted(): void {
      window.clearTimeout(timer);
      reject(new DOMException('The request was aborted', 'AbortError'));
    }
    abortSignal.addEventListener('abort', rejectAsAborted, { once: true });
  });
}

function jsonResponse(httpStatus: number, body: unknown): Response {
  return new Response(JSON.stringify(body), {
    status: httpStatus,
    headers: { 'Content-Type': 'application/json' },
  });
}

function problemResponse(httpStatus: number, title: string, detail: string): Response {
  return new Response(JSON.stringify({ title, detail, status: httpStatus }), {
    status: httpStatus,
    headers: { 'Content-Type': 'application/problem+json' },
  });
}

class SampleEventSource extends EventTarget {
  onopen: ((event: Event) => void) | null = null;
  onerror: ((event: Event) => void) | null = null;
  readyState = 0;
  readonly url: string;

  constructor(url: string) {
    super();
    this.url = url;
    openEventStreams.push(this);
    window.setTimeout(this.open.bind(this), 120);
  }

  deliver(eventName: string, data: string): void {
    if (this.readyState === 1) {
      this.dispatchEvent(new MessageEvent(eventName, { data }));
    }
  }

  close(): void {
    this.readyState = 2;
    const streamIndex = openEventStreams.indexOf(this);
    if (streamIndex >= 0) {
      openEventStreams.splice(streamIndex, 1);
    }
  }

  private open(): void {
    if (this.readyState === 2) {
      return;
    }
    this.readyState = 1;
    const openEvent = new Event('open');
    this.dispatchEvent(openEvent);
    if (this.onopen !== null) {
      this.onopen(openEvent);
    }
  }
}
