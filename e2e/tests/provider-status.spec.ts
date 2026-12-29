import { expect, test } from '@playwright/test';
import { openDashboard } from '../support/dashboardPage';

const PROVIDER_NAMES = ['Alpha', 'Beta', 'Gamma'];
const KNOWN_PROVIDER_STATUS = /OK|Timed out|Provider error|Circuit open/;

// The first scheduled ingestion starts ~15 s after the ingestion-service boots.
const FIRST_INGESTION_TIMEOUT_MS = 45_000;

test('the system status panel shows the status of the three providers', async ({ page }) => {
  // given
  await openDashboard(page);

  // when
  const systemStatus = page.getByRole('complementary', { name: 'System status' });
  const providerRows = systemStatus.getByTestId('provider-status-row');

  // then
  await expect(systemStatus.getByRole('heading', { name: 'Providers' })).toBeVisible();
  await expect(providerRows).toHaveCount(PROVIDER_NAMES.length, { timeout: FIRST_INGESTION_TIMEOUT_MS });
  for (let index = 0; index < PROVIDER_NAMES.length; index++) {
    const providerRow = providerRows.nth(index);
    await expect(providerRow).toContainText(PROVIDER_NAMES[index]);
    await expect(providerRow.getByTestId('provider-status-label')).toHaveText(KNOWN_PROVIDER_STATUS);
  }
});

test('the system status summary shows the outcome of the latest ingestion', async ({ page }) => {
  // given / when
  await openDashboard(page);

  // then
  const statusSummary = page.locator('summary').filter({ hasText: 'Provider status' });
  await expect(statusSummary).toContainText(/Ingestion (complete|partial|failed)/, {
    timeout: FIRST_INGESTION_TIMEOUT_MS,
  });
});
