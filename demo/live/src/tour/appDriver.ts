import type { AppRectangle } from './tourStage';
import { TourClock, easeInOutCubic, interpolate } from './tourClock';

const TYPING_DELAY_MS = 85;

// Operates the real dashboard inside the iframe the way a person would: focus, type, click, scroll.
// It only uses public DOM hooks the app already has (ids, classes, roles, test ids).
export class AppDriver {
  constructor(
    private readonly clock: TourClock,
    private readonly appFrame: HTMLIFrameElement,
  ) {}

  appWindow(): Window & typeof globalThis {
    const frameWindow = this.appFrame.contentWindow;
    if (frameWindow === null) {
      throw new Error('The dashboard frame is not loaded');
    }
    return frameWindow as Window & typeof globalThis;
  }

  appDocument(): Document {
    return this.appWindow().document;
  }

  find(selector: string): HTMLElement | null {
    return this.appDocument().querySelector<HTMLElement>(selector);
  }

  require(selector: string): HTMLElement {
    const element = this.find(selector);
    if (element === null) {
      throw new Error(`The dashboard has no element matching ${selector}`);
    }
    return element;
  }

  findButtonByText(buttonText: string): HTMLButtonElement | null {
    const buttons = this.appDocument().querySelectorAll<HTMLButtonElement>('button');
    for (const button of buttons) {
      if (button.textContent !== null && button.textContent.trim() === buttonText) {
        return button;
      }
    }
    return null;
  }

  rectangleOf(element: Element): AppRectangle {
    const box = element.getBoundingClientRect();
    return { left: box.left, top: box.top, width: box.width, height: box.height };
  }

  // The bounding box around several elements, for framing a group (for example three cards).
  rectangleAround(elements: Element[]): AppRectangle {
    let left = Number.POSITIVE_INFINITY;
    let top = Number.POSITIVE_INFINITY;
    let right = Number.NEGATIVE_INFINITY;
    let bottom = Number.NEGATIVE_INFINITY;
    for (const element of elements) {
      const box = element.getBoundingClientRect();
      left = Math.min(left, box.left);
      top = Math.min(top, box.top);
      right = Math.max(right, box.right);
      bottom = Math.max(bottom, box.bottom);
    }
    return { left, top, width: right - left, height: bottom - top };
  }

  itineraryCards(): HTMLElement[] {
    const cards = this.appDocument().querySelectorAll<HTMLElement>('[data-testid="itinerary-card"]');
    const cardList: HTMLElement[] = [];
    for (const card of cards) {
      cardList.push(card);
    }
    return cardList;
  }

  isSearchIdle(): boolean {
    const resultsRegion = this.find('.itinerary-list');
    return resultsRegion !== null && resultsRegion.getAttribute('aria-busy') === 'false';
  }

  async typeInto(input: HTMLInputElement, text: string): Promise<void> {
    input.focus();
    this.setInputValue(input, '');
    for (let length = 1; length <= text.length; length++) {
      await this.clock.wait(TYPING_DELAY_MS);
      this.setInputValue(input, text.slice(0, length));
    }
  }

  click(element: HTMLElement): void {
    element.click();
  }

  // The airport suggestions react to mousedown (so the input keeps its focus), not to click.
  pressMouseOn(element: HTMLElement): void {
    const appWindow = this.appWindow();
    element.dispatchEvent(new appWindow.MouseEvent('mousedown', { bubbles: true, cancelable: true }));
  }

  async scrollTo(targetScrollY: number, durationMs: number): Promise<void> {
    const appWindow = this.appWindow();
    const startScrollY = appWindow.scrollY;
    const maximumScrollY = appWindow.document.documentElement.scrollHeight - appWindow.innerHeight;
    const endScrollY = Math.max(0, Math.min(targetScrollY, maximumScrollY));
    await this.clock.animate(durationMs, easeInOutCubic, function scrollStep(progress) {
      appWindow.scrollTo(0, interpolate(startScrollY, endScrollY, progress));
    });
  }

  currentScrollY(): number {
    return this.appWindow().scrollY;
  }

  // React tracks the value of controlled inputs, so the value is set through the native setter and
  // announced with an input event, exactly as typing would.
  private setInputValue(input: HTMLInputElement, value: string): void {
    const appWindow = this.appWindow();
    const valueProperty = Object.getOwnPropertyDescriptor(appWindow.HTMLInputElement.prototype, 'value');
    if (valueProperty === undefined || valueProperty.set === undefined) {
      throw new Error('This browser does not expose the input value setter');
    }
    valueProperty.set.call(input, value);
    input.dispatchEvent(new appWindow.Event('input', { bubbles: true }));
  }
}
