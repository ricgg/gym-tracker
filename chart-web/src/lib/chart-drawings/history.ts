export interface History<T> {
  past: T[];
  present: T;
  future: T[];
}

export type HistoryAction<T> =
  | { type: "commit"; value: T }
  | { type: "undo" }
  | { type: "redo" }
  /** A freshly loaded value: nothing before it to undo. */
  | { type: "reset"; value: T };

const MAX_STEPS = 100;

export function initialHistory<T>(value: T): History<T> {
  return { past: [], present: value, future: [] };
}

/** Undo / redo for the drawings list, kept for the session only. */
export function historyReducer<T>(state: History<T>, action: HistoryAction<T>): History<T> {
  switch (action.type) {
    case "commit":
      return { past: [...state.past, state.present].slice(-MAX_STEPS), present: action.value, future: [] };
    case "undo": {
      if (state.past.length === 0) return state;
      const previous = state.past[state.past.length - 1];
      return { past: state.past.slice(0, -1), present: previous, future: [state.present, ...state.future] };
    }
    case "redo": {
      if (state.future.length === 0) return state;
      const [next, ...future] = state.future;
      return { past: [...state.past, state.present], present: next, future };
    }
    case "reset":
      return initialHistory(action.value);
  }
}
