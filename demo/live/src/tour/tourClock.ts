// Every animation and pause of the tour runs on this clock instead of CSS transitions. Tour time only
// advances while playing, so "pause" freezes cursor, camera and typing mid-move, and a step can be
// skipped at any moment. Built on requestAnimationFrame, so the video renderer can drive it with
// Playwright's fake clock and capture perfectly even frames.

export class TourSkipped extends Error {
  constructor() {
    super('The tour step was skipped');
    this.name = 'TourSkipped';
  }
}

type FrameListener = (tourTimeMs: number) => void;

export class TourClock {
  private tourTimeMs = 0;
  private lastFrameAt: number | null = null;
  private paused = false;
  private skipRequested = false;
  private readonly frameListeners: FrameListener[] = [];

  start(): void {
    requestAnimationFrame(this.onAnimationFrame.bind(this));
  }

  now(): number {
    return this.tourTimeMs;
  }

  isPaused(): boolean {
    return this.paused;
  }

  setPaused(paused: boolean): void {
    this.paused = paused;
  }

  requestSkip(): void {
    this.skipRequested = true;
  }

  clearSkip(): void {
    this.skipRequested = false;
  }

  throwIfSkipped(): void {
    if (this.skipRequested) {
      throw new TourSkipped();
    }
  }

  async wait(milliseconds: number): Promise<void> {
    const endsAt = this.tourTimeMs + milliseconds;
    while (this.tourTimeMs < endsAt) {
      this.throwIfSkipped();
      await this.nextFrame();
    }
    this.throwIfSkipped();
  }

  // Calls drawAtProgress with an eased 0..1 progress on every frame, for durationMs of tour time.
  async animate(durationMs: number, easing: (progress: number) => number, drawAtProgress: (progress: number) => void): Promise<void> {
    const startsAt = this.tourTimeMs;
    let progress = 0;
    while (progress < 1) {
      this.throwIfSkipped();
      progress = Math.min(1, (this.tourTimeMs - startsAt) / durationMs);
      drawAtProgress(easing(progress));
      if (progress < 1) {
        await this.nextFrame();
      }
    }
  }

  // Waits (in tour time) until the condition holds, checking once per frame.
  async waitUntil(condition: () => boolean, timeoutMs: number): Promise<boolean> {
    const givesUpAt = this.tourTimeMs + timeoutMs;
    while (!condition()) {
      this.throwIfSkipped();
      if (this.tourTimeMs >= givesUpAt) {
        return false;
      }
      await this.nextFrame();
    }
    return true;
  }

  onFrame(listener: FrameListener): void {
    this.frameListeners.push(listener);
  }

  private nextFrame(): Promise<number> {
    return new Promise(function resolveOnNextFrame(resolve) {
      requestAnimationFrame(resolve);
    });
  }

  private onAnimationFrame(frameAt: number): void {
    if (this.lastFrameAt !== null && !this.paused) {
      // A long gap (background tab) is capped so the tour never jumps ahead.
      this.tourTimeMs += Math.min(frameAt - this.lastFrameAt, 50);
    }
    this.lastFrameAt = frameAt;
    for (const listener of this.frameListeners) {
      listener(this.tourTimeMs);
    }
    requestAnimationFrame(this.onAnimationFrame.bind(this));
  }
}

export function easeInOutCubic(progress: number): number {
  if (progress < 0.5) {
    return 4 * progress * progress * progress;
  }
  const remaining = -2 * progress + 2;
  return 1 - (remaining * remaining * remaining) / 2;
}

export function easeOutCubic(progress: number): number {
  const remaining = 1 - progress;
  return 1 - remaining * remaining * remaining;
}

export function interpolate(startValue: number, endValue: number, progress: number): number {
  return startValue + (endValue - startValue) * progress;
}
