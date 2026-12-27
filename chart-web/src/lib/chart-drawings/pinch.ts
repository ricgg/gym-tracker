import type { Px } from "./types";

interface Range {
  from: number;
  to: number;
}

/** The chart's ranges and the two fingers as they were when the second one landed. */
export interface PinchStart {
  /** The time scale's visible range in fractional bar indexes. */
  logical: Range;
  price: Range;
  /** Midway between the fingers, on the pane in CSS pixels. */
  mid: Px;
  /** Between the fingers, in CSS pixels. */
  distance: number;
}

/** The narrowest zoom, in bars. */
export const MIN_VISIBLE_BARS = 5;

/**
 * Two-finger pan and zoom while a drawing tool is armed (see
 * `docs/chart-drawings.md`): the bar and price under the fingers' midpoint stay
 * under it as it moves, and spreading the fingers narrows the time span by the
 * same ratio. Prices only pan; their scale stays.
 */
export function pinchRanges(
  start: PinchStart,
  now: { mid: Px; distance: number },
  pane: { width: number; height: number }
): { logical: Range; price: Range } {
  const scale = now.distance / Math.max(1, start.distance);
  const span0 = start.logical.to - start.logical.from;
  const anchor = start.logical.from + (start.mid.x / pane.width) * span0;
  const span = Math.max(MIN_VISIBLE_BARS, span0 / scale);
  const from = anchor - (now.mid.x / pane.width) * span;

  const shift = ((now.mid.y - start.mid.y) * (start.price.to - start.price.from)) / pane.height;
  return {
    logical: { from, to: from + span },
    price: { from: start.price.from + shift, to: start.price.to + shift },
  };
}
