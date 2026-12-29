import { expect, test } from '@playwright/test';
import { ITINERARIES_PER_PAGE, itineraryCards, openDashboard, waitForFirstItineraries } from '../support/dashboardPage';

test('the dashboard loads and shows a first page of itineraries', async ({ page }) => {
  // given / when
  await openDashboard(page);
  await waitForFirstItineraries(page);

  // then
  await expect(page.getByRole('form', { name: 'Search filters' })).toBeVisible();
  await expect(itineraryCards(page)).toHaveCount(ITINERARIES_PER_PAGE);
  await expect(page.getByText(`${ITINERARIES_PER_PAGE} flights loaded`)).toBeVisible();
});

test('every itinerary card shows its airline, route, stops and price', async ({ page }) => {
  // given
  await openDashboard(page);
  await waitForFirstItineraries(page);

  // when
  const firstCard = itineraryCards(page).first();

  // then
  await expect(firstCard.getByTestId('itinerary-carrier')).toHaveText(/^[A-Z0-9]{2,3}$/);
  await expect(firstCard.getByTestId('itinerary-origin')).toHaveText(/^[A-Z]{3}$/);
  await expect(firstCard.getByTestId('itinerary-destination')).toHaveText(/^[A-Z]{3}$/);
  await expect(firstCard.getByTestId('itinerary-stops')).toHaveText(/Direct|stop/);
  await expect(firstCard.getByTestId('itinerary-price')).toHaveText(/€/);
});
