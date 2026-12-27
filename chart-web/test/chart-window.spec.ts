import { chartWindow } from "@/lib/chart-window";

const DAY = 24 * 60 * 60;
const OCT_1 = Date.parse("2026-10-01T00:00:00Z") / 1000;

describe("chartWindow", () => {
  const data = [0, 1, 2, 3, 4].map((i) => ({ time: OCT_1 + i * DAY, value: i }));

  it("runs from the range's first day to the last close", () => {
    expect(chartWindow(data, "2026-10-02")).toEqual({ from: OCT_1 + DAY, to: OCT_1 + 4 * DAY });
  });

  it("shows the last two closes of a series that stopped updating before the range began", () => {
    expect(chartWindow(data, "2026-11-01")).toEqual({ from: OCT_1 + 3 * DAY, to: OCT_1 + 4 * DAY });
  });

  it("spans at least a day", () => {
    const oneClose = [{ time: OCT_1, value: 1 }];
    expect(chartWindow(oneClose, "2026-12-01")).toEqual({ from: OCT_1, to: OCT_1 + DAY });
  });

  it("has nothing to show without closes", () => {
    expect(chartWindow([], "2026-10-01")).toBeUndefined();
  });
});
