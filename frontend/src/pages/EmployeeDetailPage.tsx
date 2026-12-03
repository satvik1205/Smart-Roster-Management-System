import { useEffect, useMemo, useState, type FormEvent } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { api } from '../api/apiClient';
import { ApproveLeaveDialog } from '../components/ApproveLeaveDialog';
import { useAuth } from '../context/AuthContext';
import { EmptyState, FieldError, LoadingBlock, Modal, Notice, PageHeader, StatusTag } from '../components/ui';
import type {
  Assignment,
  Employee,
  EmployeeAvailability,
  EmployeeAvailabilityInput,
  EmployeeUpdateInput,
  LeaveApprovalResult,
  LeaveRequest,
  LeaveRequestInput,
  LeaveStatus,
  Pod,
  Weekday,
} from '../types';
import {
  NOTE_MAX_LENGTH,
  NAME_MAX_LENGTH,
  isBlank,
  isValidDateRange,
  isValidIsoDate,
  isValidId,
  serverFieldErrors,
  type FieldErrors,
} from '../lib/validation';

export function EmployeeDetailPage() {
  const { id } = useParams();
  const employeeId = Number(id);
  const { user } = useAuth();
  const navigate = useNavigate();
  const [employee, setEmployee] = useState<Employee | null>(null);
  const [assignments, setAssignments] = useState<Assignment[]>([]);
  const [pods, setPods] = useState<Pod[]>([]);
  const [availability, setAvailability] = useState<EmployeeAvailability | null>(null);
  const [leaveRequests, setLeaveRequests] = useState<LeaveRequest[]>([]);
  const [tab, setTab] = useState<'assignments' | 'availability' | 'leave'>('assignments');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<unknown>(null);
  const [actionError, setActionError] = useState<unknown>(null);
  const [actionNotice, setActionNotice] = useState<string | null>(null);
  const [editOpen, setEditOpen] = useState(false);
  const [availabilityOpen, setAvailabilityOpen] = useState(false);
  const [leaveOpen, setLeaveOpen] = useState(false);
  const [approvingLeave, setApprovingLeave] = useState<LeaveRequest | null>(null);
  const [decidingId, setDecidingId] = useState<number | null>(null);
  const [deleteOpen, setDeleteOpen] = useState(false);
  const [deleting, setDeleting] = useState(false);

  const isAdmin = user?.role === 'ADMIN';
  const isSelf = user?.employeeId === employeeId;
  const canEditSchedule = isAdmin || user?.role === 'POD_LEAD' || isSelf;
  const canDecideLeave = isAdmin || user?.role === 'POD_LEAD';

  const load = async () => {
    setLoading(true);
    setError(null);
    setActionError(null);
    try {
      const [employeeData, assignmentData, podData, availabilityData, leaveData] =
        await Promise.all([
          api.get<Employee>(`/employees/${employeeId}`),
          api.get<Assignment[]>('/assignments'),
          api.get<Pod[]>('/pods'),
          api.get<EmployeeAvailability>(`/employees/${employeeId}/availability`),
          api.get<LeaveRequest[]>(`/leave-requests?employeeId=${employeeId}`),
        ]);
      setEmployee(employeeData);
      setAssignments(assignmentData.filter((assignment) => assignment.employeeId === employeeId));
      setPods(podData);
      setAvailability(availabilityData);
      setLeaveRequests(leaveData);
    } catch (loadError) {
      setError(loadError);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    if (Number.isFinite(employeeId)) {
      void load();
    }
  }, [employeeId]);

  const processSummary = useMemo(() => {
    const groups = new Map<string, Assignment[]>();
    for (const assignment of assignments) {
      const list = groups.get(assignment.brandName) ?? [];
      list.push(assignment);
      groups.set(assignment.brandName, list);
    }
    return [...groups.entries()];
  }, [assignments]);

  async function handleDelete() {
    setDeleting(true);
    try {
      await api.delete(`/employees/${employeeId}`);
      setDeleteOpen(false);
      navigate('/employees');
    } catch (deleteError) {
      setError(deleteError);
      setDeleteOpen(false);
    } finally {
      setDeleting(false);
    }
  }

  async function decideLeave(leaveId: number, status: LeaveStatus) {
    if (decidingId === leaveId) {
      return;
    }
    if (status !== 'APPROVED' && status !== 'REJECTED') {
      return;
    }
    setDecidingId(leaveId);
    setActionError(null);
    setActionNotice(null);
    try {
      const updated = await api.patch<LeaveRequest>(`/leave-requests/${leaveId}/decision`, { status });
      setLeaveRequests((rows) => rows.map((row) => (row.id === updated.id ? updated : row)));
      setActionNotice(
        `Leave request #${String(updated.id).padStart(4, '0')} marked ${updated.status.toLowerCase()}.`,
      );
    } catch (decisionError) {
      setActionError(decisionError);
    } finally {
      setDecidingId(null);
    }
  }

  function handleApproved(result: LeaveApprovalResult) {
    setApprovingLeave(null);
    setLeaveRequests((rows) =>
      rows.map((row) => (row.id === result.leave.id ? result.leave : row)),
    );
    const dates =
      result.revalidatedDates.length === 0
        ? 'No scheduled dates needed recomputing.'
        : `Revalidated ${result.revalidatedDates.length} scheduled ${
            result.revalidatedDates.length === 1 ? 'date' : 'dates'
          }. ${result.highConflictCount} high ${
            result.highConflictCount === 1 ? 'conflict' : 'conflicts'
          } on those dates.`;
    setActionNotice(`Leave approved. ${dates}`);
  }

  if (loading) {
    return <LoadingBlock label="Loading employee record" />;
  }

  if (error || !employee) {
    return (
      <div>
        <PageHeader eyebrow="People ledger / Record" title="Employee record unavailable" />
        <Notice error={error ?? new Error('Employee not found')} />
        <Link to="/employees" className="btn-ghost">
          Back to employees
        </Link>
      </div>
    );
  }

  return (
    <div>
      <PageHeader
        eyebrow={isSelf ? 'My profile / Self scope' : 'People ledger / Employee record'}
        title={employee.name}
        description={`${employee.email} · ${employee.podName} pod`}
        actions={
          <div className="flex flex-wrap gap-2">
            <Link to="/employees" className="btn-ghost">
              Back
            </Link>
            <Link to={`/roster/me?employeeId=${employee.id}`} className="btn-ghost">
              My week
            </Link>
            {isAdmin && (
              <>
                <button type="button" className="btn-ghost" onClick={() => setEditOpen(true)}>
                  Edit record
                </button>
                <button type="button" className="btn-danger" onClick={() => setDeleteOpen(true)}>
                  Soft delete
                </button>
              </>
            )}
          </div>
        }
      />

      <div className="grid gap-5 lg:grid-cols-[1.5fr_1fr]">
        <section className="panel">
          <div className="flex items-start justify-between border-b border-line px-5 py-4">
            <div>
              <p className="eyebrow">Identity</p>
              <p className="mt-1 font-mono text-[10px] uppercase tracking-[0.16em] text-ink-muted">
                Employee #{String(employee.id).padStart(5, '0')}
              </p>
            </div>
            <StatusTag active={employee.active} />
          </div>
          <dl className="grid gap-0 sm:grid-cols-2">
            <InfoCell label="Name" value={employee.name} />
            <InfoCell label="Work email" value={employee.email} mono />
            <InfoCell label="Pod" value={employee.podName} />
            <InfoCell label="User account" value={`#${String(employee.userId).padStart(4, '0')}`} mono />
            <InfoCell label="Scope" value={isSelf ? 'Self read' : 'Role-scoped read'} />
            <InfoCell label="Record state" value={employee.active ? 'Active on roster' : 'Soft deleted'} />
          </dl>
        </section>

        <section className="panel">
          <div className="border-b border-line px-5 py-4">
            <p className="eyebrow">Assignment footprint</p>
            <p className="mt-1 font-mono text-2xl tracking-tight text-ink">
              {String(assignments.length).padStart(2, '0')}
            </p>
          </div>
          <div className="px-5 py-4">
            {assignments.length === 0 ? (
              <p className="text-sm text-ink-muted">No brand or process assignments yet.</p>
            ) : (
              <ul className="divide-y divide-line/70">
                {processSummary.map(([brand, brandAssignments]) => (
                  <li key={brand} className="flex items-start justify-between gap-3 py-2.5">
                    <span className="font-medium text-ink">{brand}</span>
                    <span className="flex flex-wrap justify-end gap-1">
                      {brandAssignments.map((assignment) => (
                        <span key={assignment.id} className="chip">
                          {assignment.processName}
                        </span>
                      ))}
                    </span>
                  </li>
                ))}
              </ul>
            )}
          </div>
          <div className="border-t border-line bg-paper/60 px-5 py-3">
            <p className="font-mono text-[9px] uppercase tracking-[0.16em] text-ink-muted">
              {assignments.length === 0
                ? 'Unassigned capacity'
                : `${processSummary.length} brand${processSummary.length === 1 ? '' : 's'} covered`}
            </p>
          </div>
        </section>
      </div>

      <Notice error={actionError} message={actionNotice} />

      <div
        className="mt-5 flex flex-wrap gap-1 border-b border-line"
        role="tablist"
        aria-label="Employee record sections"
      >
        <TabButton active={tab === 'assignments'} onClick={() => setTab('assignments')}>
          Assignments
        </TabButton>
        <TabButton active={tab === 'availability'} onClick={() => setTab('availability')}>
          Availability
        </TabButton>
        <TabButton active={tab === 'leave'} onClick={() => setTab('leave')}>
          Leave
        </TabButton>
      </div>

      {tab === 'assignments' ? (
      <section className="mt-5 overflow-hidden border border-line bg-paper-card">
        <div className="flex flex-wrap items-center justify-between gap-2 border-b border-line px-5 py-4">
          <div>
            <p className="eyebrow">Assignments</p>
            <h2 className="mt-1 font-sans text-lg font-semibold tracking-tight">Brand / process map</h2>
          </div>
          <p className="font-mono text-[9px] uppercase tracking-[0.16em] text-ink-muted">
            {assignments.length} active rows
          </p>
        </div>
        {assignments.length === 0 ? (
          <div className="p-5">
            <EmptyState
              title="No assignments"
              body="This employee is not yet mapped to a brand process. Admins create assignments from the brand detail screen."
            />
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full min-w-[560px] border-collapse text-sm">
              <thead>
                <tr className="table-head">
                  <th scope="col" className="px-5 py-3">
                    Brand
                  </th>
                  <th scope="col" className="px-5 py-3">
                    Process
                  </th>
                  <th scope="col" className="px-5 py-3">
                    Pod
                  </th>
                  <th scope="col" className="px-5 py-3 text-right">
                    Assignment
                  </th>
                </tr>
              </thead>
              <tbody>
                {assignments.map((assignment) => (
                  <tr key={assignment.id} className="table-row">
                    <td className="px-5 py-3.5 font-medium">{assignment.brandName}</td>
                    <td className="px-5 py-3.5">
                      <span className="chip">{assignment.processName}</span>
                    </td>
                    <td className="px-5 py-3.5 text-ink-muted">{assignment.podName}</td>
                    <td className="px-5 py-3.5 text-right font-mono text-[10px] text-ink-muted">
                      #{String(assignment.id).padStart(4, '0')}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
      ) : tab === 'availability' ? (
        <AvailabilityPanel
          availability={availability}
          canEdit={canEditSchedule}
          onEdit={() => setAvailabilityOpen(true)}
        />
      ) : (
        <LeavePanel
          leaveRequests={leaveRequests}
          canRequest={canEditSchedule}
          canDecide={canDecideLeave}
          decidingId={decidingId}
          onRequest={() => setLeaveOpen(true)}
          onApprove={(leave) => setApprovingLeave(leave)}
          onDecision={(leaveId, status) => void decideLeave(leaveId, status)}
        />
      )}

      {isAdmin && editOpen && (
        <EditEmployeeModal
          employee={employee}
          pods={pods}
          onClose={() => setEditOpen(false)}
          onSaved={() => {
            setEditOpen(false);
            void load();
          }}
        />
      )}

      {availabilityOpen && (
        <AvailabilityModal
          employeeId={employeeId}
          availability={availability}
          onClose={() => setAvailabilityOpen(false)}
          onSaved={(saved) => {
            setAvailability(saved);
            setAvailabilityOpen(false);
          }}
        />
      )}

      {approvingLeave && (
        <ApproveLeaveDialog
          leave={approvingLeave}
          onClose={() => setApprovingLeave(null)}
          onApproved={handleApproved}
        />
      )}

      {leaveOpen && (
        <RequestLeaveModal
          employeeId={employeeId}
          onClose={() => setLeaveOpen(false)}
          onSaved={(created) => {
            setLeaveRequests((rows) => [created, ...rows]);
            setLeaveOpen(false);
          }}
        />
      )}

      {isAdmin && deleteOpen && (
        <Modal
          eyebrow="People ledger / Confirm"
          title="Soft delete this employee?"
          onClose={() => setDeleteOpen(false)}
          footer={
            <div className="flex items-center justify-between gap-3">
              <p className="font-mono text-[9px] uppercase tracking-[0.16em] text-ink-muted">
                Record remains for audit history
              </p>
              <div className="flex gap-2">
                <button type="button" className="btn-ghost" onClick={() => setDeleteOpen(false)}>
                  Cancel
                </button>
                <button type="button" className="btn-danger" disabled={deleting} onClick={() => void handleDelete()}>
                  {deleting ? 'Deleting' : 'Soft delete'}
                </button>
              </div>
            </div>
          }
        >
          <p className="text-sm leading-6 text-ink-soft">
            {employee.name} will be marked inactive and their login will be disabled. Assignments
            and history stay attached to the record.
          </p>
        </Modal>
      )}
    </div>
  );
}

function InfoCell({ label, value, mono }: { label: string; value: string; mono?: boolean }) {
  return (
    <div className="border-b border-line/70 px-5 py-4 sm:border-r sm:last:border-r-0 sm:[&:nth-child(2n)]:border-r-0">
      <dt className="font-mono text-[9px] uppercase tracking-[0.18em] text-ink-muted">{label}</dt>
      <dd className={`mt-1 text-sm text-ink ${mono ? 'font-mono text-[12px]' : ''}`}>{value}</dd>
    </div>
  );
}

function EditEmployeeModal({
  employee,
  pods,
  onClose,
  onSaved,
}: {
  employee: Employee;
  pods: Pod[];
  onClose: () => void;
  onSaved: () => void;
}) {
  const [form, setForm] = useState<EmployeeUpdateInput>({
    name: employee.name,
    podId: employee.podId,
    active: employee.active,
  });
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<unknown>(null);
  const [fieldErrors, setFieldErrors] = useState<FieldErrors>({});

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (submitting) {
      return;
    }
    const errors: FieldErrors = {};
    if (isBlank(form.name)) {
      errors.name = 'Full name is required';
    } else if (form.name.trim().length > NAME_MAX_LENGTH) {
      errors.name = `Full name must be at most ${NAME_MAX_LENGTH} characters`;
    }
    if (!isValidId(form.podId)) {
      errors.podId = 'Pod is required';
    }
    setFieldErrors(errors);
    if (Object.keys(errors).length > 0) {
      return;
    }
    setSubmitting(true);
    setError(null);
    try {
      await api.put<Employee>(`/employees/${employee.id}`, { ...form, name: form.name.trim() });
      onSaved();
    } catch (submitError) {
      setError(submitError);
      setFieldErrors(serverFieldErrors(submitError, ['name', 'podId']));
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <Modal
      eyebrow="People ledger / Edit"
      title={`Edit ${employee.name}`}
      onClose={onClose}
      footer={
        <div className="flex items-center justify-between gap-3">
          <p className="font-mono text-[9px] uppercase tracking-[0.16em] text-ink-muted">
            Changes apply immediately
          </p>
          <button type="submit" form="edit-employee-form" className="btn-primary" disabled={submitting}>
            {submitting ? 'Saving' : 'Save changes'}
          </button>
        </div>
      }
    >
      <form id="edit-employee-form" className="space-y-4" onSubmit={submit}>
        <Notice error={error} />
        <div>
          <label className="label" htmlFor="edit-name">
            Full name
          </label>
          <input
            id="edit-name"
            className="input"
            required
            maxLength={NAME_MAX_LENGTH}
            value={form.name}
            onChange={(event) => setForm({ ...form, name: event.target.value })}
            aria-invalid={fieldErrors.name ? true : undefined}
            aria-describedby={fieldErrors.name ? 'edit-name-error' : undefined}
          />
          <div id="edit-name-error"><FieldError message={fieldErrors.name} /></div>
        </div>
        <div>
          <label className="label" htmlFor="edit-pod">
            Pod
          </label>
          <select
            id="edit-pod"
            className="input"
            required
            value={form.podId}
            onChange={(event) => setForm({ ...form, podId: Number(event.target.value) })}
            aria-invalid={fieldErrors.podId ? true : undefined}
            aria-describedby={fieldErrors.podId ? 'edit-pod-error' : undefined}
          >
            {pods.map((pod) => (
              <option key={pod.id} value={pod.id}>
                {pod.name}
              </option>
            ))}
          </select>
          <div id="edit-pod-error"><FieldError message={fieldErrors.podId} /></div>
        </div>
        <label className="flex items-center gap-2 text-sm text-ink-soft">
          <input
            type="checkbox"
            checked={form.active ?? true}
            onChange={(event) => setForm({ ...form, active: event.target.checked })}
          />
          Account is active
        </label>
      </form>
    </Modal>
  );
}

const WEEKDAY_ORDER: Weekday[] = [
  'MONDAY',
  'TUESDAY',
  'WEDNESDAY',
  'THURSDAY',
  'FRIDAY',
  'SATURDAY',
  'SUNDAY',
];

const WEEKDAY_LABEL: Record<Weekday, string> = {
  MONDAY: 'Monday',
  TUESDAY: 'Tuesday',
  WEDNESDAY: 'Wednesday',
  THURSDAY: 'Thursday',
  FRIDAY: 'Friday',
  SATURDAY: 'Saturday',
  SUNDAY: 'Sunday',
};

const LEAVE_TYPE_LABEL: Record<LeaveRequest['type'], string> = {
  LEAVE: 'Leave',
  COMP_OFF: 'Comp off',
};

const LEAVE_STATUS_COPY: Record<LeaveStatus, { label: string; tone: string }> = {
  PENDING: { label: 'Pending', tone: 'border-amber/40 bg-amber-soft text-amber' },
  APPROVED: { label: 'Approved', tone: 'border-teal/40 bg-teal-soft text-teal-deep' },
  REJECTED: { label: 'Rejected', tone: 'border-rust/40 bg-rust-soft text-rust' },
};

function dateRangeLabel(startDate: string, endDate: string): string {
  return startDate === endDate ? startDate : `${startDate} → ${endDate}`;
}

function dateRangeDays(startDate: string, endDate: string): number {
  const start = Date.parse(`${startDate}T00:00:00Z`);
  const end = Date.parse(`${endDate}T00:00:00Z`);
  if (Number.isNaN(start) || Number.isNaN(end)) {
    return 0;
  }
  return Math.round((end - start) / 86_400_000) + 1;
}

function TabButton({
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
      role="tab"
      aria-selected={active}
      onClick={onClick}
      className={`-mb-px border-b-2 px-4 py-3 font-mono text-[10px] uppercase tracking-[0.18em] transition-colors ${
        active
          ? 'border-teal text-teal-deep'
          : 'border-transparent text-ink-muted hover:border-line-strong hover:text-ink'
      }`}
    >
      {children}
    </button>
  );
}

function AvailabilityPanel({
  availability,
  canEdit,
  onEdit,
}: {
  availability: EmployeeAvailability | null;
  canEdit: boolean;
  onEdit: () => void;
}) {
  if (!availability) {
    return (
      <div className="mt-5">
        <EmptyState
          title="Availability unavailable"
          body="Weekly off days could not be loaded for this employee."
        />
      </div>
    );
  }

  const offDays = availability.weeklyOffDays;
  const workingDays = Math.max(0, WEEKDAY_ORDER.length - offDays.length);

  return (
    <div className="mt-5 grid gap-5 lg:grid-cols-[1fr_320px]">
      <section className="overflow-hidden border border-line bg-paper-card">
        <div className="flex flex-wrap items-center justify-between gap-3 border-b border-line px-5 py-4">
          <div>
            <p className="eyebrow">Phase 2 / Availability</p>
            <h2 className="mt-1 font-sans text-lg font-semibold tracking-tight">
              Weekly off pattern
            </h2>
          </div>
          {canEdit ? (
            <button type="button" className="btn-ghost" onClick={onEdit}>
              Update availability
            </button>
          ) : (
            <span className="font-mono text-[9px] uppercase tracking-[0.16em] text-ink-muted">
              Read only
            </span>
          )}
        </div>

        <div className="grid grid-cols-2 gap-px bg-line sm:grid-cols-4">
          <MetricCell label="Weekly off" value={String(offDays.length).padStart(2, '0')} />
          <MetricCell label="Working days" value={String(workingDays).padStart(2, '0')} />
          <MetricCell label="Allowed off" value={String(availability.maxWeeklyOffDays).padStart(2, '0')} />
          <MetricCell
            label="Pattern"
            value={offDays.length === 0 ? 'None' : offDays.length === 1 ? 'Single' : 'Double'}
          />
        </div>

        <div className="grid grid-cols-2 gap-px bg-line sm:grid-cols-7">
          {WEEKDAY_ORDER.map((day) => {
            const isOff = offDays.includes(day);
            return (
              <div
                key={day}
                className={`px-3 py-4 ${isOff ? 'bg-paper-deep' : 'bg-paper-card'}`}
              >
                <p className="font-mono text-[9px] uppercase tracking-[0.16em] text-ink-muted">
                  {WEEKDAY_LABEL[day].slice(0, 3)}
                </p>
                <p
                  className={`mt-1 font-mono text-[10px] uppercase tracking-[0.12em] ${
                    isOff ? 'text-rust' : 'text-teal-deep'
                  }`}
                >
                  {isOff ? 'Off' : 'Work'}
                </p>
              </div>
            );
          })}
        </div>

        <div className="border-t border-line bg-paper/60 px-5 py-3">
          <p className="font-mono text-[9px] uppercase tracking-[0.16em] text-ink-muted">
            Maximum {availability.maxWeeklyOffDays} weekly off days per employee
          </p>
        </div>
      </section>

      <aside className="space-y-4">
        <div className="panel px-5 py-5">
          <p className="eyebrow">Off days on record</p>
          {offDays.length === 0 ? (
            <p className="mt-2 text-sm leading-6 text-ink-muted">
              No fixed weekly off days. Availability is fully open for this employee.
            </p>
          ) : (
            <div className="mt-3 flex flex-wrap gap-1.5">
              {offDays.map((day) => (
                <span key={day} className="chip">
                  {WEEKDAY_LABEL[day]}
                </span>
              ))}
            </div>
          )}
        </div>
        <div className="border border-line bg-paper-card px-5 py-5">
          <p className="eyebrow">How this is used</p>
          <ul className="mt-3 space-y-3 text-sm leading-5 text-ink-muted">
            <li className="flex gap-2">
              <span className="mt-1.5 status-dot flex-none bg-teal" />
              The roster generator in Phase 3 will avoid scheduling on off days.
            </li>
            <li className="flex gap-2">
              <span className="mt-1.5 status-dot flex-none bg-teal" />
              Admins and the employee&apos;s own pod lead can change the pattern.
            </li>
          </ul>
        </div>
      </aside>
    </div>
  );
}

function MetricCell({ label, value }: { label: string; value: string }) {
  return (
    <div className="bg-paper-card px-5 py-4">
      <p className="font-mono text-[9px] uppercase tracking-[0.18em] text-ink-muted">{label}</p>
      <p className="mt-1 font-mono text-lg tracking-tight text-ink">{value}</p>
    </div>
  );
}

function LeavePanel({
  leaveRequests,
  canRequest,
  canDecide,
  decidingId,
  onRequest,
  onApprove,
  onDecision,
}: {
  leaveRequests: LeaveRequest[];
  canRequest: boolean;
  canDecide: boolean;
  decidingId: number | null;
  onRequest: () => void;
  onApprove: (leave: LeaveRequest) => void;
  onDecision: (leaveId: number, status: LeaveStatus) => void;
}) {
  return (
    <section className="mt-5 overflow-hidden border border-line bg-paper-card">
      <div className="flex flex-wrap items-center justify-between gap-3 border-b border-line px-5 py-4">
        <div>
          <p className="eyebrow">Phase 2 / Leave</p>
          <h2 className="mt-1 font-sans text-lg font-semibold tracking-tight">Leave and comp off</h2>
        </div>
        <div className="flex items-center gap-3">
          <span className="font-mono text-[9px] uppercase tracking-[0.16em] text-ink-muted">
            {leaveRequests.length} request{leaveRequests.length === 1 ? '' : 's'}
          </span>
          {canRequest && (
            <button type="button" className="btn-primary" onClick={onRequest}>
              Request leave
            </button>
          )}
        </div>
      </div>

      {leaveRequests.length === 0 ? (
        <div className="p-5">
          <EmptyState
            title="No leave on record"
            body="Leave and comp-off requests appear here once submitted. Overlapping dates are rejected by the API."
          />
        </div>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full min-w-[720px] border-collapse text-sm">
            <thead>
              <tr className="table-head">
                <th scope="col" className="px-5 py-3">
                  Type
                </th>
                <th scope="col" className="px-5 py-3">
                  Dates
                </th>
                <th scope="col" className="px-5 py-3">
                  Days
                </th>
                <th scope="col" className="px-5 py-3">
                  Status
                </th>
                <th scope="col" className="px-5 py-3">
                  Reason
                </th>
                <th scope="col" className="px-5 py-3 text-right">
                  Decision
                </th>
              </tr>
            </thead>
            <tbody>
              {leaveRequests.map((leave) => {
                const status = LEAVE_STATUS_COPY[leave.status];
                const pending = leave.status === 'PENDING';
                const busy = decidingId === leave.id;
                return (
                  <tr key={leave.id} className="table-row align-top">
                    <td className="px-5 py-3.5">
                      <span className="chip">{LEAVE_TYPE_LABEL[leave.type]}</span>
                      <p className="mt-1 font-mono text-[9px] uppercase tracking-[0.14em] text-ink-muted">
                        #{String(leave.id).padStart(4, '0')}
                      </p>
                    </td>
                    <td className="px-5 py-3.5 font-mono text-[11px] text-ink">
                      {dateRangeLabel(leave.startDate, leave.endDate)}
                    </td>
                    <td className="px-5 py-3.5 font-mono text-[11px] text-ink-muted">
                      {String(dateRangeDays(leave.startDate, leave.endDate)).padStart(2, '0')}
                    </td>
                    <td className="px-5 py-3.5">
                      <span
                        className={`inline-flex border px-2 py-1 font-mono text-[9px] uppercase tracking-[0.14em] ${status.tone}`}
                      >
                        {status.label}
                      </span>
                    </td>
                    <td className="max-w-[220px] px-5 py-3.5 text-ink-muted">
                      <p className="leading-5">{leave.reason ?? '—'}</p>
                      {leave.decisionNote && (
                        <p className="mt-1 font-mono text-[9px] uppercase tracking-[0.1em] text-ink-muted/80">
                          Note: {leave.decisionNote}
                        </p>
                      )}
                    </td>
                    <td className="px-5 py-3.5 text-right">
                      {canDecide && pending ? (
                        <div className="flex justify-end gap-1.5">
                          <button
                            type="button"
                            className="btn-ghost min-h-8 px-3 py-1 text-[10px]"
                            disabled={busy}
                            onClick={() => onApprove(leave)}
                          >
                            Approve
                          </button>
                          <button
                            type="button"
                            className="btn-danger min-h-8 px-3 py-1 text-[10px]"
                            disabled={busy}
                            onClick={() => onDecision(leave.id, 'REJECTED')}
                          >
                            Reject
                          </button>
                        </div>
                      ) : (
                        <span className="font-mono text-[9px] uppercase tracking-[0.14em] text-ink-muted">
                          {pending ? 'Awaiting approver' : 'Decided'}
                        </span>
                      )}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      )}

      <div className="border-t border-line bg-paper/60 px-5 py-3">
        <p className="font-mono text-[9px] uppercase tracking-[0.16em] text-ink-muted">
          Pending and approved leave both block overlapping requests
        </p>
      </div>
    </section>
  );
}

function AvailabilityModal({
  employeeId,
  availability,
  onClose,
  onSaved,
}: {
  employeeId: number;
  availability: EmployeeAvailability | null;
  onClose: () => void;
  onSaved: (saved: EmployeeAvailability) => void;
}) {
  const maxDays = availability?.maxWeeklyOffDays ?? 2;
  const [days, setDays] = useState<Weekday[]>(availability?.weeklyOffDays ?? []);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<unknown>(null);
  const [fieldErrors, setFieldErrors] = useState<FieldErrors>({});

  function toggle(day: Weekday) {
    setDays((current) => {
      if (current.includes(day)) {
        return current.filter((value) => value !== day);
      }
      if (current.length >= maxDays) {
        return current;
      }
      return [...current, day];
    });
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (submitting) {
      return;
    }
    const weeklyOffDays = WEEKDAY_ORDER.filter((day) => days.includes(day));
    const errors: FieldErrors = {};
    if (weeklyOffDays.length > maxDays) {
      errors.weeklyOffDays = `Select at most ${maxDays} weekly off days`;
    }
    setFieldErrors(errors);
    if (Object.keys(errors).length > 0) {
      return;
    }
    setSubmitting(true);
    setError(null);
    try {
      const payload: EmployeeAvailabilityInput = { weeklyOffDays };
      const saved = await api.put<EmployeeAvailability>(
        `/employees/${employeeId}/availability`,
        payload,
      );
      onSaved(saved);
    } catch (submitError) {
      setError(submitError);
      setFieldErrors(serverFieldErrors(submitError, ['weeklyOffDays']));
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <Modal
      eyebrow="People ledger / Availability"
      title="Weekly off pattern"
      onClose={onClose}
      footer={
        <div className="flex items-center justify-between gap-3">
          <p className="font-mono text-[9px] uppercase tracking-[0.16em] text-ink-muted">
            {days.length} of {maxDays} off days selected
          </p>
          <button
            type="submit"
            form="availability-form"
            className="btn-primary"
            disabled={submitting || days.length > maxDays}
          >
            {submitting ? 'Saving' : 'Save availability'}
          </button>
        </div>
      }
    >
      <form id="availability-form" className="space-y-4" onSubmit={submit}>
        <Notice error={error} />
        <p className="text-sm leading-6 text-ink-muted">
          Select up to {maxDays} fixed weekly off days. Off days are excluded when the Phase 3
          roster generator builds a schedule.
        </p>
        <div className="grid grid-cols-2 gap-2 sm:grid-cols-3">
          {WEEKDAY_ORDER.map((day) => {
            const checked = days.includes(day);
            const blocked = !checked && days.length >= maxDays;
            return (
              <label
                key={day}
                className={`flex cursor-pointer items-center gap-2 border px-3 py-2.5 text-sm transition-colors ${
                  checked
                    ? 'border-teal bg-teal-soft text-teal-deep'
                    : blocked
                      ? 'cursor-not-allowed border-line bg-paper/50 text-ink-muted/60'
                      : 'border-line bg-paper-card text-ink-soft hover:border-line-strong'
                }`}
              >
                <input
                  type="checkbox"
                  className="accent-teal"
                  checked={checked}
                  disabled={blocked}
                  onChange={() => toggle(day)}
                />
                {WEEKDAY_LABEL[day]}
              </label>
            );
          })}
        </div>
        <div id="weeklyOffDays-error"><FieldError message={fieldErrors.weeklyOffDays} /></div>
      </form>
    </Modal>
  );
}

function RequestLeaveModal({
  employeeId,
  onClose,
  onSaved,
}: {
  employeeId: number;
  onClose: () => void;
  onSaved: (created: LeaveRequest) => void;
}) {
  const [type, setType] = useState<LeaveRequestInput['type']>('LEAVE');
  const [startDate, setStartDate] = useState('');
  const [endDate, setEndDate] = useState('');
  const [reason, setReason] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<unknown>(null);
  const [fieldErrors, setFieldErrors] = useState<FieldErrors>({});

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (submitting) {
      return;
    }
    const errors: FieldErrors = {};
    if (!isValidId(employeeId)) {
      errors.employeeId = 'Employee is required';
    }
    if (type !== 'LEAVE' && type !== 'COMP_OFF') {
      errors.type = 'Leave type is required';
    }
    if (isBlank(startDate) || !isValidIsoDate(startDate)) {
      errors.startDate = 'Enter a valid start date';
    }
    if (isBlank(endDate) || !isValidIsoDate(endDate)) {
      errors.endDate = 'Enter a valid end date';
    }
    if (!errors.startDate && !errors.endDate && !isValidDateRange(startDate, endDate)) {
      errors.endDate = 'The end date must be on or after the start date';
    }
    if (reason.length > NOTE_MAX_LENGTH) {
      errors.reason = `Reason must be at most ${NOTE_MAX_LENGTH} characters`;
    }
    setFieldErrors(errors);
    if (Object.keys(errors).length > 0) {
      return;
    }
    setSubmitting(true);
    setError(null);
    try {
      const payload: LeaveRequestInput = {
        employeeId,
        type,
        startDate,
        endDate,
        reason: reason.trim() ? reason.trim() : undefined,
      };
      const created = await api.post<LeaveRequest>('/leave-requests', payload);
      onSaved(created);
    } catch (submitError) {
      setError(submitError);
      setFieldErrors(serverFieldErrors(submitError, ['employeeId', 'type', 'startDate', 'endDate', 'reason']));
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <Modal
      eyebrow="People ledger / Leave"
      title="Request leave"
      onClose={onClose}
      footer={
        <div className="flex items-center justify-between gap-3">
          <p className="font-mono text-[9px] uppercase tracking-[0.16em] text-ink-muted">
            Requests start as pending
          </p>
          <button type="submit" form="request-leave-form" className="btn-primary" disabled={submitting}>
            {submitting ? 'Submitting' : 'Submit request'}
          </button>
        </div>
      }
    >
      <form id="request-leave-form" className="space-y-4" onSubmit={submit}>
        <Notice error={error} />
        <div>
          <label className="label" htmlFor="leave-type">
            Leave type
          </label>
          <select
            id="leave-type"
            className="input"
            required
            value={type}
            onChange={(event) => setType(event.target.value as LeaveRequestInput['type'])}
            aria-invalid={fieldErrors.type ? true : undefined}
          >
            <option value="LEAVE">Leave</option>
            <option value="COMP_OFF">Comp off</option>
          </select>
          <div id="leave-type-error"><FieldError message={fieldErrors.type} /></div>
        </div>
        <div className="grid gap-4 sm:grid-cols-2">
          <div>
            <label className="label" htmlFor="leave-start">
              Start date
            </label>
            <input
              id="leave-start"
              type="date"
              className="input"
              required
              value={startDate}
              onChange={(event) => {
                setStartDate(event.target.value);
                if (!endDate) {
                  setEndDate(event.target.value);
                }
              }}
              aria-invalid={fieldErrors.startDate ? true : undefined}
            />
            <div id="leave-start-error"><FieldError message={fieldErrors.startDate} /></div>
          </div>
          <div>
            <label className="label" htmlFor="leave-end">
              End date
            </label>
            <input
              id="leave-end"
              type="date"
              className="input"
              required
              min={startDate || undefined}
              value={endDate}
              onChange={(event) => setEndDate(event.target.value)}
              aria-invalid={fieldErrors.endDate ? true : undefined}
            />
            <div id="leave-end-error"><FieldError message={fieldErrors.endDate} /></div>
          </div>
        </div>
        <div>
          <label className="label" htmlFor="leave-reason">
            Reason
          </label>
          <textarea
            id="leave-reason"
            className="input min-h-[84px]"
            maxLength={NOTE_MAX_LENGTH}
            value={reason}
            onChange={(event) => setReason(event.target.value)}
            aria-invalid={fieldErrors.reason ? true : undefined}
          />
          <div id="leave-reason-error"><FieldError message={fieldErrors.reason} /></div>
        </div>
        <p className="text-sm leading-6 text-ink-muted">
          The API rejects requests that overlap existing pending or approved leave with a 409.
        </p>
      </form>
    </Modal>
  );
}
