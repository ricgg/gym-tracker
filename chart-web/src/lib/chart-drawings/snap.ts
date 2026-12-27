import type { DrawingPoint } from "./types";

/** The index of the bar at or nearest to `time` (unix seconds); bars are sorted by time. */
export function nearestBarIndex(bars: ReadonlyArray<{ time: number }>, time: number): number {
  let lo = 0;
  let hi = bars.length - 1;
  if (hi < 0) return 0;
  if (time <= bars[0].time) return 0;
  if (time >= bars[hi].time) return hi;
  while (hi - lo > 1) {
    const mid = (lo + hi) >> 1;
    if (bars[mid].time <= time) lo = mid;
    else hi = mid;
  }
  return time - bars[lo].time <= bars[hi].time - time ? lo : hi;
}

/**
 * The magnet on: a horizontal position on the chart (a fractional bar index, as
 * lightweight-charts' `coordinateToLogical` gives it) lands on the nearest
 * bar's time and close. A future bar has no close, so there it keeps
 * `fallbackPrice`, the price under the finger.
 */
export function snapToBar(
  bars: ReadonlyArray<{ time: number; value?: number }>,
  logical: number,
  fallbackPrice: number
): DrawingPoint {
  const index = Math.min(bars.length - 1, Math.max(0, Math.round(logical)));
  return { time: bars[index].time, price: bars[index].value ?? fallbackPrice };
}

/**
 * The magnet off: the price stays exactly under the finger, and only the date
 * lands on the nearest bar (a point is stored by its bar).
 */
export function freePoint(bars: ReadonlyArray<{ time: number }>, logical: number, price: number): DrawingPoint {
  const index = Math.min(bars.length - 1, Math.max(0, Math.round(logical)));
  return { time: bars[index].time, price };
}
