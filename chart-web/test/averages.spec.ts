import { parseAverages, toggleAverage } from "@/lib/averages";

describe("averages", () => {
  it("adds, removes and stops at three", () => {
    expect(toggleAverage([7], 21)).toEqual([7, 21]);
    expect(toggleAverage([7, 21], 7)).toEqual([21]);
    expect(toggleAverage([7, 14, 30], 60)).toEqual([7, 14, 30]);
  });

  it("refuses ranges that make no average", () => {
    for (const days of [0, 1, 2.5, 366, NaN]) expect(toggleAverage([], days)).toEqual([]);
  });

  it("reads what was stored and survives rubbish", () => {
    expect(parseAverages("[21]", [7])).toEqual([21]);
    expect(parseAverages("[]", [7])).toEqual([]);
    expect(parseAverages(null, [7])).toEqual([7]);
    expect(parseAverages("{", [7])).toEqual([7]);
    expect(parseAverages('["a",1,30]', [7])).toEqual([30]);
  });
});
