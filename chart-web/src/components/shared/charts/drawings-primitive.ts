import type {
  IPrimitivePaneRenderer,
  IPrimitivePaneView,
  ISeriesPrimitive,
  ISeriesPrimitiveAxisView,
  Logical,
  SeriesAttachedParameter,
  Time,
} from "lightweight-charts";

import { fibLevelPrices, measureStats } from "@/lib/chart-drawings/geometry";
import { DRAWING_COLOR_TOKEN } from "@/lib/chart-drawings/palette";
import { drawShapes, type DrawContext, type RenderShape } from "@/lib/chart-drawings/render";
import { nearestBarIndex } from "@/lib/chart-drawings/snap";
import type { ChartDrawing, DrawingPoint, Px } from "@/lib/chart-drawings/types";
import { withAlpha } from "@/lib/css-color";

type DrawTarget = Parameters<IPrimitivePaneRenderer["draw"]>[0];
type AxisColors = { text: string; back: string };

export interface DrawingsLayerState {
  drawings: ChartDrawing[];
  selectedId: string | null;
  /** A drawing being placed or dragged: shown in place of the saved one with its id. */
  draft: ChartDrawing | null;
  /** The ruler's two points while it is up; never saved. */
  measure: DrawingPoint[] | null;
  /** Where the armed tool would place its next point; null while no tool is armed. */
  crosshair: DrawingPoint | null;
}

interface DrawingsPrimitiveOptions {
  /** The chart's bars, to place a point by its bar rather than its exact time. */
  bars: ReadonlyArray<{ time: number }>;
  /** Resolves a `globals.css` token to a colour (canvas can't read `var(--…)`). */
  color: (token: string) => string;
  /** The date label on the time axis for a vertical line. */
  formatTime: (time: number) => string;
  /** The ruler's readout, e.g. "+1,234 (+5.6%) · 14d". */
  measureLabel: (stats: ReturnType<typeof measureStats>, formatPrice: (price: number) => string) => string;
}

/**
 * Draws the user's chart drawings over the price series, through
 * lightweight-charts' primitives API, and labels horizontal lines on the price
 * axis and vertical lines on the time axis. It holds no state of its own beyond
 * what `setState` hands it; the drawing hook owns interaction.
 */
export class DrawingsPrimitive implements ISeriesPrimitive<Time> {
  private params: SeriesAttachedParameter<Time> | null = null;
  private state: DrawingsLayerState = { drawings: [], selectedId: null, draft: null, measure: null, crosshair: null };

  constructor(private readonly options: DrawingsPrimitiveOptions) {}

  attached(params: SeriesAttachedParameter<Time>) {
    this.params = params;
  }

  detached() {
    this.params = null;
  }

  setState(state: DrawingsLayerState) {
    this.state = state;
    this.params?.requestUpdate();
  }

  /** A drawing's points on the pane in CSS pixels, or null while any is off the series. */
  toPixels(drawing: ChartDrawing): Px[] | null {
    if (!this.params) return null;
    const { chart, series } = this.params;
    const points: Px[] = [];
    for (const point of drawing.points) {
      const index = nearestBarIndex(this.options.bars, point.time);
      const x = chart.timeScale().logicalToCoordinate(index as Logical);
      const y = series.priceToCoordinate(point.price);
      if (x === null || y === null) return null;
      points.push({ x, y });
    }
    return points;
  }

  /** The saved drawings with the draft standing in for (or added to) them. */
  visibleDrawings(): ChartDrawing[] {
    const { drawings, draft } = this.state;
    if (!draft) return drawings;
    return drawings.some((d) => d.id === draft.id)
      ? drawings.map((d) => (d.id === draft.id ? draft : d))
      : [...drawings, draft];
  }

  private colorOf(drawing: ChartDrawing): string {
    return this.options.color(DRAWING_COLOR_TOKEN[drawing.style.color]);
  }

  private formatPrice = (price: number) => this.params?.series.priceFormatter().format(price) ?? String(price);

