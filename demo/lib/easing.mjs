// Cubic ease-in-out: slow start, slow finish. Used for every camera and cursor move.
export function easeInOutCubic(progress) {
  if (progress < 0.5) {
    return 4 * progress * progress * progress;
  }
  const remaining = -2 * progress + 2;
  return 1 - (remaining * remaining * remaining) / 2;
}

export function easeOutCubic(progress) {
  const remaining = 1 - progress;
  return 1 - remaining * remaining * remaining;
}

export function interpolate(startValue, endValue, progress) {
  return startValue + (endValue - startValue) * progress;
}
