import {
  ColorType,
  createChart,
  createSeriesMarkers,
  CrosshairMode,
  LineSeries,
  LineStyle,
  TickMarkType,
  type IChartApi,
  type ISeriesApi,
  type Time,
} from "lightweight-charts";
import { useEffect, useRef } from "react";

import { cssColor } from "@/lib/css-color";
import { locale } from "@/lib/lang";
import type { DailyBar, Reading } from "@/lib/daily-bars";

export type ChartBar = { time: number; value?: number };

/** What the drawings layer needs; null once the chart is gone. */
export interface PriceChartApi {
  chart: IChartApi;
  series: ISeriesApi<"Line">;
  element: HTMLDivElement;
  bars: ChartBar[];
  isRemoved: () => boolean;
}

export type TimeWindow = { from: number; to: number };

const FUTURE_BARS = 365;
export const INTERACTIVE_SCROLL = { mouseWheel: true, pressedMouseMove: true, horzTouchDrag: true, vertTouchDrag: true };
export const INTERACTIVE_SCALE = { mouseWheel: true, pinch: true, axisPressedMouseMove: true, axisDoubleClickReset: true };
export const HIDDEN_CROSSHAIR = CrosshairMode.Hidden;

interface Props {
  bars: DailyBar[];
  /** Moving averages; `color` is a token. */
  averages: { color: string; data: Reading[] }[];
  minMove: number;
  format: (value: number) => string;
  visibleRange: TimeWindow | undefined;
  /** Bumped when a range is picked again, to snap back after a pan. */
  snap: number;
  onReady: (api: PriceChartApi | null) => void;
  onHover: (time: number | null) => void;
}

/** Eraria's full-screen line chart, without its trades, privacy mode and currency parts. */
export function PriceHistoryChart({ bars, averages, minMove, format, visibleRange, snap, onReady, onHover }: Props) {
  const containerRef = useRef<HTMLDivElement>(null);
  const chartRef = useRef<IChartApi | null>(null);
  const callbacks = useRef({ onReady, onHover, format });
  useEffect(() => {
    callbacks.current = { onReady, onHover, format };
  });

  useEffect(() => {
    const element = containerRef.current;
    if (!element || bars.length === 0) return;
    const color = cssColor("--accent-blue") ?? "#2d9fd8";
    const axisText = cssColor("--chart-axis-text");
    const grid = cssColor("--chart-grid");
    const crosshair = cssColor("--chart-crosshair");
    const priceFormatter = (value: number) => callbacks.current.format(value);

    const chart = createChart(element, {
      localization: { priceFormatter, locale: locale() },
      // The notice and link to TradingView that the licence asks for are in the app's settings.
      layout: {
        background: { type: ColorType.Solid, color: "transparent" },
        textColor: axisText,
        fontFamily: "sans-serif",
        attributionLogo: false,
      },
      grid: { vertLines: { color: grid }, horzLines: { color: grid } },
      rightPriceScale: { borderColor: "transparent", scaleMargins: { top: 0.1, bottom: 0.1 }, tickMarkDensity: 5 },
      timeScale: {
        borderColor: "transparent",
        minBarSpacing: 0.01,
        enableConflation: true,
        tickMarkFormatter: (time: Time, type: TickMarkType) => {
          const date = new Date((time as number) * 1000);
          if (type === TickMarkType.Year) return String(date.getUTCFullYear());
          if (type === TickMarkType.Month) return date.toLocaleString(locale(), { month: "short", timeZone: "UTC" });
          return String(date.getUTCDate());
        },
      },
      crosshair: { vertLine: { color: crosshair, width: 1 }, horzLine: { color: crosshair, width: 1 } },
      handleScroll: INTERACTIVE_SCROLL,
      handleScale: INTERACTIVE_SCALE,
      width: element.clientWidth,
      height: element.clientHeight,
    });
    chartRef.current = chart;

    const priceFormat = { type: "custom" as const, minMove, formatter: priceFormatter };
    const series = chart.addSeries(LineSeries, {
      priceFormat,
      color,
      lineWidth: 2,
      crosshairMarkerRadius: 3,
      priceLineStyle: LineStyle.Dotted,
      priceLineColor: color,
    });
    const allBars: ChartBar[] = [
      ...bars.map(({ time, value }) => ({ time, value })),
      ...Array.from({ length: FUTURE_BARS }, (_, i) => ({ time: bars[bars.length - 1].time + (i + 1) * 86400 })),
    ];
    series.setData(allBars.map((b) => ({ ...b, time: b.time as Time })));
    createSeriesMarkers(
      series,
      bars
        .filter((b) => b.measured)
        .map((b) => ({ time: b.time as Time, price: b.value, position: "atPriceMiddle", shape: "circle", color, size: 0.4 }))
    );
    for (const average of averages) {
      const line = chart.addSeries(LineSeries, {
        priceFormat,
        color: cssColor(average.color) ?? "gray",
        lineWidth: 1,
        crosshairMarkerVisible: false,
        priceLineVisible: false,
        lastValueVisible: false,
      });
      line.setData(average.data.map((d) => ({ time: d.time as Time, value: d.value })));
    }

    let disposed = false;
    chart.subscribeCrosshairMove(({ time }) => callbacks.current.onHover(time === undefined ? null : (time as number)));
    callbacks.current.onReady({ chart, series, element, bars: allBars, isRemoved: () => disposed });
    const observer = new ResizeObserver(() => {
      if (!disposed) chart.applyOptions({ width: element.clientWidth, height: element.clientHeight });
    });
    observer.observe(element);
    return () => {
      disposed = true;
      observer.disconnect();
      callbacks.current.onReady(null);
      chart.remove();
      chartRef.current = null;
    };
  }, [bars, averages, minMove]);

  const from = visibleRange?.from;
  const to = visibleRange?.to;
  useEffect(() => {
    if (chartRef.current && from !== undefined && to !== undefined && from < to) {
      chartRef.current.timeScale().setVisibleRange({ from: from as Time, to: to as Time });
    }
  }, [from, to, snap, bars, averages]);

  return <div ref={containerRef} className="plot" />;
}
