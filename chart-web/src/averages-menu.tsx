import { useState } from "react";

import { AVERAGE_COLORS, MAX_AVERAGES, MAX_DAYS, PRESETS } from "@/lib/averages";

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
        <h2>Medias móviles</h2>
        <p>Cada punto es la media de tus datos de los días anteriores. Puedes ver hasta {MAX_AVERAGES} a la vez.</p>
        <div className="chips">
          {options.map((option) => {
            const index = averages.indexOf(option);
            return (
              <button key={option} aria-pressed={index >= 0} disabled={index < 0 && full} onClick={() => onToggle(option)}>
                {index >= 0 && <span className="swatch" style={{ background: `var(${AVERAGE_COLORS[index]})` }} />}
                {option} días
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
            placeholder="Otro número de días"
            aria-label="Número de días"
            value={typed}
            onChange={(event) => setTyped(event.target.value)}
          />
          <button type="submit" disabled={full || !Number.isInteger(days) || days < 2 || days > MAX_DAYS || averages.includes(days)}>
            Añadir
          </button>
        </form>
      </div>
    </div>
  );
}
