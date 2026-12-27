const mockDrawShapes = jest.fn();
jest.mock("@/lib/chart-drawings/render", () => ({ drawShapes: (...args: unknown[]) => mockDrawShapes(...args) }));

import { DrawingsPrimitive } from "@/components/shared/charts/drawings-primitive";
import type { ChartDrawing } from "@/lib/chart-drawings/types";

const bars = [100, 200, 300, 400].map((time, i) => ({ time, value: 10 + i }));
const style = { color: "blue", line_style: "solid", width: 1 } as const;
const empty = { drawings: [], selectedId: null, draft: null, measure: null, crosshair: null };

const horizontal: ChartDrawing = { id: "h", type: "horizontal_line", points: [{ time: 200, price: 50 }], style, locked: false };
const vertical: ChartDrawing = { id: "v", type: "vertical_line", points: [{ time: 300, price: 0 }], style, locked: false };
const trend: ChartDrawing = {
  id: "t",
  type: "trend_line",
  points: [
    { time: 100, price: 20 },
    { time: 400, price: 80 },
  ],
  style: { color: "red", line_style: "dashed", width: 2 },
  locked: false,
};

/** A chart whose bar i sits at x = 10·i and whose price p sits at y = 300 − p. */
function attach(primitive: DrawingsPrimitive) {
  const requestUpdate = jest.fn();
  primitive.attached({
    chart: { timeScale: () => ({ logicalToCoordinate: (i: number) => i * 10 }) },
    series: { priceToCoordinate: (p: number) => 300 - p, priceFormatter: () => ({ format: (p: number) => `$${p}` }) },
    requestUpdate,
  } as never);
  return requestUpdate;
}

function newPrimitive() {
  return new DrawingsPrimitive({
    bars,
    color: (token) => `color(${token})`,
    formatTime: (time) => `day ${time}`,
    measureLabel: ({ change, percent, days }, format) => `${format(change)} ${percent}% ${days}d`,
  });
}

