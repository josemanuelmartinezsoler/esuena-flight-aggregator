import type { ProviderStatus } from '../api/types';
import { displayProviderName } from '../format/providerNames';
import { TONE_BY_PROVIDER_STATUS, describeProviderStatus, normalizeProviderStatus } from './providerStatusLabels';

interface ProviderStatusCardProps {
  providerStatus: ProviderStatus;
}

export function ProviderStatusCard({ providerStatus }: ProviderStatusCardProps) {
  const providerName = displayProviderName(providerStatus.provider);
  const status = normalizeProviderStatus(providerStatus.status);
  const tone = TONE_BY_PROVIDER_STATUS[status];
  const hasFailureDetail = providerStatus.failureDetail !== null && providerStatus.failureDetail !== '';
  return (
    <li className="provider-row" data-testid="provider-status-row">
      <p className="provider-row__name">
        <span className={`tone-dot tone-dot--${tone}`} aria-hidden="true" />
        {providerName}
      </p>
      <p
        className={`provider-row__status provider-row__status--${tone}`}
        title={status}
        data-testid="provider-status-label"
      >
        {describeProviderStatus(providerStatus)}
      </p>
      {hasFailureDetail && <p className="provider-row__detail">{providerStatus.failureDetail}</p>}
    </li>
  );
}
