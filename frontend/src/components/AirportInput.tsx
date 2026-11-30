import { useState } from 'react';
import type { ChangeEvent, KeyboardEvent, MouseEvent } from 'react';
import { findAirportSuggestions } from '../data/airportSuggestions';
import type { Airport } from '../data/airports';
import { toIataCode } from '../format/iataCode';

interface AirportInputProps {
  id: string;
  label: string;
  value: string;
  placeholder: string;
  title: string;
  onValueChange: (value: string) => void;
}

export function AirportInput({ id, label, value, placeholder, title, onValueChange }: AirportInputProps) {
  const [isOpen, setIsOpen] = useState(false);
  const [highlightedIndex, setHighlightedIndex] = useState(0);

  const suggestions = findAirportSuggestions(value);
  const showSuggestions = isOpen && suggestions.length > 0;
  const suggestionListId = `${id}-suggestions`;

  function handleTextChange(event: ChangeEvent<HTMLInputElement>): void {
    onValueChange(toIataCode(event.target.value));
    setHighlightedIndex(0);
    setIsOpen(true);
  }

  function selectAirport(airport: Airport): void {
    onValueChange(airport.code);
    setIsOpen(false);
  }

  function handleKeyDown(event: KeyboardEvent<HTMLInputElement>): void {
    if (!showSuggestions) {
      return;
    }
    if (event.key === 'ArrowDown') {
      event.preventDefault();
      setHighlightedIndex((highlightedIndex + 1) % suggestions.length);
    } else if (event.key === 'ArrowUp') {
      event.preventDefault();
      setHighlightedIndex((highlightedIndex + suggestions.length - 1) % suggestions.length);
    } else if (event.key === 'Enter') {
      event.preventDefault();
      const highlightedAirport = suggestions[highlightedIndex];
      if (highlightedAirport !== undefined) {
        selectAirport(highlightedAirport);
      }
    } else if (event.key === 'Escape') {
      setIsOpen(false);
    }
  }

  // mousedown (not click) so the input does not lose focus and close the list first.
  function handleOptionMouseDown(event: MouseEvent<HTMLLIElement>, airport: Airport): void {
    event.preventDefault();
    selectAirport(airport);
  }

  return (
    <div className="field airport-field">
      <label className="field__label" htmlFor={id}>
        {label}
      </label>
      <input
        id={id}
        className="field__input field__input--code"
        role="combobox"
        aria-expanded={showSuggestions}
        aria-controls={suggestionListId}
        aria-autocomplete="list"
        aria-activedescendant={showSuggestions ? `${id}-option-${highlightedIndex}` : undefined}
        value={value}
        onChange={handleTextChange}
        onKeyDown={handleKeyDown}
        onFocus={() => setIsOpen(true)}
        onBlur={() => setIsOpen(false)}
        placeholder={placeholder}
        maxLength={3}
        pattern="[A-Z]{3}"
        title={title}
        autoComplete="off"
      />
      {showSuggestions && (
        <ul id={suggestionListId} className="airport-suggestions" role="listbox" aria-label={`${label} suggestions`}>
          {suggestions.map((airport, index) => (
            <li
              key={airport.code}
              id={`${id}-option-${index}`}
              role="option"
              aria-selected={index === highlightedIndex}
              className={index === highlightedIndex ? 'airport-suggestion airport-suggestion--highlighted' : 'airport-suggestion'}
              onMouseDown={(event) => handleOptionMouseDown(event, airport)}
            >
              <span className="airport-suggestion__code">{airport.code}</span>
              <span className="airport-suggestion__name">
                {airport.city} · {airport.name}
              </span>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
