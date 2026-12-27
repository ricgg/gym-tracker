/** The chart's moving averages, as day counts. Three at most: more lines than that hide the readings. */
export const MAX_AVERAGES = 3;
export const MAX_DAYS = 365;
export const PRESETS = [7, 14, 30, 60, 90] as const;
export const AVERAGE_COLORS = ["--warn", "--accent-purple", "--positive"] as const;

const valid = (days: unknown): days is number => Number.isInteger(days) && (days as number) >= 2 && (days as number) <= MAX_DAYS;

/** Adds the average, or takes it off when it is already there; a fourth one is refused. */
export function toggleAverage(current: readonly number[], days: number): number[] {
  if (current.includes(days)) return current.filter((d) => d !== days);
  return valid(days) && current.length < MAX_AVERAGES ? [...current, days] : [...current];
}

/** What a chart remembered, or `fallback` when it has nothing readable. */
export function parseAverages(stored: string | null, fallback: number[]): number[] {
  try {
    const value: unknown = JSON.parse(stored ?? "");
    return Array.isArray(value) ? value.filter(valid).slice(0, MAX_AVERAGES) : fallback;
  } catch {
    return fallback;
  }
}
