import { monthKeyId, monthLabel, parseMonthKey, shiftMonth, type MonthKey } from '../lib/roster';

export function MonthPicker({
  value,
  onChange,
  label = 'Roster period',
}: {
  value: MonthKey;
  onChange: (next: MonthKey) => void;
  label?: string;
}) {
  return (
    <div>
      <span className="label">{label}</span>
      <div className="flex items-stretch">
        <button
          type="button"
          className="btn-ghost min-h-11 border-r-0 px-3 text-[10px]"
          onClick={() => onChange(shiftMonth(value, -1))}
          aria-label="Previous month"
        >
          Prev
        </button>
        <input
          type="month"
          className="input w-[10.5rem] border-x-0 text-center font-mono text-[12px]"
          value={monthKeyId(value)}
          min="2000-01"
          max="2100-12"
          aria-label={label}
          onChange={(event) => {
            if (event.target.value) {
              onChange(parseMonthKey(event.target.value));
            }
          }}
        />
        <button
          type="button"
          className="btn-ghost min-h-11 border-l-0 px-3 text-[10px]"
          onClick={() => onChange(shiftMonth(value, 1))}
          aria-label="Next month"
        >
          Next
        </button>
      </div>
      <p className="mt-1 font-mono text-[9px] uppercase tracking-[0.16em] text-ink-muted">
        {monthLabel(value)}
      </p>
    </div>
  );
}
