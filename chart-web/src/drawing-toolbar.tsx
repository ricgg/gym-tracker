import { Copy, Lock, LockOpen, Trash } from "lucide-react";
import { useState } from "react";

import { DRAWING_COLOR_TOKEN, DRAWING_COLORS } from "@/lib/chart-drawings/palette";
import type { ChartDrawing, DrawingColor, DrawingLineStyle } from "@/lib/chart-drawings/types";

type Panel = "color" | "line" | "width";

const LINE_STYLES: [DrawingLineStyle, string, string | undefined][] = [
  ["solid", "Línea continua", undefined],
  ["dashed", "Línea discontinua", "5 3"],
  ["dotted", "Línea punteada", "1 3"],
];
const WIDTHS = [1, 2, 3, 4] as const;
const COLOR_NAME: Record<DrawingColor, string> = {
  blue: "Azul",
  light_blue: "Azul claro",
  purple: "Morado",
  green: "Verde",
  red: "Rojo",
  amber: "Ámbar",
  white: "Blanco",
};

const Line = ({ dash, width }: { dash?: string; width: number }) => (
  <svg viewBox="0 0 20 20" width="20" height="20" aria-hidden>
    <line x1="2" y1="10" x2="18" y2="10" stroke="currentColor" strokeWidth={width} strokeDasharray={dash} strokeLinecap="round" />
  </svg>
);
const Swatch = ({ color }: { color: DrawingColor }) => (
  <span className="swatch" style={{ background: `var(${DRAWING_COLOR_TOKEN[color]})` }} />
);

interface Props {
  drawing: ChartDrawing;
  onChange: (drawing: ChartDrawing) => void;
  onDuplicate: () => void;
  onDelete: () => void;
}

/** The selected drawing's toolbar: colour, line, thickness, lock, duplicate and delete. */
export function DrawingToolbar({ drawing, onChange, onDuplicate, onDelete }: Props) {
  const [panel, setPanel] = useState<Panel | null>(null);
  const { style } = drawing;
  const toggle = (next: Panel) => setPanel((open) => (open === next ? null : next));
  const setStyle = (change: Partial<ChartDrawing["style"]>) => {
    setPanel(null);
    onChange({ ...drawing, style: { ...style, ...change } } as ChartDrawing);
  };
  const dash = LINE_STYLES.find(([id]) => id === style.line_style)?.[2];

  return (
    <div className="toolbar" role="toolbar" aria-label="Dibujo">
      <div>
        <button aria-label="Color" aria-expanded={panel === "color"} onClick={() => toggle("color")}>
          <Swatch color={style.color} />
        </button>
        <button aria-label="Estilo de línea" aria-expanded={panel === "line"} onClick={() => toggle("line")}>
          <Line dash={dash} width={1.5} />
        </button>
        <button aria-label="Grosor" aria-expanded={panel === "width"} onClick={() => toggle("width")}>
          <Line width={style.width} />
        </button>
        <i />
        <button
          aria-label={drawing.locked ? "Desbloquear" : "Bloquear"}
          aria-pressed={drawing.locked}
          onClick={() => onChange({ ...drawing, locked: !drawing.locked })}
        >
          {drawing.locked ? <Lock size={20} /> : <LockOpen size={20} />}
        </button>
        <button aria-label="Duplicar" onClick={onDuplicate}>
          <Copy size={20} />
        </button>
        <button aria-label="Eliminar" className="danger" onClick={onDelete}>
          <Trash size={20} />
        </button>
      </div>
      {panel === "color" && (
        <div>
          {DRAWING_COLORS.map((color) => (
            <button key={color} aria-label={COLOR_NAME[color]} aria-pressed={style.color === color} onClick={() => setStyle({ color })}>
              <Swatch color={color} />
            </button>
          ))}
        </div>
      )}
      {panel === "line" && (
        <div>
          {LINE_STYLES.map(([id, name, sample]) => (
            <button key={id} aria-label={name} aria-pressed={style.line_style === id} onClick={() => setStyle({ line_style: id })}>
              <Line dash={sample} width={1.5} />
            </button>
          ))}
        </div>
      )}
      {panel === "width" && (
        <div>
          {WIDTHS.map((width) => (
            <button key={width} aria-label={`${width} px`} aria-pressed={style.width === width} onClick={() => setStyle({ width })}>
              <Line width={width} />
            </button>
          ))}
        </div>
      )}
    </div>
  );
}
