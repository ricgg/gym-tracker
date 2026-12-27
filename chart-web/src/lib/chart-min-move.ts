/**
 * Smallest price increment a lightweight-charts series should resolve.
 *
 * The library quantises its price scale to `minMove`, so the default of 0.01
 * flattens any series that lives below a cent — a coin trading at $0.0000012
 * renders as a straight line on a single tick. Deriving the step from the
 * series keeps roughly four significant digits, matching the sub-1 rule in `number-format.ts`.
 */
const DEFAULT_MIN_MOVE = 0.01;
const FLOOR = 1e-12;
const SIGNIFICANT_DIGITS = 4;

export function chartMinMove(values: number[]): number {
  let smallest = Infinity;
  for (const value of values) {
    const magnitude = Math.abs(value);
    if (!Number.isFinite(magnitude) || magnitude === 0) continue;
    if (magnitude < smallest) smallest = magnitude;
  }

  if (smallest === Infinity || smallest >= 1) return DEFAULT_MIN_MOVE;

  const exponent = Math.floor(Math.log10(smallest)) - (SIGNIFICANT_DIGITS - 1);
  // `10 ** -4` is 0.00009999999999999999; the literal form is exact.
  const step = Number(`1e${exponent}`);
  return Math.min(DEFAULT_MIN_MOVE, Math.max(FLOOR, step));
}
