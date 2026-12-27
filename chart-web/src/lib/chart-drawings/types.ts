import type { ApiChartDrawing } from "@/api/types";

/** One shape on the price chart, as the API stores it (see `docs/chart-drawings.md`). */
export type ChartDrawing = ApiChartDrawing;
export type DrawingType = ChartDrawing["type"];
export type DrawingPoint = ChartDrawing["points"][number];
export type DrawingColor = ChartDrawing["style"]["color"];
export type DrawingLineStyle = ChartDrawing["style"]["line_style"];

/** What the Drawings menu can arm: a saved shape, or the temporary ruler. */
export type DrawingTool = DrawingType | "measure";

/** A point on the chart pane, in CSS pixels. */
export interface Px {
  x: number;
  y: number;
}

const ONE_POINT: ReadonlySet<DrawingType> = new Set(["horizontal_line", "vertical_line"]);

/** How many taps place a shape. */
export function pointCount(type: DrawingTool): 1 | 2 {
  return type !== "measure" && ONE_POINT.has(type) ? 1 : 2;
}
