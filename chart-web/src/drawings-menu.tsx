import {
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

import { t } from "@/lib/lang";
import type { DrawingTool } from "@/lib/chart-drawings/types";

const TOOLS: [DrawingTool, string, string, LucideIcon][] = [
  ["measure", "Medir", "Measure", Ruler],
  ["trend_line", "Línea de tendencia", "Trend line", TrendingUp],
  ["ray", "Rayo", "Ray", MoveUpRight],
  ["horizontal_line", "Línea horizontal", "Horizontal line", Minus],
  ["vertical_line", "Línea vertical", "Vertical line", SeparatorVertical],
  ["rectangle", "Rectángulo", "Rectangle", RectangleHorizontal],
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
  const Armed = TOOLS.find(([id]) => id === tool)?.[3];
  return (
    <>
      {Armed ? (
        <button className="icon on" aria-label={t("Dejar de dibujar", "Stop drawing")} onClick={() => onTool(null)}>
          <Armed size={22} />
        </button>
      ) : (
        <button className="icon" aria-label={t("Dibujos", "Drawings")} onClick={() => onSheet("tools")}>
          <PencilLine size={22} />
        </button>
      )}
      {sheet && (
        <div className="scrim" onClick={() => onSheet(null)}>
          <div className="sheet" onClick={(event) => event.stopPropagation()}>
            {sheet === "tools" ? (
              <>
                <h2>{t("Dibujos", "Drawings")}</h2>
                {TOOLS.map(([id, es, en, Icon]) => (
                  <button
                    key={id}
                    className="tool"
                    onClick={() => {
                      onSheet(null);
                      onTool(id);
                    }}
                  >
                    <Icon size={20} />
                    {t(es, en)}
                  </button>
                ))}
                <div className="row">
                  <button aria-label={t("Imán", "Magnet")} aria-pressed={magnet} onClick={() => onMagnet(!magnet)}>
                    <Magnet size={20} />
                    {magnet ? t("Activado", "On") : t("Desactivado", "Off")}
                  </button>
                  <button
                    className="square danger"
                    aria-label={t("Eliminar todos los dibujos", "Remove all drawings")}
                    disabled={!hasDrawings}
                    onClick={() => onSheet("confirm")}
                  >
                    <Trash size={20} />
                  </button>
                </div>
              </>
            ) : (
              <>
                <h2>{t("¿Eliminar todos los dibujos?", "Remove all drawings?")}</h2>
                <p>
                  {t(
                    "Se borran todos los dibujos de este gráfico. Aún puedes deshacerlo mientras el gráfico esté abierto.",
                    "Every drawing on this chart is deleted. You can still undo it while the chart is open."
                  )}
                </p>
                <div className="row">
                  <button onClick={() => onSheet(null)}>{t("Cancelar", "Cancel")}</button>
                  <button
                    className="danger"
                    onClick={() => {
                      onSheet(null);
                      onRemoveAll();
                    }}
                  >
                    {t("Eliminar todos", "Remove all")}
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
