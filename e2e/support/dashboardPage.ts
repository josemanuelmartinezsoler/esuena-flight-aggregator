import { expect } from '@playwright/test';
import type { Locator, Page } from '@playwright/test';

export const ITINERARIES_PER_PAGE = 30;

// Waiting for the first ingestion can take a while right after "docker compose up".
const FIRST_RESULTS_TIMEOUT_MS = 45_000;

export async function openDashboard(page: Page): Promise<void> {
  await page.goto('/');
  await expect(page.getByRole('heading', { name: 'Flight search' })).toBeVisible();
}

export function itineraryCards(page: Page): Locator {
  return page.getByTestId('itinerary-card');
}

export async function waitForFirstItineraries(page: Page): Promise<void> {
  await expect(itineraryCards(page).first()).toBeVisible({ timeout: FIRST_RESULTS_TIMEOUT_MS });
}

export async function chooseAirport(page: Page, fieldName: 'Origin' | 'Destination', airportCode: string): Promise<void> {
  const airportField = page.getByRole('combobox', { name: fieldName });
  await airportField.fill(airportCode);
  await airportField.press('Escape');
}

export async function submitSearchAndWaitForResults(page: Page, expectedQueryFragment: string): Promise<void> {
  const searchResponse = page.waitForResponse(isSearchResponseContaining(expectedQueryFragment));
  await page.getByRole('button', { name: 'Search flights' }).click();
  await searchResponse;
  await expect(page.getByRole('region', { name: 'Flights' })).toHaveAttribute('aria-busy', 'false');
}

function isSearchResponseContaining(expectedQueryFragment: string) {
  return function matchesSearchResponse(response: { url(): string }): boolean {
    const url = response.url();
    return url.includes('/api/itineraries') && url.includes(expectedQueryFragment);
  };
}

export async function readTextOfEveryCard(page: Page, testId: string): Promise<string[]> {
  const cardParts = page.getByTestId(testId);
  const texts: string[] = [];
  const partCount = await cardParts.count();
  for (let index = 0; index < partCount; index++) {
    const text = await cardParts.nth(index).innerText();
    texts.push(text.trim());
  }
  return texts;
}

export async function readEveryFinalPrice(page: Page): Promise<number[]> {
  const priceTexts = await readTextOfEveryCard(page, 'itinerary-price');
  const prices: number[] = [];
  for (const priceText of priceTexts) {
    prices.push(parsePrice(priceText));
  }
  return prices;
}

// "€1,234.56" -> 1234.56 (the dashboard formats prices with the en-GB locale).
export function parsePrice(priceText: string): number {
  const digitsAndDecimalPoint = priceText.replace(/[^0-9.]/g, '');
  return Number(digitsAndDecimalPoint);
}

export function isSortedFromCheapestToMostExpensive(prices: number[]): boolean {
  for (let index = 1; index < prices.length; index++) {
    if (prices[index] < prices[index - 1]) {
      return false;
    }
  }
  return true;
}
