import { useState } from "react";

import { AVERAGE_COLORS, MAX_AVERAGES, MAX_DAYS, PRESETS } from "@/lib/averages";
import { t } from "@/lib/lang";

interface Props {
  averages: number[];
  onToggle: (days: number) => void;
  onClose: () => void;
}

/** Which moving averages to draw: the usual ranges, or any number of days. */
export function AveragesSheet({ averages, onToggle, onClose }: Props) {
  const [typed, setTyped] = useState("");
  const days = Number(typed);
  const full = averages.length >= MAX_AVERAGES;
  const options = [...new Set<number>([...PRESETS, ...averages])].sort((a, b) => a - b);
  return (
    <div className="scrim" onClick={onClose}>
      <div className="sheet" onClick={(event) => event.stopPropagation()}>
        <h2>{t("Medias móviles", "Moving averages")}</h2>
        <p>
          {t(
            `Cada punto es la media de tus datos de los días anteriores. Puedes ver hasta ${MAX_AVERAGES} a la vez.`,
            `Each point is the mean of your readings over the days before it. You can see up to ${MAX_AVERAGES} at once.`
          )}
        </p>
        <div className="chips">
          {options.map((option) => {
            const index = averages.indexOf(option);
            return (
              <button key={option} aria-pressed={index >= 0} disabled={index < 0 && full} onClick={() => onToggle(option)}>
                {index >= 0 && <span className="swatch" style={{ background: `var(${AVERAGE_COLORS[index]})` }} />}
                {option} {t("días", "days")}
              </button>
            );
          })}
        </div>
        <form
          className="row"
          onSubmit={(event) => {
            event.preventDefault();
            onToggle(days);
            setTyped("");
          }}
        >
          <input
            type="number"
            inputMode="numeric"
            min={2}
            max={MAX_DAYS}
            placeholder={t("Otro número de días", "Another number of days")}
            aria-label={t("Número de días", "Number of days")}
            value={typed}
            onChange={(event) => setTyped(event.target.value)}
          />
          <button type="submit" disabled={full || !Number.isInteger(days) || days < 2 || days > MAX_DAYS || averages.includes(days)}>
            {t("Añadir", "Add")}
          </button>
        </form>
      </div>
    </div>
  );
}
