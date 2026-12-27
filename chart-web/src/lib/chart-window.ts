const DAY_SECONDS = 24 * 60 * 60;

/**
 * The window a lightweight-charts chart shows for a picked range: from the range's first day
 * (UTC `YYYY-MM-DD`) to the last close, in unix seconds. A listing that stopped updating has no
 * close inside a short window, so it shows its last two instead.
 */
export function chartWindow(data: { time: number }[], from: string): { from: number; to: number } | undefined {
  if (data.length === 0) return undefined;
  const to = data[data.length - 1].time;
  const start = Math.min(Date.parse(`${from}T00:00:00.000Z`) / 1000, data[Math.max(0, data.length - 2)].time);
  return { from: start, to: Math.max(to, start + DAY_SECONDS) };
}
