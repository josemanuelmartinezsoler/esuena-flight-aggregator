import type { FlightSegment } from '../api/types';

interface RouteWithStopsProps {
  segments: FlightSegment[];
  stops: number;
  durationLabel: string;
}

export function RouteWithStops({ segments, stops, durationLabel }: RouteWithStopsProps) {
  const connectionAirports = listConnectionAirports(segments);
  return (
    <div className="flight-path">
      <span className="flight-path__duration">{durationLabel}</span>
      <span className="flight-path__line" aria-hidden="true">
        {connectionAirports.map(renderStopMarker)}
      </span>
      <span
        className={stops === 0 ? 'flight-path__stops flight-path__stops--direct' : 'flight-path__stops'}
        data-testid="itinerary-stops"
      >
        {describeStops(stops, connectionAirports)}
      </span>
    </div>
  );
}

function renderStopMarker(airportCode: string, position: number) {
  return <span className="flight-path__stop-marker" key={`${airportCode}-${position}`} title={airportCode} />;
}

function listConnectionAirports(segments: FlightSegment[]): string[] {
  const connectionAirports: string[] = [];
  const lastSegmentIndex = segments.length - 1;
  let segmentIndex = 0;
  for (const segment of segments) {
    if (segmentIndex < lastSegmentIndex) {
      connectionAirports.push(segment.destination);
    }
    segmentIndex++;
  }
  return connectionAirports;
}

function describeStops(stops: number, connectionAirports: string[]): string {
  if (stops === 0) {
    return 'Direct';
  }
  const stopsLabel = stops === 1 ? '1 stop' : `${stops} stops`;
  if (connectionAirports.length === 0) {
    return stopsLabel;
  }
  return `${stopsLabel} · ${connectionAirports.join(', ')}`;
}
