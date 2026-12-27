import { MIN_VISIBLE_BARS, pinchRanges, type PinchStart } from "@/lib/chart-drawings/pinch";

// A 400 × 300 pane showing bars 0–40 and prices 100–400.
const pane = { width: 400, height: 300 };
const start: PinchStart = {
  logical: { from: 0, to: 40 },
  price: { from: 100, to: 400 },
  mid: { x: 200, y: 150 },
  distance: 100,
};

describe("pinchRanges", () => {
  it("leaves both ranges alone while the fingers stay put", () => {
    expect(pinchRanges(start, { mid: start.mid, distance: 100 }, pane)).toEqual({
      logical: { from: 0, to: 40 },
      price: { from: 100, to: 400 },
    });
  });

  it("pans the time scale with the fingers: dragged 100px right shows bars 10 earlier", () => {
    const { logical } = pinchRanges(start, { mid: { x: 300, y: 150 }, distance: 100 }, pane);
    expect(logical).toEqual({ from: -10, to: 30 });
  });

  it("zooms around the fingers: spreading them 2× halves the span and keeps the bar under them", () => {
    const { logical } = pinchRanges(start, { mid: { x: 100, y: 150 }, distance: 200 }, pane);
    expect(logical.to - logical.from).toBe(20);
    // Bar 20 sat under the midpoint at x = 200; now the midpoint is at x = 100, a quarter in.
    expect(logical.from + (100 / 400) * 20).toBe(20);
  });

  it("pans the price scale with the fingers: dragged down shows higher prices", () => {
    const { price } = pinchRanges(start, { mid: { x: 200, y: 180 }, distance: 100 }, pane);
    expect(price).toEqual({ from: 130, to: 430 });
  });

  it("never zooms in past a handful of bars", () => {
    const { logical } = pinchRanges(start, { mid: start.mid, distance: 10_000 }, pane);
    expect(logical.to - logical.from).toBe(MIN_VISIBLE_BARS);
  });
});
