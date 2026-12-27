import type { ChartDrawing, DrawingColor } from "./types";

/** The swatches, in toolbar order; each is a design token in `globals.css`. */
export const DRAWING_COLORS: readonly DrawingColor[] = ["blue", "light_blue", "purple", "green", "red", "amber", "white"];

export const DRAWING_COLOR_TOKEN: Record<DrawingColor, string> = {
  blue: "--accent-blue",
  light_blue: "--accent-light-blue",
  purple: "--accent-purple",
  green: "--positive",
  red: "--negative",
  amber: "--warn",
  white: "--ft-1",
};

export const DEFAULT_DRAWING_STYLE: ChartDrawing["style"] = { color: "blue", line_style: "solid", width: 1 };
