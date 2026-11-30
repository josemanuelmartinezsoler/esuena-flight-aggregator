export type StatusTone = 'positive' | 'warning' | 'negative' | 'neutral';

interface StatusPillProps {
  tone: StatusTone;
  label: string;
}

export function StatusPill({ tone, label }: StatusPillProps) {
  return (
    <span className={`status-pill status-pill--${tone}`}>
      <span className="status-pill__dot" aria-hidden="true" />
      {label}
    </span>
  );
}
