import { drawShapes, type DrawContext, type RenderShape } from "@/lib/chart-drawings/render";

type Call = { op: string; args: unknown[]; style?: { strokeStyle: unknown; lineWidth: unknown; dash: number[] } };

/** Records every call and the style in force when each stroke happened. */
function fakeContext() {
  const calls: Call[] = [];
  let dash: number[] = [];
  const ctx = {
    strokeStyle: "" as unknown,
    fillStyle: "" as unknown,
    lineWidth: 1,
    save: () => calls.push({ op: "save", args: [] }),
    restore: () => calls.push({ op: "restore", args: [] }),
    beginPath: () => calls.push({ op: "beginPath", args: [] }),
    moveTo: (...args: number[]) => calls.push({ op: "moveTo", args }),
    lineTo: (...args: number[]) => calls.push({ op: "lineTo", args }),
    arc: (...args: number[]) => calls.push({ op: "arc", args }),
    fillText: (...args: unknown[]) => calls.push({ op: "fillText", args }),
    measureText: (text: string) => ({ width: text.length * 6 }),
    font: "",
    textAlign: "",
    textBaseline: "",
    fill: () => calls.push({ op: "fill", args: [] }),
    closePath: () => calls.push({ op: "closePath", args: [] }),
    setLineDash: (d: number[]) => {
      dash = d;
    },
    stroke: () =>
      calls.push({ op: "stroke", args: [], style: { strokeStyle: ctx.strokeStyle, lineWidth: ctx.lineWidth, dash } }),
  };
  return { ctx: ctx as unknown as DrawContext, calls };
}

const size = { width: 300, height: 200 };
const shape = (over: Partial<RenderShape>): RenderShape => ({
  type: "trend_line",
  points: [
    { x: 10, y: 20 },
    { x: 110, y: 120 },
  ],
  color: "#2d9fd8",
  lineStyle: "solid",
  width: 1,
  selected: false,
  ...over,
});

const first = (calls: Call[], op: string) => calls.filter((c) => c.op === op)[0];

describe("drawShapes", () => {
  it("draws a trend line between its points in its colour and width", () => {
    const { ctx, calls } = fakeContext();
    drawShapes(ctx, [shape({ width: 2 })], size);
    expect(first(calls, "moveTo").args).toEqual([10, 20]);
    expect(first(calls, "lineTo").args).toEqual([110, 120]);
    expect(first(calls, "stroke").style).toEqual({ strokeStyle: "#2d9fd8", lineWidth: 2, dash: [] });
  });

  it("runs a horizontal line across the whole pane and a vertical one down it", () => {
    const h = fakeContext();
    drawShapes(h.ctx, [shape({ type: "horizontal_line", points: [{ x: 50, y: 70 }] })], size);
    expect(first(h.calls, "moveTo").args).toEqual([0, 70]);
    expect(first(h.calls, "lineTo").args).toEqual([300, 70]);

    const v = fakeContext();
    drawShapes(v.ctx, [shape({ type: "vertical_line", points: [{ x: 50, y: 70 }] })], size);
    expect(first(v.calls, "moveTo").args).toEqual([50, 0]);
    expect(first(v.calls, "lineTo").args).toEqual([50, 200]);
  });

  it("extends a ray to the pane's edge", () => {
    const { ctx, calls } = fakeContext();
    const points = [
      { x: 0, y: 100 },
      { x: 10, y: 100 },
    ];
    drawShapes(ctx, [shape({ type: "ray", points })], size);
    expect(first(calls, "lineTo").args).toEqual([300, 100]);
  });

  it("dashes and dots lines", () => {
    const dashed = fakeContext();
    drawShapes(dashed.ctx, [shape({ lineStyle: "dashed" })], size);
    expect(first(dashed.calls, "stroke").style!.dash).toEqual([6, 4]);

    const dotted = fakeContext();
    drawShapes(dotted.ctx, [shape({ lineStyle: "dotted" })], size);
    expect(first(dotted.calls, "stroke").style!.dash).toEqual([1, 3]);
  });

  it("draws a handle on each point of the selected shape only", () => {
    const { ctx, calls } = fakeContext();
    drawShapes(ctx, [shape({ selected: true }), shape({ selected: false })], size);
    expect(calls.filter((c) => c.op === "arc").map((c) => c.args.slice(0, 2))).toEqual([
      [10, 20],
      [110, 120],
    ]);
  });

  it("draws a Fibonacci level line between the two dates, labelled, plus the dashed diagonal", () => {
    const { ctx, calls } = fakeContext();
    const levels = [
      { y: 100, label: "0 (200)" },
      { y: 200, label: "1 (100)" },
    ];
    drawShapes(
      ctx,
      [shape({ type: "fib_retracement", points: [{ x: 120, y: 200 }, { x: 20, y: 100 }], levels })],
      size
    );
    const moves = calls.filter((c) => c.op === "moveTo").map((c) => c.args);
    const lines = calls.filter((c) => c.op === "lineTo").map((c) => c.args);
    expect(moves).toEqual(expect.arrayContaining([[20, 100], [20, 200]]));
    expect(lines).toEqual(expect.arrayContaining([[120, 100], [120, 200]]));
    expect(calls.filter((c) => c.op === "fillText").map((c) => c.args[0])).toEqual(["0 (200)", "1 (100)"]);
  });

  it("outlines and tints a rectangle", () => {
    const { ctx, calls } = fakeContext();
    drawShapes(ctx, [shape({ type: "rectangle", fill: "rgba(1, 2, 3, 0.1)" })], size);
    expect(calls.filter((c) => c.op === "lineTo")).toHaveLength(3);
    expect(calls.some((c) => c.op === "fill")).toBe(true);
  });

  it("draws the ruler as a tinted box with its label", () => {
    const { ctx, calls } = fakeContext();
    drawShapes(ctx, [shape({ type: "measure", fill: "rgba(0, 0, 0, 0.1)", label: "+20 (+25%) · 14d" })], size);
    expect(calls.filter((c) => c.op === "fillText").map((c) => c.args[0])).toEqual(["+20 (+25%) · 14d"]);
  });

  it("draws the placement crosshair as dashed lines across the pane through its point, with a dot there", () => {
    const { ctx, calls } = fakeContext();
    drawShapes(ctx, [shape({ type: "crosshair", points: [{ x: 50, y: 70 }], lineStyle: "dashed" })], size);
    const moves = calls.filter((c) => c.op === "moveTo").map((c) => c.args);
    const lines = calls.filter((c) => c.op === "lineTo").map((c) => c.args);
    expect(moves).toEqual(expect.arrayContaining([[0, 70], [50, 0]]));
    expect(lines).toEqual(expect.arrayContaining([[300, 70], [50, 200]]));
    expect(first(calls, "stroke").style!.dash).toEqual([6, 4]);
    expect(first(calls, "arc").args.slice(0, 2)).toEqual([50, 70]);
    expect(calls.some((c) => c.op === "fill")).toBe(true);
  });

  it("keeps the ruler's readout inside the pane, and below the box when it touches the top", () => {
    const { ctx, calls } = fakeContext();
    const points = [
      { x: 260, y: 10 },
      { x: 296, y: 120 },
    ];
    drawShapes(ctx, [shape({ type: "measure", points, label: "-$1 942.17 (-2.3%) · 7 days" })], size);
    const [text, x, y] = calls.find((c) => c.op === "fillText")!.args as [string, number, number];
    const half = (text.length * 6) / 2;
    expect(x + half).toBeLessThanOrEqual(300);
    expect(y).toBeGreaterThan(120);
  });
});
