import { dailyBars, movingAverage } from "@/lib/daily-bars";

const DAY = 86400;

describe("dailyBars", () => {
  it("fills the days between two readings along the line that joins them", () => {
    const bars = dailyBars([
      { time: 0, value: 80 },
      { time: 4 * DAY, value: 84 },
    ]);
    expect(bars.map((b) => b.value)).toEqual([80, 81, 82, 83, 84]);
    expect(bars.map((b) => b.measured)).toEqual([true, false, false, false, true]);
  });

  it("handles none and one", () => {
    expect(dailyBars([])).toEqual([]);
    expect(dailyBars([{ time: DAY, value: 3 }])).toEqual([{ time: DAY, value: 3, measured: true }]);
  });
});

describe("movingAverage", () => {
  it("averages only real readings inside the window", () => {
    const bars = dailyBars([
      { time: 0, value: 80 },
      { time: 2 * DAY, value: 84 },
    ]);
    expect(movingAverage(bars, 7).map((b) => b.value)).toEqual([80, 80, 82]);
  });

  it("leaves out days with no reading in the window", () => {
    const bars = dailyBars([
      { time: 0, value: 80 },
      { time: 5 * DAY, value: 90 },
    ]);
    expect(movingAverage(bars, 2).map((b) => b.time / DAY)).toEqual([0, 1, 5]);
  });
});