  private shapes(): RenderShape[] {
    const shapes: RenderShape[] = [];
    for (const drawing of this.visibleDrawings()) {
      const points = this.toPixels(drawing);
      if (!points) continue;
      const color = this.colorOf(drawing);
      shapes.push({
        type: drawing.type,
        points,
        color,
        lineStyle: drawing.style.line_style,
        width: drawing.style.width,
        selected: drawing.id === this.state.selectedId || drawing.id === this.state.draft?.id,
        levels: drawing.type === "fib_retracement" ? this.fibLevels(drawing) : undefined,
        fill: drawing.type === "rectangle" ? withAlpha(color, 0.12) : undefined,
      });
    }
    const ruler = this.ruler();
    if (ruler) shapes.push(ruler);
    const crosshair = this.crosshairPixel();
    if (crosshair) {
      shapes.push({
        type: "crosshair",
        points: [crosshair],
        color: this.options.color("--ft-2"),
        lineStyle: "dashed",
        width: 1,
        selected: false,
      });
    }
    return shapes;
  }

  private crosshairPixel(): Px | null {
    const { crosshair } = this.state;
    return crosshair ? (this.toPixels({ points: [crosshair] } as ChartDrawing)?.[0] ?? null) : null;
  }

  private fibLevels(drawing: ChartDrawing): { y: number; label: string }[] {
    const [first, second] = drawing.points;
    const series = this.params?.series;
    if (!series) return [];
    return fibLevelPrices(first.price, second.price).flatMap(({ level, price }) => {
      const y = series.priceToCoordinate(price);
      return y === null ? [] : [{ y, label: `${level} (${this.formatPrice(price)})` }];
    });
  }

  private ruler(): RenderShape | null {
    const { measure } = this.state;
    if (!measure || measure.length < 2) return null;
    const pixels = this.toPixels({ points: measure } as ChartDrawing);
    if (!pixels) return null;
    const stats = measureStats(measure[0], measure[1]);
    const color = this.options.color(stats.change >= 0 ? "--positive" : "--negative");
    return {
      type: "measure",
      points: pixels,
      color,
      lineStyle: "solid",
      width: 1,
      selected: false,
      fill: withAlpha(color, 0.12),
      label: this.options.measureLabel(stats, this.formatPrice),
    };
  }

  paneViews(): IPrimitivePaneView[] {
    return [
      {
        renderer: () => ({
          draw: (target: DrawTarget) =>
            target.useMediaCoordinateSpace(({ context, mediaSize }) =>
              drawShapes(context as unknown as DrawContext, this.shapes(), mediaSize, this.options.color("--background"))
            ),
        }),
      },
    ];
  }

  priceAxisViews(): ISeriesPrimitiveAxisView[] {
    const series = this.params?.series;
    if (!series) return [];
    const views = this.visibleDrawings()
      .filter((d) => d.type === "horizontal_line")
      .map((d) => {
        const price = d.points[0].price;
        return this.axisView(series.priceToCoordinate(price), series.priceFormatter().format(price), this.lineColors(d));
      });
    const { crosshair } = this.state;
    if (crosshair) {
      const y = this.crosshairPixel()?.y ?? null;
      views.push(this.axisView(y, series.priceFormatter().format(crosshair.price), this.crosshairColors()));
    }
    return views;
  }

  timeAxisViews(): ISeriesPrimitiveAxisView[] {
    const views = this.visibleDrawings()
      .filter((d) => d.type === "vertical_line")
      .map((d) => {
        const x = this.toPixels(d)?.[0].x ?? null;
        return this.axisView(x, this.options.formatTime(d.points[0].time), this.lineColors(d));
      });
    const { crosshair } = this.state;
    if (crosshair) {
      const x = this.crosshairPixel()?.x ?? null;
      views.push(this.axisView(x, this.options.formatTime(crosshair.time), this.crosshairColors()));
    }
    return views;
  }

  private lineColors(drawing: ChartDrawing): AxisColors {
    return { text: this.options.color("--background"), back: this.colorOf(drawing) };
  }

  private crosshairColors(): AxisColors {
    return { text: this.options.color("--ft-1"), back: this.options.color("--background-tertiary") };
  }

  private axisView(coordinate: number | null, text: string, colors: AxisColors): ISeriesPrimitiveAxisView {
    return {
      coordinate: () => coordinate ?? -1,
      text: () => text,
      textColor: () => colors.text,
      backColor: () => colors.back,
      visible: () => coordinate !== null,
    };
  }
}
