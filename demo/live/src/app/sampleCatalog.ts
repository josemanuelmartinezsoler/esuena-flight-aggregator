import type { FlightSegment, Itinerary } from '../../../../frontend/src/api/types';

// Sample data for the live demo. It is deterministic (seeded) so every visitor sees the same tour,
// and its dates start from today so the flights never look stale.

const CARRIERS = ['IB', 'VY', 'UX', 'FR', 'U2', 'TP', 'AF', 'LH', 'KL', 'AZ', 'BA', 'LX'];
const PROVIDERS = ['ALPHA', 'BETA', 'GAMMA'];
const HUB_AIRPORTS = ['MAD', 'BCN', 'LIS', 'CDG', 'AMS', 'FRA', 'FCO', 'LHR'];
const LEISURE_AIRPORTS = ['PMI', 'AGP', 'ALC', 'TFS', 'OPO', 'MUC', 'ATH', 'DUB', 'BER', 'VIE', 'CPH', 'PRG'];
const MINUTES_PER_HOUR = 60;
const MILLISECONDS_PER_MINUTE = 60_000;
const DAYS_AHEAD = 28;
const OTA_MARKUP = 1.05;

export class SeededRandom {
  private state: number;

  constructor(seed: number) {
    this.state = seed >>> 0;
  }

  // mulberry32: tiny, fast and good enough for sample data.
  nextFraction(): number {
    this.state = (this.state + 0x6d2b79f5) >>> 0;
    let mixed = this.state;
    mixed = Math.imul(mixed ^ (mixed >>> 15), mixed | 1);
    mixed ^= mixed + Math.imul(mixed ^ (mixed >>> 7), mixed | 61);
    return ((mixed ^ (mixed >>> 14)) >>> 0) / 4294967296;
  }

  nextInteger(minimumInclusive: number, maximumInclusive: number): number {
    return minimumInclusive + Math.floor(this.nextFraction() * (maximumInclusive - minimumInclusive + 1));
  }

  pick<T>(choices: T[]): T {
    const chosen = choices[this.nextInteger(0, choices.length - 1)];
    if (chosen === undefined) {
      throw new Error('Cannot pick from an empty list');
    }
    return chosen;
  }
}

export class SampleCatalog {
  private readonly itineraries: Itinerary[] = [];
  private nextId = 1;
  private readonly random: SeededRandom;
  private readonly firstDayUtc: number;

  constructor(seed: number) {
    this.random = new SeededRandom(seed);
    const today = new Date();
    this.firstDayUtc = Date.UTC(today.getUTCFullYear(), today.getUTCMonth(), today.getUTCDate() + 1);
  }

  addRandomItineraries(count: number, priceDiscount: number): number {
    for (let index = 0; index < count; index++) {
      this.itineraries.push(this.createItinerary(priceDiscount));
    }
    return count;
  }

  allItineraries(): Itinerary[] {
    return this.itineraries;
  }

  private createItinerary(priceDiscount: number): Itinerary {
    const origin = this.pickOrigin();
    const destination = this.pickDestinationOtherThan(origin);
    const stops = this.pickNumberOfStops();
    const segments = this.createSegments(origin, destination, stops);
    const firstSegment = segments[0];
    const lastSegment = segments[segments.length - 1];
    if (firstSegment === undefined || lastSegment === undefined) {
      throw new Error('An itinerary needs at least one segment');
    }
    const carrier = firstSegment.flightNumber.slice(0, 2);
    const flightNumbers: string[] = [];
    for (const segment of segments) {
      flightNumbers.push(segment.flightNumber);
    }
    return {
      id: this.nextId++,
      provider: this.random.pick(PROVIDERS),
      carrier,
      flightNumbers,
      origin,
      destination,
      departureTime: firstSegment.departureTime,
      arrivalTime: lastSegment.arrivalTime,
      stops,
      segments,
      finalPrice: this.createFinalPrice(stops, priceDiscount),
      currency: 'EUR',
    };
  }

  // Madrid is the busiest origin so the tour's "MAD" search always has several pages.
  private pickOrigin(): string {
    if (this.random.nextFraction() < 0.3) {
      return 'MAD';
    }
    return this.random.pick(HUB_AIRPORTS.concat(LEISURE_AIRPORTS));
  }

  private pickDestinationOtherThan(origin: string): string {
    let destination = this.random.pick(LEISURE_AIRPORTS.concat(HUB_AIRPORTS));
    while (destination === origin) {
      destination = this.random.pick(LEISURE_AIRPORTS.concat(HUB_AIRPORTS));
    }
    return destination;
  }

  private pickNumberOfStops(): number {
    const roll = this.random.nextFraction();
    if (roll < 0.62) {
      return 0;
    }
    if (roll < 0.92) {
      return 1;
    }
    return 2;
  }

  private createSegments(origin: string, destination: string, stops: number): FlightSegment[] {
    const carrier = this.random.pick(CARRIERS);
    const airportsInOrder = [origin];
    for (let stop = 0; stop < stops; stop++) {
      airportsInOrder.push(this.pickConnectionAirport(airportsInOrder, destination));
    }
    airportsInOrder.push(destination);

    const dayOffset = this.random.nextInteger(0, DAYS_AHEAD);
    const departureMinuteOfDay = this.random.nextInteger(6 * 12, 22 * 12) * 5;
    let departureInstant = this.firstDayUtc + (dayOffset * 24 * MINUTES_PER_HOUR + departureMinuteOfDay) * MILLISECONDS_PER_MINUTE;

    const segments: FlightSegment[] = [];
    for (let legIndex = 0; legIndex < airportsInOrder.length - 1; legIndex++) {
      const flightMinutes = this.random.nextInteger(9, 44) * 5;
      const arrivalInstant = departureInstant + flightMinutes * MILLISECONDS_PER_MINUTE;
      segments.push({
        flightNumber: carrier + String(this.random.nextInteger(100, 8999)),
        origin: airportsInOrder[legIndex] ?? origin,
        destination: airportsInOrder[legIndex + 1] ?? destination,
        departureTime: new Date(departureInstant).toISOString(),
        arrivalTime: new Date(arrivalInstant).toISOString(),
      });
      const connectionMinutes = this.random.nextInteger(10, 36) * 5;
      departureInstant = arrivalInstant + connectionMinutes * MILLISECONDS_PER_MINUTE;
    }
    return segments;
  }

  private pickConnectionAirport(airportsSoFar: string[], destination: string): string {
    let connection = this.random.pick(HUB_AIRPORTS);
    while (airportsSoFar.includes(connection) || connection === destination) {
      connection = this.random.pick(HUB_AIRPORTS);
    }
    return connection;
  }

  // Flights stored by a later ingestion get a discount, so they visibly take the top of the list.
  private createFinalPrice(stops: number, priceDiscount: number): number {
    const basePrice = this.random.nextInteger(3900, 32000) / 100 - stops * 6;
    const discountedPrice = Math.max(14.99, basePrice * (1 - priceDiscount));
    return Math.round(discountedPrice * OTA_MARKUP * 100) / 100;
  }

}
