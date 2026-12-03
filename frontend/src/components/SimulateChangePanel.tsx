import { useEffect, useMemo, useState, type FormEvent } from 'react';
import { api } from '../api/apiClient';
import { formatDay, monthDays, monthLabel, pluralize, type MonthKey } from '../lib/roster';
import type {
  Assignment,
  Employee,
  RosterChangeSimulation,
  RosterEditResult,
  RosterEntry,
} from '../types';
import { EmptyState, FieldError, Notice } from './ui';
import { OVERRIDE_REASON_MAX_LENGTH, isValidDateRange, isValidIsoDate, isValidId, type FieldErrors } from '../lib/validation';

type SimulationMode = 'ABSENCE' | 'REASSIGNMENT';

/**
 * Admin change-impact desk. A simulation is read-only: it removes an absence or
 * proposes a reassignment, recomputes conflicts in memory and offers backups.
 * Picking a backup commits a real manual edit with a recorded override reason.
 */
export function SimulateChangePanel({
  month,
  entries,
  onApplied,
}: {
  month: MonthKey;
  entries: RosterEntry[];
  onApplied: (result: RosterEditResult) => void;
}) {
  const days = useMemo(() => monthDays(month), [month.year, month.month]);
  const [mode, setMode] = useState<SimulationMode>('ABSENCE');
  const [employees, setEmployees] = useState<Employee[]>([]);
  const [assignments, setAssignments] = useState<Assignment[]>([]);
  const [loadingPeople, setLoadingPeople] = useState(true);
  const [employeeId, setEmployeeId] = useState<number | ''>('');
  const [startDate, setStartDate] = useState(days[0]);
  const [endDate, setEndDate] = useState(days[days.length - 1]);
  const [entryId, setEntryId] = useState<number | ''>('');
  const [proposedEmployeeId, setProposedEmployeeId] = useState<number | ''>('');
  const [reason, setReason] = useState('');
  const [simulation, setSimulation] = useState<RosterChangeSimulation | null>(null);
  const [simulating, setSimulating] = useState(false);
  const [applyingKey, setApplyingKey] = useState<string | null>(null);
  const [error, setError] = useState<unknown>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<FieldErrors>({});

  useEffect(() => {
    setStartDate(days[0]);
    setEndDate(days[days.length - 1]);
    setSimulation(null);
  }, [days]);

  useEffect(() => {
    let cancelled = false;
    async function load() {
      setLoadingPeople(true);
      try {
        const [employeeData, assignmentData] = await Promise.all([
          api.get<Employee[]>('/employees'),
          api.get<Assignment[]>('/assignments'),
        ]);
        if (!cancelled) {
          setEmployees(employeeData.filter((employee) => employee.active));
          setAssignments(assignmentData);
        }
      } catch (loadError) {
        if (!cancelled) {
          setError(loadError);
        }
      } finally {
        if (!cancelled) {
          setLoadingPeople(false);
        }
      }
    }
    void load();
    return () => {
      cancelled = true;
    };
  }, []);

  const entryOptions = useMemo(
    () =>
      [...entries].sort(
        (left, right) =>
          left.workDate.localeCompare(right.workDate) ||
          left.brandName.localeCompare(right.brandName) ||
          left.employeeName.localeCompare(right.employeeName),
      ),
    [entries],
  );

  const selectedEntry = entryOptions.find((entry) => entry.id === entryId) ?? null;

  const reassignmentCandidates = useMemo(() => {
    if (!selectedEntry) {
      return [];
    }
    const eligibleIds = new Set(
      assignments
        .filter(
          (assignment) =>
            assignment.brandId === selectedEntry.brandId &&
            assignment.processId === selectedEntry.processId,
        )
        .map((assignment) => assignment.employeeId),
    );
    return employees
      .filter(
        (employee) =>
          eligibleIds.has(employee.id) && employee.id !== selectedEntry.employeeId,
      )
      .sort((left, right) => left.name.localeCompare(right.name));
  }, [assignments, employees, selectedEntry]);

  async function simulate(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (simulating) {
      return;
    }
    const errors: FieldErrors = {};
    if (mode === 'ABSENCE') {
      if (!isValidId(employeeId)) {
        errors.employeeId = 'Employee is required';
      }
      if (!isValidIsoDate(startDate)) {
        errors.startDate = 'Enter a valid start date';
      }
      if (!isValidIsoDate(endDate)) {
        errors.endDate = 'Enter a valid end date';
      }
      if (!errors.startDate && !errors.endDate && !isValidDateRange(startDate, endDate)) {
        errors.endDate = 'The end date must be on or after the start date';
      }
    } else {
      if (!isValidId(entryId)) {
        errors.entryId = 'Roster entry is required';
      }
      if (!isValidId(proposedEmployeeId)) {
        errors.proposedEmployeeId = 'Proposed employee is required';
      }
    }
    setFieldErrors(errors);
    if (Object.keys(errors).length > 0) {
      return;
    }
    setSimulating(true);
    setError(null);
    setNotice(null);
    setSimulation(null);
    try {
      const payload =
        mode === 'ABSENCE'
          ? { employeeId, startDate, endDate }
          : { entryId, proposedEmployeeId };
      const result = await api.post<RosterChangeSimulation>(
        `/rosters/${month.year}/${month.month}/simulate-change`,
        payload,
      );
      setSimulation(result);
    } catch (simulationError) {
      setError(simulationError);
    } finally {
      setSimulating(false);
    }
  }

  async function applyBackup(entryToEdit: number, backupEmployeeId: number, key: string) {
    if (applyingKey !== null) {
      return;
    }
    if (!reason.trim()) {
      setError(new Error('Enter an override reason before assigning a backup.'));
      return;
    }
    if (reason.trim().length > OVERRIDE_REASON_MAX_LENGTH) {
      setError(new Error(`Override reason must be at most ${OVERRIDE_REASON_MAX_LENGTH} characters.`));
      return;
    }
    setApplyingKey(key);
    setError(null);
    setNotice(null);
    try {
      const result = await api.patch<RosterEditResult>(
        `/rosters/entries/${entryToEdit}`,
        { employeeId: backupEmployeeId, overrideReason: reason.trim() },
      );
      onApplied(result);
      setNotice(
        `Backup assigned for entry #${String(entryToEdit).padStart(4, '0')}. Coverage and conflicts recalculated.`,
      );
      setSimulation(null);
    } catch (applyError) {
      setError(applyError);
    } finally {
      setApplyingKey(null);
    }
  }

  const canSimulate =
    mode === 'ABSENCE'
      ? employeeId !== '' && Boolean(startDate) && Boolean(endDate)
      : entryId !== '' && proposedEmployeeId !== '';

  return (
    <section className="panel" aria-label="Simulate a roster change">
      <header className="flex flex-wrap items-start justify-between gap-3 border-b border-line px-4 py-3.5">
        <div>
          <p className="eyebrow">Change handling</p>
          <p className="mt-1 font-sans text-sm font-medium tracking-tight text-ink">
            Simulate an absence or swap
          </p>
        </div>
        <span className="chip border-teal/30 bg-teal-soft text-teal-deep">
          {monthLabel(month)} · read only until applied
        </span>
      </header>

      <div className="space-y-4 px-4 py-4">
        <Notice error={error} message={notice} />

        <div className="flex gap-1 border border-line bg-paper p-1">
          <ModeButton
            active={mode === 'ABSENCE'}
            onClick={() => {
              setMode('ABSENCE');
              setSimulation(null);
            }}
          >
            Absence
          </ModeButton>
          <ModeButton
            active={mode === 'REASSIGNMENT'}
            onClick={() => {
              setMode('REASSIGNMENT');
              setSimulation(null);
            }}
          >
            Reassign
          </ModeButton>
        </div>

        <form className="space-y-3" onSubmit={simulate}>
          {loadingPeople ? (
            <p className="font-mono text-[10px] uppercase tracking-[0.14em] text-ink-muted">
              Loading people
            </p>
          ) : mode === 'ABSENCE' ? (
            <>
              <div>
                <label className="label" htmlFor="simulate-absence-employee">
                  Employee
                </label>
                <select
                  id="simulate-absence-employee"
                  className="input"
                  required
                  value={employeeId}
                  onChange={(event) => setEmployeeId(event.target.value === '' ? '' : Number(event.target.value))}
                >
                  <option value="">Select an employee</option>
                  {employees.map((employee) => (
                    <option key={employee.id} value={employee.id}>
                      {employee.name} · {employee.podName}
                    </option>
                  ))}
                </select>
                <FieldError message={fieldErrors.employeeId} />
              </div>
              <div className="grid gap-3 sm:grid-cols-2">
                <div>
                  <label className="label" htmlFor="simulate-start">
                    From
                  </label>
                  <input
                    id="simulate-start"
                    type="date"
                    className="input"
                    required
                    value={startDate}
                    onChange={(event) => setStartDate(event.target.value)}
                  />
                  <FieldError message={fieldErrors.startDate} />
                </div>
                <div>
                  <label className="label" htmlFor="simulate-end">
                    To
                  </label>
                  <input
                    id="simulate-end"
                    type="date"
                    className="input"
                    required
                    min={startDate || undefined}
                    value={endDate}
                    onChange={(event) => setEndDate(event.target.value)}
                  />
                  <FieldError message={fieldErrors.endDate} />
                </div>
              </div>
            </>
          ) : (
            <>
              <div>
                <label className="label" htmlFor="simulate-entry">
                  Roster entry
                </label>
                <select
                  id="simulate-entry"
                  className="input"
                  required
                  value={entryId}
                  onChange={(event) => {
                    setEntryId(event.target.value === '' ? '' : Number(event.target.value));
                    setProposedEmployeeId('');
                  }}
                >
                  <option value="">Select an entry</option>
                  {entryOptions.map((entry) => (
                    <option key={entry.id} value={entry.id}>
                      {formatDay(entry.workDate)} · {entry.brandName} / {entry.processName} ·{' '}
                      {entry.employeeName}
                    </option>
                  ))}
                </select>
                <FieldError message={fieldErrors.entryId} />
              </div>
              <div>
                <label className="label" htmlFor="simulate-proposed">
                  Proposed employee
                </label>
                <select
                  id="simulate-proposed"
                  className="input"
                  required
                  disabled={!selectedEntry}
                  value={proposedEmployeeId}
                  onChange={(event) => setProposedEmployeeId(event.target.value === '' ? '' : Number(event.target.value))}
                >
                  <option value="">
                    {selectedEntry ? 'Select a teammate' : 'Select an entry first'}
                  </option>
                  {reassignmentCandidates.map((employee) => (
                    <option key={employee.id} value={employee.id}>
                      {employee.name} · {employee.podName}
                    </option>
                  ))}
                </select>
                <FieldError message={fieldErrors.proposedEmployeeId} />
              </div>
            </>
          )}

          <button type="submit" className="btn-ghost w-full" disabled={simulating || !canSimulate}>
            {simulating ? 'Simulating change' : 'Run impact simulation'}
          </button>
        </form>

        {simulation && (
          <div className="space-y-3 border-t border-line pt-4">
            <div className="grid grid-cols-2 gap-2">
              <Metric label="Entries" value={`${simulation.entriesBefore} → ${simulation.entriesAfter}`} />
              <Metric
                label="High conflicts"
                value={`${simulation.highConflictsBefore} → ${simulation.highConflictsAfter}`}
              />
            </div>

            <div>
              <label className="label" htmlFor="simulate-reason">
                Override reason for backup assignment
              </label>
              <input
                id="simulate-reason"
                className="input"
                maxLength={OVERRIDE_REASON_MAX_LENGTH}
                placeholder="Required before applying a backup"
                value={reason}
                onChange={(event) => setReason(event.target.value)}
              />
            </div>

            {simulation.affectedSlots.length === 0 ? (
              <EmptyState
                title="No affected slots"
                body="This change does not touch any scheduled brand-process seat."
              />
            ) : (
              <ul className="space-y-2">
                {simulation.affectedSlots.map((slot) => {
                  const key = `${slot.workDate}-${slot.brandId}-${slot.processId}`;
                  return (
                    <li key={key} className="border border-line bg-paper/60 px-3 py-3">
                      <div className="flex flex-wrap items-start justify-between gap-2">
                        <div>
                          <p className="font-mono text-[9px] uppercase tracking-[0.14em] text-ink-muted">
                            {formatDay(slot.workDate)}
                          </p>
                          <p className="mt-0.5 text-sm font-medium text-ink">
                            {slot.brandName} <span className="chip ml-1">{slot.processName}</span>
                          </p>
                        </div>
                        <span
                          className={`font-mono text-[9px] uppercase tracking-[0.12em] ${
                            slot.covered ? 'text-teal-deep' : 'text-rust'
                          }`}
                        >
                          {slot.scheduledBefore} → {slot.scheduledAfter} / {slot.required} ·{' '}
                          {slot.covered ? 'Covered' : 'Gap'}
                        </span>
                      </div>

                      {slot.backups.length > 0 && slot.entryIds.length > 0 ? (
                        <div className="mt-2.5 border-t border-line/60 pt-2.5">
                          <p className="font-mono text-[9px] uppercase tracking-[0.14em] text-ink-muted">
                            Pick a backup to apply
                          </p>
                          <div className="mt-1.5 flex flex-wrap gap-1.5">
                            {slot.backups.map((backup) => {
                              const busy = applyingKey === `${key}-${backup.employeeId}`;
                              return (
                                <button
                                  key={backup.employeeId}
                                  type="button"
                                  className="btn-ghost min-h-8 px-2.5 py-1 text-[9px]"
                                  disabled={applyingKey !== null}
                                  onClick={() =>
                                    void applyBackup(
                                      slot.entryIds[0],
                                      backup.employeeId,
                                      `${key}-${backup.employeeId}`,
                                    )
                                  }
                                  title={`${backup.monthAssignments} ${pluralize(
                                    backup.monthAssignments,
                                    'assignment',
                                  )} this month`}
                                >
                                  {busy ? 'Assigning' : backup.employeeName}
                                  <span className="text-ink-muted">
                                    {' '}
                                    · {backup.monthAssignments}
                                  </span>
                                </button>
                              );
                            })}
                          </div>
                        </div>
                      ) : (
                        <p className="mt-2 font-mono text-[9px] uppercase tracking-[0.12em] text-ink-muted">
                          No free eligible backup for this slot
                        </p>
                      )}
                    </li>
                  );
                })}
              </ul>
            )}

            {simulation.introducedConflicts.length > 0 && (
              <div>
                <p className="font-mono text-[9px] uppercase tracking-[0.14em] text-rust">
                  Introduced conflicts
                </p>
                <ul className="mt-1.5 space-y-1">
                  {simulation.introducedConflicts.slice(0, 5).map((conflict) => (
                    <li
                      key={conflict.id}
                      className={`text-xs leading-5 ${
                        conflict.severity === 'HIGH' ? 'text-rust' : 'text-amber'
                      }`}
                    >
                      {formatDay(conflict.workDate)} · {conflict.message}
                    </li>
                  ))}
                </ul>
              </div>
            )}
          </div>
        )}
      </div>
    </section>
  );
}

function ModeButton({
  active,
  onClick,
  children,
}: {
  active: boolean;
  onClick: () => void;
  children: string;
}) {
  return (
    <button
      type="button"
      onClick={onClick}
      aria-pressed={active}
      className={`flex-1 border px-3 py-2 font-mono text-[10px] uppercase tracking-[0.14em] transition-colors ${
        active
          ? 'border-teal bg-teal-soft text-teal-deep'
          : 'border-transparent text-ink-muted hover:border-line-strong hover:text-ink'
      }`}
    >
      {children}
    </button>
  );
}

function Metric({ label, value }: { label: string; value: string }) {
  return (
    <div className="border border-line bg-paper px-3 py-2">
      <p className="font-mono text-[9px] uppercase tracking-[0.14em] text-ink-muted">{label}</p>
      <p className="mt-0.5 font-mono text-sm text-ink">{value}</p>
    </div>
  );
}

