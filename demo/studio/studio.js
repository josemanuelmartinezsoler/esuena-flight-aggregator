// Browser side of the demo studio. Node computes every frame's state and calls applyStudioState(state).
const APP_VIEWPORT_WIDTH = 1440;
const APP_VIEWPORT_HEIGHT = 900;
const ZOOM_AT_WHICH_EDGES_FULLY_FADE = 1.25;
function findElement(elementId) {
  return document.getElementById(elementId);
}

function applyCamera(camera) {
  const appFrame = findElement('app-frame');
  appFrame.style.transform = `translate(${camera.translateX}px, ${camera.translateY}px) scale(${camera.scale})`;
  applyEdgeFades(camera);
}

function applyEdgeFades(camera) {
  const fadeStrength = Math.min(1, (camera.scale - 1) / (ZOOM_AT_WHICH_EDGES_FULLY_FADE - 1));
  const isCutOnTheLeft = camera.translateX < -0.5;
  const isCutOnTheRight = camera.translateX > APP_VIEWPORT_WIDTH * (1 - camera.scale) + 0.5;
  const isCutAtTheTop = camera.translateY < -0.5;
  const isCutAtTheBottom = camera.translateY > APP_VIEWPORT_HEIGHT * (1 - camera.scale) + 0.5;
  setEdgeFadeOpacity('edge-fade-left', isCutOnTheLeft, fadeStrength);
  setEdgeFadeOpacity('edge-fade-right', isCutOnTheRight, fadeStrength);
  setEdgeFadeOpacity('edge-fade-top', isCutAtTheTop, fadeStrength);
  setEdgeFadeOpacity('edge-fade-bottom', isCutAtTheBottom, fadeStrength);
}

function setEdgeFadeOpacity(elementId, isCut, fadeStrength) {
  let opacity = 0;
  if (isCut) {
    opacity = Math.max(0, fadeStrength);
  }
  findElement(elementId).style.opacity = String(opacity);
}

function stagePointForAppPoint(camera, appPoint) {
  const viewportBox = findElement('viewport').getBoundingClientRect();
  return {
    x: viewportBox.left + camera.translateX + appPoint.x * camera.scale,
    y: viewportBox.top + camera.translateY + appPoint.y * camera.scale,
  };
}

function applyCursor(camera, cursor) {
  const cursorElement = findElement('cursor');
  cursorElement.style.opacity = String(cursor.opacity);
  const stagePoint = stagePointForAppPoint(camera, cursor);
  cursorElement.style.transform = `translate(${stagePoint.x}px, ${stagePoint.y}px)`;

  const ripple = findElement('cursor-ripple');
  if (cursor.rippleProgress === null) {
    ripple.style.opacity = '0';
    return;
  }
  const rippleScale = 0.35 + cursor.rippleProgress * 1.15;
  ripple.style.opacity = String(0.9 * (1 - cursor.rippleProgress));
  ripple.style.transform = `scale(${rippleScale})`;
}

function applyCaption(caption) {
  findElement('caption-step').textContent = caption.step;
  findElement('caption-title').textContent = caption.title;
  findElement('caption-body').textContent = caption.body;
  const captionElement = findElement('caption');
  captionElement.style.opacity = String(caption.opacity);
  captionElement.style.transform = `translateY(${caption.offsetY}px)`;
}

function applyProgress(progress) {
  const progressList = findElement('progress');
  if (progressList.children.length !== progress.totalSteps) {
    progressList.replaceChildren();
    for (let stepIndex = 0; stepIndex < progress.totalSteps; stepIndex++) {
      const segment = document.createElement('li');
      progressList.appendChild(segment);
    }
  }
  for (let stepIndex = 0; stepIndex < progress.totalSteps; stepIndex++) {
    const segment = progressList.children[stepIndex];
    segment.className = progressSegmentClass(stepIndex, progress.currentStep);
  }
}

function progressSegmentClass(stepIndex, currentStep) {
  if (stepIndex === currentStep) {
    return 'progress__segment progress__segment--current';
  }
  if (stepIndex < currentStep) {
    return 'progress__segment progress__segment--done';
  }
  return 'progress__segment';
}

function applyCover(cover) {
  findElement('cover-kicker').textContent = cover.kicker;
  findElement('cover-title').textContent = cover.title;
  findElement('cover-subtitle').textContent = cover.subtitle;
  findElement('cover-footnote').textContent = cover.footnote;
  findElement('cover').style.opacity = String(cover.opacity);
}

function applyStudioState(state) {
  applyCamera(state.camera);
  applyCursor(state.camera, state.cursor);
  applyCaption(state.caption);
  applyProgress(state.progress);
  applyCover(state.cover);
  findElement('crossfade-snapshot').style.opacity = String(state.crossfadeOpacity);
}

window.applyStudioState = applyStudioState;
