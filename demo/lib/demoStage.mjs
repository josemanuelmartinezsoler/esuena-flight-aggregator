import path from 'node:path';
import { easeInOutCubic, easeOutCubic, interpolate } from './easing.mjs';

export const APP_VIEWPORT_WIDTH = 1440;
export const APP_VIEWPORT_HEIGHT = 900;

const CAPTION_FADE_OUT_SECONDS = 0.35;
const CAPTION_FADE_IN_SECONDS = 0.55;
const CAPTION_SLIDE_DISTANCE = 14;
const CLICK_RIPPLE_SECONDS = 0.5;
// Zooming further than this makes the dashboard feel cramped and the motion dizzying.
export const MAXIMUM_CAMERA_SCALE = 1.6;

// Holds the state of every frame (camera, cursor, captions, covers) and renders it frame by frame.
export class DemoStage {
  constructor(studioPage, appFrame, frameRecorder, totalSteps) {
    this.studioPage = studioPage;
    this.appFrame = appFrame;
    this.frameRecorder = frameRecorder;
    this.state = {
      camera: { scale: 1, translateX: 0, translateY: 0 },
      cursor: { x: 1180, y: 760, opacity: 0, rippleProgress: null },
      caption: { step: '', title: '', body: '', opacity: 0, offsetY: CAPTION_SLIDE_DISTANCE },
      progress: { totalSteps, currentStep: -1 },
      cover: { kicker: '', title: '', subtitle: '', footnote: '', opacity: 1 },
      crossfadeOpacity: 0,
    };
  }

  async renderFrame() {
    await this.studioPage.evaluate(applyStateInStudio, this.state);
    const jpegFrame = await this.studioPage.screenshot({ type: 'jpeg', quality: 94, caret: 'initial' });
    await this.frameRecorder.writeFrame(jpegFrame);
  }

  async animate(seconds, updateForProgress) {
    const frameCount = Math.max(1, Math.round(seconds * this.frameRecorder.framesPerSecond));
    for (let frameIndex = 1; frameIndex <= frameCount; frameIndex++) {
      await updateForProgress(frameIndex / frameCount);
      await this.renderFrame();
    }
  }

  async hold(seconds) {
    await this.animate(seconds, doNothing);
  }

  // Keeps rendering frames until the app has finished its work, so loading states appear on video.
  async holdUntil(pendingWork, minimumSeconds) {
    let isFinished = false;
    const markFinished = function markFinished() {
      isFinished = true;
    };
    pendingWork.then(markFinished, markFinished);
    const minimumFrames = Math.round(minimumSeconds * this.frameRecorder.framesPerSecond);
    let renderedFrames = 0;
    while (!isFinished || renderedFrames < minimumFrames) {
      await this.renderFrame();
      renderedFrames++;
    }
    await pendingWork;
  }

  async showCover(coverText, fadeSeconds) {
    const cover = this.state.cover;
    Object.assign(cover, coverText);
    const startOpacity = cover.opacity;
    function fadeCoverIn(progress) {
      cover.opacity = interpolate(startOpacity, 1, easeInOutCubic(progress));
    }
    await this.animate(fadeSeconds, fadeCoverIn);
  }

  async hideCover(fadeSeconds) {
    const cover = this.state.cover;
    const startOpacity = cover.opacity;
    function fadeCoverOut(progress) {
      cover.opacity = interpolate(startOpacity, 0, easeInOutCubic(progress));
    }
    await this.animate(fadeSeconds, fadeCoverOut);
  }

  async showCaption(stepIndex, title, body) {
    const caption = this.state.caption;
    function fadeCaptionOut(progress) {
      caption.opacity = 1 - easeInOutCubic(progress);
    }
    function fadeAndSlideCaptionIn(progress) {
      const easedProgress = easeOutCubic(progress);
      caption.opacity = easedProgress;
      caption.offsetY = CAPTION_SLIDE_DISTANCE * (1 - easedProgress);
    }
    if (caption.opacity > 0) {
      await this.animate(CAPTION_FADE_OUT_SECONDS, fadeCaptionOut);
    }
    caption.step = `${formatStepNumber(stepIndex + 1)} / ${formatStepNumber(this.state.progress.totalSteps)}`;
    caption.title = title;
    caption.body = body;
    this.state.progress.currentStep = stepIndex;
    await this.animate(CAPTION_FADE_IN_SECONDS, fadeAndSlideCaptionIn);
  }

