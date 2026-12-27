import { freePoint, nearestBarIndex, snapToBar } from "@/lib/chart-drawings/snap";

const bars = [
  { time: 100, value: 10 },
  { time: 200, value: 20 },
  { time: 300, value: 30 },
  { time: 400, value: 40 },
];

describe("nearestBarIndex", () => {
  it("finds the bar at or nearest to a time", () => {
    expect(nearestBarIndex(bars, 200)).toBe(1);
    expect(nearestBarIndex(bars, 240)).toBe(1);
    expect(nearestBarIndex(bars, 260)).toBe(2);
  });

  it("clamps to the first and last bar", () => {
    expect(nearestBarIndex(bars, 0)).toBe(0);
    expect(nearestBarIndex(bars, 9999)).toBe(3);
  });
});

describe("snapToBar", () => {
  it("lands on the nearest bar's time and close", () => {
    expect(snapToBar(bars, 1.4, 0)).toEqual({ time: 200, price: 20 });
    expect(snapToBar(bars, 1.6, 0)).toEqual({ time: 300, price: 30 });
  });

  it("clamps a position off either end of the series", () => {
    expect(snapToBar(bars, -3, 0)).toEqual({ time: 100, price: 10 });
    expect(snapToBar(bars, 12, 0)).toEqual({ time: 400, price: 40 });
  });
});

describe("snapToBar past the last close", () => {
  it("keeps the price under the finger on a future bar, which has no close", () => {
    const withFuture = [...bars, { time: 500 }, { time: 600 }];
    expect(snapToBar(withFuture, 4.8, 33.5)).toEqual({ time: 600, price: 33.5 });
  });
});

describe("freePoint", () => {
  it("keeps the price under the finger, on the nearest bar's date", () => {
    expect(freePoint(bars, 1.6, 27.25)).toEqual({ time: 300, price: 27.25 });
    expect(freePoint(bars, -2, 5)).toEqual({ time: 100, price: 5 });
  });
});
