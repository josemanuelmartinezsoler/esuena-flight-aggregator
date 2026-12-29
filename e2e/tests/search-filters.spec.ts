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

// The mock catalog depends on the current date, so routes and prices are taken from the live list.
const ORIGIN_WITH_MANY_FLIGHTS = 'MAD';

test.beforeEach(async ({ page }) => {
  await openDashboard(page);
  await waitForFirstItineraries(page);
});

test('only shows flights from the chosen origin to the chosen destination', async ({ page }) => {
  // given: the route of the cheapest itinerary on the first page
  const firstCard = itineraryCards(page).first();
  const routeOrigin = (await firstCard.getByTestId('itinerary-origin').innerText()).trim();
  const routeDestination = (await firstCard.getByTestId('itinerary-destination').innerText()).trim();
  await chooseAirport(page, 'Origin', routeOrigin);
  await chooseAirport(page, 'Destination', routeDestination);

  // when
  await submitSearchAndWaitForResults(page, `origin=${routeOrigin}&destination=${routeDestination}`);

  // then
  await expect(itineraryCards(page).first()).toBeVisible();
  const origins = await readTextOfEveryCard(page, 'itinerary-origin');
  const destinations = await readTextOfEveryCard(page, 'itinerary-destination');
  for (const origin of origins) {
    expect(origin).toBe(routeOrigin);
  }
  for (const destination of destinations) {
    expect(destination).toBe(routeDestination);
  }
});

test('only shows flights at or below the max price', async ({ page }) => {
  // given: a max price in the middle of the first page, so some flights stay and some go
  const firstPagePrices = await readEveryFinalPrice(page);
  const maxPrice = Math.floor(firstPagePrices[Math.floor(firstPagePrices.length / 2)]);
  await page.getByLabel('Max price').fill(String(maxPrice));

  // when
  await submitSearchAndWaitForResults(page, `maxPrice=${maxPrice}`);

  // then
  await expect(itineraryCards(page).first()).toBeVisible();
  const prices = await readEveryFinalPrice(page);
  for (const price of prices) {
    expect(price).toBeLessThanOrEqual(maxPrice);
  }
});

test('the clear button removes the filters and brings back every route', async ({ page }) => {
  // given
  await chooseAirport(page, 'Origin', ORIGIN_WITH_MANY_FLIGHTS);
  await submitSearchAndWaitForResults(page, `origin=${ORIGIN_WITH_MANY_FLIGHTS}`);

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