  async fadeCursorIn(seconds) {
    const cursor = this.state.cursor;
    function fadeCursor(progress) {
      cursor.opacity = easeInOutCubic(progress);
    }
    await this.animate(seconds, fadeCursor);
  }

  async moveCamera(targetCamera, seconds) {
    await this.moveCameraAndCursor(targetCamera, null, seconds);
  }

  async moveCursor(targetPoint, seconds) {
    await this.moveCameraAndCursor(null, targetPoint, seconds);
  }

  async moveCameraAndCursor(targetCamera, targetPoint, seconds) {
    const camera = this.state.camera;
    const cursor = this.state.cursor;
    const startCamera = { ...camera };
    const startPoint = { x: cursor.x, y: cursor.y };
    function moveTowardsTargets(progress) {
      const easedProgress = easeInOutCubic(progress);
      if (targetCamera !== null) {
        camera.scale = interpolate(startCamera.scale, targetCamera.scale, easedProgress);
        camera.translateX = interpolate(startCamera.translateX, targetCamera.translateX, easedProgress);
        camera.translateY = interpolate(startCamera.translateY, targetCamera.translateY, easedProgress);
      }
      if (targetPoint !== null) {
        cursor.x = interpolate(startPoint.x, targetPoint.x, easedProgress);
        cursor.y = interpolate(startPoint.y, targetPoint.y, easedProgress);
      }
    }
    await this.animate(seconds, moveTowardsTargets);
  }

  // Shows the click ripple and runs the real action on its first frame.
  async click(performClick) {
    const cursor = this.state.cursor;
    function expandRipple(progress) {
      cursor.rippleProgress = easeOutCubic(progress);
    }
    await performClick();
    await this.animate(CLICK_RIPPLE_SECONDS, expandRipple);
    cursor.rippleProgress = null;
  }

  async typeText(fieldLocator, text, seconds) {
    let typedLength = 0;
    async function typeNextCharacters(progress) {
      const lengthForThisFrame = Math.min(text.length, Math.ceil(progress * text.length));
      if (lengthForThisFrame !== typedLength) {
        typedLength = lengthForThisFrame;
        await fieldLocator.fill(text.slice(0, typedLength));
      }
    }
    await this.animate(seconds, typeNextCharacters);
  }

  async scrollAppTo(targetScrollY, seconds) {
    const appFrame = this.appFrame;
    const startScrollY = await appFrame.evaluate(readScrollY);
    const deepestScrollY = await appFrame.evaluate(readDeepestScrollY);
    const reachableTargetY = clamp(targetScrollY, 0, deepestScrollY);
    async function scrollTowardsTarget(progress) {
      const scrollY = Math.round(interpolate(startScrollY, reachableTargetY, easeInOutCubic(progress)));
      await appFrame.evaluate(scrollAppWindowTo, scrollY);
    }
    await this.animate(seconds, scrollTowardsTarget);
  }

  // Crossfade: a snapshot of the current view covers the dashboard while it changes underneath,
  // then fades out. No frame ever shows a blank or half-rendered window.
  async crossfadeTransition(seconds, changeWhileCovered) {
    const state = this.state;
    const snapshotDataUrl = await this.captureViewportWithoutCursor();
    await this.studioPage.evaluate(showCrossfadeSnapshot, snapshotDataUrl);
    state.crossfadeOpacity = 1;
    await changeWhileCovered();
    await this.appFrame.evaluate(waitForTwoAnimationFrames);
    function fadeSnapshotOut(progress) {
      state.crossfadeOpacity = 1 - easeInOutCubic(progress);
    }
    await this.animate(seconds, fadeSnapshotOut);
  }

  async captureViewportWithoutCursor() {
    const cursorOpacity = this.state.cursor.opacity;
    this.state.cursor.opacity = 0;
    await this.studioPage.evaluate(applyStateInStudio, this.state);
    const snapshot = await this.studioPage.locator('#viewport').screenshot({ type: 'png' });
    this.state.cursor.opacity = cursorOpacity;
    return `data:image/png;base64,${snapshot.toString('base64')}`;
  }

