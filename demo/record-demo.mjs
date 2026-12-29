// Records the guided demo of the E-sueña dashboard: an mp4 plus a few representative stills.
// Usage (with the stack running): cd demo && npm install && npm run record
import { mkdir } from 'node:fs/promises';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { chromium } from 'playwright';
import { findCleanCamera, readContentBlocks } from './lib/cleanFraming.mjs';
import { APP_VIEWPORT_WIDTH, DemoStage, MAXIMUM_CAMERA_SCALE, areaOf, centerOf, wideCamera } from './lib/demoStage.mjs';
import { FrameRecorder } from './lib/frameRecorder.mjs';
import { STUDIO_PATH, installStudioRoutes } from './lib/studioRoutes.mjs';

const DEMO_DIRECTORY = path.dirname(fileURLToPath(import.meta.url));
const REPOSITORY_ROOT = path.resolve(DEMO_DIRECTORY, '..');

const BASE_URL = process.env.ESUENA_BASE_URL ?? 'http://localhost:8080';
const OUTPUT_DIRECTORY = process.env.DEMO_OUTPUT_DIR ?? path.join(DEMO_DIRECTORY, 'recordings');
const FFMPEG_PATH = process.env.FFMPEG_PATH ?? 'ffmpeg';
const CHROMIUM_EXECUTABLE = process.env.PLAYWRIGHT_CHROMIUM_EXECUTABLE;
const DEMO_ORIGIN = process.env.DEMO_ORIGIN ?? 'LHR';
const DEMO_DESTINATION = process.env.DEMO_DESTINATION ?? 'ALC';

const FRAMES_PER_SECOND = 30;
const STAGE_WIDTH = 1920;
const STAGE_HEIGHT = 1080;
const TOTAL_STEPS = 6;
// Far enough down for the sticky status panels to sit right under the top bar.
const STATUS_SCENE_SCROLL_Y = 420;
// Empty page margin kept around a framed area, so crops land in blank space.
const FRAME_MARGIN = 28;
// Room under the airport fields for the suggestion list.
const SUGGESTIONS_HEIGHT = 100;

const STUDIO_FILES_BY_NAME = {
  'studio.html': path.join(DEMO_DIRECTORY, 'studio', 'studio.html'),
  'studio.css': path.join(DEMO_DIRECTORY, 'studio', 'studio.css'),
  'studio.js': path.join(DEMO_DIRECTORY, 'studio', 'studio.js'),
  'inter.woff2': path.join(REPOSITORY_ROOT, 'frontend', 'src', 'assets', 'fonts', 'inter-latin-wght-normal.woff2'),
};

const INTRO_COVER = {
  kicker: 'Guided demo',
  title: 'E-sueña',
  subtitle: 'Flight aggregation and cache optimization',
  footnote: 'Three simulated GDS · Deduplication · Keyset pagination · Live provider status',
};

const OUTRO_COVER = {
  kicker: 'E-sueña',
  title: 'Thank you',
  subtitle: 'Java 21 · Spring Boot · PostgreSQL · Redis · React',
  footnote: 'Runs locally with docker compose up --build',
};

async function main() {
  await mkdir(OUTPUT_DIRECTORY, { recursive: true });
  const browser = await chromium.launch(buildLaunchOptions());
  const context = await browser.newContext({
    viewport: { width: STAGE_WIDTH, height: STAGE_HEIGHT },
    deviceScaleFactor: 1,
    bypassCSP: true,
  });
  const studioPage = await context.newPage();
  await installStudioRoutes(studioPage, BASE_URL, STUDIO_FILES_BY_NAME);
  await studioPage.goto(`${BASE_URL}${STUDIO_PATH}studio.html`);
  const appFrame = await findAppFrame(studioPage);
  await waitUntilTheDashboardIsReady(studioPage, appFrame);

  const videoPath = path.join(OUTPUT_DIRECTORY, 'esuena-demo.mp4');
  const frameRecorder = new FrameRecorder(FFMPEG_PATH, videoPath, FRAMES_PER_SECOND);
  const stage = new DemoStage(studioPage, appFrame, frameRecorder, TOTAL_STEPS);

  await playIntro(stage);
  await playOverviewScene(stage);
  await playRouteSearchScene(stage, appFrame);
  await playComparisonScene(stage, appFrame);
  await playPriceFilterScene(stage, appFrame);
  await playInfiniteScrollScene(stage, appFrame);
  await playProviderStatusScene(stage, appFrame);
  await playOutro(stage);

  await frameRecorder.finish();
  await browser.close();
  console.log(`Video: ${videoPath} (${frameRecorder.recordedSeconds().toFixed(1)} s)`);
  console.log(`Stills: ${OUTPUT_DIRECTORY}`);
}

