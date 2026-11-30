interface SearchErrorNoticeProps {
  errorMessage: string;
  onRetry: () => void;
}

export function SearchErrorNotice({ errorMessage, onRetry }: SearchErrorNoticeProps) {
  return (
    <div className="notice notice--error notice--with-action" role="alert">
      <div>
        <p className="notice__title">Could not load the flights</p>
        <p className="notice__text">{errorMessage}</p>
      </div>
      <button className="button button--secondary button--on-tint" type="button" onClick={onRetry}>
        Retry
      </button>
    </div>
  );
}
