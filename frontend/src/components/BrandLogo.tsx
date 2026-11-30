export function BrandLogo() {
  return (
    <a className="brand-logo" href="/" aria-label="E-sueña, go to the home page">
      <span className="brand-logo__mark" aria-hidden="true">
        <svg className="brand-logo__icon" viewBox="0 0 24 24">
          <path d="M3 11.5 L21 4 L14.5 20 L11 13 Z" />
          <path d="M11 13 L21 4" />
        </svg>
      </span>
      <span className="brand-logo__name" aria-hidden="true">
        E-sueña
      </span>
    </a>
  );
}