function buildLaunchOptions() {
  if (CHROMIUM_EXECUTABLE === undefined) {
    return {};
  }
  return { executablePath: CHROMIUM_EXECUTABLE };
}

async function findAppFrame(studioPage) {
  const frameElement = await studioPage.waitForSelector('#app-frame');
  return frameElement.contentFrame();
}

async function waitUntilTheDashboardIsReady(studioPage, appFrame) {
  await appFrame.getByTestId('itinerary-card').first().waitFor({ timeout: 60_000 });
  await appFrame.getByTestId('provider-status-row').first().waitFor({ timeout: 60_000 });
  await studioPage.evaluate(waitForFonts);
  await appFrame.evaluate(waitForFonts);
}

async function playIntro(stage) {
  await stage.showCover(INTRO_COVER, 0.01);
  await stage.hold(3.2);
}

async function playOverviewScene(stage) {
  await stage.hideCover(1.2);
  await stage.showCaption(
    0,
    'One list, three providers',
    'Itineraries from Alpha (JSON), Beta (XML) and Gamma (CSV) are deduplicated, priced with a 5% markup and sorted by final price.',
  );
  await stage.fadeCursorIn(0.6);
  await stage.hold(3.0);
  await stage.saveStill(OUTPUT_DIRECTORY, '01-dashboard-overview.png');
}

async function playRouteSearchScene(stage, appFrame) {
  await stage.showCaption(
    1,
    'Search by route',
    'Origin and destination take IATA airport codes, with suggestions while typing.',
  );
  const originField = appFrame.getByRole('combobox', { name: 'Origin' });
  const destinationField = appFrame.getByRole('combobox', { name: 'Destination' });
  const filtersCamera = await cameraOnSearchFilters(appFrame, SUGGESTIONS_HEIGHT);
  await stage.moveCameraAndCursor(filtersCamera, await centerOf(originField), 1.6);

  await chooseAirportWithSuggestions(stage, appFrame, originField, 'origin', DEMO_ORIGIN, null);
  await stage.moveCursor(await centerOf(destinationField), 0.8);
  await chooseAirportWithSuggestions(stage, appFrame, destinationField, 'destination', DEMO_DESTINATION, '02-route-search.png');

  const searchButton = appFrame.getByRole('button', { name: 'Search flights' });
  await stage.moveCursor(await centerOf(searchButton), 1.0);
  await submitSearch(stage, appFrame, searchButton, `destination=${DEMO_DESTINATION}`);
  await stage.hold(0.8);
}

async function chooseAirportWithSuggestions(stage, appFrame, airportField, fieldId, airportCode, stillFileName) {
  await stage.click(async function focusAirportField() {
    await airportField.focus();
  });
  await stage.typeText(airportField, airportCode, 0.7);
  await stage.hold(0.5);
  if (stillFileName !== null) {
    await stage.saveStill(OUTPUT_DIRECTORY, stillFileName);
  }
  const matchingSuggestion = appFrame.locator(`#${fieldId}-suggestions [role="option"]`).filter({ hasText: airportCode }).first();
  await stage.moveCursor(await centerOf(matchingSuggestion), 0.6);
  await stage.click(async function pickSuggestion() {
    await matchingSuggestion.dispatchEvent('mousedown');
  });
  await stage.hold(0.3);
}

