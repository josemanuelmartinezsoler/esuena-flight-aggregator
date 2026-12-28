import { APP_VIEWPORT_HEIGHT, APP_VIEWPORT_WIDTH, cameraLookingAt } from './demoStage.mjs';

// A crop edge must stay at least this far from any text or control.
const EDGE_CLEARANCE = 8;
const SCALE_STEP = 0.005;

// Finds a zoom whose four edges fall in empty space: never through text, a control or a card.
// It tries the largest scale first and only zooms out when no clean position exists.
// Strict mode also keeps whole cards and panels out of the edges; relaxed mode only protects text.
export function findCleanCamera(framingRequest, contentBlocks) {
  const strictCamera = searchScales(framingRequest, contentBlocks.strict);
  if (strictCamera !== null) {
    return strictCamera;
  }
  const relaxedCamera = searchScales(framingRequest, contentBlocks.textOnly);
  if (relaxedCamera !== null) {
    return relaxedCamera;
  }
  console.warn(`No clean framing found for "${framingRequest.name}"; using the largest scale.`);
  return cameraLookingAt(framingRequest.centerX, framingRequest.preferredCenterY, framingRequest.largestScale);
}

function searchScales(framingRequest, blocks) {
  for (let scale = framingRequest.largestScale; scale >= framingRequest.smallestScale - 0.0001; scale -= SCALE_STEP) {
    const camera = searchVerticalPositions(framingRequest, blocks, scale);
    if (camera !== null) {
      return camera;
    }
  }
  return null;
}

function searchVerticalPositions(framingRequest, blocks, scale) {
  const visibleHeight = APP_VIEWPORT_HEIGHT / scale;
  const candidateTops = listCandidateTops(framingRequest, visibleHeight);
  for (const top of candidateTops) {
    const camera = cameraLookingAt(framingRequest.centerX, top + visibleHeight / 2, scale);
    const visibleWindow = visibleWindowOf(camera);
    if (showsTheRequiredArea(visibleWindow, framingRequest.mustShow) && hasCleanEdges(visibleWindow, blocks)) {
      return camera;
    }
  }
  return null;
}

// Every top position that keeps the required area in view, closest to the preferred one first.
function listCandidateTops(framingRequest, visibleHeight) {
  const lowestTop = Math.max(0, Math.ceil(framingRequest.mustShow.bottom - visibleHeight));
  const highestTop = Math.min(Math.floor(framingRequest.mustShow.top), Math.floor(APP_VIEWPORT_HEIGHT - visibleHeight));
  const preferredTop = framingRequest.preferredCenterY - visibleHeight / 2;
  const candidateTops = [];
  for (let top = lowestTop; top <= highestTop; top++) {
    candidateTops.push(top);
  }
  candidateTops.sort(compareByDistanceTo(preferredTop));
  return candidateTops;
}

function compareByDistanceTo(preferredTop) {
  return function closerToThePreferredTopFirst(firstTop, secondTop) {
    return Math.abs(firstTop - preferredTop) - Math.abs(secondTop - preferredTop);
  };
}

export function visibleWindowOf(camera) {
  const left = -camera.translateX / camera.scale;
  const top = -camera.translateY / camera.scale;
  return {
    left,
    top,
    right: left + APP_VIEWPORT_WIDTH / camera.scale,
    bottom: top + APP_VIEWPORT_HEIGHT / camera.scale,
  };
}

function showsTheRequiredArea(visibleWindow, mustShow) {
  return visibleWindow.top <= mustShow.top && visibleWindow.bottom >= mustShow.bottom;
}

function hasCleanEdges(visibleWindow, blocks) {
  const isCroppedOnTheLeft = visibleWindow.left > 0.5;
  const isCroppedOnTheRight = visibleWindow.right < APP_VIEWPORT_WIDTH - 0.5;
  const isCroppedAtTheTop = visibleWindow.top > 0.5;
  for (const block of blocks) {
    const overlapsColumns = block.right > visibleWindow.left && block.left < visibleWindow.right;
    const overlapsRows = block.bottom > visibleWindow.top && block.top < visibleWindow.bottom;
    if (overlapsColumns && isCroppedAtTheTop && cutsThrough(visibleWindow.top, block.top, block.bottom)) {
      return false;
    }
    // The bottom edge is always checked: at full height it is the browser's own fold.
    if (overlapsColumns && cutsThrough(visibleWindow.bottom, block.top, block.bottom)) {
      return false;
    }
    if (overlapsRows && isCroppedOnTheLeft && cutsThrough(visibleWindow.left, block.left, block.right)) {
      return false;
    }
    if (overlapsRows && isCroppedOnTheRight && cutsThrough(visibleWindow.right, block.left, block.right)) {
      return false;
    }
  }
  return true;
}

function cutsThrough(edgePosition, blockStart, blockEnd) {
  return edgePosition > blockStart - EDGE_CLEARANCE && edgePosition < blockEnd + EDGE_CLEARANCE;
}

export async function readContentBlocks(appFrame) {
  return appFrame.evaluate(collectContentBlocksInBrowser);
}

// Runs inside the browser. Text blocks: any visible element with its own text, plus inputs,
// buttons and icons. Strict blocks add whole cards, so an edge never slices a card's border.
function collectContentBlocksInBrowser() {
  const wholeBoxSelector = '.itinerary-card, .placeholder-card, .provider-row, .stat-grid__item, .field__input, .button';
  const textOnly = [];
  const wholeBoxes = [];
  const allElements = document.body.querySelectorAll('*');
  for (const element of allElements) {
    const box = element.getBoundingClientRect();
    if (box.width < 2 || box.height < 2) {
      continue;
    }
    const block = { left: box.left, top: box.top, right: box.right, bottom: box.bottom };
    if (hasOwnText(element) || isControlOrIcon(element)) {
      textOnly.push(block);
    }
    if (element.matches(wholeBoxSelector)) {
      wholeBoxes.push(block);
    }
  }
  return { textOnly, strict: textOnly.concat(wholeBoxes) };

  function hasOwnText(element) {
    for (const childNode of element.childNodes) {
      if (childNode.nodeType === Node.TEXT_NODE && childNode.textContent.trim() !== '') {
        return true;
      }
    }
    return false;
  }

  function isControlOrIcon(element) {
    const tagName = element.tagName.toLowerCase();
    return tagName === 'input' || tagName === 'button' || tagName === 'svg';
  }
}
