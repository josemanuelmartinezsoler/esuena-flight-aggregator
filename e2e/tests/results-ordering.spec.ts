import { expect, test } from '@playwright/test';
import {
  ITINERARIES_PER_PAGE,
  chooseAirport,
  isSortedFromCheapestToMostExpensive,
  itineraryCards,
  openDashboard,
  readEveryFinalPrice,
  submitSearchAndWaitForResults,
  waitForFirstItineraries,
} from '../support/dashboardPage';

test('lists flights from the cheapest to the most expensive', async ({ page }) => {
  // given
  await openDashboard(page);
  await waitForFirstItineraries(page);

  // when
  const prices = await readEveryFinalPrice(page);

  // then
  expect(prices.length).toBe(ITINERARIES_PER_PAGE);
  expect(isSortedFromCheapestToMostExpensive(prices)).toBe(true);
});

test('scrolling to the end of the list loads the next page and keeps the price order', async ({ page }) => {
  // given: one origin has far more flights than a single page
  await openDashboard(page);
  await waitForFirstItineraries(page);
  await chooseAirport(page, 'Origin', 'MAD');
  await submitSearchAndWaitForResults(page, 'origin=MAD');
  await expect(itineraryCards(page)).toHaveCount(ITINERARIES_PER_PAGE);

  // when
  const nextPageResponse = page.waitForResponse(isNextPageResponse);
  await itineraryCards(page).last().scrollIntoViewIfNeeded();
  await nextPageResponse;

  // then
  await expect(itineraryCards(page)).toHaveCount(ITINERARIES_PER_PAGE * 2);
  const prices = await readEveryFinalPrice(page);
  expect(isSortedFromCheapestToMostExpensive(prices)).toBe(true);
});

function isNextPageResponse(response: { url(): string }): boolean {
  const url = response.url();
  return url.includes('/api/itineraries') && url.includes('cursor=');
}
