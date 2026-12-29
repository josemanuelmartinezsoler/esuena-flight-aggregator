import './tour.css';
import { AppDriver } from './appDriver';
import { CaptionBar } from './captionBar';
import { TourClock, TourSkipped } from './tourClock';
import { TourStage } from './tourStage';
import { TOUR_STEPS } from './tourSteps';
import type { TourContext } from './tourSteps';

const DASHBOARD_READY_TIMEOUT_MS = 15_000;
const HANDOVER_CAPTION = 'You are in control: search, filter, scroll and refresh as you like.';

// ?mode=video hides the controls, for the rendered fallback video.
if (new URLSearchParams(window.location.search).get('mode') === 'video') {
  document.body.classList.add('mode-video');
}

const clock = new TourClock();
const appFrame = requireElement<HTMLIFrameElement>('.screen__app');
const stage = new TourStage(
  clock,
  requireElement('.stage__screen-area'),
  requireElement('.screen'),
  appFrame,
  requireElement('.screen__cursor'),
  requireElement('.screen__click'),
);
const app = new AppDriver(clock, appFrame);
const inputShield = requireElement('.screen__shield');
let tourIsOver = false;

const captions = new CaptionBar(clock, requireElement('.caption-bar'), TOUR_STEPS.length, {
  onTogglePause: togglePause,
  onSkip: skipCurrentStep,
  onTakeControl: takeControl,
  onReplay: replayTour,
});
const context: TourContext = { clock, stage, app, captions };

inputShield.addEventListener('click', togglePause);
document.addEventListener('keydown', handleShortcut);
window.addEventListener('message', handleMessageFromEmbeddingPage);
clock.start();
void runTour();

async function runTour(): Promise<void> {
  captions.setCaptionImmediately('Loading the dashboard with sample data…');
  const dashboardIsReady = await waitForDashboard();
  if (!dashboardIsReady) {
    captions.setCaptionImmediately('The dashboard could not start. Reload the page to try again.');
    return;
  }
  for (let stepIndex = 0; stepIndex < TOUR_STEPS.length && !tourIsOver; stepIndex++) {
    const step = TOUR_STEPS[stepIndex];
    if (step === undefined) {
      continue;
    }
    await runStep(stepIndex, step.plannedMs, step.run);
  }
  handOverControl();
}

async function runStep(stepIndex: number, plannedMs: number, run: (context: TourContext) => Promise<void>): Promise<void> {
  clock.clearSkip();
  captions.startStep(stepIndex, plannedMs, clock.now());
  try {
    await run(context);
  } catch (error) {
    if (!(error instanceof TourSkipped)) {
      console.warn('A tour step failed; moving on to the next one', error);
    }
  }
}

async function waitForDashboard(): Promise<boolean> {
  return clock.waitUntil(dashboardShowsItsFirstResults, DASHBOARD_READY_TIMEOUT_MS);
}

function dashboardShowsItsFirstResults(): boolean {
  try {
    return app.itineraryCards().length > 0 && app.find('[data-testid="provider-status-row"]') !== null;
  } catch {
    return false;
  }
}

function togglePause(): void {
  if (tourIsOver) {
    return;
  }
  clock.setPaused(!clock.isPaused());
  captions.showPaused(clock.isPaused());
}

function skipCurrentStep(): void {
  if (tourIsOver) {
    return;
  }
  clock.setPaused(false);
  captions.showPaused(false);
  clock.requestSkip();
}

function takeControl(): void {
  if (tourIsOver) {
    return;
  }
  tourIsOver = true;
  clock.setPaused(false);
  clock.requestSkip();
  handOverControl();
}

// Leaves the plain, fully interactive dashboard: no zoom, no cursor, no shield.
function handOverControl(): void {
  tourIsOver = true;
  stage.resetCameraImmediately();
  stage.hideCursor();
  inputShield.hidden = true;
  captions.showPaused(false);
  captions.showFinished();
  captions.setCaptionImmediately(HANDOVER_CAPTION);
  document.body.classList.add('tour-finished');
}

function replayTour(): void {
  window.location.reload();
}

function handleShortcut(event: KeyboardEvent): void {
  if (event.key === ' ' && !tourIsOver) {
    event.preventDefault();
    togglePause();
  } else if (event.key === 'ArrowRight') {
    skipCurrentStep();
  } else if (event.key === 'Escape') {
    takeControl();
  }
}

// A portfolio page can steer an embedded demo with postMessage({ esuenaTour: 'pause' | 'play' | 'take-control' }).
function handleMessageFromEmbeddingPage(event: MessageEvent): void {
  const command = readTourCommand(event.data);
  if (command === 'pause' && !clock.isPaused()) {
    togglePause();
  } else if (command === 'play' && clock.isPaused()) {
    togglePause();
  } else if (command === 'take-control') {
    takeControl();
  }
}

function readTourCommand(messageData: unknown): unknown {
  if (typeof messageData !== 'object' || messageData === null) {
    return undefined;
  }
  return (messageData as { esuenaTour?: unknown }).esuenaTour;
}

function requireElement<T extends HTMLElement = HTMLElement>(selector: string): T {
  const element = document.querySelector<T>(selector);
  if (element === null) {
    throw new Error(`The demo page has no ${selector}`);
  }
  return element;
}
