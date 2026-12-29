import { ArrowLeft, Redo2, Undo2 } from "lucide-react";
import { useEffect, useMemo, useReducer, useRef, useState } from "react";
import { createRoot } from "react-dom/client";

import { PriceHistoryChart, type PriceChartApi } from "@/components/shared/charts/price-history";
import { useChartDrawing } from "@/hooks/use-chart-drawing";
import { translate } from "@/lib/chart-drawings/geometry";
import { historyReducer, initialHistory, type HistoryAction } from "@/lib/chart-drawings/history";
import { DEFAULT_DRAWING_STYLE } from "@/lib/chart-drawings/palette";
import { pointCount, type ChartDrawing, type DrawingTool } from "@/lib/chart-drawings/types";
import { AVERAGE_COLORS, parseAverages, toggleAverage } from "@/lib/averages";
import { chartMinMove } from "@/lib/chart-min-move";
import { chartWindow } from "@/lib/chart-window";
import { locale, setLang, t } from "@/lib/lang";
import { dailyBars, movingAverage } from "@/lib/daily-bars";
import { AveragesSheet } from "./averages-menu";
import { DrawingsMenu, type Sheet } from "./drawings-menu";
import { DrawingToolbar } from "./drawing-toolbar";
import { closeChart, loadInput, saveDrawings, saveRange, type ChartInput } from "./host";
import "./styles.css";

const DAY = 86400;
const RANGES: [string, number | null][] = [
  ["7D", 7],
  ["1M", 30],
  ["3M", 91],
  ["6M", 182],
  ["1Y", 365],
  ["ALL", null],
];
const MAGNET_KEY = "chartDrawings.magnet";
const DUPLICATE_OFFSET_BARS = 5;

const number = () => new Intl.NumberFormat(locale(), { maximumFractionDigits: 2 });
const percentage = () => new Intl.NumberFormat(locale(), { maximumFractionDigits: 2, signDisplay: "always" });
const shortDate = () => new Intl.DateTimeFormat(locale(), { day: "numeric", month: "short", year: "2-digit", timeZone: "UTC" });
const longDate = () => new Intl.DateTimeFormat(locale(), { day: "numeric", month: "short", year: "numeric", timeZone: "UTC" });
const formatTime = (time: number) => shortDate().format(new Date(time * 1000));
const formatDay = (time: number) => longDate().format(new Date(time * 1000));
const formatValue = (value: number) => number().format(value);
const newId = () => `${Date.now().toString(36)}${Math.random().toString(36).slice(2, 8)}`;