  jumpCameraTo(targetCamera) {
    Object.assign(this.state.camera, targetCamera);
  }

  async saveStill(outputDirectory, fileName) {
    await this.studioPage.evaluate(applyStateInStudio, this.state);
    await this.studioPage.screenshot({ path: path.join(outputDirectory, fileName), type: 'png' });
  }
}

export function wideCamera() {
  return { scale: 1, translateX: 0, translateY: 0 };
}

// Frames an area of the dashboard (in app viewport coordinates) with some breathing room around it.
export function cameraFraming(area, padding) {
  const scaleToFitWidth = APP_VIEWPORT_WIDTH / (area.width + 2 * padding);
  const scaleToFitHeight = APP_VIEWPORT_HEIGHT / (area.height + 2 * padding);
  const scale = clamp(Math.min(scaleToFitWidth, scaleToFitHeight), 1, MAXIMUM_CAMERA_SCALE);
  const centerX = area.x + area.width / 2;
  const centerY = area.y + area.height / 2;
  return cameraLookingAt(centerX, centerY, scale);
}

// Shows exactly the columns between two x positions, so the crop lands on a gap between columns.
export function cameraShowingColumns(leftX, rightX, centerY) {
  const scale = clamp(APP_VIEWPORT_WIDTH / (rightX - leftX), 1, MAXIMUM_CAMERA_SCALE);
  return cameraLookingAt((leftX + rightX) / 2, centerY, scale);
}

// The translation is clamped so the zoomed dashboard always fills the viewport (no empty edges).
export function cameraLookingAt(centerX, centerY, scale) {
  const translateX = clamp(APP_VIEWPORT_WIDTH / 2 - centerX * scale, APP_VIEWPORT_WIDTH * (1 - scale), 0);
  const translateY = clamp(APP_VIEWPORT_HEIGHT / 2 - centerY * scale, APP_VIEWPORT_HEIGHT * (1 - scale), 0);
  return { scale, translateX, translateY };
}

export async function areaOf(locator) {
  return locator.evaluate(readBoundingBox);
}

export async function centerOf(locator) {
  const area = await areaOf(locator);
  return { x: area.x + area.width / 2, y: area.y + area.height / 2 };
}

export function combineAreas(firstArea, secondArea) {
  const left = Math.min(firstArea.x, secondArea.x);
  const top = Math.min(firstArea.y, secondArea.y);
  const right = Math.max(firstArea.x + firstArea.width, secondArea.x + secondArea.width);
  const bottom = Math.max(firstArea.y + firstArea.height, secondArea.y + secondArea.height);
  return { x: left, y: top, width: right - left, height: bottom - top };
}

function clamp(value, minimum, maximum) {
  if (value < minimum) {
    return minimum;
  }
  if (value > maximum) {
    return maximum;
  }
  return value;
}

function formatStepNumber(stepNumber) {
  return String(stepNumber).padStart(2, '0');
}

function doNothing() {}

// The functions below run inside the browser.
function applyStateInStudio(state) {
  window.applyStudioState(state);
}

async function showCrossfadeSnapshot(snapshotDataUrl) {
  const snapshotImage = document.getElementById('crossfade-snapshot');
  snapshotImage.src = snapshotDataUrl;
  await snapshotImage.decode();
  snapshotImage.style.opacity = '1';
}

function waitForTwoAnimationFrames() {
  return new Promise(function waitForFirstFrame(resolve) {
    requestAnimationFrame(function waitForSecondFrame() {
      requestAnimationFrame(resolve);
    });
  });
}

function readBoundingBox(element) {
  const box = element.getBoundingClientRect();
  return { x: box.x, y: box.y, width: box.width, height: box.height };
}

function readScrollY() {
  return window.scrollY;
}

function readDeepestScrollY() {
  return document.documentElement.scrollHeight - window.innerHeight;
}

function scrollAppWindowTo(scrollY) {
  window.scrollTo(0, scrollY);
}
