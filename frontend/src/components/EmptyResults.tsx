export function EmptyResults() {
  return (
    <div className="empty-state">
      <span className="empty-state__icon" aria-hidden="true">
        <svg viewBox="0 0 24 24">
          <circle cx="10.5" cy="10.5" r="6" />
          <path d="M15 15 L20 20" />
        </svg>
      </span>
      <p className="empty-state__title">No flights for these filters</p>
      <p className="empty-state__hint">Try raising the maximum price or removing the airline.</p>
    </div>
  );
}
