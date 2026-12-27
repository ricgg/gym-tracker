import type { ChartDrawing } from "@/lib/chart-drawings/types";
import type { Reading } from "@/lib/daily-bars";

/** What the app hands the page: see `ChartScreen.kt`. */
export interface ChartInput {
  title: string;
  unit: string;
  /** Oldest first, at most one a day, at UTC midnight. */
  points: Reading[];
  drawings: ChartDrawing[];
  theme: "light" | "dark";
  /** Offers a 7-day average line (body weight, whose daily readings jump around). */
  average: boolean;
}

interface Bridge {
  load(): string;
  save(drawings: string): void;
  close(): void;
}

declare global {
  interface Window {
    GymHost?: Bridge;
    /** The phone's back gesture: true when the page used it to put something away. */
    onHostBack?: () => boolean;
  }
}

const DEMO: ChartInput = {
  title: "Peso",
  unit: "kg",
  theme: "dark",
  average: true,
  drawings: [],
  points: Array.from({ length: 60 }, (_, i) => ({
    time: 1767225600 + i * 3 * 86400,
    value: Math.round((84 - i * 0.07 + Math.sin(i * 1.7) * 0.6) * 10) / 10,
  })),
};

export const loadInput = (): ChartInput => (window.GymHost ? (JSON.parse(window.GymHost.load()) as ChartInput) : DEMO);
export const saveDrawings = (drawings: ChartDrawing[]) => window.GymHost?.save(JSON.stringify(drawings));
export const closeChart = () => window.GymHost?.close();
