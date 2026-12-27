import { FIB_LEVELS, fibLevelPrices, hitTest, measureStats } from "@/lib/chart-drawings/geometry";

const opts = { handleRadius: 22, lineTolerance: 12 };

describe("Fibonacci retracement", () => {
  it("has TradingView's levels, 0 at the second point and 1 at the first", () => {
    expect(FIB_LEVELS).toEqual([0, 0.236, 0.382, 0.5, 0.618, 0.786, 1]);
    const prices = fibLevelPrices(100, 200);
    expect(prices[0]).toEqual({ level: 0, price: 200 });
    expect(prices[3]).toEqual({ level: 0.5, price: 150 });
    expect(prices[6]).toEqual({ level: 1, price: 100 });
    expect(prices[4].price).toBeCloseTo(138.2);
  });

  it("is hit on any level line between its two dates, not beyond them", () => {
    // From (0, 300) to (200, 100): level 0.5 sits at y = 200.
    const points = [
      { x: 0, y: 300 },
      { x: 200, y: 100 },
    ];
    expect(hitTest("fib_retracement", points, { x: 120, y: 205 }, opts)).toEqual({ part: "body" });
    expect(hitTest("fib_retracement", points, { x: 260, y: 200 }, opts)).toBeNull();
    expect(hitTest("fib_retracement", points, { x: 120, y: 160 }, opts)).toBeNull();
  });
});

describe("rectangle", () => {
  const points = [
    { x: 50, y: 50 },
    { x: 150, y: 120 },
  ];

  it("is hit anywhere inside, and by its corners", () => {
    expect(hitTest("rectangle", points, { x: 100, y: 90 }, opts)).toEqual({ part: "body" });
    expect(hitTest("rectangle", points, { x: 148, y: 118 }, opts)).toEqual({ part: "handle", index: 1 });
    expect(hitTest("rectangle", points, { x: 220, y: 90 }, opts)).toBeNull();
  });
});

describe("measureStats", () => {
  it("measures the price change, its percent and the days between two points", () => {
    const day = 86400;
    expect(
      measureStats(
        { time: 10 * day, price: 80 },
        { time: 24 * day, price: 100 }
      )
    ).toEqual({ change: 20, percent: 25, days: 14 });
  });

  it("has no percent from a zero price", () => {
    expect(measureStats({ time: 0, price: 0 }, { time: 86400, price: 5 })).toEqual({ change: 5, percent: null, days: 1 });
  });
});