async function submitSearch(stage, appFrame, searchButton, expectedQueryFragment) {
  const searchFinished = appFrame.page().waitForResponse(isSearchResponseContaining(expectedQueryFragment));
  await stage.click(async function pressSearch() {
    await searchButton.evaluate(clickElement);
  });
  await stage.holdUntil(searchFinished, 0.4);
  await appFrame.getByRole('region', { name: 'Flights' }).and(appFrame.locator('[aria-busy="false"]')).waitFor();
}

async function playComparisonScene(stage, appFrame) {
  await stage.showCaption(
    2,
    'Compare itineraries',
    'Results run from the cheapest to the most expensive. Each card shows flight numbers, duration, stops and the provider with the best price.',
  );
  const resultsList = appFrame.getByRole('region', { name: 'Flights' });
  const listTop = await scrollPositionOf(appFrame, resultsList);
  await stage.moveCameraAndCursor(wideCamera(), { x: 1040, y: 560 }, 1.2);
  await stage.scrollAppTo(listTop - 40, 1.8);
  await stage.hold(0.8);
  await stage.scrollAppTo(listTop + 420, 2.4);

  const stopsLabelWithConnections = appFrame.getByTestId('itinerary-stops').filter({ hasText: 'stop' });
  const cardWithStops = appFrame.getByTestId('itinerary-card').filter({ has: stopsLabelWithConnections }).first();
  await stage.scrollAppTo(await scrollPositionToCenter(appFrame, cardWithStops), 1.2);
  const stopsLabel = cardWithStops.getByTestId('itinerary-stops');
  const cardCamera = await cameraOnItineraryCard(appFrame, cardWithStops);
  await stage.moveCameraAndCursor(cardCamera, await centerOf(stopsLabel), 1.6);
  await stage.hold(2.2);
  await stage.saveStill(OUTPUT_DIRECTORY, '03-itinerary-comparison.png');
  await stage.moveCursor(await centerOf(cardWithStops.getByTestId('itinerary-price')), 0.9);
  await stage.hold(1.0);
}

async function playPriceFilterScene(stage, appFrame) {
  await stage.showCaption(
    3,
    'Refine by price',
    'A maximum price narrows the same search. The order by final price is kept.',
  );
  const maxPrice = await pickMaxPriceThatKeepsHalfOfTheResults(appFrame);
  await stage.moveCamera(wideCamera(), 1.0);
  await stage.scrollAppTo(0, 1.4);

  const maxPriceField = appFrame.getByLabel('Max price');
  const searchButton = appFrame.getByRole('button', { name: 'Search flights' });
  const filtersCamera = await cameraOnSearchFilters(appFrame, 0);
  await stage.moveCameraAndCursor(filtersCamera, await centerOf(maxPriceField), 1.4);
  await stage.click(async function focusMaxPrice() {
    await maxPriceField.focus();
  });
  await stage.typeText(maxPriceField, String(maxPrice), 0.6);
  await stage.hold(0.4);
  await stage.moveCursor(await centerOf(searchButton), 0.7);
  await submitSearch(stage, appFrame, searchButton, `maxPrice=${maxPrice}`);

  const resultsList = appFrame.getByRole('region', { name: 'Flights' });
  const listTop = await scrollPositionOf(appFrame, resultsList);
  await stage.moveCameraAndCursor(wideCamera(), { x: 1100, y: 700 }, 1.2);
  await stage.scrollAppTo(listTop - 40, 1.6);
  await stage.hold(1.8);
}

