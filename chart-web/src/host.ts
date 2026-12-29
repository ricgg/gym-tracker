import type { ChartDrawing } from "@/lib/chart-drawings/types";
import type { Reading } from "@/lib/daily-bars";

/** What the app hands the page: see `ChartScreen.kt`. */
export interface ChartInput {
  /** Which chart it is; its averages are remembered under it. */
  key: string;
  title: string;
  unit: string;
  /** Oldest first, at most one a day, at UTC midnight. */
  points: Reading[];
  drawings: ChartDrawing[];
  theme: "light" | "dark";
  lang: "es" | "en";
  /** The moving averages it opens with until the user picks others, in days. */
  averages: number[];
  /** The range it opens on, a `ChartRange` id: the one picked last, here or in the small chart. */
  range: string;
}

interface Bridge {
  load(): string;
  save(drawings: string): void;
  range(id: string): void;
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
  key: "demo",
  title: "Peso",
  unit: "kg",
  theme: "dark",
  lang: "es",
  averages: [7],
  range: "ALL",
  drawings: [],
  points: Array.from({ length: 60 }, (_, i) => ({
    time: 1767225600 + i * 3 * 86400,
    value: Math.round((84 - i * 0.07 + Math.sin(i * 1.7) * 0.6) * 10) / 10,
  })),
};

export const loadInput = (): ChartInput => (window.GymHost ? (JSON.parse(window.GymHost.load()) as ChartInput) : DEMO);
export const saveDrawings = (drawings: ChartDrawing[]) => window.GymHost?.save(JSON.stringify(drawings));
export const saveRange = (id: string) => window.GymHost?.range(id);
export const closeChart = () => window.GymHost?.close();
