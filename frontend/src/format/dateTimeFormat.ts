import { formatCount } from './numberFormat';

const TIME_IN_UTC = new Intl.DateTimeFormat('en-GB', {
  timeZone: 'UTC',
  hour: '2-digit',
  minute: '2-digit',
});

const DAY_IN_UTC = new Intl.DateTimeFormat('en-GB', {
  timeZone: 'UTC',
  weekday: 'short',
  day: 'numeric',
  month: 'short',
});

const DATE_AND_TIME_IN_UTC = new Intl.DateTimeFormat('en-GB', {
  timeZone: 'UTC',
  day: 'numeric',
  month: 'short',
  hour: '2-digit',
  minute: '2-digit',
  second: '2-digit',
});

const MILLISECONDS_PER_MINUTE = 60_000;
const MINUTES_PER_HOUR = 60;

export function formatTimeUtc(isoInstant: string): string {
  return TIME_IN_UTC.format(new Date(isoInstant));
}

export function formatDayUtc(isoInstant: string): string {
  return DAY_IN_UTC.format(new Date(isoInstant));
}

export function formatDateTimeUtc(isoInstant: string): string {
  return `${DATE_AND_TIME_IN_UTC.format(new Date(isoInstant))} UTC`;
}

export function formatFlightDuration(departureIso: string, arrivalIso: string): string {
  const durationMs = Date.parse(arrivalIso) - Date.parse(departureIso);
  const totalMinutes = Math.round(durationMs / MILLISECONDS_PER_MINUTE);
  const hours = Math.floor(totalMinutes / MINUTES_PER_HOUR);
  const minutes = totalMinutes % MINUTES_PER_HOUR;
  if (hours === 0) {
    return `${minutes} min`;
  }
  if (minutes === 0) {
    return `${hours} h`;
  }
  return `${hours} h ${minutes} min`;
}

export function formatMilliseconds(durationMs: number): string {
  if (durationMs < 1000) {
    return `${durationMs} ms`;
  }
  const seconds = durationMs / 1000;
  return `${seconds.toLocaleString('en-GB', { maximumFractionDigits: 1 })} s`;
}

export function formatExactMilliseconds(durationMs: number): string {
  return `${formatCount(durationMs)} ms`;
}
