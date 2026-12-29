// Renders the short fallback video (demo/esuena-demo.mp4) from the live demo in demo/site.
// The page runs on Playwright's fake clock and time moves exactly 1/30 s per captured frame, so the
// video is perfectly smooth however long each screenshot takes. Usage: npm run demo
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { chromium } from 'playwright';
import { FrameRecorder } from './lib/frameRecorder.mjs';
import { startStaticServer } from './lib/staticServer.mjs';

const DEMO_DIRECTORY = path.dirname(fileURLToPath(import.meta.url));
const OUTPUT_VIDEO = process.env.DEMO_VIDEO_PATH ?? path.join(DEMO_DIRECTORY, 'esuena-demo.mp4');
const FFMPEG_PATH = process.env.FFMPEG_PATH ?? 'ffmpeg';
const CHROMIUM_EXECUTABLE = process.env.PLAYWRIGHT_CHROMIUM_EXECUTABLE;

const FRAMES_PER_SECOND = 30;
const FRAME_DURATION_MS = 1000 / FRAMES_PER_SECOND;
const VIDEO_SIZE = { width: 1920, height: 1080 };
const MAXIMUM_VIDEO_SECONDS = 75;
const SECONDS_KEPT_AFTER_THE_TOUR = 1.5;

async function renderVideo() {
  const server = await startStaticServer();
  const browser = await chromium.launch(CHROMIUM_EXECUTABLE ? { executablePath: CHROMIUM_EXECUTABLE } : {});
  try {
    const context = await browser.newContext({ viewport: VIDEO_SIZE, deviceScaleFactor: 1 });
    // Without pauseAt the fake clock would still flow in real time between captured frames.
    const startTime = Date.now();
    await context.clock.install({ time: startTime });
    await context.clock.pauseAt(startTime + 1000);
    const page = await context.newPage();
    await page.goto(`${server.baseUrl}/index.html?mode=video`);
    await page.frameLocator('.screen__app').locator('#root').waitFor({ state: 'attached' });

    const recorder = new FrameRecorder(FFMPEG_PATH, OUTPUT_VIDEO, FRAMES_PER_SECOND);
    let secondsAfterTheTour = 0;
    while (recorder.recordedSeconds() < MAXIMUM_VIDEO_SECONDS && secondsAfterTheTour < SECONDS_KEPT_AFTER_THE_TOUR) {
      await page.clock.runFor(FRAME_DURATION_MS);
      await recorder.writeFrame(await page.screenshot({ type: 'jpeg', quality: 92 }));
      if (await page.evaluate(isTourFinished)) {
        secondsAfterTheTour += FRAME_DURATION_MS / 1000;
      }
      if (recorder.recordedFrameCount % (FRAMES_PER_SECOND * 5) === 0) {
        console.log(`  ${recorder.recordedSeconds().toFixed(0)} s rendered`);
      }
    }
    await recorder.finish();
    console.log(`Saved ${OUTPUT_VIDEO} (${recorder.recordedSeconds().toFixed(1)} s)`);
  } finally {
    await browser.close();
    await server.close();
  }
}

function isTourFinished() {
  return document.body.classList.contains('tour-finished');
}

await renderVideo();
