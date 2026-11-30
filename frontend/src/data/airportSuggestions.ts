import { AIRPORTS } from './airports';
import type { Airport } from './airports';

const MAXIMUM_SUGGESTIONS = 8;

// Code matches come first (typing "B" lists BCN, BER, BIO, BRU...), then airports where
// the city, name or country has a word starting with what was typed.
export function findAirportSuggestions(typedText: string): Airport[] {
  const searchText = typedText.trim().toUpperCase();
  if (searchText === '') {
    return [];
  }

  const codeMatches: Airport[] = [];
  const nameMatches: Airport[] = [];
  for (const airport of AIRPORTS) {
    if (airport.code.startsWith(searchText)) {
      codeMatches.push(airport);
    } else if (hasWordStartingWith(airport, searchText)) {
      nameMatches.push(airport);
    }
  }

  const allMatches = codeMatches.concat(nameMatches);
  return allMatches.slice(0, MAXIMUM_SUGGESTIONS);
}

function hasWordStartingWith(airport: Airport, searchText: string): boolean {
  const description = `${airport.city} ${airport.name} ${airport.country}`.toUpperCase();
  const words = description.split(/[\s-]+/);
  for (const word of words) {
    if (word.startsWith(searchText)) {
      return true;
    }
  }
  return false;
}
