// Checks the built live demo (demo/site) in a real browser: it starts on its own, pause freezes it,
// skip moves on, and "Take control" leaves a working dashboard. Usage: npm run demo:check
import { chromium } from 'playwright';
import { startStaticServer } from './lib/staticServer.mjs';

const CHROMIUM_EXECUTABLE = process.env.PLAYWRIGHT_CHROMIUM_EXECUTABLE;

const checks = [];

function check(description, passed) {
  checks.push({ description, passed });
  console.log(`${passed ? '  [OK]  ' : '  [FAIL]'} ${description}`);
}

async function readCaption(page) {
  return (await page.locator('.caption-bar__text').innerText()).trim();
}

async function readStepProgress(page) {
  return page.locator('.caption-bar__segment > span').evaluateAll(readScaleOfEverySegment);
}

function readScaleOfEverySegment(fills) {
  const scales = [];
  for (const fill of fills) {
    const match = /scaleX\(([\d.]+)\)/.exec(fill.style.transform);
    scales.push(match === null ? 0 : Number(match[1]));
  }
  return scales;
}

function sumOf(numbers) {
  let total = 0;
  for (const number of numbers) {
    total += number;
  }
  return total;
}

async function runChecks(baseUrl) {
  const browser = await chromium.launch(CHROMIUM_EXECUTABLE ? { executablePath: CHROMIUM_EXECUTABLE } : {});
  const page = await browser.newPage({ viewport: { width: 1280, height: 800 } });
  const pageErrors = [];
  page.on('pageerror', function rememberPageError(error) {
    pageErrors.push(error.message);
  });

  await page.goto(`${baseUrl}/index.html`);
  const appFrame = page.frameLocator('.screen__app');
  await appFrame.getByTestId('itinerary-card').first().waitFor({ timeout: 15_000 });
  await page.waitForFunction(isPastTheLoadingCaption, null, { timeout: 10_000 });
  check('the tour starts on its own once the sample dashboard has loaded', true);

  await page.waitForTimeout(1_500);
  await page.getByRole('button', { name: 'Pause the tour' }).click();
  const progressWhenPaused = sumOf(await readStepProgress(page));
  await page.waitForTimeout(1_200);
  const progressAfterWaiting = sumOf(await readStepProgress(page));
  check('pause freezes the tour', Math.abs(progressAfterWaiting - progressWhenPaused) < 0.001);

  await page.getByRole('button', { name: 'Resume the tour' }).click();
  const captionBeforeSkip = await readCaption(page);
  await page.getByRole('button', { name: 'Skip to the next step' }).click();
  await page.waitForTimeout(1_000);
  check('skip moves on to the next step', (await readCaption(page)) !== captionBeforeSkip);

  await page.getByRole('button', { name: 'Take control' }).click();
  await page.waitForFunction(isTourFinished, null, { timeout: 5_000 });
  check('take control ends the tour and shows the replay button', await page.getByRole('button', { name: 'Replay tour' }).isVisible());
  check('the input shield is gone after taking control', await page.locator('.screen__shield').isHidden());

  const originField = appFrame.getByRole('combobox', { name: 'Origin' });
  await originField.click();
  await originField.fill('BCN');
  await originField.press('Escape');
  await appFrame.getByRole('button', { name: 'Search flights' }).click();
  await page.waitForTimeout(150);
  await appFrame.locator('.itinerary-list[aria-busy="false"]').waitFor({ timeout: 5_000 });
  const origins = await appFrame.getByTestId('itinerary-origin').allInnerTexts();
  let everyOriginIsBarcelona = origins.length > 0;
  for (const origin of origins) {
    everyOriginIsBarcelona = everyOriginIsBarcelona && origin.trim() === 'BCN';
  }
  check('after taking control, the viewer can search the sample data (origin BCN)', everyOriginIsBarcelona);
  check('no JavaScript errors on the page', pageErrors.length === 0);

  await browser.close();
}

function isPastTheLoadingCaption() {
  const caption = document.querySelector('.caption-bar__text');
  return caption !== null && caption.textContent !== '' && !caption.textContent.startsWith('Loading');
}

function isTourFinished() {
  return document.body.classList.contains('tour-finished');
}

const server = await startStaticServer();
try {
  await runChecks(server.baseUrl);
} finally {
  await server.close();
}
let failedCount = 0;
for (const result of checks) {
  if (!result.passed) {
    failedCount++;
  }
}
console.log(`\nResult: ${checks.length - failedCount} checks OK, ${failedCount} failed.`);
process.exit(failedCount === 0 ? 0 : 1);
