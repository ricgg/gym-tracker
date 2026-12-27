/**
 * @jest-environment jsdom
 */
import { act, renderHook } from "@testing-library/react";

const mockSetState = jest.fn();
let mockPixels: (d: { points: { time: number; price: number }[] }) => { x: number; y: number }[];
jest.mock("@/components/shared/charts/drawings-primitive", () => ({
  DrawingsPrimitive: jest.fn().mockImplementation(() => ({
    setState: mockSetState,
    toPixels: (d: { points: { time: number; price: number }[] }) => mockPixels(d),
  })),
}));
jest.mock("@/components/shared/charts/price-history", () => ({
  INTERACTIVE_SCROLL: { scroll: true },
  INTERACTIVE_SCALE: { scale: true },
  HIDDEN_CROSSHAIR: 2,
}));

import { useChartDrawing } from "@/hooks/use-chart-drawing";
import { pinchRanges } from "@/lib/chart-drawings/pinch";
import type { ChartDrawing } from "@/lib/chart-drawings/types";

// Bar i sits at x = 10·i, price p at y = 300 − p. The pane is 400 × 300.
const bars = Array.from({ length: 40 }, (_, i) => ({ time: 1000 + i * 100, value: 100 + i }));
const timeX = (time: number) => ((time - 1000) / 100) * 10;

function fakeApi() {
  const element = document.createElement("div");
  element.getBoundingClientRect = () => ({ left: 0, top: 0, width: 460, height: 330 }) as DOMRect;
  const view = { barOffset: 0, onRange: null as (() => void) | null };
  const timeScale = {
    coordinateToLogical: (x: number) => x / 10 + view.barOffset,
    width: () => 400,
    getVisibleLogicalRange: () => ({ from: 0, to: 40 }),
    setVisibleLogicalRange: jest.fn(),
    subscribeVisibleLogicalRangeChange: jest.fn((handler: () => void) => {
      view.onRange = handler;
    }),
    unsubscribeVisibleLogicalRangeChange: jest.fn(),
  };
  const priceScale = { getVisibleRange: () => ({ from: 0, to: 300 }), setVisibleRange: jest.fn() };
  const chart = {
    applyOptions: jest.fn(),
    options: () => ({ crosshair: { mode: 1 } }),
    timeScale: () => timeScale,
    paneSize: () => ({ width: 400, height: 300 }),
  };
  const series = {
    attachPrimitive: jest.fn(),
    detachPrimitive: jest.fn(),
    coordinateToPrice: (y: number) => 300 - y,
    priceScale: () => priceScale,
  };
  const life = { removed: false };
  const isRemoved = () => life.removed;
  return { chart, series, element, bars, timeScale, priceScale, view, life, isRemoved } as never as {
    chart: typeof chart;
    series: typeof series;
    element: HTMLDivElement;
    bars: typeof bars;
    timeScale: typeof timeScale;
    priceScale: typeof priceScale;
    view: typeof view;
    life: typeof life;
    isRemoved: typeof isRemoved;
  };
}

interface PointerInit {
  pointerType?: string;
  pointerId?: number;
}

function pointer(target: EventTarget, type: string, x: number, y: number, over: PointerInit = {}) {
  const init = { pointerType: "mouse", pointerId: 1, ...over };
  act(() => {
    // jsdom has no PointerEvent: a MouseEvent carries the pointer fields the hook reads.
    const event = new MouseEvent(type, { clientX: x, clientY: y, bubbles: true });
    for (const [key, value] of Object.entries(init)) Object.defineProperty(event, key, { value });
    target.dispatchEvent(event);
  });
}
const tap = (api: { element: HTMLElement }, x: number, y: number) => {
  pointer(api.element, "pointerdown", x, y);
  pointer(window, "pointerup", x, y);
};

const finger = (pointerId = 1): PointerInit => ({ pointerType: "touch", pointerId });
const touchTap = (api: { element: HTMLElement }, x: number, y: number) => {
  pointer(api.element, "pointerdown", x, y, finger());
  pointer(window, "pointerup", x, y, finger());
};
const touchDrag = (api: { element: HTMLElement }, from: [number, number], to: [number, number]) => {
  pointer(api.element, "pointerdown", ...from, finger());
  pointer(window, "pointermove", ...to, finger());
  pointer(window, "pointerup", ...to, finger());
};

