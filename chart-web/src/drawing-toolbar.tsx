import { Copy, Lock, LockOpen, Trash } from "lucide-react";
import { useState } from "react";

import { DRAWING_COLOR_TOKEN, DRAWING_COLORS } from "@/lib/chart-drawings/palette";
import { t } from "@/lib/lang";
import type { ChartDrawing, DrawingColor, DrawingLineStyle } from "@/lib/chart-drawings/types";

type Panel = "color" | "line" | "width";

const LINE_STYLES: [DrawingLineStyle, () => string, string | undefined][] = [
  ["solid", () => t("Línea continua", "Solid line"), undefined],
  ["dashed", () => t("Línea discontinua", "Dashed line"), "5 3"],
  ["dotted", () => t("Línea punteada", "Dotted line"), "1 3"],
];
const WIDTHS = [1, 2, 3, 4] as const;
const COLOR_NAME: Record<DrawingColor, () => string> = {
  blue: () => t("Azul", "Blue"),
  light_blue: () => t("Azul claro", "Light blue"),
  purple: () => t("Morado", "Purple"),
  green: () => t("Verde", "Green"),
  red: () => t("Rojo", "Red"),
  amber: () => t("Ámbar", "Amber"),
  white: () => t("Blanco", "White"),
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
    <div className="toolbar" role="toolbar" aria-label={t("Dibujo", "Drawing")}>
      <div>
        <button aria-label="Color" aria-expanded={panel === "color"} onClick={() => toggle("color")}>
          <Swatch color={style.color} />
        </button>
        <button aria-label={t("Estilo de línea", "Line style")} aria-expanded={panel === "line"} onClick={() => toggle("line")}>
          <Line dash={dash} width={1.5} />
        </button>
        <button aria-label={t("Grosor", "Thickness")} aria-expanded={panel === "width"} onClick={() => toggle("width")}>
          <Line width={style.width} />
        </button>
        <i />
        <button
          aria-label={drawing.locked ? t("Desbloquear", "Unlock") : t("Bloquear", "Lock")}
          aria-pressed={drawing.locked}
          onClick={() => onChange({ ...drawing, locked: !drawing.locked })}
        >
          {drawing.locked ? <Lock size={20} /> : <LockOpen size={20} />}
        </button>
        <button aria-label={t("Duplicar", "Duplicate")} onClick={onDuplicate}>
          <Copy size={20} />
        </button>
        <button aria-label={t("Eliminar", "Delete")} className="danger" onClick={onDelete}>
          <Trash size={20} />
        </button>
      </div>
      {panel === "color" && (
        <div>
          {DRAWING_COLORS.map((color) => (
            <button key={color} aria-label={COLOR_NAME[color]()} aria-pressed={style.color === color} onClick={() => setStyle({ color })}>
              <Swatch color={color} />
            </button>
          ))}
        </div>
      )}
      {panel === "line" && (
        <div>
          {LINE_STYLES.map(([id, name, sample]) => (
            <button key={id} aria-label={name()} aria-pressed={style.line_style === id} onClick={() => setStyle({ line_style: id })}>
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
