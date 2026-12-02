import type { ReactNode } from 'react';
import { dayNumber, initials, isSunday, weekdayShort } from '../lib/roster';
import type { RosterEntry } from '../types';
import { EmptyState } from './ui';

export interface RosterDayGridRow {
  key: string;
  label: string;
  meta?: string;
  entries: RosterEntry[];
}

/**
 * Shared month grid used by the pod, brand and process planning views. Rows are
 * the resource being viewed (people, processes or brands) and columns are the
 * days of the month. Cells may be interactive for administrators.
 */
export function RosterDayGrid({
  days,
  rows,
  canEdit,
  onEdit,
  renderEntry,
  emptyTitle,
  emptyBody,
}: {
  days: string[];
  rows: RosterDayGridRow[];
  canEdit: boolean;
  onEdit: (entry: RosterEntry) => void;
  renderEntry?: (entry: RosterEntry) => ReactNode;
  emptyTitle: string;
  emptyBody: string;
}) {
  if (rows.length === 0) {
    return (
      <div className="px-4 py-6">
        <EmptyState title={emptyTitle} body={emptyBody} />
      </div>
    );
  }

  return (
    <div className="max-h-[70vh] overflow-auto">
      <table className="w-full border-collapse text-left">
        <thead>
          <tr>
            <th
              scope="col"
              className="sticky left-0 top-0 z-30 min-w-[13rem] border-b border-r border-line bg-paper-deep px-3 py-2 text-left font-mono text-[9px] uppercase tracking-[0.16em] text-ink-muted"
            >
              Resource
            </th>
            {days.map((day) => (
              <th
                key={day}
                scope="col"
                className={`sticky top-0 z-20 min-w-[2.45rem] border-b border-line px-1 py-1.5 text-center font-mono ${
                  isSunday(day) ? 'bg-paper text-ink-muted' : 'bg-paper-deep text-ink-muted'
                }`}
              >
                <span className="block text-[8px] uppercase tracking-[0.08em]">
                  {weekdayShort(day)}
                </span>
                <span className="block text-[10px] text-ink">{dayNumber(day)}</span>
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {rows.map((row) => {
            const byDate = new Map<string, RosterEntry[]>();
            for (const entry of row.entries) {
              const list = byDate.get(entry.workDate) ?? [];
              list.push(entry);
              byDate.set(entry.workDate, list);
            }
            return (
              <tr key={row.key} className="border-b border-line/60">
                <th
                  scope="row"
                  className="sticky left-0 z-10 min-w-[13rem] border-r border-line bg-paper-card px-3 py-2.5 text-left align-top font-normal"
                >
                  <span className="block truncate font-sans text-xs font-semibold text-ink">
                    {row.label}
                  </span>
                  {row.meta && (
                    <span className="mt-0.5 block truncate font-mono text-[9px] uppercase tracking-[0.1em] text-ink-muted">
                      {row.meta}
                    </span>
                  )}
                </th>
                {days.map((day) => {
                  const cell = byDate.get(day) ?? [];
                  const label =
                    cell.length > 0
                      ? cell
                          .map(
                            (entry) =>
                              `${entry.employeeName} · ${entry.brandName} / ${entry.processName}`,
                          )
                          .join(', ')
                      : 'No placement';
                  return (
                    <td
                      key={day}
                      title={label}
                      className={`border-l border-line/40 px-0.5 py-1.5 text-center align-middle ${
                        isSunday(day) ? 'bg-paper/70' : ''
                      }`}
                    >
                      <div className="flex flex-wrap items-center justify-center gap-0.5">
                        {cell.map((entry) =>
                          canEdit ? (
                            <button
                              key={entry.id}
                              type="button"
                              title={`${entry.employeeName} · ${entry.brandName} / ${entry.processName} · click to edit`}
                              className="inline-flex h-5 min-w-[1.4rem] items-center justify-center border border-line bg-paper px-1 font-mono text-[8px] text-ink hover:border-teal hover:text-teal-deep"
                              onClick={() => onEdit(entry)}
                            >
                              {renderEntry ? renderEntry(entry) : initials(entry.employeeName)}
                            </button>
                          ) : (
                            <span
                              key={entry.id}
                              title={`${entry.employeeName} · ${entry.brandName} / ${entry.processName}`}
                              className="inline-flex h-5 min-w-[1.4rem] items-center justify-center border border-line bg-paper px-1 font-mono text-[8px] text-ink"
                            >
                              {renderEntry ? renderEntry(entry) : initials(entry.employeeName)}
                            </span>
                          ),
                        )}
                        {cell.length === 0 && (
                          <span className="font-mono text-[9px] text-ink-muted/40">·</span>
                        )}
                      </div>
                    </td>
                  );
                })}
              </tr>
            );
          })}
        </tbody>
      </table>
    </div>
  );
}