/** The layer state the hook pushed last. */
const lastState = () => mockSetState.mock.calls.at(-1)![0] as Record<string, unknown>;

const ARMED = {
  handleScroll: { mouseWheel: true, pressedMouseMove: false, horzTouchDrag: false, vertTouchDrag: false },
  handleScale: { mouseWheel: true, pinch: false, axisPressedMouseMove: true, axisDoubleClickReset: true },
};
const UNLOCKED = { handleScroll: { scroll: true }, handleScale: { scale: true } };

const style = { color: "blue", line_style: "solid", width: 1 } as const;

type DrawingOptions = Parameters<typeof useChartDrawing>[0];

function setup(over: Partial<Omit<DrawingOptions, "onCommit" | "onSelect" | "onToolDone">> = {}) {
  const api = fakeApi();
  const props = {
    api: api as never,
    drawings: [] as ChartDrawing[],
    selectedId: null as string | null,
    tool: null as DrawingOptions["tool"],
    newStyle: style,
    formatTime: String,
    measureLabel: () => "",
    magnet: true,
    onCommit: jest.fn(),
    onSelect: jest.fn(),
    onToolDone: jest.fn(),
    ...over,
  };
  const hook = renderHook((p: typeof props) => useChartDrawing(p), { initialProps: props });
  return { api, props, hook };
}

