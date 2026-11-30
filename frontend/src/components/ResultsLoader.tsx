interface ResultsLoaderProps {
  showPlaceholderCards: boolean;
}

const PLACEHOLDER_CARD_NAMES = ['first-placeholder', 'second-placeholder', 'third-placeholder'];

export function ResultsLoader({ showPlaceholderCards }: ResultsLoaderProps) {
  return (
    <div className="results-loader" role="status">
      {showPlaceholderCards && (
        <div className="results-loader__placeholders" aria-hidden="true">
          {PLACEHOLDER_CARD_NAMES.map(renderPlaceholderCard)}
        </div>
      )}
      <p className="results-loader__label">
        <span className="spinner" aria-hidden="true" />
        Loading flights…
      </p>
    </div>
  );
}

function renderPlaceholderCard(placeholderName: string) {
  return (
    <div className="placeholder-card" key={placeholderName}>
      <span className="placeholder-card__block placeholder-card__block--badge" />
      <span className="placeholder-card__block placeholder-card__block--journey" />
      <span className="placeholder-card__block placeholder-card__block--price" />
    </div>
  );
}
