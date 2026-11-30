import { formatCount } from '../format/numberFormat';

interface NewFlightsBannerProps {
  newItineraries: number;
  onRefresh: () => void;
  onDismiss: () => void;
}

export function NewFlightsBanner({ newItineraries, onRefresh, onDismiss }: NewFlightsBannerProps) {
  if (newItineraries <= 0) {
    return null;
  }
  return (
    <div className="new-flights-banner" role="status" aria-live="polite">
      <p className="new-flights-banner__message">
        <span className="new-flights-banner__dot" aria-hidden="true" />
        <span>
          New flights available{' '}
          <span className="new-flights-banner__count">({formatCount(newItineraries)})</span>
        </span>
      </p>
      <div className="new-flights-banner__actions">
        <button className="button button--text" type="button" onClick={onDismiss}>
          Dismiss
        </button>
        <button className="button button--primary button--small" type="button" onClick={onRefresh}>
          Refresh results
        </button>
      </div>
    </div>
  );
}
