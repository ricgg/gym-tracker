import { nearestBarIndex } from "./snap";
import type { ChartDrawing, DrawingPoint, DrawingType, Px } from "./types";

export type Hit = { part: "handle"; index: number } | { part: "body" };

export interface HitOptions {
  /** How close a finger must land to a point to grab it (CSS px). */
  handleRadius: number;
  /** How close it must land to a line to select it (CSS px). */
  lineTolerance: number;
}

/** Touch-sized defaults: a fingertip covers ~7 mm. */
export const TOUCH_HIT: HitOptions = { handleRadius: 22, lineTolerance: 14 };
/** A mouse points at a pixel: finger-sized areas would pick lines the cursor is plainly off. */
export const MOUSE_HIT: HitOptions = { handleRadius: 8, lineTolerance: 5 };

const distance = (a: Px, b: Px) => Math.hypot(a.x - b.x, a.y - b.y);

/** Where along a→b (as a multiple of its length) the point nearest `p` sits. */
function projection(p: Px, a: Px, b: Px): number {
  const dx = b.x - a.x;
  const dy = b.y - a.y;
  const lengthSq = dx * dx + dy * dy;
  return lengthSq === 0 ? 0 : ((p.x - a.x) * dx + (p.y - a.y) * dy) / lengthSq;
}

function pointAt(a: Px, b: Px, t: number): Px {
  return { x: a.x + (b.x - a.x) * t, y: a.y + (b.y - a.y) * t };
}

export function distanceToSegment(p: Px, a: Px, b: Px): number {
  return distance(p, pointAt(a, b, Math.min(1, Math.max(0, projection(p, a, b)))));
}

/** A ray starts at `a` and runs through `b` forever. */
export function distanceToRay(p: Px, a: Px, b: Px): number {
  return distance(p, pointAt(a, b, Math.max(0, projection(p, a, b))));
}

/** Where a ray from `a` through `b` leaves the pane. */
export function rayEnd(a: Px, b: Px, size: { width: number; height: number }): Px {
  const dx = b.x - a.x;
  const dy = b.y - a.y;
  if (dx === 0 && dy === 0) return b;
  if (dx === 0) return { x: a.x, y: dy > 0 ? size.height : 0 };
  const edgeX = dx > 0 ? size.width : 0;
  return { x: edgeX, y: a.y + (dy * (edgeX - a.x)) / dx };
}

/** TradingView's retracement levels: 0 sits at the second point, 1 at the first. */
export const FIB_LEVELS = [0, 0.236, 0.382, 0.5, 0.618, 0.786, 1] as const;

export function fibLevelPrices(firstPrice: number, secondPrice: number): { level: number; price: number }[] {
  return FIB_LEVELS.map((level) => ({ level, price: secondPrice + (firstPrice - secondPrice) * level }));
}

/** The ruler's readout between two points. */
export function measureStats(
  from: DrawingPoint,
  to: DrawingPoint
): { change: number; percent: number | null; days: number } {
  const change = to.price - from.price;
  return {
    change,
    percent: from.price === 0 ? null : (change / from.price) * 100,
    days: Math.round(Math.abs(to.time - from.time) / 86400),
  };
}

const between = (v: number, a: number, b: number) => v >= Math.min(a, b) && v <= Math.max(a, b);

/** What a finger at `p` lands on, the points first so a short line's ends stay grabbable. */
export function hitTest(type: DrawingType, points: Px[], p: Px, opts: HitOptions): Hit | null {
  for (let i = points.length - 1; i >= 0; i--) {
    if (distance(p, points[i]) <= opts.handleRadius) return { part: "handle", index: i };
  }
  const [a, b] = points;
  let d: number;
  switch (type) {
    case "horizontal_line":
      d = Math.abs(p.y - a.y);
      break;
    case "vertical_line":
      d = Math.abs(p.x - a.x);
      break;
    case "ray":
      d = distanceToRay(p, a, b);
      break;
    case "rectangle":
      return between(p.x, a.x, b.x) && between(p.y, a.y, b.y) ? { part: "body" } : null;
    case "fib_retracement":
      // Price and pixels are linear on the chart's scale, so the levels interpolate in y too.
      if (!between(p.x, a.x, b.x)) return null;
      d = Math.min(...FIB_LEVELS.map((level) => Math.abs(p.y - (b.y + (a.y - b.y) * level))));
      break;
    default:
      d = distanceToSegment(p, a, b);
  }
  return d <= opts.lineTolerance ? { part: "body" } : null;
}

export function movePoint(drawing: ChartDrawing, index: number, point: DrawingPoint): ChartDrawing {
  return { ...drawing, points: drawing.points.map((p, i) => (i === index ? point : p)) } as ChartDrawing;
}

/**
 * Shifts the whole shape by whole bars and a price. Bars, not seconds, so a
 * moved line still sits on trading days; clamped to the series.
 */
export function translate(
  drawing: ChartDrawing,
  deltaBars: number,
  deltaPrice: number,
  bars: ReadonlyArray<{ time: number }>
): ChartDrawing {
  const last = bars.length - 1;
  const points = drawing.points.map((p) => {
    const index = Math.min(last, Math.max(0, nearestBarIndex(bars, p.time) + deltaBars));
    return { time: bars[index].time, price: p.price + deltaPrice };
  });
  return { ...drawing, points } as ChartDrawing;
}
