"use client";

import type { IChartApi } from "lightweight-charts";
import { useEffect, useRef, useState } from "react";

import {
  HIDDEN_CROSSHAIR,
  INTERACTIVE_SCALE,
  INTERACTIVE_SCROLL,
  type PriceChartApi,
} from "@/components/shared/charts/price-history";
import { useDrawingsPrimitive } from "@/hooks/use-drawings-layer";
import {
  hitTest,
  measureStats,
  MOUSE_HIT,
  movePoint,
  TOUCH_HIT,
  translate,
  type Hit,
  type HitOptions,
} from "@/lib/chart-drawings/geometry";
import { pinchRanges, type PinchStart } from "@/lib/chart-drawings/pinch";
import { freePoint, snapToBar } from "@/lib/chart-drawings/snap";
import { pointCount, type ChartDrawing, type DrawingPoint, type DrawingTool, type Px } from "@/lib/chart-drawings/types";

interface UseChartDrawingOptions {
  api: PriceChartApi | null;
  drawings: ChartDrawing[];
  selectedId: string | null;
  /** The armed tool, or null to select and drag. */
  tool: DrawingTool | null;
  /** On, points land on the nearest close; off, at the price under the crosshair. */
  magnet: boolean;
  /** The style a new drawing starts with. */
  newStyle: ChartDrawing["style"];
  /** A vertical line's date label on the time axis. */
  formatTime: (time: number) => string;
  /** The ruler's readout. */
  measureLabel: (stats: ReturnType<typeof measureStats>, formatPrice: (price: number) => string) => string;
  /** A finished change: a drawing placed or moved. */
  onCommit: (drawings: ChartDrawing[]) => void;
  onSelect: (id: string | null) => void;
  /** The armed tool placed its last point; null for the ruler, which saves nothing. */
  onToolDone: (created: ChartDrawing | null) => void;
}

interface UseChartDrawing {
  /** How many points the armed tool has placed so far. */
  placedPoints: number;
}

type Gesture =
  | { kind: "aim"; pointerId: number; start: Px; aimStart: Px; moved: boolean }
  | { kind: "pinch"; start: PinchStart | null }
  | { kind: "drag"; hit: Hit; original: ChartDrawing; startLogical: number; startPrice: number; moved: boolean }
  | { kind: "tap"; start: Px; reach: HitOptions };

const DRAFT_ID = "__draft__";
// Below this a press is a tap, not a drag (CSS px).
const TAP_SLOP = 6;

const LOCKED = { handleScroll: false, handleScale: false } as const;
const UNLOCKED = { handleScroll: INTERACTIVE_SCROLL, handleScale: INTERACTIVE_SCALE };
// An armed tool owns every touch (the hook pans and zooms for two fingers itself); the wheel and axes stay the chart's.
const ARMED = {
  handleScroll: { mouseWheel: true, pressedMouseMove: false, horzTouchDrag: false, vertTouchDrag: false },
  handleScale: { mouseWheel: true, pinch: false, axisPressedMouseMove: true, axisDoubleClickReset: true },
};

function newId(): string {
  return `${Date.now().toString(36)}${Math.random().toString(36).slice(2, 8)}`;
}

function pointAtPx({ chart, series, bars }: PriceChartApi, { x, y }: Px, magnet: boolean): DrawingPoint {
  const logical = chart.timeScale().coordinateToLogical(x) ?? 0;
  const price = series.coordinateToPrice(y) ?? 0;
  return magnet ? snapToBar(bars, logical, price) : freePoint(bars, logical, price);
}

function paneSize(chart: IChartApi) {
  return { width: chart.timeScale().width(), height: chart.paneSize().height };
}

function clampToPane(chart: IChartApi, { x, y }: Px): Px {
  const { width, height } = paneSize(chart);
  return { x: Math.min(width, Math.max(0, x)), y: Math.min(height, Math.max(0, y)) };
}

/** The mouse cursor over the chart ("" for the chart's own). */
function setCursor(element: HTMLElement, cursor: "" | "pointer" | "grab" | "grabbing") {
  element.style.cursor = cursor;
}

/** How close a pointer must be to pick a drawing: a mouse is precise, a fingertip is not. */
const reachOf = (event: PointerEvent): HitOptions => (event.pointerType === "mouse" ? MOUSE_HIT : TOUCH_HIT);

