export interface FlightSegment {
  flightNumber: string;
  origin: string;
  destination: string;
  departureTime: string;
  arrivalTime: string;
}

export interface Itinerary {
  id: number;
  provider: string;
  carrier: string;
  flightNumbers: string[];
  origin: string;
  destination: string;
  departureTime: string;
  arrivalTime: string;
  stops: number;
  segments: FlightSegment[];
  finalPrice: number;
  currency: string;
}

export interface SearchPage {
  items: Itinerary[];
  nextCursor: string | null;
  count: number;
}

export interface SearchFilters {
  origin: string;
  destination: string;
  maxPrice: string;
  carrier: string;
}

export const EMPTY_SEARCH_FILTERS: SearchFilters = {
  origin: '',
  destination: '',
  maxPrice: '',
  carrier: '',
};

export type ProviderFetchStatus = 'OK' | 'FAILED' | 'TIMEOUT' | 'CIRCUIT_OPEN' | 'UNKNOWN';

export interface ProviderStatus {
  provider: string;
  status: ProviderFetchStatus;
  itineraryCount: number;
  durationMs: number;
  failureDetail: string | null;
}

export type IngestionOutcome = 'COMPLETE' | 'PARTIAL' | 'FAILED' | 'UNKNOWN';

export interface IngestionSummary {
  ingestionId: string;
  startedAt: string;
  finishedAt: string;
  outcome: IngestionOutcome;
  itinerariesReceived: number;
  itinerariesRejected: number;
  uniqueItineraries: number;
  itinerariesStored: number;
  providers: ProviderStatus[];
}

export interface ProvidersStatusResponse {
  lastIngestion: IngestionSummary | null;
}

export interface IngestionReport {
  ingestionId: string;
  trigger: string;
  startedAt: string;
  finishedAt: string;
  durationMs: number;
  outcome: IngestionOutcome;
  providers: ProviderStatus[];
  itinerariesReceived: number;
  itinerariesRejected: number;
  rejectionsByReason: Record<string, number>;
  uniqueItineraries: number;
  itinerariesStored: number;
  markupPercentageByProvider: Record<string, number>;
}
