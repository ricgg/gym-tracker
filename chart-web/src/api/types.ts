/** The shape Eraria's API stores; here it is saved as JSON in the app's own database. */
export interface ApiChartDrawing {
  id: string;
  type: "horizontal_line" | "vertical_line" | "trend_line" | "ray" | "fib_retracement" | "rectangle";
  /** One point for the horizontal and vertical lines, two for the rest. */
  points: { time: number; price: number }[];
  style: {
    color: "blue" | "light_blue" | "purple" | "green" | "red" | "amber" | "white";
    line_style: "solid" | "dashed" | "dotted";
    width: 1 | 2 | 3 | 4;
  };
  locked: boolean;
}