const midpoint = (a: Px, b: Px): Px => ({ x: (a.x + b.x) / 2, y: (a.y + b.y) / 2 });
const distance = (a: Px, b: Px) => Math.hypot(a.x - b.x, a.y - b.y);

function placementDraft(armed: DrawingTool, points: DrawingPoint[], style: ChartDrawing["style"]): ChartDrawing {
  return {
    id: DRAFT_ID,
    type: armed === "measure" ? "trend_line" : armed,
    points: pointCount(armed) === 1 ? [points[0]] : [points[0], points[1] ?? points[0]],
    style,
    locked: false,
  } as ChartDrawing;
}

/**
 * Placing, selecting and dragging drawings on the full-screen price chart (see
 * `docs/chart-drawings.md`). It attaches a `DrawingsPrimitive` to the chart's
 * series and listens for pointers on the chart. With a tool armed it shows a
 * crosshair: a mouse aims it directly, a finger drags it from wherever the
 * finger lands, and a tap or click places the next point under it; two
 * fingers pan and zoom. Without one, a tap selects the drawing under it and
 * dragging a selected, unlocked drawing moves a handle or the whole shape.
 * Only finished changes reach `onCommit`; the in-between shape is drawn as the
 * primitive's draft.
 */
export function useChartDrawing(options: UseChartDrawingOptions): UseChartDrawing {
  const { api, drawings, selectedId, tool } = options;
  const optionsRef = useRef(options);
  const draftRef = useRef<ChartDrawing | null>(null);
  const placedRef = useRef<DrawingPoint[]>([]);
  const measureRef = useRef<DrawingPoint[] | null>(null);
  // Where the crosshair sits on the pane, unsnapped; it stays put on screen while the chart moves under it.
  const aimRef = useRef<Px | null>(null);
  const pointersRef = useRef(new Map<number, Px>());
  // Keyed by tool, so arming another one (or none) starts the count over.
  const [placed, setPlacedState] = useState({ tool, count: 0 });
  if (placed.tool !== tool) setPlacedState({ tool, count: 0 });

  useEffect(() => {
    optionsRef.current = options;
  });

  const aimPoint = (): DrawingPoint | null => {
    const { api: current, tool: armed, magnet } = optionsRef.current;
    return current && armed && aimRef.current ? pointAtPx(current, aimRef.current, magnet) : null;
  };

  const push = () => {
    const { drawings: list, selectedId: selected, api: current } = optionsRef.current;
    // Between the chart's removal and this hook hearing of it, an update would redraw a disposed chart.
    if (current?.isRemoved()) return;
    primitiveRef.current?.setState({
      drawings: list,
      selectedId: selected,
      draft: draftRef.current,
      measure: measureRef.current,
      crosshair: aimPoint(),
    });
  };

  /** Shows the crosshair and what the armed tool would place there, stretched from its placed points. */
  const showAim = () => {
    const { tool: armed, newStyle } = optionsRef.current;
    const point = aimPoint();
    const placed = placedRef.current;
    if (armed && point && placed.length) {
      const points = [...placed, point];
      if (armed === "measure") measureRef.current = points;
      else draftRef.current = placementDraft(armed, points, newStyle);
    }
    push();
  };

  const setPlaced = (points: DrawingPoint[]) => {
    placedRef.current = points;
    setPlacedState({ tool: optionsRef.current.tool, count: points.length });
  };

  const primitiveRef = useDrawingsPrimitive(api, {
    formatTime: (time) => optionsRef.current.formatTime(time),
    measureLabel: (stats, formatPrice) => optionsRef.current.measureLabel(stats, formatPrice),
    onAttached: () => push(),
  });

  useEffect(push, [drawings, selectedId]);

  // An armed tool starts aiming from the pane's centre and owns every touch, in place of the chart's crosshair.
  useEffect(() => {
    placedRef.current = [];
    draftRef.current = null;
    pointersRef.current.clear();
    if (tool) measureRef.current = null;
    aimRef.current = api && tool ? { x: paneSize(api.chart).width / 2, y: paneSize(api.chart).height / 2 } : null;
    push();
    if (!api || !tool) return;
    setCursor(api.element, "");
    const { chart } = api;
    const mode = chart.options().crosshair.mode;
    chart.applyOptions({ ...ARMED, crosshair: { mode: HIDDEN_CROSSHAIR } });
    const timeScale = chart.timeScale();
    timeScale.subscribeVisibleLogicalRangeChange(showAim);
    return () => {
      if (api.isRemoved()) return;
      timeScale.unsubscribeVisibleLogicalRangeChange(showAim);
      chart.applyOptions({ ...UNLOCKED, crosshair: { mode } });
    };
  }, [api, tool]);

  useEffect(() => {
    if (!api) return;
    const { chart, series, element, bars } = api;
    const pointers = pointersRef.current;
    let gesture: Gesture | null = null;

    const local = (event: MouseEvent): Px => {
      const rect = element.getBoundingClientRect();
      return { x: event.clientX - rect.left, y: event.clientY - rect.top };
    };
    const inPane = ({ x, y }: Px) =>
      x >= 0 && y >= 0 && x <= chart.timeScale().width() && y <= chart.paneSize().height;
    const logicalAt = (x: number) => chart.timeScale().coordinateToLogical(x) ?? 0;
    const priceAt = (y: number) => series.coordinateToPrice(y) ?? 0;
    const pointAt = (p: Px) => pointAtPx(api, p, optionsRef.current.magnet);

    const dragged = (g: Extract<Gesture, { kind: "drag" }>, p: Px): ChartDrawing =>
      g.hit.part === "handle"
        ? movePoint(g.original, g.hit.index, pointAt(p))
        : translate(g.original, Math.round(logicalAt(p.x) - g.startLogical), priceAt(p.y) - g.startPrice, bars);

    /** The topmost drawing under the pointer (the last drawn sits on top). */
    const drawingAt = (p: Px, reach: HitOptions) =>
      [...optionsRef.current.drawings].reverse().find((d) => {
        const pixels = primitiveRef.current?.toPixels(d);
        return pixels && hitTest(d.type, pixels, p, reach);
      });

    /** A mouse sees what it can pick, and what it can drag. */
    const showCursor = (p: Px) => {
      const { drawings: list, selectedId: selected } = optionsRef.current;
      const target = list.find((d) => d.id === selected);
      const pixels = target && !target.locked ? primitiveRef.current?.toPixels(target) : null;
      const draggable = target && pixels && inPane(p) && hitTest(target.type, pixels, p, MOUSE_HIT);
      setCursor(element, draggable ? "grab" : inPane(p) && drawingAt(p, MOUSE_HIT) ? "pointer" : "");
    };

    const aimAt = (p: Px) => {
      aimRef.current = clampToPane(chart, p);
      showAim();
    };

    const pinchStart = (): PinchStart | null => {
      const [a, b] = [...pointers.values()];
      const logical = chart.timeScale().getVisibleLogicalRange();
      const price = series.priceScale().getVisibleRange();
      if (!logical || !price) return null;
      return { logical: { from: logical.from, to: logical.to }, price, mid: midpoint(a, b), distance: distance(a, b) };
    };

    /** The armed tool takes the point under the crosshair. */
    const place = () => {
      const { tool: armed, drawings: list, newStyle, onCommit, onToolDone } = optionsRef.current;
      const point = aimPoint();
      if (!armed || !point) return;
      const points = [...placedRef.current, point];
      if (points.length < pointCount(armed)) {
        setPlaced(points);
        showAim();
        return;
      }
      setPlaced([]);
      draftRef.current = null;
      if (armed === "measure") {
        measureRef.current = points;
        push();
        onToolDone(null);
        return;
      }
      const created = { id: newId(), type: armed, points, style: newStyle, locked: false } as ChartDrawing;
      onCommit([...list, created]);
      onToolDone(created);
    };

    const armedDown = (event: PointerEvent, p: Px) => {
      if (pointers.size >= 2 || (pointers.size === 0 && !inPane(p))) return;
      pointers.set(event.pointerId, p);
      if (event.pointerType === "mouse") {
        gesture = { kind: "aim", pointerId: event.pointerId, start: p, aimStart: p, moved: false };
        aimAt(p);
      } else if (pointers.size === 1) {
        const aimStart = aimRef.current ?? p;
        gesture = { kind: "aim", pointerId: event.pointerId, start: p, aimStart, moved: false };
      } else {
        // The first finger was the start of a pinch, not an aim: undo what it moved.
        if (gesture?.kind === "aim") aimRef.current = gesture.aimStart;
        gesture = { kind: "pinch", start: pinchStart() };
        showAim();
      }
    };

    const armedMove = (event: PointerEvent, p: Px) => {
      if (!gesture) {
        if (event.pointerType === "mouse" && inPane(p)) aimAt(p);
        return;
      }
      if (!pointers.has(event.pointerId)) return;
      pointers.set(event.pointerId, p);
      if (gesture.kind === "aim" && gesture.pointerId === event.pointerId) {
        const { start, aimStart } = gesture;
        if (distance(p, start) > TAP_SLOP) gesture.moved = true;
        aimAt(event.pointerType === "mouse" ? p : { x: aimStart.x + p.x - start.x, y: aimStart.y + p.y - start.y });
      } else if (gesture.kind === "pinch" && gesture.start && pointers.size === 2) {
        const [a, b] = [...pointers.values()];
        const ranges = pinchRanges(gesture.start, { mid: midpoint(a, b), distance: distance(a, b) }, paneSize(chart));
        chart.timeScale().setVisibleLogicalRange(ranges.logical);
        series.priceScale().setVisibleRange(ranges.price);
        showAim();
      }
    };

    const armedUp = (event: PointerEvent) => {
      if (!pointers.delete(event.pointerId)) return;
      const g = gesture;
      if (g?.kind === "aim" && g.pointerId === event.pointerId) {
        gesture = null;
        // A mouse places where it lets go; a finger that dragged was only aiming.
        if (event.pointerType === "mouse" || !g.moved) place();
        return;
      }
      if (pointers.size === 0) gesture = null;
    };

    const onDown = (event: PointerEvent) => {
      const p = local(event);
      const { tool: armed, drawings: list, selectedId: selected } = optionsRef.current;
      if (armed) {
        armedDown(event, p);
        return;
      }
      if (!inPane(p)) return;
      if (measureRef.current) {
        // The tap that puts the ruler away does nothing else.
        measureRef.current = null;
        push();
        return;
      }
      const target = list.find((d) => d.id === selected);
      const pixels = target && !target.locked ? primitiveRef.current?.toPixels(target) : null;
      const hit = target && pixels ? hitTest(target.type, pixels, p, reachOf(event)) : null;
      if (target && hit) {
        // Before the chart sees the touch, or it would pan with the drag.
        chart.applyOptions(LOCKED);
        if (event.pointerType === "mouse") setCursor(element, "grabbing");
        gesture = { kind: "drag", hit, original: target, startLogical: logicalAt(p.x), startPrice: priceAt(p.y), moved: false };
        return;
      }
      gesture = { kind: "tap", start: p, reach: reachOf(event) };
    };

    const onMove = (event: PointerEvent) => {
      const p = local(event);
      if (optionsRef.current.tool) {
        armedMove(event, p);
        return;
      }
      if (gesture?.kind === "drag") {
        gesture.moved = true;
        draftRef.current = dragged(gesture, p);
        push();
      } else if (!gesture && event.pointerType === "mouse") {
        showCursor(p);
      }
    };

    const onUp = (event: PointerEvent) => {
      const { tool: armed, drawings: list, onCommit, onSelect } = optionsRef.current;
      if (armed) {
        armedUp(event);
        return;
      }
      const g = gesture;
      gesture = null;
      if (!g) return;
      const p = local(event);

      if (g.kind === "drag") {
        draftRef.current = null;
        chart.applyOptions(UNLOCKED);
        if (event.pointerType === "mouse") setCursor(element, "grab");
        if (g.moved) {
          const moved = dragged(g, p);
          onCommit(list.map((d) => (d.id === moved.id ? moved : d)));
        } else push();
        return;
      }

      if (g.kind === "tap" && distance(p, g.start) <= TAP_SLOP) onSelect(drawingAt(p, g.reach)?.id ?? null);
    };

    const onCancel = () => {
      if (gesture?.kind === "drag") chart.applyOptions(UNLOCKED);
      gesture = null;
      pointers.clear();
      draftRef.current = null;
      showAim();
    };

    element.addEventListener("pointerdown", onDown, true);
    window.addEventListener("pointermove", onMove);
    window.addEventListener("pointerup", onUp);
    window.addEventListener("pointercancel", onCancel);
    return () => {
      element.removeEventListener("pointerdown", onDown, true);
      window.removeEventListener("pointermove", onMove);
      window.removeEventListener("pointerup", onUp);
      window.removeEventListener("pointercancel", onCancel);
    };
  }, [api]);

  return { placedPoints: placed.tool === tool ? placed.count : 0 };
}
