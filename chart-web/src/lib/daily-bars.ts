const DAY = 86400;

export interface Reading {
  time: number;
  value: number;
}

/** `measured` is false on a day filled in between two readings. */
export interface DailyBar extends Reading {
  measured: boolean;
}

/**
 * One bar per day from the first reading to the last. The chart spaces bars
 * evenly, so without the days in between a month's gap would look like one day.
 * A filled day lies on the straight line between its neighbours, which is what
 * the chart draws there anyway, so the magnet and the ruler land on the line.
 */
export function dailyBars(readings: readonly Reading[]): DailyBar[] {
  const bars: DailyBar[] = [];
  for (const [i, reading] of readings.entries()) {
    const previous = readings[i - 1];
    if (previous) {
      const span = reading.time - previous.time;
      for (let time = previous.time + DAY; time < reading.time; time += DAY) {
        const value = previous.value + ((reading.value - previous.value) * (time - previous.time)) / span;
        bars.push({ time, value, measured: false });
      }
    }
    bars.push({ ...reading, measured: true });
  }
  return bars;
}

/** The mean of the readings (not the filled days) in the `days` up to each bar. */
export function movingAverage(bars: readonly DailyBar[], days: number): Reading[] {
  return bars.flatMap((bar, i) => {
    const window = bars.slice(Math.max(0, i - days + 1), i + 1).filter((b) => b.measured);
    if (window.length === 0) return [];
    return [{ time: bar.time, value: window.reduce((sum, b) => sum + b.value, 0) / window.length }];
  });
}