async function playInfiniteScrollScene(stage, appFrame) {
  await stage.showCaption(
    4,
    'Infinite scroll',
    'Clearing the filters lists every route. Pages load while scrolling; keyset pagination on (final price, id) keeps each page equally fast.',
  );
  await stage.scrollAppTo(0, 1.2);
  const clearButton = appFrame.getByRole('button', { name: 'Clear' });
  const filtersCamera = await cameraOnSearchFilters(appFrame, 0);
  await stage.moveCameraAndCursor(filtersCamera, await centerOf(clearButton), 1.2);
  const unfilteredSearchFinished = appFrame.page().waitForResponse(isUnfilteredSearchResponse);
  await stage.click(async function pressClear() {
    await clearButton.evaluate(clickElement);
    await appFrame.evaluate(blurFocusedElement);
  });
  await stage.holdUntil(unfilteredSearchFinished, 0.5);

  const resultsList = appFrame.getByRole('region', { name: 'Flights' });
  const listTop = await scrollPositionOf(appFrame, resultsList);
  await stage.moveCameraAndCursor(wideCamera(), { x: 1100, y: 640 }, 1.1);
  const nextPageLoaded = appFrame.page().waitForResponse(isNextPageResponse);
  const endOfFirstPage = await scrollPositionToCenter(appFrame, appFrame.getByTestId('itinerary-card').last());
  await stage.scrollAppTo(listTop - 40, 1.0);
  await stage.scrollAppTo(endOfFirstPage, 5.0);
  await stage.holdUntil(nextPageLoaded, 0.3);
  await stage.scrollAppTo(endOfFirstPage + 900, 2.6);
  await stage.hold(1.0);
}

async function playProviderStatusScene(stage, appFrame) {
  await stage.crossfadeTransition(0.8, async function scrollUntilTheStatusPanelsAreInView() {
    await appFrame.evaluate(blurFocusedElement);
    await appFrame.evaluate(scrollAppWindowTo, STATUS_SCENE_SCROLL_Y);
    stage.jumpCameraTo(wideCamera());
  });
  await stage.showCaption(
    5,
    'Live provider status',
    'Every ingestion reports Alpha, Beta and Gamma separately. If one provider is slow or failing, the others are still shown.',
  );
  const refreshButton = appFrame.getByRole('button', { name: 'Refresh' });
  await stage.moveCursor(await centerOf(refreshButton), 1.2);
  const ingestionFinished = appFrame.page().waitForResponse(isIngestionResponse, { timeout: 30_000 });
  await stage.click(async function pressRefresh() {
    await refreshButton.evaluate(clickElement);
  });

  const statusPanels = appFrame.getByRole('complementary', { name: 'System status' });
  const statusCamera = await cameraOnStatusPanels(appFrame, statusPanels);
  const statusArea = await areaOf(statusPanels);
  await stage.moveCameraAndCursor(statusCamera, { x: statusArea.x + statusArea.width - 30, y: statusArea.y + 40 }, 1.6);
  await stage.holdUntil(ingestionFinished, 0.5);
  await stage.hold(0.4);
  await stage.moveCamera(await cameraOnStatusPanels(appFrame, statusPanels), 0.9);
  await stage.hold(2.4);
  await stage.saveStill(OUTPUT_DIRECTORY, '04-provider-status.png');
  await stage.moveCamera(wideCamera(), 1.4);
  await stage.hold(1.0);
}

// The whole filter bar, from the headline to the Clear button, with room for the suggestions.
async function cameraOnSearchFilters(appFrame, spaceBelowTheFields) {
  const formArea = await areaOf(appFrame.getByRole('form', { name: 'Search filters' }));
  const headlineArea = await areaOf(appFrame.getByRole('heading', { name: 'Flight search' }));
  const leftX = formArea.x - FRAME_MARGIN;
  const rightX = formArea.x + formArea.width + FRAME_MARGIN;
  const mustShow = { top: headlineArea.y - 16, bottom: formArea.y + formArea.height + spaceBelowTheFields };
  const framingRequest = {
    name: 'search filters',
    centerX: (leftX + rightX) / 2,
    largestScale: Math.min(APP_VIEWPORT_WIDTH / (rightX - leftX), MAXIMUM_CAMERA_SCALE),
    smallestScale: 1,
    mustShow,
    preferredCenterY: (mustShow.top + mustShow.bottom) / 2,
  };
  return findCleanCamera(framingRequest, await readContentBlocks(appFrame));
}

