import { historyReducer, initialHistory } from "@/lib/chart-drawings/history";

type S = string[];

describe("drawings history", () => {
  it("records each change and steps back and forward through them", () => {
    let h = initialHistory<S>([]);
    h = historyReducer(h, { type: "commit", value: ["a"] });
    h = historyReducer(h, { type: "commit", value: ["a", "b"] });
    expect(h.present).toEqual(["a", "b"]);

    h = historyReducer(h, { type: "undo" });
    expect(h.present).toEqual(["a"]);
    h = historyReducer(h, { type: "undo" });
    expect(h.present).toEqual([]);
    h = historyReducer(h, { type: "undo" });
    expect(h.present).toEqual([]);

    h = historyReducer(h, { type: "redo" });
    expect(h.present).toEqual(["a"]);
  });

  it("drops the redo path on a new change", () => {
    let h = initialHistory<S>([]);
    h = historyReducer(h, { type: "commit", value: ["a"] });
    h = historyReducer(h, { type: "undo" });
    h = historyReducer(h, { type: "commit", value: ["b"] });
    expect(h.future).toEqual([]);
    expect(historyReducer(h, { type: "redo" }).present).toEqual(["b"]);
  });

  it("resets to a loaded value with nothing to undo", () => {
    let h = initialHistory<S>([]);
    h = historyReducer(h, { type: "commit", value: ["a"] });
    h = historyReducer(h, { type: "reset", value: ["server"] });
    expect(h).toEqual({ past: [], present: ["server"], future: [] });
  });

  it("keeps at most 100 steps back", () => {
    let h = initialHistory<S>([]);
    for (let i = 0; i < 150; i++) h = historyReducer(h, { type: "commit", value: [String(i)] });
    expect(h.past).toHaveLength(100);
  });
});
