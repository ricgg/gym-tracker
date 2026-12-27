"use client";

import { useEffect, useRef, type RefObject } from "react";

import { DrawingsPrimitive } from "@/components/shared/charts/drawings-primitive";
import type { PriceChartApi } from "@/components/shared/charts/price-history";
import { cssColor } from "@/lib/css-color";
import type { measureStats } from "@/lib/chart-drawings/geometry";
import type { ChartDrawing } from "@/lib/chart-drawings/types";

interface DrawingsPrimitiveOptions {
  /** A vertical line's date label on the time axis. */
  formatTime: (time: number) => string;
  /** The ruler's readout. */
  measureLabel?: (stats: ReturnType<typeof measureStats>, formatPrice: (price: number) => string) => string;
  /** The layer is on a (new) chart and wants its first state. */
  onAttached?: () => void;
}

/**
 * Puts a `DrawingsPrimitive` on the chart's series, one per chart instance (the chart is rebuilt
 * when its data or colour changes), and takes it off as the chart goes.
 */
export function useDrawingsPrimitive(
  api: PriceChartApi | null,
  options: DrawingsPrimitiveOptions
): RefObject<DrawingsPrimitive | null> {
  const primitiveRef = useRef<DrawingsPrimitive | null>(null);
  const optionsRef = useRef(options);
  useEffect(() => {
    optionsRef.current = options;
  });

  useEffect(() => {
    if (!api) return;
    const primitive = new DrawingsPrimitive({
      bars: api.bars,
      color: (token) => cssColor(token) ?? "gray",
      formatTime: (time) => optionsRef.current.formatTime(time),
      measureLabel: (stats, formatPrice) => optionsRef.current.measureLabel?.(stats, formatPrice) ?? "",
    });
    api.series.attachPrimitive(primitive);
    primitiveRef.current = primitive;
    optionsRef.current.onAttached?.();
    return () => {
      // A removed chart took the layer with it; detaching would redraw its disposed canvases.
      if (!api.isRemoved()) api.series.detachPrimitive(primitive);
      primitiveRef.current = null;
    };
  }, [api]);

  return primitiveRef;
}

/**
 * The saved drawings on a chart that only shows them: nothing to select, move or place (the
 * desktop chart panels; the full-screen chart edits them, see `docs/chart-drawings.md`).
 */
export function useDrawingsLayer(
  api: PriceChartApi | null,
  drawings: ChartDrawing[],
  formatTime: (time: number) => string
): void {
  const drawingsRef = useRef(drawings);
  useEffect(() => {
    drawingsRef.current = drawings;
  });

  const push = () => {
    if (api?.isRemoved()) return;
    primitiveRef.current?.setState({
      drawings: drawingsRef.current,
      selectedId: null,
      draft: null,
      measure: null,
      crosshair: null,
    });
  };
  const primitiveRef = useDrawingsPrimitive(api, { formatTime, onAttached: push });

  useEffect(push, [drawings]);
}
