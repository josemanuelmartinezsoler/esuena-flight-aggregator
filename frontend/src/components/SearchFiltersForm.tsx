import { useState } from 'react';
import type { ChangeEvent, FormEvent } from 'react';
import { EMPTY_SEARCH_FILTERS } from '../api/types';
import { toIataCode } from '../format/iataCode';
import { AirportInput } from './AirportInput';
import type { SearchFilters } from '../api/types';

interface SearchFiltersFormProps {
  appliedFilters: SearchFilters;
  onApplyFilters: (filters: SearchFilters) => void;
}

export function SearchFiltersForm({ appliedFilters, onApplyFilters }: SearchFiltersFormProps) {
  const [draftFilters, setDraftFilters] = useState<SearchFilters>(appliedFilters);

  function updateDraftField(fieldName: keyof SearchFilters, value: string): void {
    setDraftFilters({ ...draftFilters, [fieldName]: value });
  }

  function handleOriginChange(airportCode: string): void {
    updateDraftField('origin', airportCode);
  }

  function handleDestinationChange(airportCode: string): void {
    updateDraftField('destination', airportCode);
  }

  function handleCarrierChange(event: ChangeEvent<HTMLInputElement>): void {
    updateDraftField('carrier', toIataCode(event.target.value));
  }

  function handleMaxPriceChange(event: ChangeEvent<HTMLInputElement>): void {
    updateDraftField('maxPrice', event.target.value);
  }

  function handleSubmit(event: FormEvent<HTMLFormElement>): void {
    event.preventDefault();
    onApplyFilters(draftFilters);
  }

  function handleClear(): void {
    setDraftFilters(EMPTY_SEARCH_FILTERS);
    onApplyFilters(EMPTY_SEARCH_FILTERS);
  }

  return (
    <form className="search-filters" onSubmit={handleSubmit} aria-labelledby="search-filters-title">
      <h2 id="search-filters-title" className="visually-hidden">
        Search filters
      </h2>
      <div className="search-filters__route">
        <AirportInput
          id="origin"
          label="Origin"
          value={draftFilters.origin}
          placeholder="MAD"
          title="Airport IATA code: 3 letters (e.g. MAD)"
          onValueChange={handleOriginChange}
        />
        <span className="search-filters__arrow" aria-hidden="true">
          <svg viewBox="0 0 16 16">
            <path d="M2.5 8h11" />
            <path d="M9.5 4l4 4-4 4" />
          </svg>
        </span>
        <AirportInput
          id="destination"
          label="Destination"
          value={draftFilters.destination}
          placeholder="JFK"
          title="Airport IATA code: 3 letters (e.g. JFK)"
          onValueChange={handleDestinationChange}
        />
      </div>

      <label className="field search-filters__price">
        <span className="field__label">Max price</span>
        <span className="field__control">
          <input
            className="field__input field__input--with-suffix"
            type="number"
            inputMode="decimal"
            min="0"
            step="0.01"
            value={draftFilters.maxPrice}
            onChange={handleMaxPriceChange}
            placeholder="No limit"
          />
          <span className="field__suffix" aria-hidden="true">
            €
          </span>
        </span>
      </label>

      <label className="field search-filters__carrier">
        <span className="field__label">Airline</span>
        <input
          className="field__input field__input--code"
          value={draftFilters.carrier}
          onChange={handleCarrierChange}
          placeholder="IB"
          maxLength={3}
          pattern="[A-Z0-9]{2,3}"
          title="Airline IATA code: 2 or 3 characters (e.g. IB, U2)"
          autoComplete="off"
        />
      </label>
      <div className="search-filters__actions">
        <button className="button button--primary button--large" type="submit">
          Search flights
        </button>
        <button className="button button--text" type="button" onClick={handleClear}>
          Clear
        </button>
      </div>
    </form>
  );
}
