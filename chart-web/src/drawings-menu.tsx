import {
  ChartNoAxesGantt,
  Magnet,
  Minus,
  MoveUpRight,
  PencilLine,
  RectangleHorizontal,
  Ruler,
  SeparatorVertical,
  Trash,
  TrendingUp,
  type LucideIcon,
} from "lucide-react";

import type { DrawingTool } from "@/lib/chart-drawings/types";

const TOOLS: [DrawingTool, string, LucideIcon][] = [
  ["measure", "Medir", Ruler],
  ["trend_line", "Línea de tendencia", TrendingUp],
  ["ray", "Rayo", MoveUpRight],
  ["horizontal_line", "Línea horizontal", Minus],
  ["vertical_line", "Línea vertical", SeparatorVertical],
  ["fib_retracement", "Retroceso de Fibonacci", ChartNoAxesGantt],
  ["rectangle", "Rectángulo", RectangleHorizontal],
];

export type Sheet = "tools" | "confirm" | null;

interface Props {
  sheet: Sheet;
  onSheet: (sheet: Sheet) => void;
  tool: DrawingTool | null;
  onTool: (tool: DrawingTool | null) => void;
  magnet: boolean;
  onMagnet: (on: boolean) => void;
  hasDrawings: boolean;
  onRemoveAll: () => void;
}

/** The pencil: opens the tools; with one armed it shows that tool, and a tap puts it away. */
export function DrawingsMenu({ sheet, onSheet, tool, onTool, magnet, onMagnet, hasDrawings, onRemoveAll }: Props) {
  const Armed = TOOLS.find(([id]) => id === tool)?.[2];
  return (
    <>
      {Armed ? (
        <button className="icon on" aria-label="Dejar de dibujar" onClick={() => onTool(null)}>
          <Armed size={22} />
        </button>
      ) : (
        <button className="icon" aria-label="Dibujos" onClick={() => onSheet("tools")}>
          <PencilLine size={22} />
        </button>
      )}
      {sheet && (
        <div className="scrim" onClick={() => onSheet(null)}>
          <div className="sheet" onClick={(event) => event.stopPropagation()}>
            {sheet === "tools" ? (
              <>
                <h2>Dibujos</h2>
                {TOOLS.map(([id, name, Icon]) => (
                  <button
                    key={id}
                    className="tool"
                    onClick={() => {
                      onSheet(null);
                      onTool(id);
                    }}
                  >
                    <Icon size={20} />
                    {name}
                  </button>
                ))}
                <div className="row">
                  <button aria-label="Imán" aria-pressed={magnet} onClick={() => onMagnet(!magnet)}>
                    <Magnet size={20} />
                    {magnet ? "Activado" : "Desactivado"}
                  </button>
                  <button
                    className="square danger"
                    aria-label="Eliminar todos los dibujos"
                    disabled={!hasDrawings}
                    onClick={() => onSheet("confirm")}
                  >
                    <Trash size={20} />
                  </button>
                </div>
              </>
            ) : (
              <>
                <h2>¿Eliminar todos los dibujos?</h2>
                <p>Se borran todos los dibujos de este gráfico. Aún puedes deshacerlo mientras el gráfico esté abierto.</p>
                <div className="row">
                  <button onClick={() => onSheet(null)}>Cancelar</button>
                  <button
                    className="danger"
                    onClick={() => {
                      onSheet(null);
                      onRemoveAll();
                    }}
                  >
                    Eliminar todos
                  </button>
                </div>
              </>
            )}
          </div>
        </div>
      )}
    </>
  );
}
