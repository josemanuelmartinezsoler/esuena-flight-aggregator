import { TourClock, easeInOutCubic, easeOutCubic, interpolate } from './tourClock';

// The dashboard always renders at a desktop size of 1440x900 (inside an iframe, so its own media
// queries see a desktop), and the whole "screen" is scaled to fit wherever the demo is embedded.
export const SCREEN_WIDTH = 1440;
export const SCREEN_HEIGHT = 900;
const MAXIMUM_ZOOM = 1.85;
const FRAMING_MARGIN = 0.86;

export interface ScreenPoint {
  x: number;
  y: number;
}

export interface AppRectangle {
  left: number;
  top: number;
  width: number;
  height: number;
}

interface CameraPosition {
  zoom: number;
  offsetX: number;
  offsetY: number;
}

const WIDE_CAMERA: CameraPosition = { zoom: 1, offsetX: 0, offsetY: 0 };

export class TourStage {
  private camera: CameraPosition = WIDE_CAMERA;
  private cursorPosition: ScreenPoint = { x: SCREEN_WIDTH * 0.62, y: SCREEN_HEIGHT + 40 };

  constructor(
    private readonly clock: TourClock,
    private readonly screenArea: HTMLElement,
    private readonly screen: HTMLElement,
    private readonly appFrame: HTMLIFrameElement,
    private readonly cursor: HTMLElement,
    private readonly clickRipple: HTMLElement,
  ) {
    this.fitScreenToArea();
    window.addEventListener('resize', this.fitScreenToArea.bind(this));
    this.drawCamera();
    this.drawCursor();
  }

  // Moves camera and cursor together, so the cursor lands exactly where the element ends up.
  async focusAndPoint(areaToFrame: AppRectangle | null, pointTarget: AppRectangle | null, durationMs: number): Promise<void> {
    const startCamera = this.camera;
    const endCamera = areaToFrame === null ? WIDE_CAMERA : cameraFraming(areaToFrame);
    const startCursor = this.cursorPosition;
    const endCursor = pointTarget === null ? startCursor : projectCenter(pointTarget, endCamera);
    const stage = this;
    await this.clock.animate(durationMs, easeInOutCubic, function drawStep(progress) {
      stage.camera = {
        zoom: interpolate(startCamera.zoom, endCamera.zoom, progress),
        offsetX: interpolate(startCamera.offsetX, endCamera.offsetX, progress),
        offsetY: interpolate(startCamera.offsetY, endCamera.offsetY, progress),
      };
      stage.cursorPosition = {
        x: interpolate(startCursor.x, endCursor.x, progress),
        y: interpolate(startCursor.y, endCursor.y, progress),
      };
      stage.drawCamera();
      stage.drawCursor();
    });
  }

  async pointAt(target: AppRectangle, durationMs: number): Promise<void> {
    const startCursor = this.cursorPosition;
    const endCursor = projectCenter(target, this.camera);
    const stage = this;
    await this.clock.animate(durationMs, easeInOutCubic, function drawStep(progress) {
      stage.cursorPosition = {
        x: interpolate(startCursor.x, endCursor.x, progress),
        y: interpolate(startCursor.y, endCursor.y, progress),
      };
      stage.drawCursor();
    });
  }

  async showClick(): Promise<void> {
    const ripple = this.clickRipple;
    const cursor = this.cursor;
    ripple.style.left = `${this.cursorPosition.x}px`;
    ripple.style.top = `${this.cursorPosition.y}px`;
    await this.clock.animate(380, easeOutCubic, function drawRipple(progress) {
      ripple.style.opacity = String(0.55 * (1 - progress));
      ripple.style.transform = `translate(-50%, -50%) scale(${interpolate(0.3, 1.6, progress)})`;
      cursor.style.scale = String(progress < 0.35 ? 0.88 : 1);
    });
    ripple.style.opacity = '0';
  }

  // Used when the viewer takes control: never skipped, always back to the plain dashboard.
  resetCameraImmediately(): void {
    this.camera = WIDE_CAMERA;
    this.drawCamera();
  }

  hideCursor(): void {
    this.cursor.style.opacity = '0';
  }

  private drawCamera(): void {
    const camera = this.camera;
    this.appFrame.style.transform = `translate(${camera.offsetX}px, ${camera.offsetY}px) scale(${camera.zoom})`;
  }

  private drawCursor(): void {
    this.cursor.style.transform = `translate(${this.cursorPosition.x}px, ${this.cursorPosition.y}px)`;
  }

  private fitScreenToArea(): void {
    const availableWidth = this.screenArea.clientWidth;
    const availableHeight = this.screenArea.clientHeight;
    const fitScale = Math.min(availableWidth / SCREEN_WIDTH, availableHeight / SCREEN_HEIGHT);
    const left = (availableWidth - SCREEN_WIDTH * fitScale) / 2;
    const top = (availableHeight - SCREEN_HEIGHT * fitScale) / 2;
    this.screen.style.transform = `translate(${left}px, ${top}px) scale(${fitScale})`;
  }
}

function cameraFraming(area: AppRectangle): CameraPosition {
  const zoomToFitWidth = (SCREEN_WIDTH * FRAMING_MARGIN) / area.width;
  const zoomToFitHeight = (SCREEN_HEIGHT * FRAMING_MARGIN) / area.height;
  const zoom = clamp(Math.min(zoomToFitWidth, zoomToFitHeight), 1, MAXIMUM_ZOOM);
  const areaCenterX = area.left + area.width / 2;
  const areaCenterY = area.top + area.height / 2;
  // Keep the framed area centered, but never show anything outside the dashboard.
  const offsetX = clamp(SCREEN_WIDTH / 2 - zoom * areaCenterX, SCREEN_WIDTH - SCREEN_WIDTH * zoom, 0);
  const offsetY = clamp(SCREEN_HEIGHT / 2 - zoom * areaCenterY, SCREEN_HEIGHT - SCREEN_HEIGHT * zoom, 0);
  return { zoom, offsetX, offsetY };
}

function projectCenter(target: AppRectangle, camera: CameraPosition): ScreenPoint {
  const centerX = target.left + target.width / 2;
  const centerY = target.top + target.height / 2;
  return { x: centerX * camera.zoom + camera.offsetX, y: centerY * camera.zoom + camera.offsetY };
}

function clamp(value: number, minimum: number, maximum: number): number {
  return Math.max(minimum, Math.min(maximum, value));
}
