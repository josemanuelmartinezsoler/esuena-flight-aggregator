import type { Itinerary } from '../api/types';
import { formatDayUtc, formatFlightDuration, formatTimeUtc } from '../format/dateTimeFormat';
import { formatPrice } from '../format/priceFormat';
import { displayProviderName } from '../format/providerNames';
import { RouteWithStops } from './RouteWithStops';

interface ItineraryCardProps {
  itinerary: Itinerary;
}

const MILLISECONDS_PER_DAY = 86_400_000;

export function ItineraryCard({ itinerary }: ItineraryCardProps) {
  const daysAfterDeparture = countCalendarDaysBetweenUtc(itinerary.departureTime, itinerary.arrivalTime);
  const flightNumbersLabel = itinerary.flightNumbers.join(' · ');
  return (
    <article className="itinerary-card" data-testid="itinerary-card">
      <div className="itinerary-card__airline">
        <span className="carrier-badge" data-testid="itinerary-carrier" title={`Airline ${itinerary.carrier}`}>
          {itinerary.carrier}
        </span>
        <div className="itinerary-card__airline-text">
          <span className="itinerary-card__flight-numbers" title={flightNumbersLabel}>
            {flightNumbersLabel}
          </span>
          <span className="itinerary-card__date">{formatDayUtc(itinerary.departureTime)}</span>
        </div>
      </div>

      <div className="itinerary-card__journey">
        <div className="itinerary-card__endpoint">
          <span className="itinerary-card__time">{formatTimeUtc(itinerary.departureTime)}</span>
          <span className="itinerary-card__airport" data-testid="itinerary-origin">
            {itinerary.origin}
          </span>
        </div>
        <RouteWithStops
          segments={itinerary.segments}
          stops={itinerary.stops}
          durationLabel={formatFlightDuration(itinerary.departureTime, itinerary.arrivalTime)}
        />
        <div className="itinerary-card__endpoint itinerary-card__endpoint--arrival">
          <span className="itinerary-card__time">
            {formatTimeUtc(itinerary.arrivalTime)}
            {daysAfterDeparture > 0 && <DayOffsetMark days={daysAfterDeparture} />}
          </span>
          <span className="itinerary-card__airport" data-testid="itinerary-destination">
            {itinerary.destination}
          </span>
        </div>
      </div>

      <div className="itinerary-card__price">
        <span className="visually-hidden">Final price: </span>
        <strong className="itinerary-card__price-value" data-testid="itinerary-price">{formatPrice(itinerary.finalPrice, itinerary.currency)}</strong>
        <span className="itinerary-card__provider">via {displayProviderName(itinerary.provider)}</span>
      </div>
    </article>
  );
}

function DayOffsetMark({ days }: { days: number }) {
  const explanation = days === 1 ? 'Arrives the next day' : `Arrives ${days} days later`;
  return (
    <sup className="itinerary-card__day-offset" title={explanation}>
      +{days}
      <span className="visually-hidden"> ({explanation})</span>
    </sup>
  );
}

function countCalendarDaysBetweenUtc(departureIso: string, arrivalIso: string): number {
  const departureMidnight = utcMidnightOf(departureIso);
  const arrivalMidnight = utcMidnightOf(arrivalIso);
  return Math.round((arrivalMidnight - departureMidnight) / MILLISECONDS_PER_DAY);
}

function utcMidnightOf(isoInstant: string): number {
  const instant = new Date(isoInstant);
  return Date.UTC(instant.getUTCFullYear(), instant.getUTCMonth(), instant.getUTCDate());
}