describe("useChartDrawing", () => {
  beforeEach(() => {
    mockSetState.mockReset();
    mockPixels = (d) => d.points.map((p) => ({ x: timeX(p.time), y: 300 - p.price }));
  });

  it("attaches the drawing layer to the series and detaches it on unmount", () => {
    const { api, hook } = setup();
    expect(api.series.attachPrimitive).toHaveBeenCalledTimes(1);
    hook.unmount();
    expect(api.series.detachPrimitive).toHaveBeenCalledTimes(1);
  });

  // The chart is rebuilt when its colour flips (a range that fell instead of rose); the old one is
  // removed before this hook hears of it, and touching it then schedules a redraw that throws.
  it("leaves a chart that was removed under it alone", () => {
    const { api, props, hook } = setup({ tool: "trend_line" });
    const appliedBefore = api.chart.applyOptions.mock.calls.length;
    const pushedBefore = mockSetState.mock.calls.length;
    api.life.removed = true;

    hook.rerender({ ...props, tool: "trend_line", api: null as never });

    expect(api.series.detachPrimitive).not.toHaveBeenCalled();
    expect(api.chart.applyOptions).toHaveBeenCalledTimes(appliedBefore);
    expect(mockSetState).toHaveBeenCalledTimes(pushedBefore);
  });

  it("stops one-finger panning while a tool is armed, keeps the mouse wheel, and gives it all back after", () => {
    const { api, props, hook } = setup();
    hook.rerender({ ...props, tool: "trend_line" });
    expect(api.chart.applyOptions).toHaveBeenLastCalledWith({ ...ARMED, crosshair: { mode: 2 } });
    hook.rerender({ ...props, tool: null });
    expect(api.chart.applyOptions).toHaveBeenLastCalledWith({ ...UNLOCKED, crosshair: { mode: 1 } });
  });

  it("shows its own crosshair in the middle of the pane while a tool is armed, and takes it away after", () => {
    const { props, hook } = setup();
    expect(lastState().crosshair).toBeNull();
    hook.rerender({ ...props, tool: "trend_line" });
    // The centre (200, 150) is bar 20, whose close the magnet takes.
    expect(lastState().crosshair).toEqual({ time: 3000, price: 120 });
    hook.rerender({ ...props, tool: null });
    expect(lastState().crosshair).toBeNull();
  });

  it("moves the crosshair by as far as a finger drags, wherever the finger lands", () => {
    const { api, props } = setup({ tool: "trend_line", magnet: false });
    touchDrag(api, [50, 250], [80, 230]);
    expect(lastState().crosshair).toEqual({ time: 3300, price: 170 });
    expect(props.onCommit).not.toHaveBeenCalled();
  });

  it("places a point at the crosshair, not under the finger that taps", () => {
    const { api, props } = setup({ tool: "horizontal_line" });
    touchTap(api, 50, 250);
    const [drawings] = props.onCommit.mock.calls[0] as [ChartDrawing[]];
    expect(drawings[0].points).toEqual([{ time: 3000, price: 120 }]);
    expect(props.onToolDone).toHaveBeenCalledWith(drawings[0]);
  });

  it("draws a trend line by aiming and tapping twice, stretching it to the crosshair in between", () => {
    const { api, props, hook } = setup({ tool: "trend_line" });
    expect(hook.result.current.placedPoints).toBe(0);
    touchDrag(api, [100, 100], [50, 100]);
    touchTap(api, 300, 250);
    expect(hook.result.current.placedPoints).toBe(1);
    expect(lastState().draft).toMatchObject({ points: [{ time: 2500, price: 115 }, { time: 2500, price: 115 }] });

    pointer(api.element, "pointerdown", 100, 100, finger());
    pointer(window, "pointermove", 150, 80, finger());
    expect(lastState().draft).toMatchObject({ points: [{ time: 2500, price: 115 }, { time: 3000, price: 120 }] });
    pointer(window, "pointerup", 150, 80, finger());
    expect(props.onCommit).not.toHaveBeenCalled();

    touchTap(api, 10, 10);
    const [drawings] = props.onCommit.mock.calls[0] as [ChartDrawing[]];
    expect(drawings[0]).toMatchObject({
      type: "trend_line",
      points: [
        { time: 2500, price: 115 },
        { time: 3000, price: 120 },
      ],
    });
    expect(hook.result.current.placedPoints).toBe(0);
  });

  it("keeps the crosshair inside the pane", () => {
    const { api } = setup({ tool: "horizontal_line", magnet: false });
    touchDrag(api, [10, 10], [390, 290]);
    expect(lastState().crosshair).toEqual({ time: 4900, price: 0 });
  });

  it("with a mouse, the crosshair follows the pointer and a click places the point there", () => {
    const { api, props } = setup({ tool: "horizontal_line" });
    pointer(window, "pointermove", 52, 120);
    expect(lastState().crosshair).toEqual({ time: 1500, price: 105 });
    tap(api, 52, 120);
    const [drawings] = props.onCommit.mock.calls[0] as [ChartDrawing[]];
    expect(drawings[0].points).toEqual([{ time: 1500, price: 105 }]);
  });

  it("pans and zooms with two fingers, leaving the crosshair where it was before they landed", () => {
    const { api, props } = setup({ tool: "horizontal_line" });
    pointer(api.element, "pointerdown", 100, 100, finger(1));
    pointer(window, "pointermove", 130, 100, finger(1));
    pointer(api.element, "pointerdown", 330, 100, finger(2));
    expect(lastState().crosshair).toEqual({ time: 3000, price: 120 });

    pointer(window, "pointermove", 30, 100, finger(1));
    const expected = pinchRanges(
      { logical: { from: 0, to: 40 }, price: { from: 0, to: 300 }, mid: { x: 230, y: 100 }, distance: 200 },
      { mid: { x: 180, y: 100 }, distance: 300 },
      { width: 400, height: 300 }
    );
    expect(api.timeScale.setVisibleLogicalRange).toHaveBeenLastCalledWith(expected.logical);
    expect(api.priceScale.setVisibleRange).toHaveBeenLastCalledWith(expected.price);
    expect(lastState().crosshair).toEqual({ time: 3000, price: 120 });

    pointer(window, "pointerup", 30, 100, finger(1));
    pointer(window, "pointerup", 330, 100, finger(2));
    expect(props.onCommit).not.toHaveBeenCalled();

    touchTap(api, 50, 50);
    const [drawings] = props.onCommit.mock.calls[0] as [ChartDrawing[]];
    expect(drawings[0].points).toEqual([{ time: 3000, price: 120 }]);
  });

  it("keeps the crosshair at its place on screen when the chart scrolls under it", () => {
    const { api, props, hook } = setup({ tool: "horizontal_line" });
    api.view.barOffset = 5;
    act(() => api.view.onRange!());
    expect(lastState().crosshair).toEqual({ time: 3500, price: 125 });
    hook.rerender({ ...props, tool: null });
    expect(api.timeScale.unsubscribeVisibleLogicalRangeChange).toHaveBeenCalledWith(api.view.onRange);
  });

  it("places a horizontal line with one tap, snapped to the nearest close", () => {
    const { api, props } = setup({ tool: "horizontal_line" });
    tap(api, 52, 120);
    const [drawings] = props.onCommit.mock.calls[0] as [ChartDrawing[]];
    expect(drawings).toHaveLength(1);
    expect(drawings[0]).toMatchObject({ type: "horizontal_line", points: [{ time: 1500, price: 105 }], style });
    expect(props.onToolDone).toHaveBeenCalledWith(drawings[0]);
  });

  it("places a trend line with two clicks, showing the first point in between", () => {
    const { api, props } = setup({ tool: "trend_line" });
    tap(api, 20, 100);
    expect(props.onCommit).not.toHaveBeenCalled();
    expect(mockSetState).toHaveBeenLastCalledWith(
      expect.objectContaining({ draft: expect.objectContaining({ points: [{ time: 1200, price: 102 }, { time: 1200, price: 102 }] }) })
    );

    tap(api, 90, 100);
    const [drawings] = props.onCommit.mock.calls[0] as [ChartDrawing[]];
    expect(drawings[0]).toMatchObject({
      type: "trend_line",
      points: [
        { time: 1200, price: 102 },
        { time: 1900, price: 109 },
      ],
    });
  });

  it("ignores taps on the axes", () => {
    const { api, props } = setup({ tool: "horizontal_line" });
    tap(api, 430, 100);
    tap(api, 100, 315);
    expect(props.onCommit).not.toHaveBeenCalled();
  });

  const line: ChartDrawing = {
    id: "t",
    type: "trend_line",
    points: [
      { time: 1000, price: 200 },
      { time: 2000, price: 200 },
    ],
    style,
    locked: false,
  };

  it("selects the drawing under a tap, and clears the selection on empty space", () => {
    const { api, props } = setup({ drawings: [line] });
    tap(api, 50, 104);
    expect(props.onSelect).toHaveBeenLastCalledWith("t");
    tap(api, 50, 200);
    expect(props.onSelect).toHaveBeenLastCalledWith(null);
  });

  it("needs a mouse closer to a line than a finger to select it", () => {
    const { api, props } = setup({ drawings: [line] });
    tap(api, 50, 112);
    expect(props.onSelect).toHaveBeenLastCalledWith(null);
    touchTap(api, 50, 112);
    expect(props.onSelect).toHaveBeenLastCalledWith("t");
  });

  it("selects a line with a mouse a few pixels away", () => {
    const { api, props } = setup({ drawings: [line] });
    tap(api, 50, 96);
    expect(props.onSelect).toHaveBeenLastCalledWith("t");
  });

  it("grabs a handle only within a mouse's reach of it", () => {
    const { api, props } = setup({ drawings: [line], selectedId: "t" });
    // 15px off the line's end: a finger would grab it, a mouse misses.
    pointer(api.element, "pointerdown", 115, 100);
    expect(api.chart.applyOptions).not.toHaveBeenCalledWith({ handleScroll: false, handleScale: false });
    pointer(window, "pointerup", 115, 100);
    expect(props.onCommit).not.toHaveBeenCalled();
  });

  it("shows a mouse what it can pick, and what it can drag", () => {
    const { api, hook, props } = setup({ drawings: [line, { ...line, id: "l", locked: true, points: [{ time: 1000, price: 150 }, { time: 2000, price: 150 }] }] });
    pointer(window, "pointermove", 50, 102);
    expect(api.element.style.cursor).toBe("pointer");
    pointer(window, "pointermove", 50, 200);
    expect(api.element.style.cursor).toBe("");

    hook.rerender({ ...props, selectedId: "t" });
    pointer(window, "pointermove", 50, 102);
    expect(api.element.style.cursor).toBe("grab");
    // A locked drawing can be picked, not moved.
    hook.rerender({ ...props, selectedId: "l" });
    pointer(window, "pointermove", 50, 150);
    expect(api.element.style.cursor).toBe("pointer");
  });

  it("leaves the cursor alone for a finger, and resets it when a tool is armed", () => {
    const { api, hook, props } = setup({ drawings: [line] });
    pointer(window, "pointermove", 50, 102, finger());
    expect(api.element.style.cursor).toBe("");
    pointer(window, "pointermove", 50, 102);
    hook.rerender({ ...props, tool: "horizontal_line" });
    expect(api.element.style.cursor).toBe("");
  });

  it("drags a selected drawing's handle to another close, without panning meanwhile", () => {
    const { api, props } = setup({ drawings: [line], selectedId: "t" });
    pointer(api.element, "pointerdown", 100, 100);
    expect(api.chart.applyOptions).toHaveBeenLastCalledWith({ handleScroll: false, handleScale: false });
    pointer(window, "pointermove", 150, 60);
    pointer(window, "pointerup", 150, 60);
    const [drawings] = props.onCommit.mock.calls[0] as [ChartDrawing[]];
    expect(drawings[0].points).toEqual([
      { time: 1000, price: 200 },
      { time: 2500, price: 115 },
    ]);
    expect(api.chart.applyOptions).toHaveBeenLastCalledWith({ handleScroll: { scroll: true }, handleScale: { scale: true } });
  });

  it("drags a selected drawing's body by whole bars and a price", () => {
    const { api, props } = setup({ drawings: [line], selectedId: "t" });
    pointer(api.element, "pointerdown", 50, 100);
    pointer(window, "pointermove", 80, 90);
    pointer(window, "pointerup", 80, 90);
    const [drawings] = props.onCommit.mock.calls[0] as [ChartDrawing[]];
    expect(drawings[0].points).toEqual([
      { time: 1300, price: 210 },
      { time: 2300, price: 210 },
    ]);
  });

  it("leaves a locked drawing where it is and lets the chart pan", () => {
    const { api, props } = setup({ drawings: [{ ...line, locked: true }], selectedId: "t" });
    pointer(api.element, "pointerdown", 50, 100);
    pointer(window, "pointermove", 80, 90);
    pointer(window, "pointerup", 80, 90);
    expect(props.onCommit).not.toHaveBeenCalled();
    expect(api.chart.applyOptions).not.toHaveBeenCalledWith({ handleScroll: false, handleScale: false });
  });

  it("measures between two taps without saving anything, and the next tap puts the ruler away", () => {
    const { api, props, hook } = setup({ tool: "measure", drawings: [line] });
    tap(api, 20, 100);
    tap(api, 90, 100);
    expect(props.onCommit).not.toHaveBeenCalled();
    expect(props.onToolDone).toHaveBeenCalledWith(null);
    expect(mockSetState).toHaveBeenLastCalledWith(
      expect.objectContaining({
        measure: [
          { time: 1200, price: 102 },
          { time: 1900, price: 109 },
        ],
      })
    );

    hook.rerender({ ...props, tool: null });
    expect(mockSetState).toHaveBeenLastCalledWith(expect.objectContaining({ measure: expect.any(Array) }));
    tap(api, 50, 104);
    expect(mockSetState).toHaveBeenLastCalledWith(expect.objectContaining({ measure: null }));
    expect(props.onSelect).not.toHaveBeenCalled();
  });

  it("with the magnet off, places a point at the price under the finger", () => {
    const { api, props } = setup({ tool: "horizontal_line", magnet: false });
    tap(api, 52, 120);
    const [drawings] = props.onCommit.mock.calls[0] as [ChartDrawing[]];
    expect(drawings[0].points).toEqual([{ time: 1500, price: 180 }]);
  });

  it("with the magnet off, drags a handle to the price under the finger", () => {
    const { api, props } = setup({ drawings: [line], selectedId: "t", magnet: false });
    pointer(api.element, "pointerdown", 100, 100);
    pointer(window, "pointermove", 150, 60);
    pointer(window, "pointerup", 150, 60);
    const [drawings] = props.onCommit.mock.calls[0] as [ChartDrawing[]];
    expect(drawings[0].points[1]).toEqual({ time: 2500, price: 240 });
  });

  it("places a point among the future bars, at the price under the finger since there is no close", () => {
    const { api, props } = setup({ tool: "horizontal_line" });
    (api as unknown as { bars: { time: number; value?: number }[] }).bars.push({ time: 5000 }, { time: 5100 });
    tap(api, 405, 0);
    tap(api, 395, 150);
    const [drawings] = props.onCommit.mock.calls[0] as [ChartDrawing[]];
    expect(drawings[0].points).toEqual([{ time: 5000, price: 150 }]);
  });
});