// The results column only: the right edge stays in the gap before the status panels.
async function cameraOnItineraryCard(appFrame, card) {
  const cardArea = await areaOf(card);
  const gapBeforeStatusPanels = await gapBetweenResultsAndStatusPanels(appFrame);
  const framingRequest = {
    name: 'itinerary card',
    centerX: gapBeforeStatusPanels / 2,
    largestScale: MAXIMUM_CAMERA_SCALE,
    smallestScale: APP_VIEWPORT_WIDTH / gapBeforeStatusPanels,
    mustShow: { top: cardArea.y - FRAME_MARGIN, bottom: cardArea.y + cardArea.height + FRAME_MARGIN },
    preferredCenterY: cardArea.y + cardArea.height / 2,
  };
  return findCleanCamera(framingRequest, await readContentBlocks(appFrame));
}

// Whole cards on the left and the whole status panels on the right: both side edges fall in page margins.
async function cameraOnStatusPanels(appFrame, statusPanels) {
  const statusArea = await areaOf(statusPanels);
  const resultsArea = await areaOf(appFrame.getByRole('region', { name: 'Flights' }));
  const leftX = resultsArea.x - FRAME_MARGIN;
  const rightX = statusArea.x + statusArea.width + FRAME_MARGIN;
  const framingRequest = {
    name: 'status panels',
    centerX: (leftX + rightX) / 2,
    largestScale: Math.min(APP_VIEWPORT_WIDTH / (rightX - leftX), MAXIMUM_CAMERA_SCALE),
    smallestScale: 1,
    mustShow: { top: statusArea.y - 12, bottom: statusArea.y + statusArea.height + 12 },
    preferredCenterY: statusArea.y + statusArea.height / 2,
  };
  return findCleanCamera(framingRequest, await readContentBlocks(appFrame));
}

async function gapBetweenResultsAndStatusPanels(appFrame) {
  const resultsArea = await areaOf(appFrame.getByRole('region', { name: 'Flights' }));
  const statusArea = await areaOf(appFrame.getByRole('complementary', { name: 'System status' }));
  const resultsRightEdge = resultsArea.x + resultsArea.width;
  return Math.round((resultsRightEdge + statusArea.x) / 2);
}

async function playOutro(stage) {
  await stage.showCover(OUTRO_COVER, 1.2);
  await stage.hold(3.0);
}

async function pickMaxPriceThatKeepsHalfOfTheResults(appFrame) {
  const priceTexts = await appFrame.getByTestId('itinerary-price').allInnerTexts();
  const middlePriceText = priceTexts[Math.floor(priceTexts.length / 2)];
  const middlePrice = Number(middlePriceText.replace(/[^0-9.]/g, ''));
  return Math.ceil(middlePrice / 10) * 10;
}

async function scrollPositionOf(appFrame, locator) {
  const area = await areaOf(locator);
  const currentScrollY = await appFrame.evaluate(readScrollY);
  return Math.max(0, Math.round(currentScrollY + area.y));
}

async function scrollPositionToCenter(appFrame, locator) {
  const area = await areaOf(locator);
  const currentScrollY = await appFrame.evaluate(readScrollY);
  const viewportHeight = await appFrame.evaluate(readViewportHeight);
  return Math.max(0, Math.round(currentScrollY + area.y + area.height / 2 - viewportHeight / 2));
}

function isSearchResponseContaining(expectedQueryFragment) {
  return function matchesSearchResponse(response) {
    const url = response.url();
    return url.includes('/api/itineraries') && url.includes(expectedQueryFragment);
  };
}

function isUnfilteredSearchResponse(response) {
  const url = response.url();
  return url.includes('/api/itineraries') && !url.includes('origin=') && !url.includes('cursor=');
}

function isNextPageResponse(response) {
  const url = response.url();
  return url.includes('/api/itineraries') && url.includes('cursor=');
}

function isIngestionResponse(response) {
  return response.url().endsWith('/api/ingestions') && response.request().method() === 'POST';
}

// The functions below run inside the browser.
async function waitForFonts() {
  await document.fonts.ready;
}

function clickElement(element) {
  element.click();
}

function readScrollY() {
  return window.scrollY;
}

function readViewportHeight() {
  return window.innerHeight;
}

function scrollAppWindowTo(scrollY) {
  window.scrollTo(0, scrollY);
}

function blurFocusedElement() {
  if (document.activeElement instanceof HTMLElement) {
    document.activeElement.blur();
  }
}

await main();
