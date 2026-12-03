import { useState, type FormEvent } from 'react';
import { api } from '../api/apiClient';
import { formatDate, pluralize } from '../lib/roster';
import type { LeaveApprovalResult, LeaveRequest } from '../types';
import { FieldError, Modal, Notice } from './ui';
import { NOTE_MAX_LENGTH, serverFieldErrors, type FieldErrors } from '../lib/validation';

/**
 * Approving leave revalidates only the roster dates where the employee is
 * actually scheduled. The dialog reports exactly which dates were recomputed so
 * the approver can see the blast radius before and after confirming.
 */
export function ApproveLeaveDialog({
  leave,
  onClose,
  onApproved,
}: {
  leave: LeaveRequest;
  onClose: () => void;
  onApproved: (result: LeaveApprovalResult) => void;
}) {
  const [decisionNote, setDecisionNote] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<unknown>(null);
  const [fieldErrors, setFieldErrors] = useState<FieldErrors>({});

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (submitting) {
      return;
    }
    const errors: FieldErrors = {};
    if (decisionNote.length > NOTE_MAX_LENGTH) {
      errors.decisionNote = `Decision note must be at most ${NOTE_MAX_LENGTH} characters`;
    }
    setFieldErrors(errors);
    if (Object.keys(errors).length > 0) {
      return;
    }
    setSubmitting(true);
    setError(null);
    try {
      const result = await api.post<LeaveApprovalResult>(`/leaves/${leave.id}/approve`, {
        decisionNote: decisionNote.trim() ? decisionNote.trim() : undefined,
      });
      onApproved(result);
    } catch (submitError) {
      setError(submitError);
      setFieldErrors(serverFieldErrors(submitError, ['decisionNote']));
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <Modal
      eyebrow="Leave register / Approve"
      title={`Approve ${leave.employeeName}?`}
      onClose={onClose}
      footer={
        <div className="flex flex-wrap items-center justify-between gap-3">
          <p className="font-mono text-[9px] uppercase tracking-[0.14em] text-ink-muted">
            Only scheduled dates are revalidated
          </p>
          <div className="flex gap-2">
            <button type="button" className="btn-ghost" onClick={onClose}>
              Cancel
            </button>
            <button type="submit" form="approve-leave-form" className="btn-primary" disabled={submitting}>
              {submitting ? 'Approving leave' : 'Approve leave'}
            </button>
          </div>
        </div>
      }
    >
      <form id="approve-leave-form" className="space-y-4" onSubmit={submit}>
        <Notice error={error} />
        <div className="grid gap-3 border border-line bg-paper/60 px-4 py-3 sm:grid-cols-3">
          <Field label="Employee" value={leave.employeeName} />
          <Field label="Pod" value={leave.podName} />
          <Field
            label="Dates"
            value={
              leave.startDate === leave.endDate
                ? formatDate(leave.startDate)
                : `${formatDate(leave.startDate)} → ${formatDate(leave.endDate)}`
            }
          />
        </div>
        <p className="text-sm leading-6 text-ink-soft">
          Approving this {leave.type === 'COMP_OFF' ? 'comp off' : 'leave'} request locks the
          decision. The roster engine will recompute conflicts for{' '}
          <span className="font-mono text-[11px] text-ink">only the affected dates</span> where this
          employee is currently scheduled; the rest of the month keeps its conflict history.
        </p>
        <div>
          <label className="label" htmlFor="approve-leave-note">
            Decision note
          </label>
          <textarea
            id="approve-leave-note"
            className="input min-h-[76px]"
            maxLength={NOTE_MAX_LENGTH}
            placeholder="Optional note for the employee"
            value={decisionNote}
            onChange={(event) => setDecisionNote(event.target.value)}
            aria-invalid={fieldErrors.decisionNote ? true : undefined}
          />
          <div id="approve-leave-note-error"><FieldError message={fieldErrors.decisionNote} /></div>
          <p className="mt-1 font-mono text-[9px] uppercase tracking-[0.12em] text-ink-muted">
            Leave spans{' '}
            {pluralize(
              Math.max(
                1,
                Math.round(
                  (Date.parse(`${leave.endDate}T00:00:00Z`) -
                    Date.parse(`${leave.startDate}T00:00:00Z`)) /
                    86_400_000,
                ) + 1,
              ),
              'calendar day',
            )}
          </p>
        </div>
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
