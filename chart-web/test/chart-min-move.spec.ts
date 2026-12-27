import { chartMinMove } from "@/lib/chart-min-move";

describe("chartMinMove", () => {
  it("uses cent granularity for ordinary prices", () => {
    expect(chartMinMove([100, 250.5, 98.25])).toBe(0.01);
  });

  it("falls back to cent granularity for an empty series", () => {
    expect(chartMinMove([])).toBe(0.01);
  });

  it("keeps four significant digits for micro-cap coin prices", () => {
    expect(chartMinMove([0.0000012, 0.0000031])).toBe(1e-9);
  });

  it("goes finer than a cent for sub-dollar prices", () => {
    expect(chartMinMove([0.5, 0.7])).toBe(1e-4);
  });

  it("ignores zero, negative, and non-finite values", () => {
    expect(chartMinMove([NaN, 0, -5, Infinity, 100])).toBe(0.01);
  });

  it("clamps absurdly small values to a floor", () => {
    expect(chartMinMove([1e-20])).toBe(1e-12);
  });
});