describe("DrawingsPrimitive", () => {
  beforeEach(() => mockDrawShapes.mockReset());

  it("projects each drawing onto the pane and draws it in its token colour", () => {
    const primitive = newPrimitive();
    const requestUpdate = attach(primitive);
    primitive.setState({ drawings: [trend], selectedId: "t", draft: null, measure: null, crosshair: null });
    expect(requestUpdate).toHaveBeenCalled();

    const target = {
      useMediaCoordinateSpace: (fn: (scope: unknown) => void) =>
        fn({ context: "ctx", mediaSize: { width: 500, height: 300 } }),
    };
    primitive.paneViews()[0].renderer()!.draw(target as never);

    expect(mockDrawShapes).toHaveBeenCalledWith(
      "ctx",
      [
        {
          type: "trend_line",
          points: [
            { x: 0, y: 280 },
            { x: 30, y: 220 },
          ],
          color: "color(--negative)",
          lineStyle: "dashed",
          width: 2,
          selected: true,
        },
      ],
      { width: 500, height: 300 },
      "color(--background)"
    );
  });

  it("draws the in-progress draft in place of the drawing it edits", () => {
    const primitive = newPrimitive();
    attach(primitive);
    const moved = { ...horizontal, points: [{ time: 200, price: 70 }] };
    primitive.setState({ drawings: [horizontal], selectedId: null, draft: moved, measure: null, crosshair: null });
    const target = { useMediaCoordinateSpace: (fn: (scope: unknown) => void) => fn({ context: "ctx", mediaSize: {} }) };
    primitive.paneViews()[0].renderer()!.draw(target as never);
    const shapes = mockDrawShapes.mock.calls[0][1] as { points: { y: number }[] }[];
    expect(shapes).toHaveLength(1);
    expect(shapes[0].points[0].y).toBe(230);
  });

  it("labels a horizontal line's price on the price axis and a vertical line's date on the time axis", () => {
    const primitive = newPrimitive();
    attach(primitive);
    primitive.setState({ drawings: [horizontal, vertical, trend], selectedId: null, draft: null, measure: null, crosshair: null });

    const [price] = primitive.priceAxisViews();
    expect(primitive.priceAxisViews()).toHaveLength(1);
    expect(price.coordinate()).toBe(250);
    expect(price.text()).toBe("$50");
    expect(price.backColor()).toBe("color(--accent-blue)");

    const [time] = primitive.timeAxisViews();
    expect(primitive.timeAxisViews()).toHaveLength(1);
    expect(time.coordinate()).toBe(20);
    expect(time.text()).toBe("day 300");
  });

  it("gives back each drawing's pixel points for hit-testing", () => {
    const primitive = newPrimitive();
    attach(primitive);
    expect(primitive.toPixels(trend)).toEqual([
      { x: 0, y: 280 },
      { x: 30, y: 220 },
    ]);
  });

  const drawn = (primitive: DrawingsPrimitive) => {
    mockDrawShapes.mockReset();
    const target = { useMediaCoordinateSpace: (fn: (scope: unknown) => void) => fn({ context: "ctx", mediaSize: {} }) };
    primitive.paneViews()[0].renderer()!.draw(target as never);
    return mockDrawShapes.mock.calls[0][1] as Record<string, unknown>[];
  };

  it("works out each Fibonacci level's place and label", () => {
    const primitive = newPrimitive();
    attach(primitive);
    const fib: ChartDrawing = { ...trend, id: "f", type: "fib_retracement", style };
    primitive.setState({ drawings: [fib], selectedId: null, draft: null, measure: null, crosshair: null });
    const [shape] = drawn(primitive) as { levels: { y: number; label: string }[] }[];
    expect(shape.levels[0]).toEqual({ y: 220, label: "0 ($80)" });
    expect(shape.levels[3]).toEqual({ y: 250, label: "0.5 ($50)" });
    expect(shape.levels[6]).toEqual({ y: 280, label: "1 ($20)" });
  });

  it("tints a rectangle in its own colour", () => {
    const primitive = newPrimitive();
    attach(primitive);
    const rect: ChartDrawing = { ...trend, id: "r", type: "rectangle", style };
    primitive.setState({ drawings: [rect], selectedId: null, draft: null, measure: null, crosshair: null });
    const [shape] = drawn(primitive);
    expect(shape.fill).toBe("color(--accent-blue)");
  });

  it("draws the placement crosshair on top of everything and labels its price and date on the axes", () => {
    const primitive = newPrimitive();
    attach(primitive);
    primitive.setState({ ...empty, drawings: [trend], crosshair: { time: 300, price: 40 } });
    const shapes = drawn(primitive);
    expect(shapes[shapes.length - 1]).toMatchObject({
      type: "crosshair",
      points: [{ x: 20, y: 260 }],
      color: "color(--ft-2)",
      lineStyle: "dashed",
      selected: false,
    });

    const [price] = primitive.priceAxisViews();
    expect(price.coordinate()).toBe(260);
    expect(price.text()).toBe("$40");
    expect(price.backColor()).toBe("color(--background-tertiary)");
    expect(price.textColor()).toBe("color(--ft-1)");
    const [time] = primitive.timeAxisViews();
    expect(time.coordinate()).toBe(20);
    expect(time.text()).toBe("day 300");
  });

  it("has no crosshair or crosshair labels while none is set", () => {
    const primitive = newPrimitive();
    attach(primitive);
    primitive.setState({ ...empty, drawings: [trend] });
    expect(drawn(primitive).some((s) => s.type === "crosshair")).toBe(false);
    expect(primitive.priceAxisViews()).toHaveLength(0);
    expect(primitive.timeAxisViews()).toHaveLength(0);
  });

  it("draws the ruler with its readout, green when the price rose", () => {
    const primitive = newPrimitive();
    attach(primitive);
    primitive.setState({
      drawings: [],
      selectedId: null,
      draft: null,
      measure: [
        { time: 100, price: 20 },
        { time: 100 + 14 * 86400, price: 25 },
      ],
      crosshair: null,
    });
    const [shape] = drawn(primitive);
    expect(shape).toMatchObject({ type: "measure", color: "color(--positive)", label: "$5 25% 14d" });
  });
});
