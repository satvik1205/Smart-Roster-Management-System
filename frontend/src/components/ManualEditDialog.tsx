import { useEffect, useMemo, useState, type FormEvent } from 'react';
import { api, ApiError } from '../api/apiClient';
import { formatDay, initials, pluralize } from '../lib/roster';
import type {
  Assignment,
  Employee,
  RosterChangeSimulation,
  RosterEditResult,
  RosterEntry,
} from '../types';
import { EmptyState, FieldError, LoadingBlock, Modal, Notice } from './ui';
import { OVERRIDE_REASON_MAX_LENGTH, isValidId, serverFieldErrors, type FieldErrors } from '../lib/validation';

/**
 * Admin-only manual edit. The slot (brand / process / date) stays fixed while
 * the assigned employee can change; every edit must carry an override reason.
 * The impact preview calls the read-only simulation endpoint first so the
 * administrator sees coverage and conflicts before committing.
 */
export function ManualEditDialog({
  entry,
  onClose,
  onSaved,
}: {
  entry: RosterEntry;
  onClose: () => void;
  onSaved: (result: RosterEditResult) => void;
}) {
  const year = Number(entry.workDate.slice(0, 4));
  const month = Number(entry.workDate.slice(5, 7));

  const [employeeId, setEmployeeId] = useState(entry.employeeId);
  const [reason, setReason] = useState('');
  const [assignments, setAssignments] = useState<Assignment[] | null>(null);
  const [employees, setEmployees] = useState<Employee[] | null>(null);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<unknown>(null);
  const [error, setError] = useState<unknown>(null);
  const [fieldErrors, setFieldErrors] = useState<FieldErrors>({});
  const [simulation, setSimulation] = useState<RosterChangeSimulation | null>(null);
  const [simulating, setSimulating] = useState(false);
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    let cancelled = false;
    async function load() {
      setLoading(true);
      setLoadError(null);
      try {
        const [assignmentData, employeeData] = await Promise.all([
          api.get<Assignment[]>('/assignments'),
          api.get<Employee[]>('/employees'),
        ]);
        if (!cancelled) {
          setAssignments(assignmentData);
          setEmployees(employeeData);
        }
      } catch (loadFailure) {
        if (!cancelled) {
          setLoadError(loadFailure);
        }
      } finally {
        if (!cancelled) {
          setLoading(false);
        }
      }
    }
    void load();
    return () => {
      cancelled = true;
    };
  }, []);

  const eligible = useMemo(() => {
    if (!assignments || !employees) {
      return [];
    }
    const eligibleIds = new Set(
      assignments
        .filter(
          (assignment) =>
            assignment.brandId === entry.brandId && assignment.processId === entry.processId,
        )
        .map((assignment) => assignment.employeeId),
    );
    const byId = new Map(employees.map((employee) => [employee.id, employee]));
    return [...eligibleIds]
      .map((id) => byId.get(id))
      .filter((employee): employee is Employee => Boolean(employee && employee.active))
      .sort((left, right) => left.name.localeCompare(right.name));
  }, [assignments, employees, entry.brandId, entry.processId]);

  const changed = employeeId !== entry.employeeId;

  async function preview() {
    if (!changed) {
      setError(new Error('Select a different employee to preview an impact.'));
      return;
    }
    setSimulating(true);
    setError(null);
    setSimulation(null);
    try {
      const result = await api.post<RosterChangeSimulation>(
        `/rosters/${year}/${month}/simulate-change`,
        { entryId: entry.id, proposedEmployeeId: employeeId },
      );
      setSimulation(result);
    } catch (simulationError) {
      setError(simulationError);
    } finally {
      setSimulating(false);
    }
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (submitting) {
      return;
    }
    const errors: FieldErrors = {};
    if (!changed) {
      errors.employeeId = 'Select a different employee before saving';
    }
    if (!isValidId(employeeId)) {
      errors.employeeId = 'An employee must be selected';
    }
    if (!reason.trim()) {
      errors.overrideReason = 'An override reason is required for manual roster edits';
    } else if (reason.trim().length > OVERRIDE_REASON_MAX_LENGTH) {
      errors.overrideReason = `Override reason must be at most ${OVERRIDE_REASON_MAX_LENGTH} characters`;
    }
    setFieldErrors(errors);
    if (Object.keys(errors).length > 0) {
      return;
    }
    setSubmitting(true);
    setError(null);
    try {
      const result = await api.patch<RosterEditResult>(`/rosters/entries/${entry.id}`, {
        employeeId,
        overrideReason: reason.trim(),
      });
      onSaved(result);
    } catch (submitError) {
      setError(submitError);
      const mapped = serverFieldErrors(submitError, [
        'employeeId',
        'overrideReason',
        'brandId',
        'processId',
      ]);
      if (submitError instanceof ApiError) {
        if (
          submitError.code === 'ROSTER_DOUBLE_BOOKED' ||
          submitError.code === 'EMPLOYEE_NOT_ELIGIBLE' ||
          submitError.code === 'INVALID_TARGET_SLOT'
        ) {
          mapped.employeeId = submitError.message;
        }
      }
      setFieldErrors(mapped);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <Modal
      eyebrow="Roster planning / Manual edit"
      title={`${entry.brandName} · ${entry.processName}`}
      onClose={onClose}
      footer={
        <div className="flex flex-wrap items-center justify-between gap-3">
          <p className="font-mono text-[9px] uppercase tracking-[0.14em] text-ink-muted">
            {formatDay(entry.workDate)} · {entry.podName}
          </p>
          <div className="flex gap-2">
            <button
              type="button"
              className="btn-ghost"
              disabled={simulating || loading || !changed}
              onClick={() => void preview()}
            >
              {simulating ? 'Simulating' : 'Preview impact'}
            </button>
            <button
              type="submit"
              form="manual-edit-form"
              className="btn-primary"
              disabled={submitting || loading}
            >
              {submitting ? 'Saving edit' : 'Save edit'}
            </button>
          </div>
        </div>
      }
    >
      <form id="manual-edit-form" className="space-y-4" onSubmit={submit}>
        <Notice error={error ?? loadError} />

        <div className="grid gap-3 border border-line bg-paper/60 px-4 py-3 sm:grid-cols-3">
          <Field label="Date" value={formatDay(entry.workDate)} />
          <Field label="Current employee" value={entry.employeeName} />
          <Field label="Current pod" value={entry.podName} />
        </div>

        {entry.overrideReason && (
          <div className="border border-amber/30 bg-amber-soft px-4 py-3 text-sm leading-5 text-amber">
            <p className="font-mono text-[9px] uppercase tracking-[0.14em]">
              Previous override
            </p>
            <p className="mt-1">{entry.overrideReason}</p>
            <p className="mt-1 font-mono text-[9px] uppercase tracking-[0.12em] opacity-80">
              {entry.lastEditedBy ?? 'Unknown editor'} · {entry.lastEditedAt ?? 'No timestamp'}
            </p>
          </div>
        )}

        {loading ? (
          <LoadingBlock label="Loading eligible employees" />
        ) : eligible.length === 0 ? (
          <EmptyState
            title="No eligible employees"
            body="Nobody is assigned to this brand and process. Add an assignment before editing the roster."
          />
        ) : (
          <div>
            <label className="label" htmlFor="manual-edit-employee">
              Assign employee
            </label>
            <select
              id="manual-edit-employee"
              className="input"
              value={employeeId}
              aria-invalid={fieldErrors.employeeId ? true : undefined}
              onChange={(event) => {
                setEmployeeId(Number(event.target.value));
                setFieldErrors((current) => {
                  const next = { ...current };
                  delete next.employeeId;
                  return next;
                });
                setError(null);
                setSimulation(null);
              }}
            >
              {eligible.map((employee) => (
                <option key={employee.id} value={employee.id}>
                  {employee.name} · {employee.podName}
                </option>
              ))}
            </select>
            <FieldError message={fieldErrors.employeeId} />
            <p className="mt-1.5 font-mono text-[9px] uppercase tracking-[0.12em] text-ink-muted">
              {eligible.length} eligible {pluralize(eligible.length, 'employee')} assigned to this
              slot · target stays {entry.brandName} / {entry.processName}
            </p>
          </div>
        )}

        <div>
          <label className="label" htmlFor="manual-edit-reason">
            Override reason
          </label>
          <textarea
            id="manual-edit-reason"
            className="input min-h-[84px]"
            required
            maxLength={OVERRIDE_REASON_MAX_LENGTH}
            placeholder="Why is this manual edit needed?"
            value={reason}
            onChange={(event) => setReason(event.target.value)}
            aria-invalid={fieldErrors.overrideReason ? true : undefined}
          />
          <div id="manual-edit-reason-error"><FieldError message={fieldErrors.overrideReason} /></div>
          <p className="mt-1 font-mono text-[9px] uppercase tracking-[0.12em] text-ink-muted">
            Recorded on the entry and in the immutable edit log
          </p>
        </div>

        {simulation && (
          <div className="space-y-3 border border-teal/30 bg-teal-soft/40 px-4 py-3">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <p className="font-mono text-[9px] uppercase tracking-[0.14em] text-teal-deep">
                Impact preview · not saved
              </p>
              <span className="font-mono text-[9px] uppercase tracking-[0.12em] text-ink-muted">
                {simulation.entriesBefore} → {simulation.entriesAfter} entries
              </span>
            </div>
            <div className="grid gap-2 sm:grid-cols-2">
              {simulation.affectedSlots.map((slot) => (
                <div
                  key={`${slot.workDate}-${slot.brandId}-${slot.processId}`}
                  className="border border-line bg-paper-card px-3 py-2"
                >
                  <p className="font-mono text-[9px] uppercase tracking-[0.1em] text-ink-muted">
                    {formatDay(slot.workDate)}
                  </p>
                  <p className="mt-1 text-sm text-ink">
                    {slot.scheduledBefore} → {slot.scheduledAfter} of {slot.required} minimum
                  </p>
                  <p
                    className={`mt-0.5 font-mono text-[9px] uppercase tracking-[0.12em] ${
                      slot.covered ? 'text-teal-deep' : 'text-rust'
                    }`}
                  >
                    {slot.covered ? 'Covered' : 'Coverage gap'}
                  </p>
                  {slot.backups.length > 0 && (
                    <p className="mt-1 font-mono text-[9px] uppercase tracking-[0.1em] text-ink-muted">
                      Backups: {slot.backups.map((backup) => initials(backup.employeeName)).join(' · ')}
                    </p>
                  )}
                </div>
              ))}
            </div>
            <div className="flex flex-wrap gap-2 font-mono text-[9px] uppercase tracking-[0.12em]">
              <span className="chip border-teal/30 bg-paper text-teal-deep">
                {simulation.highConflictsBefore} → {simulation.highConflictsAfter} high conflicts
              </span>
              <span className="chip">
                {simulation.introducedConflicts.length} introduced ·{' '}
                {simulation.resolvedConflicts.length} resolved
              </span>
            </div>
            {simulation.introducedConflicts.slice(0, 4).map((conflict) => (
              <p
                key={conflict.id}
                className={`text-xs leading-5 ${
                  conflict.severity === 'HIGH' ? 'text-rust' : 'text-amber'
                }`}
              >
                {formatDay(conflict.workDate)} · {conflict.message}
              </p>
            ))}
          </div>
        )}
      </form>
    </Modal>
  );
}

function Field({ label, value }: { label: string; value: string }) {
  return (
    <div>
      <p className="font-mono text-[9px] uppercase tracking-[0.14em] text-ink-muted">{label}</p>
      <p className="mt-1 truncate text-sm text-ink">{value}</p>
    </div>
  );
}
