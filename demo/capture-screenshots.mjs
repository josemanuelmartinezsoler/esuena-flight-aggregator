// Captures the redesign screenshots (desktop 1440x900) from the running stack.
// Usage: node capture-screenshots.mjs <before|after>   (needs `docker compose up` on ESUENA_BASE_URL)
import { mkdir } from 'node:fs/promises';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { chromium } from 'playwright';

const BASE_URL = process.env.ESUENA_BASE_URL ?? 'http://localhost:8080';
const CHROMIUM_EXECUTABLE = process.env.PLAYWRIGHT_CHROMIUM_EXECUTABLE;
const OUTPUT_FOLDER = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..', 'docs', 'redesign');
const VIEWPORT = { width: 1440, height: 900 };

const prefix = process.argv[2];
if (prefix !== 'before' && prefix !== 'after') {
  console.error('Usage: node capture-screenshots.mjs <before|after>');
  process.exit(1);
}

async function captureAllScreens() {
  await mkdir(OUTPUT_FOLDER, { recursive: true });
  const browser = await chromium.launch(CHROMIUM_EXECUTABLE ? { executablePath: CHROMIUM_EXECUTABLE } : {});
  const page = await browser.newPage({ viewport: VIEWPORT, deviceScaleFactor: 1 });

  await page.goto(BASE_URL);
  await page.getByTestId('itinerary-card').first().waitFor({ timeout: 60_000 });
  await page.getByTestId('provider-status-row').first().waitFor({ timeout: 60_000 });
  await settle(page);
  await saveScreenshot(page, 'dashboard');

  await page.locator('#origin').fill('MAD');
  await page.locator('#origin').press('Escape');
  await page.locator('.search-filters__price input').fill('150');
  await page.locator('.search-filters button[type="submit"]').click();
  await page.waitForResponse(isFilteredSearchResponse);
  await settle(page);
  await saveScreenshot(page, 'filtered-search');

  await page.locator('.top-bar__actions button').click();
  await page.locator('.stat-grid').waitFor({ timeout: 60_000 });
  await settle(page);
  await saveScreenshot(page, 'ingestion');

  await page.screenshot({ path: path.join(OUTPUT_FOLDER, `${prefix}-full-page.png`), fullPage: true });
  await browser.close();
}

function isFilteredSearchResponse(response) {
  return response.url().includes('/api/itineraries') && response.url().includes('origin=MAD');
}

async function settle(page) {
  await page.mouse.move(0, 0);
  await page.waitForTimeout(600);
}

async function saveScreenshot(page, screenName) {
  const filePath = path.join(OUTPUT_FOLDER, `${prefix}-${screenName}.png`);
  await page.screenshot({ path: filePath });
  console.log(`Saved ${filePath}`);
}

await captureAllScreens();
