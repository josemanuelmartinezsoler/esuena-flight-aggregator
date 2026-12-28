import { expect, test } from '@playwright/test';
import {
  chooseAirport,
  itineraryCards,
  openDashboard,
  readEveryFinalPrice,
  readTextOfEveryCard,
  submitSearchAndWaitForResults,
  waitForFirstItineraries,
} from '../support/dashboardPage';

const ORIGIN = 'MAD';
const DESTINATION = 'BCN';
const MAX_PRICE = 150;

test.beforeEach(async ({ page }) => {
  await openDashboard(page);
  await waitForFirstItineraries(page);
});

test('only shows flights from the chosen origin to the chosen destination', async ({ page }) => {
  // given
  await chooseAirport(page, 'Origin', ORIGIN);
  await chooseAirport(page, 'Destination', DESTINATION);

  // when
  await submitSearchAndWaitForResults(page, `origin=${ORIGIN}&destination=${DESTINATION}`);

  // then
  await expect(itineraryCards(page).first()).toBeVisible();
  const origins = await readTextOfEveryCard(page, 'itinerary-origin');
  const destinations = await readTextOfEveryCard(page, 'itinerary-destination');
  for (const origin of origins) {
    expect(origin).toBe(ORIGIN);
  }
  for (const destination of destinations) {
    expect(destination).toBe(DESTINATION);
  }
});

test('only shows flights at or below the max price', async ({ page }) => {
  // given
  await chooseAirport(page, 'Origin', ORIGIN);
  await page.getByLabel('Max price').fill(String(MAX_PRICE));

  // when
  await submitSearchAndWaitForResults(page, `maxPrice=${MAX_PRICE}`);

  // then
  await expect(itineraryCards(page).first()).toBeVisible();
  const prices = await readEveryFinalPrice(page);
  for (const price of prices) {
    expect(price).toBeLessThanOrEqual(MAX_PRICE);
  }
});

test('the clear button removes the filters and brings back every route', async ({ page }) => {
  // given
  await chooseAirport(page, 'Origin', ORIGIN);
  await submitSearchAndWaitForResults(page, `origin=${ORIGIN}`);

  // when
  const unfilteredResponse = page.waitForResponse(isUnfilteredSearchResponse);
  await page.getByRole('button', { name: 'Clear' }).click();
  await unfilteredResponse;
  await expect(page.getByRole('region', { name: 'Flights' })).toHaveAttribute('aria-busy', 'false');

  // then
  await expect(page.getByRole('combobox', { name: 'Origin' })).toHaveValue('');
  const origins = await readTextOfEveryCard(page, 'itinerary-origin');
  expect(new Set(origins).size).toBeGreaterThan(1);
});

function isUnfilteredSearchResponse(response: { url(): string }): boolean {
  const url = response.url();
  return url.includes('/api/itineraries') && !url.includes('origin=');
}
