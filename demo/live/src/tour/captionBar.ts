import { TourClock, TourSkipped, easeOutCubic, interpolate } from './tourClock';

export interface CaptionBarControls {
  onTogglePause: () => void;
  onSkip: () => void;
  onTakeControl: () => void;
  onReplay: () => void;
}

// The strip under the screen: step progress, the English caption, and the viewer's controls.
export class CaptionBar {
  private readonly progressSegments: HTMLElement[] = [];
  private currentStepIndex = 0;
  private currentStepStartedAt = 0;
  private currentStepPlannedMs = 1;

  constructor(
    private readonly clock: TourClock,
    private readonly root: HTMLElement,
    stepCount: number,
    controls: CaptionBarControls,
  ) {
    const progressTrack = this.requireChild('.caption-bar__progress');
    for (let stepIndex = 0; stepIndex < stepCount; stepIndex++) {
      const segment = document.createElement('span');
      segment.className = 'caption-bar__segment';
      segment.appendChild(document.createElement('span'));
      progressTrack.appendChild(segment);
      this.progressSegments.push(segment);
    }
    this.requireChild('[data-control="pause"]').addEventListener('click', controls.onTogglePause);
    this.requireChild('[data-control="skip"]').addEventListener('click', controls.onSkip);
    this.requireChild('[data-control="take-control"]').addEventListener('click', controls.onTakeControl);
    this.requireChild('[data-control="replay"]').addEventListener('click', controls.onReplay);
    clock.onFrame(this.drawProgress.bind(this));
  }

  startStep(stepIndex: number, plannedMs: number, tourTimeMs: number): void {
    this.currentStepIndex = stepIndex;
    this.currentStepStartedAt = tourTimeMs;
    this.currentStepPlannedMs = plannedMs;
  }

  // Runs next to the camera moves; a skip simply leaves the caption for the next step to replace.
  async showCaption(text: string): Promise<void> {
    try {
      await this.fadeToCaption(text);
    } catch (error) {
      if (!(error instanceof TourSkipped)) {
        throw error;
      }
    }
  }

  private async fadeToCaption(text: string): Promise<void> {
    const caption = this.requireChild('.caption-bar__text');
    if (caption.textContent === text) {
      return;
    }
    await this.clock.animate(140, easeOutCubic, function fadeOut(progress) {
      caption.style.opacity = String(1 - progress);
      caption.style.transform = `translateY(${interpolate(0, -6, progress)}px)`;
    });
    caption.textContent = text;
    await this.clock.animate(220, easeOutCubic, function fadeIn(progress) {
      caption.style.opacity = String(progress);
      caption.style.transform = `translateY(${interpolate(6, 0, progress)}px)`;
    });
  }

  // Shown right away, outside tour time (the viewer may have paused or ended the tour).
  setCaptionImmediately(text: string): void {
    const caption = this.requireChild('.caption-bar__text');
    caption.textContent = text;
    caption.style.opacity = '1';
    caption.style.transform = 'none';
  }

  showPaused(paused: boolean): void {
    this.root.classList.toggle('caption-bar--paused', paused);
    const pauseButton = this.requireChild('[data-control="pause"]');
    pauseButton.setAttribute('aria-pressed', String(paused));
    pauseButton.setAttribute('aria-label', paused ? 'Resume the tour' : 'Pause the tour');
    this.requireChild('[data-control="pause"] .control__label').textContent = paused ? 'Play' : 'Pause';
  }

  showFinished(): void {
    this.root.classList.add('caption-bar--finished');
    for (const segment of this.progressSegments) {
      segment.classList.add('caption-bar__segment--done');
    }
  }

  private drawProgress(tourTimeMs: number): void {
    for (let stepIndex = 0; stepIndex < this.progressSegments.length; stepIndex++) {
      const fill = this.progressSegments[stepIndex]?.firstElementChild as HTMLElement | null;
      if (fill === null || fill === undefined) {
        continue;
      }
      let filledFraction = 0;
      if (stepIndex < this.currentStepIndex) {
        filledFraction = 1;
      } else if (stepIndex === this.currentStepIndex) {
        filledFraction = Math.min(1, (tourTimeMs - this.currentStepStartedAt) / this.currentStepPlannedMs);
      }
      fill.style.transform = `scaleX(${filledFraction})`;
    }
  }

  private requireChild(selector: string): HTMLElement {
    const child = this.root.querySelector<HTMLElement>(selector);
    if (child === null) {
      throw new Error(`The caption bar has no ${selector}`);
    }
    return child;
  }
}
