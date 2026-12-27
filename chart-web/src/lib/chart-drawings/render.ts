import { rayEnd } from "./geometry";
import type { DrawingLineStyle, DrawingType, Px } from "./types";

/** The slice of a 2D context the drawings use; passed in, never acquired (house canvas rule). */
export type DrawContext = Pick<
  CanvasRenderingContext2D,
  | "save"
  | "restore"
  | "beginPath"
  | "moveTo"
  | "lineTo"
  | "closePath"
  | "arc"
  | "fill"
  | "stroke"
  | "setLineDash"
  | "fillText"
  | "measureText"
> & {
  strokeStyle: CanvasRenderingContext2D["strokeStyle"];
  fillStyle: CanvasRenderingContext2D["fillStyle"];
  lineWidth: number;
  font: string;
  textAlign: CanvasTextAlign;
  textBaseline: CanvasTextBaseline;
};

/** A drawing already placed on the pane: its points in CSS pixels and its colour resolved. */
export interface RenderShape {
  /** A saved drawing's type, the temporary ruler, or the crosshair that aims an armed tool. */
  type: DrawingType | "measure" | "crosshair";
  points: Px[];
  color: string;
  lineStyle: DrawingLineStyle;
  width: number;
  selected: boolean;
  /** Fibonacci: each level's y and its label, worked out by the layer (it has the price formatter). */
  levels?: { y: number; label: string }[];
  /** Rectangle and ruler: the tint inside. */
  fill?: string;
  /** Ruler: its readout. */
  label?: string;
}

const DASH: Record<DrawingLineStyle, number[]> = { solid: [], dashed: [6, 4], dotted: [1, 3] };
const HANDLE_RADIUS = 5;
const CROSSHAIR_DOT_RADIUS = 3;
const LABEL_FONT = "11px sans-serif";
const LABEL_GAP = 4;
// The label's height, to drop it below a box that touches the top.
const LABEL_HEIGHT = 14;

function line(ctx: DrawContext, from: Px, to: Px) {
  ctx.beginPath();
  ctx.moveTo(from.x, from.y);
  ctx.lineTo(to.x, to.y);
  ctx.stroke();
}

function box(ctx: DrawContext, a: Px, b: Px, fill: string | undefined) {
  ctx.beginPath();
  ctx.moveTo(a.x, a.y);
  ctx.lineTo(b.x, a.y);
  ctx.lineTo(b.x, b.y);
  ctx.lineTo(a.x, b.y);
  ctx.closePath();
  if (fill) {
    ctx.fillStyle = fill;
    ctx.fill();
  }
  ctx.stroke();
}

function label(ctx: DrawContext, text: string, x: number, y: number, color: string, align: CanvasTextAlign) {
  ctx.font = LABEL_FONT;
  ctx.textAlign = align;
  ctx.textBaseline = "bottom";
  ctx.fillStyle = color;
  ctx.fillText(text, x, y);
}

/** Centred over the ruler's box, kept inside the pane: below the box when there's no room above. */
function rulerLabel(ctx: DrawContext, text: string, a: Px, b: Px, color: string, size: { width: number }) {
  ctx.font = LABEL_FONT;
  const half = ctx.measureText(text).width / 2;
  const x = Math.min(size.width - half - LABEL_GAP, Math.max(half + LABEL_GAP, (a.x + b.x) / 2));
  const top = Math.min(a.y, b.y) - LABEL_GAP;
  const y = top - LABEL_HEIGHT < 0 ? Math.max(a.y, b.y) + LABEL_GAP + LABEL_HEIGHT : top;
  label(ctx, text, x, y, color, "center");
}

function drawShape(ctx: DrawContext, shape: RenderShape, size: { width: number; height: number }) {
  const [a, b] = shape.points;
  ctx.save();
  ctx.strokeStyle = shape.color;
  ctx.lineWidth = shape.width;
  ctx.setLineDash(DASH[shape.lineStyle]);
  switch (shape.type) {
    case "horizontal_line":
      line(ctx, { x: 0, y: a.y }, { x: size.width, y: a.y });
      break;
    case "vertical_line":
      line(ctx, { x: a.x, y: 0 }, { x: a.x, y: size.height });
      break;
    case "ray":
      line(ctx, a, rayEnd(a, b, size));
      break;
    case "rectangle":
      box(ctx, a, b, shape.fill);
      break;
    case "measure":
      box(ctx, a, b, shape.fill);
      if (shape.label) rulerLabel(ctx, shape.label, a, b, shape.color, size);
      break;
    case "crosshair":
      line(ctx, { x: 0, y: a.y }, { x: size.width, y: a.y });
      line(ctx, { x: a.x, y: 0 }, { x: a.x, y: size.height });
      ctx.beginPath();
      ctx.arc(a.x, a.y, CROSSHAIR_DOT_RADIUS, 0, Math.PI * 2);
      ctx.fillStyle = shape.color;
      ctx.fill();
      break;
    case "fib_retracement": {
      const left = Math.min(a.x, b.x);
      const right = Math.max(a.x, b.x);
      for (const level of shape.levels ?? []) {
        line(ctx, { x: left, y: level.y }, { x: right, y: level.y });
        label(ctx, level.label, left + 2, level.y - 2, shape.color, "left");
      }
      ctx.setLineDash(DASH.dashed);
      line(ctx, a, b);
      break;
    }
    default:
      line(ctx, a, b);
  }
  ctx.restore();
}

function drawHandles(ctx: DrawContext, shape: RenderShape, fill: string) {
  ctx.save();
  ctx.setLineDash([]);
  ctx.lineWidth = 1.5;
  ctx.strokeStyle = shape.color;
  ctx.fillStyle = fill;
  for (const p of shape.points) {
    ctx.beginPath();
    ctx.arc(p.x, p.y, HANDLE_RADIUS, 0, Math.PI * 2);
    ctx.fill();
    ctx.stroke();
  }
  ctx.restore();
}

/**
 * Draws every shape, then the selected one's handles on top. `handleFill` is the
 * handles' hollow centre: the chart's background.
 */
export function drawShapes(
  ctx: DrawContext,
  shapes: RenderShape[],
  size: { width: number; height: number },
  handleFill = "transparent"
) {
  for (const shape of shapes) drawShape(ctx, shape, size);
  for (const shape of shapes) if (shape.selected) drawHandles(ctx, shape, handleFill);
}
