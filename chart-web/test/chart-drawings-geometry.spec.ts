import {
  distanceToRay,
  distanceToSegment,
  hitTest,
  movePoint,
  rayEnd,
  translate,
} from "@/lib/chart-drawings/geometry";
import type { ChartDrawing } from "@/lib/chart-drawings/types";

const style = { color: "blue", line_style: "solid", width: 1 } as const;
const drawing = (type: ChartDrawing["type"], points: ChartDrawing["points"]): ChartDrawing =>
  ({ id: "d", type, points, style, locked: false }) as ChartDrawing;

const opts = { handleRadius: 22, lineTolerance: 12 };

describe("distances", () => {
  it("measures to the nearest point of a segment, clamped to its ends", () => {
    expect(distanceToSegment({ x: 5, y: 3 }, { x: 0, y: 0 }, { x: 10, y: 0 })).toBe(3);
    expect(distanceToSegment({ x: 14, y: 3 }, { x: 0, y: 0 }, { x: 10, y: 0 })).toBe(5);
  });

  it("measures to a ray, which only ends at its start", () => {
    expect(distanceToRay({ x: 50, y: 3 }, { x: 0, y: 0 }, { x: 10, y: 0 })).toBe(3);
    expect(distanceToRay({ x: -4, y: 3 }, { x: 0, y: 0 }, { x: 10, y: 0 })).toBe(5);
  });
});

describe("rayEnd", () => {
  it("extends the ray from its start through its second point to the pane's edge", () => {
    expect(rayEnd({ x: 0, y: 100 }, { x: 10, y: 90 }, { width: 200, height: 300 })).toEqual({ x: 200, y: -100 });
    expect(rayEnd({ x: 100, y: 100 }, { x: 90, y: 100 }, { width: 200, height: 300 })).toEqual({ x: 0, y: 100 });
  });

  it("runs a vertical ray to the top or bottom edge", () => {
    expect(rayEnd({ x: 50, y: 100 }, { x: 50, y: 150 }, { width: 200, height: 300 })).toEqual({ x: 50, y: 300 });
  });
});

describe("hitTest", () => {
  const segment = [
    { x: 0, y: 0 },
    { x: 100, y: 0 },
  ];

  it("prefers a handle over the line", () => {
    expect(hitTest("trend_line", segment, { x: 98, y: 4 }, opts)).toEqual({ part: "handle", index: 1 });
  });

  it("hits a trend line along its length but not past its ends", () => {
    expect(hitTest("trend_line", segment, { x: 50, y: 8 }, opts)).toEqual({ part: "body" });
    expect(hitTest("trend_line", segment, { x: 160, y: 0 }, opts)).toBeNull();
  });

  it("hits a ray past its second point", () => {
    expect(hitTest("ray", segment, { x: 160, y: 5 }, opts)).toEqual({ part: "body" });
  });

  it("hits a horizontal line anywhere across the pane, and a vertical one anywhere down it", () => {
    expect(hitTest("horizontal_line", [{ x: 40, y: 50 }], { x: 300, y: 58 }, opts)).toEqual({ part: "body" });
    expect(hitTest("vertical_line", [{ x: 40, y: 50 }], { x: 46, y: 400 }, opts)).toEqual({ part: "body" });
    expect(hitTest("horizontal_line", [{ x: 40, y: 50 }], { x: 300, y: 80 }, opts)).toBeNull();
  });
});

describe("moving", () => {
  const bars = [100, 200, 300, 400, 500].map((time) => ({ time }));

  it("moves one point", () => {
    const line = drawing("trend_line", [
      { time: 100, price: 1 },
      { time: 300, price: 3 },
    ]);
    expect(movePoint(line, 1, { time: 500, price: 9 }).points).toEqual([
      { time: 100, price: 1 },
      { time: 500, price: 9 },
    ]);
  });

  it("shifts every point by whole bars and a price, clamped to the series", () => {
    const line = drawing("trend_line", [
      { time: 100, price: 1 },
      { time: 400, price: 4 },
    ]);
    expect(translate(line, 2, 0.5, bars).points).toEqual([
      { time: 300, price: 1.5 },
      { time: 500, price: 4.5 },
    ]);
  });
});