function App({ input }: { input: ChartInput }) {
  const bars = useMemo(() => dailyBars(input.points), [input.points]);
  const byTime = useMemo(() => new Map(bars.map((bar) => [bar.time, bar])), [bars]);
  const minMove = useMemo(() => chartMinMove(bars.map((bar) => bar.value)), [bars]);
  const [history, dispatch] = useReducer(historyReducer<ChartDrawing[]>, input.drawings, initialHistory);
  const [tool, setTool] = useState<DrawingTool | null>(null);
  const [selectedId, setSelectedId] = useState<string | null>(null);
  const [sheet, setSheet] = useState<Sheet>(null);
  const [api, setApi] = useState<PriceChartApi | null>(null);
  const [magnet, setMagnet] = useState(() => localStorage.getItem(MAGNET_KEY) !== "off");
  const averagesKey = `averages.${input.key}`;
  const [days, setDays] = useState(() => parseAverages(localStorage.getItem(averagesKey), input.averages));
  const [pickingAverages, setPickingAverages] = useState(false);
  const [range, setRange] = useState(input.range);
  const [snap, setSnap] = useState(0);
  const [hovered, setHovered] = useState<number | null>(null);

  const drawings = history.present;
  const selected = drawings.find((d) => d.id === selectedId) ?? null;
  const apply = (action: HistoryAction<ChartDrawing[]>) => {
    const next = historyReducer(history, action);
    if (next === history) return;
    dispatch(action);
    saveDrawings(next.present);
  };
  const commit = (value: ChartDrawing[]) => apply({ type: "commit", value });

  const { placedPoints } = useChartDrawing({
    api,
    drawings,
    selectedId,
    tool,
    magnet,
    newStyle: DEFAULT_DRAWING_STYLE,
    formatTime,
    measureLabel: ({ change, percent, days }, format) => {
      const sign = change > 0 ? "+" : change < 0 ? "-" : "";
      const parts = [`${sign}${format(Math.abs(change))} ${input.unit}`.trim()];
      if (percent !== null) parts.push(`(${percentage().format(percent)} %)`);
      return `${parts.join(" ")} · ${days} ${days === 1 ? t("día", "day") : t("días", "days")}`;
    },
    onCommit: commit,
    onSelect: setSelectedId,
    onToolDone: (created) => {
      setTool(null);
      if (created) setSelectedId(created.id);
    },
  });

  // Back puts away what is open first; only then does the app close the chart.
  const backRef = useRef<() => boolean>(() => false);
  useEffect(() => {
    backRef.current = () => {
      if (pickingAverages) setPickingAverages(false);
      else if (sheet) setSheet(null);
      else if (tool) setTool(null);
      else if (selectedId) setSelectedId(null);
      else return false;
      return true;
    };
  });
  useEffect(() => {
    window.onHostBack = () => backRef.current();
  }, []);

  const averages = useMemo(() => days.map((n, i) => ({ color: AVERAGE_COLORS[i], data: movingAverage(bars, n) })), [bars, days]);
  const visibleRange = useMemo(() => {
    const days = RANGES.find(([name]) => name === range)?.[1];
    if (!days || bars.length === 0) return bars.length ? { from: bars[0].time, to: bars[bars.length - 1].time } : undefined;
    const from = new Date((bars[bars.length - 1].time - days * DAY) * 1000).toISOString().slice(0, 10);
    const window = chartWindow(bars, from);
    return window && { from: Math.max(window.from, bars[0].time), to: window.to };
  }, [bars, range]);

  const shown = (hovered !== null && byTime.get(hovered)) || bars[bars.length - 1];
  const hint =
    tool &&
    (pointCount(tool) === 1
      ? t("Arrastra para apuntar, toca para colocarla", "Drag to aim, tap to place it")
      : placedPoints
        ? t("Arrastra para apuntar, toca para colocar el final", "Drag to aim, tap to place the end")
        : t("Arrastra para apuntar, toca para colocar el inicio", "Drag to aim, tap to place the start"));

  return (
    <div className="view">
      <header>
        <button className="icon plain" aria-label={t("Volver", "Back")} onClick={closeChart}>
          <ArrowLeft size={24} />
        </button>
        <div className="heading">
          <b>{input.title}</b>
          {shown && (
            <span>
              {formatDay(shown.time)} · {shown.measured ? "" : "≈ "}
              {formatValue(shown.value)} {input.unit}
            </span>
          )}
        </div>
        {(history.past.length > 0 || history.future.length > 0) && (
          <>
            <button className="icon" aria-label={t("Deshacer", "Undo")} disabled={!history.past.length} onClick={() => apply({ type: "undo" })}>
              <Undo2 size={20} />
            </button>
            <button className="icon" aria-label={t("Rehacer", "Redo")} disabled={!history.future.length} onClick={() => apply({ type: "redo" })}>
              <Redo2 size={20} />
            </button>
          </>
        )}
      </header>
      <main>
        {bars.length === 0 ? (
          <div className="empty">{t("Aún no hay datos para este gráfico.", "There is no data for this chart yet.")}</div>
        ) : (
          <PriceHistoryChart
            bars={bars}
            averages={averages}
            minMove={minMove}
            format={formatValue}
            visibleRange={visibleRange}
            snap={snap}
            onReady={setApi}
            onHover={setHovered}
          />
        )}
        <div className="overlay">
          {hint ? (
            <p className="hint">{hint}</p>
          ) : selected ? (
            <DrawingToolbar
              key={selected.id}
              drawing={selected}
              onChange={(changed) => commit(drawings.map((d) => (d.id === changed.id ? changed : d)))}
              onDuplicate={() => {
                const moved = api ? translate(selected, DUPLICATE_OFFSET_BARS, 0, api.bars) : selected;
                const copy = { ...moved, id: newId(), locked: false } as ChartDrawing;
                commit([...drawings, copy]);
                setSelectedId(copy.id);
              }}
              onDelete={() => {
                setSelectedId(null);
                commit(drawings.filter((d) => d.id !== selected.id));
              }}
            />
          ) : null}
        </div>
      </main>
      <footer>
        <div className="ranges">
          {RANGES.map(([name]) => (
            <button
              key={name}
              aria-pressed={range === name}
              onClick={() => {
                setRange(name);
                saveRange(name);
                setSnap((n) => n + 1);
              }}
            >
              {name === "ALL" ? t("Todo", "All") : name === "1Y" ? t("1A", "1Y") : name}
            </button>
          ))}
          {bars.length > 0 && (
            <button aria-pressed={days.length > 0} onClick={() => setPickingAverages(true)}>
              {days.length === 0
                ? t("Medias", "Averages")
                : days.map((n, i) => (
                    <b key={n} style={{ color: `var(${AVERAGE_COLORS[i]})`, fontWeight: 500 }}>
                      {i > 0 && " · "}
                      {n}d
                    </b>
                  ))}
            </button>
          )}
        </div>
        {bars.length > 0 && (
          <DrawingsMenu
            sheet={sheet}
            onSheet={setSheet}
            tool={tool}
            onTool={(next) => {
              setSelectedId(null);
              setTool(next);
            }}
            magnet={magnet}
            onMagnet={(on) => {
              setMagnet(on);
              localStorage.setItem(MAGNET_KEY, on ? "on" : "off");
            }}
            hasDrawings={drawings.length > 0}
            onRemoveAll={() => {
              setSelectedId(null);
              commit([]);
            }}
          />
        )}
      </footer>
      {pickingAverages && (
        <AveragesSheet
          averages={days}
          onToggle={(n) => {
            const next = toggleAverage(days, n);
            setDays(next);
            localStorage.setItem(averagesKey, JSON.stringify(next));
          }}
          onClose={() => setPickingAverages(false)}
        />
      )}
    </div>
  );
}

const input = loadInput();
setLang(input.lang);
document.documentElement.dataset.theme = input.theme;
createRoot(document.getElementById("root")!).render(<App input={input} />);
