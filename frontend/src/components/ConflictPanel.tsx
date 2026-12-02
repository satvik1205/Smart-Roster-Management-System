import type { ConflictType, RosterConflict } from '../types';
import { conflictTypeLabel, formatDay, pluralize } from '../lib/roster';
import { EmptyState } from './ui';

const COVERAGE_TYPES: ConflictType[] = [
  'NO_AVAILABLE_EMPLOYEE',
  'INSUFFICIENT_COVERAGE',
  'COVERAGE_GAP',
];

export interface PendingFix {
  conflictId: number;
  employeeId: number;
}

export function ConflictPanel({
  conflicts,
  canFix,
  fixing,
  onFix,
  title = 'Conflict panel',
}: {
  conflicts: RosterConflict[];
  canFix: boolean;
  fixing: PendingFix | null;
  onFix: (conflict: RosterConflict, employeeId: number) => void;
  title?: string;
}) {
  const high = conflicts.filter((conflict) => conflict.severity === 'HIGH').length;
  const low = conflicts.length - high;

  return (
    <section className="panel" aria-label="Roster conflicts">
      <header className="flex items-start justify-between gap-3 border-b border-line px-4 py-3.5">
        <div>
          <p className="eyebrow">{title}</p>
          <p className="mt-1 font-sans text-sm font-medium tracking-tight text-ink">
            {conflicts.length} open {pluralize(conflicts.length, 'conflict')}
          </p>
        </div>
        <div className="flex items-center gap-2">
          <span className="chip border-rust/30 bg-rust-soft text-rust">{high} high</span>
          <span className="chip border-amber/30 bg-amber-soft text-amber">{low} low</span>
        </div>
      </header>

      {conflicts.length === 0 ? (
        <div className="px-4 py-5">
          <EmptyState
            title="No conflicts recorded"
            body="Validation found no coverage, rule or overlap issues for this month."
          />
        </div>
      ) : (
        <ul className="max-h-[38rem] divide-y divide-line/60 overflow-y-auto">
          {conflicts.map((conflict) => (
            <ConflictRow
              key={conflict.id}
              conflict={conflict}
              canFix={canFix}
              fixing={fixing}
              onFix={onFix}
            />
          ))}
        </ul>
      )}

      {!canFix && conflicts.length > 0 && (
        <div className="border-t border-line bg-paper/60 px-4 py-3">
          <p className="font-mono text-[9px] uppercase tracking-[0.14em] text-ink-muted">
            Read-only view · admins resolve conflicts
          </p>
        </div>
      )}
    </section>
  );
}

function ConflictRow({
  conflict,
  canFix,
  fixing,
  onFix,
}: {
  conflict: RosterConflict;
  canFix: boolean;
  fixing: PendingFix | null;
  onFix: (conflict: RosterConflict, employeeId: number) => void;
}) {
  const fixable = canFix && COVERAGE_TYPES.includes(conflict.type) && conflict.backups.length > 0;
  const rowBusy = fixing?.conflictId === conflict.id;

  return (
    <li className="border-l-2 border-amber px-4 py-3.5">
      <div className="flex flex-wrap items-center justify-between gap-x-3 gap-y-1">
        <span className="font-mono text-[10px] uppercase tracking-[0.14em] text-ink-muted">
          {formatDay(conflict.workDate)}
        </span>
        <span
          className={`font-mono text-[9px] uppercase tracking-[0.16em] ${
            conflict.severity === 'HIGH' ? 'text-rust' : 'text-amber'
          }`}
        >
          {conflict.severity} · {conflictTypeLabel(conflict.type)}
        </span>
      </div>

      <p className="mt-1.5 text-sm leading-5 text-ink-soft">{conflict.message}</p>

      <p className="mt-1.5 font-mono text-[9px] uppercase tracking-[0.12em] text-ink-muted">
        {conflict.brandName ?? 'Unplaced'}
        {conflict.processName ? ` / ${conflict.processName}` : ''}
        {conflict.employeeName ? ` · ${conflict.employeeName}` : ''}
      </p>

      {fixable && (
        <div className="mt-2.5 border-t border-line/60 pt-2.5">
          <p className="font-mono text-[9px] uppercase tracking-[0.14em] text-ink-muted">
            Fix with a backup
          </p>
          <div className="mt-1.5 flex flex-wrap gap-1.5">
            {conflict.backups.map((backup) => {
              const assignBusy = rowBusy && fixing?.employeeId === backup.employeeId;
              return (
                <button
                  key={backup.employeeId}
                  type="button"
                  className="btn-ghost min-h-8 px-2.5 py-1 text-[9px]"
                  title={`${backup.monthAssignments} ${pluralize(
                    backup.monthAssignments,
                    'assignment',
                  )} this month`}
                  disabled={rowBusy}
                  onClick={() => onFix(conflict, backup.employeeId)}
                >
                  {assignBusy ? 'Assigning' : backup.employeeName}
                  <span className="text-ink-muted">· {backup.monthAssignments}</span>
                </button>
              );
            })}
          </div>
        </div>
      )}

      {canFix && !fixable && COVERAGE_TYPES.includes(conflict.type) && (
        <p className="mt-2 font-mono text-[9px] uppercase tracking-[0.12em] text-ink-muted">
          No free eligible backup · adjust availability or assignments
        </p>
      )}
    </li>
  );
}
