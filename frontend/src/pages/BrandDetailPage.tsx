import { useEffect, useMemo, useState, type FormEvent } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { api } from '../api/apiClient';
import { useAuth } from '../context/AuthContext';
import { EmptyState, FieldError, LoadingBlock, Modal, Notice, PageHeader, StatusTag } from '../components/ui';
import type {
  Assignment,
  Brand,
  BrandInput,
  BrandOperatingRule,
  BrandOperatingRuleInput,
  CalendarType,
  Employee,
  Process,
} from '../types';
import {
  HEADCOUNT_MAX,
  HEADCOUNT_MIN,
  SHORT_NAME_MAX_LENGTH,
  isBlank,
  isValidId,
  isValidIntegerInRange,
  serverFieldErrors,
  type FieldErrors,
} from '../lib/validation';

export function BrandDetailPage() {
  const { id } = useParams();
  const brandId = Number(id);
  const { user } = useAuth();
  const navigate = useNavigate();
  const [brand, setBrand] = useState<Brand | null>(null);
  const [assignments, setAssignments] = useState<Assignment[]>([]);
  const [employees, setEmployees] = useState<Employee[]>([]);
  const [processes, setProcesses] = useState<Process[]>([]);
  const [operatingRule, setOperatingRule] = useState<BrandOperatingRule | null>(null);
  const [tab, setTab] = useState<'assignments' | 'rules'>('assignments');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<unknown>(null);
  const [editOpen, setEditOpen] = useState(false);
  const [assignOpen, setAssignOpen] = useState(false);
  const [rulesOpen, setRulesOpen] = useState(false);
  const [deleteOpen, setDeleteOpen] = useState(false);
  const [deleting, setDeleting] = useState(false);
  const [removingId, setRemovingId] = useState<number | null>(null);

  const isAdmin = user?.role === 'ADMIN';

  const load = async () => {
    setLoading(true);
    setError(null);
    try {
      const [brandData, assignmentData, processData, employeeData, ruleData] = await Promise.all([
        api.get<Brand>(`/brands/${brandId}`),
        api.get<Assignment[]>('/assignments'),
        api.get<Process[]>('/processes'),
        api.get<Employee[]>('/employees'),
        api.get<BrandOperatingRule>(`/brands/${brandId}/operating-rules`),
      ]);
      setBrand(brandData);
      setAssignments(assignmentData.filter((assignment) => assignment.brandId === brandId));
      setProcesses(processData);
      setEmployees(employeeData);
      setOperatingRule(ruleData);
    } catch (loadError) {
      setError(loadError);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    if (Number.isFinite(brandId)) {
      void load();
    }
  }, [brandId]);

  const grouped = useMemo(() => {
    return processes.map((process) => ({
      process,
      assignments: assignments.filter((assignment) => assignment.processId === process.id),
    }));
  }, [assignments, processes]);

  const distinctEmployees = useMemo(
    () => new Set(assignments.map((assignment) => assignment.employeeId)).size,
    [assignments],
  );

  async function handleDelete() {
    setDeleting(true);
    try {
      await api.delete(`/brands/${brandId}`);
      navigate('/brands');
    } catch (deleteError) {
      setError(deleteError);
      setDeleteOpen(false);
    } finally {
      setDeleting(false);
    }
  }

  async function removeAssignment(assignmentId: number) {
    setRemovingId(assignmentId);
    setError(null);
    try {
      await api.delete(`/assignments/${assignmentId}`);
      await load();
    } catch (removeError) {
      setError(removeError);
    } finally {
      setRemovingId(null);
    }
  }

  if (loading) {
    return <LoadingBlock label="Loading brand registry" />;
  }

  if (error && !brand) {
    return (
      <div>
        <PageHeader eyebrow="Brand registry / Record" title="Brand unavailable" />
        <Notice error={error} />
        <Link to="/brands" className="btn-ghost">
          Back to brands
        </Link>
      </div>
    );
  }

  if (!brand) {
    return null;
  }

  return (
    <div>
      <PageHeader
        eyebrow="Brand registry / Brand record"
        title={brand.name}
        description={`${distinctEmployees} ${distinctEmployees === 1 ? 'person' : 'people'} across ${assignments.length} process assignments.`}
        actions={
          <div className="flex flex-wrap gap-2">
            <Link to="/brands" className="btn-ghost">
              Back
            </Link>
            {isAdmin && (
              <>
                <button type="button" className="btn-ghost" onClick={() => setEditOpen(true)}>
                  Edit brand
                </button>
                <button type="button" className="btn-primary" onClick={() => setAssignOpen(true)}>
                  Assign employee
                </button>
                <button type="button" className="btn-danger" onClick={() => setDeleteOpen(true)}>
                  Delete
                </button>
              </>
            )}
          </div>
        }
        meta={
          <div className="flex flex-wrap items-center gap-6">
            <div className="flex items-center gap-2">
              <span className="eyebrow">Status</span>
              <StatusTag active={brand.active} />
            </div>
            <div className="flex items-center gap-2">
              <span className="eyebrow">Brand ID</span>
              <span className="font-mono text-xs text-ink">#{String(brand.id).padStart(4, '0')}</span>
            </div>
            <div className="flex items-center gap-2">
              <span className="eyebrow">Resource model</span>
              <span className="font-mono text-[10px] uppercase tracking-[0.14em] text-teal-deep">
                {distinctEmployees > 1
                  ? 'Multi-resource'
                  : distinctEmployees === 1
                    ? 'Single-resource'
                    : 'Unassigned'}
              </span>
            </div>
          </div>
        }
      />

      <Notice error={error} />

      <div className="mb-5 flex flex-wrap gap-1 border-b border-line" role="tablist" aria-label="Brand record sections">
        <TabButton active={tab === 'assignments'} onClick={() => setTab('assignments')}>
          Assignments
        </TabButton>
        <TabButton active={tab === 'rules'} onClick={() => setTab('rules')}>
          Operating rules
        </TabButton>
      </div>

      {tab === 'assignments' ? (
      <div className="grid gap-5 lg:grid-cols-[1fr_300px]">
        <section className="overflow-hidden border border-line bg-paper-card">
          <div className="border-b border-line px-5 py-4">
            <p className="eyebrow">Process coverage</p>
            <h2 className="mt-1 font-sans text-lg font-semibold tracking-tight">
              Assignment register
            </h2>
          </div>

          <div>
            {grouped.map(({ process, assignments: processAssignments }) => (
              <div key={process.id} className="border-b border-line/70 last:border-b-0">
                <div className="flex items-center justify-between gap-4 bg-paper/60 px-5 py-3">
                  <div className="flex items-center gap-3">
                    <span
                      className={`h-2 w-2 ${processAssignments.length > 0 ? 'bg-teal' : 'bg-line-strong'}`}
                      aria-hidden="true"
                    />
                    <p className="font-mono text-[11px] font-semibold uppercase tracking-[0.16em] text-ink">
                      {process.name}
                    </p>
                  </div>
                  <p className="font-mono text-[9px] uppercase tracking-[0.16em] text-ink-muted">
                    {processAssignments.length} assigned
                  </p>
                </div>
                {processAssignments.length === 0 ? (
                  <p className="px-5 py-4 text-sm text-ink-muted">No employee assigned to this process.</p>
                ) : (
                  <ul className="divide-y divide-line/60">
                    {processAssignments.map((assignment) => (
                      <li
                        key={assignment.id}
                        className="flex flex-wrap items-center justify-between gap-3 px-5 py-3"
                      >
                        <div>
                          <p className="text-sm font-medium text-ink">{assignment.employeeName}</p>
                          <p className="mt-0.5 font-mono text-[10px] tracking-[0.04em] text-ink-muted">
                            {assignment.podName} pod · assignment #{String(assignment.id).padStart(4, '0')}
                          </p>
                        </div>
                        {isAdmin && (
                          <button
                            type="button"
                            className="font-mono text-[9px] uppercase tracking-[0.14em] text-rust underline decoration-rust/30 underline-offset-4 hover:decoration-rust disabled:opacity-50"
                            disabled={removingId === assignment.id}
                            onClick={() => void removeAssignment(assignment.id)}
                          >
                            {removingId === assignment.id ? 'Removing' : 'Remove'}
                          </button>
                        )}
                      </li>
                    ))}
                  </ul>
                )}
              </div>
            ))}
          </div>
        </section>

        <aside className="space-y-4">
          <div className="panel px-5 py-5">
            <p className="eyebrow">Coverage index</p>
            <p className="mt-2 font-mono text-4xl tracking-tight text-ink">
              {String(assignments.length).padStart(2, '0')}
              <span className="ml-1 font-sans text-[10px] uppercase tracking-[0.14em] text-ink-muted">
                / 5
              </span>
            </p>
            <div className="mt-4 h-2 w-full bg-paper-deep" aria-hidden="true">
              <div
                className="h-full bg-teal"
                style={{ width: `${(grouped.filter((group) => group.assignments.length > 0).length / 5) * 100}%` }}
              />
            </div>
            <p className="mt-2 font-mono text-[9px] uppercase tracking-[0.14em] text-ink-muted">
              {grouped.filter((group) => group.assignments.length > 0).length} of 5 processes covered
            </p>
          </div>

          <div className="border border-line bg-paper-card px-5 py-5">
            <p className="eyebrow">Control notes</p>
            <ul className="mt-3 space-y-3 text-sm leading-5 text-ink-muted">
              <li className="flex gap-2">
                <span className="mt-1.5 status-dot flex-none bg-teal" />
                Assignments are unique per employee, brand and process.
              </li>
              <li className="flex gap-2">
                <span className="mt-1.5 status-dot flex-none bg-teal" />
                Brand deletion is blocked while assignments exist.
              </li>
              <li className="flex gap-2">
                <span className="mt-1.5 status-dot flex-none bg-teal" />
                The API enforces role scope before data leaves the service.
              </li>
            </ul>
          </div>
        </aside>
      </div>
      ) : (
        <OperatingRulesPanel
          rule={operatingRule}
          isAdmin={isAdmin}
          onEdit={() => setRulesOpen(true)}
        />
      )}

      {isAdmin && editOpen && (
        <EditBrandModal
          brand={brand}
          onClose={() => setEditOpen(false)}
          onSaved={() => {
            setEditOpen(false);
            void load();
          }}
        />
      )}

      {isAdmin && assignOpen && (
        <AssignEmployeeModal
          brandId={brandId}
          employees={employees}
          processes={processes}
          onClose={() => setAssignOpen(false)}
          onCreated={() => {
            setAssignOpen(false);
            void load();
          }}
        />
      )}

      {isAdmin && rulesOpen && operatingRule && (
        <EditOperatingRulesModal
          rule={operatingRule}
          onClose={() => setRulesOpen(false)}
          onSaved={() => {
            setRulesOpen(false);
            void load();
          }}
        />
      )}

      {isAdmin && deleteOpen && (
        <Modal
          eyebrow="Brand registry / Confirm"
          title={`Delete ${brand.name}?`}
          onClose={() => setDeleteOpen(false)}
          footer={
            <div className="flex items-center justify-between gap-3">
              <p className="font-mono text-[9px] uppercase tracking-[0.16em] text-ink-muted">
                Blocked while assignments exist
              </p>
              <div className="flex gap-2">
                <button type="button" className="btn-ghost" onClick={() => setDeleteOpen(false)}>
                  Cancel
                </button>
                <button type="button" className="btn-danger" disabled={deleting} onClick={() => void handleDelete()}>
                  {deleting ? 'Deleting' : 'Delete brand'}
                </button>
              </div>
            </div>
          }
        >
          <p className="text-sm leading-6 text-ink-soft">
            Deleting a brand removes the registry record. Assignments must be removed first, so the
            roster never points at a missing brand.
          </p>
        </Modal>
      )}
    </div>
  );
}

const CALENDAR_COPY: Record<CalendarType, { label: string; description: string; note: string }> = {
  DAYS_365: {
    label: '365 days',
    description: 'The brand operates every calendar day.',
    note: 'Public holidays do not close this brand.',
  },
  EXCEPT_HOLIDAYS: {
    label: 'Except holidays',
    description: 'The brand operates every day except published public holidays.',
    note: 'Maintain the holiday register so this calendar stays accurate.',
  },
  SUN_HOLIDAY_OFF: {
    label: 'Sunday + holidays off',
    description: 'The brand closes on Sundays and published public holidays.',
    note: 'Sundays and holiday dates are treated as non-operating days.',
  },
};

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

function OperatingRulesPanel({
  rule,
  isAdmin,
  onEdit,
}: {
  rule: BrandOperatingRule | null;
  isAdmin: boolean;
  onEdit: () => void;
}) {
  if (!rule) {
    return (
      <EmptyState
        title="Operating rules unavailable"
        body="The brand exists but its operating rules could not be loaded."
      />
    );
  }

  const calendar = CALENDAR_COPY[rule.calendarType];
  const totalMinimum = rule.processRules.reduce((total, item) => total + item.minHeadcount, 0);

  return (
    <div className="grid gap-5 lg:grid-cols-[1fr_300px]">
      <section className="overflow-hidden border border-line bg-paper-card">
        <div className="flex flex-wrap items-center justify-between gap-3 border-b border-line px-5 py-4">
          <div>
            <p className="eyebrow">Phase 2 / Operating rules</p>
            <h2 className="mt-1 font-sans text-lg font-semibold tracking-tight">
              Calendar and process minimums
            </h2>
          </div>
          {isAdmin && (
            <button type="button" className="btn-primary" onClick={onEdit}>
              Edit rules
            </button>
          )}
        </div>

        <div className="border-b border-line bg-paper/60 px-5 py-4">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <p className="font-mono text-[9px] uppercase tracking-[0.18em] text-ink-muted">
                Calendar type
              </p>
              <p className="mt-1 font-sans text-sm font-medium text-ink">{calendar.label}</p>
              <p className="mt-1 text-sm text-ink-muted">{calendar.description}</p>
            </div>
            <span className="chip">{rule.calendarType}</span>
          </div>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full min-w-[480px] border-collapse text-sm">
            <thead>
              <tr className="table-head">
                <th scope="col" className="px-5 py-3">
                  Process
                </th>
                <th scope="col" className="px-5 py-3">
                  Minimum headcount
                </th>
                <th scope="col" className="px-5 py-3 text-right">
                  Coverage rule
                </th>
              </tr>
            </thead>
            <tbody>
              {rule.processRules.map((processRule) => (
                <tr key={processRule.processId} className="table-row">
                  <td className="px-5 py-3.5">
                    <span className="font-mono text-[11px] font-semibold uppercase tracking-[0.16em] text-ink">
                      {processRule.processName}
                    </span>
                  </td>
                  <td className="px-5 py-3.5">
                    <span className="font-mono text-2xl tracking-tight text-ink">
                      {String(processRule.minHeadcount).padStart(2, '0')}
                    </span>
                  </td>
                  <td className="px-5 py-3.5 text-right">
                    <span
                      className={`font-mono text-[9px] uppercase tracking-[0.14em] ${
                        processRule.minHeadcount > 0 ? 'text-teal-deep' : 'text-ink-muted'
                      }`}
                    >
                      {processRule.minHeadcount > 0 ? 'Required' : 'Not required'}
                    </span>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>

        <div className="flex flex-wrap items-center justify-between gap-2 border-t border-line bg-paper/60 px-5 py-3">
          <p className="font-mono text-[9px] uppercase tracking-[0.16em] text-ink-muted">
            {totalMinimum} minimum seats across {rule.processRules.length} processes
          </p>
          <p className="font-mono text-[9px] uppercase tracking-[0.16em] text-ink-muted">
            Admin-maintained
          </p>
        </div>
      </section>

      <aside className="space-y-4">
        <div className="panel px-5 py-5">
          <p className="eyebrow">Calendar effect</p>
          <p className="mt-2 text-sm leading-6 text-ink-muted">{calendar.note}</p>
          <Link
            to="/holidays"
            className="mt-4 inline-flex font-mono text-[9px] uppercase tracking-[0.16em] text-teal-deep underline decoration-teal/30 underline-offset-4 hover:decoration-teal"
          >
            Open holiday register
          </Link>
        </div>
        <div className="border border-line bg-paper-card px-5 py-5">
          <p className="eyebrow">Control notes</p>
          <ul className="mt-3 space-y-3 text-sm leading-5 text-ink-muted">
            <li className="flex gap-2">
              <span className="mt-1.5 status-dot flex-none bg-teal" />
              Minimum headcount is defined per process, not per pod.
            </li>
            <li className="flex gap-2">
              <span className="mt-1.5 status-dot flex-none bg-teal" />
              Calendar rules drive the Phase 3 roster generator.
            </li>
            <li className="flex gap-2">
              <span className="mt-1.5 status-dot flex-none bg-teal" />
              Only admins can change operating rules.
            </li>
          </ul>
        </div>
      </aside>
    </div>
  );
}

function EditOperatingRulesModal({
  rule,
  onClose,
  onSaved,
}: {
  rule: BrandOperatingRule;
  onClose: () => void;
  onSaved: () => void;
}) {
  const [calendarType, setCalendarType] = useState<CalendarType>(rule.calendarType);
  const [counts, setCounts] = useState<Record<number, string>>(
    Object.fromEntries(rule.processRules.map((item) => [item.processId, String(item.minHeadcount)])),
  );
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<unknown>(null);
  const [fieldErrors, setFieldErrors] = useState<FieldErrors>({});

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (submitting) {
      return;
    }
    const errors: FieldErrors = {};
    if (!calendarType) {
      errors.calendarType = 'Calendar type is required';
    }
    const processRules = rule.processRules.map((item, index) => {
      const raw = counts[item.processId] ?? '';
      const fieldKey = `processRules[${index}].minHeadcount`;
      if (raw.trim() === '') {
        errors[fieldKey] = 'Minimum headcount is required';
      } else if (!isValidIntegerInRange(raw, HEADCOUNT_MIN, HEADCOUNT_MAX)) {
        errors[fieldKey] = `Minimum headcount must be a whole number between ${HEADCOUNT_MIN} and ${HEADCOUNT_MAX}`;
      }
      return { processId: item.processId, minHeadcount: Number(raw) };
    });
    setFieldErrors(errors);
    if (Object.keys(errors).length > 0) {
      return;
    }
    setSubmitting(true);
    setError(null);
    try {
      const payload: BrandOperatingRuleInput = { calendarType, processRules };
      await api.put<BrandOperatingRule>(`/brands/${rule.brandId}/operating-rules`, payload);
      onSaved();
    } catch (submitError) {
      setError(submitError);
      setFieldErrors((current) => ({ ...current, ...serverFieldErrors(submitError) }));
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <Modal
      eyebrow="Brand registry / Operating rules"
      title="Edit calendar and minimums"
      onClose={onClose}
      footer={
        <div className="flex items-center justify-between gap-3">
          <p className="font-mono text-[9px] uppercase tracking-[0.16em] text-ink-muted">
            Every process must be configured
          </p>
          <button type="submit" form="edit-operating-rules-form" className="btn-primary" disabled={submitting}>
            {submitting ? 'Saving' : 'Save rules'}
          </button>
        </div>
      }
    >
      <form id="edit-operating-rules-form" className="space-y-4" onSubmit={submit}>
        <Notice error={error} />
        <div>
          <label className="label" htmlFor="operating-calendar-type">
            Calendar type
          </label>
          <select
            id="operating-calendar-type"
            className="input"
            value={calendarType}
            onChange={(event) => setCalendarType(event.target.value as CalendarType)}
          >
            {(Object.keys(CALENDAR_COPY) as CalendarType[]).map((type) => (
              <option key={type} value={type}>
                {CALENDAR_COPY[type].label} · {type}
              </option>
            ))}
          </select>
          <p className="mt-2 text-sm leading-5 text-ink-muted">{CALENDAR_COPY[calendarType].description}</p>
        </div>
        <div className="border border-line">
          <div className="border-b border-line bg-paper/60 px-4 py-2">
            <p className="font-mono text-[9px] uppercase tracking-[0.16em] text-ink-muted">
              Minimum headcount per process
            </p>
          </div>
          <div className="divide-y divide-line/70">
            {rule.processRules.map((processRule, index) => {
              const fieldKey = `processRules[${index}].minHeadcount`;
              return (
              <div key={processRule.processId} className="flex items-center justify-between gap-4 px-4 py-3">
                <label
                  htmlFor={`minimum-${processRule.processId}`}
                  className="font-mono text-[10px] font-semibold uppercase tracking-[0.16em] text-ink"
                >
                  {processRule.processName}
                </label>
                <div className="w-24">
                  <input
                    id={`minimum-${processRule.processId}`}
                    type="number"
                    min={HEADCOUNT_MIN}
                    max={HEADCOUNT_MAX}
                    step={1}
                    required
                    className="input h-9 w-24 text-right font-mono"
                    value={counts[processRule.processId] ?? ''}
                    onChange={(event) =>
                      setCounts({ ...counts, [processRule.processId]: event.target.value })
                    }
                    aria-invalid={fieldErrors[fieldKey] ? true : undefined}
                  />
                  <FieldError message={fieldErrors[fieldKey]} />
                </div>
              </div>
              );
            })}
          </div>
        </div>
      </form>
    </Modal>
  );
}

function EditBrandModal({
  brand,
  onClose,
  onSaved,
}: {
  brand: Brand;
  onClose: () => void;
  onSaved: () => void;
}) {
  const [form, setForm] = useState<BrandInput>({ name: brand.name, active: brand.active });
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
      errors.name = 'Brand name is required';
    } else if (form.name.trim().length > SHORT_NAME_MAX_LENGTH) {
      errors.name = `Brand name must be at most ${SHORT_NAME_MAX_LENGTH} characters`;
    }
    setFieldErrors(errors);
    if (Object.keys(errors).length > 0) {
      return;
    }
    setSubmitting(true);
    setError(null);
    try {
      await api.put<Brand>(`/brands/${brand.id}`, { ...form, name: form.name.trim() });
      onSaved();
    } catch (submitError) {
      setError(submitError);
      setFieldErrors(serverFieldErrors(submitError, ['name']));
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <Modal
      eyebrow="Brand registry / Edit"
      title={`Edit ${brand.name}`}
      onClose={onClose}
      footer={
        <div className="flex items-center justify-between gap-3">
          <p className="font-mono text-[9px] uppercase tracking-[0.16em] text-ink-muted">
            Brand ID #{brand.id}
          </p>
          <button type="submit" form="edit-brand-form" className="btn-primary" disabled={submitting}>
            {submitting ? 'Saving' : 'Save changes'}
          </button>
        </div>
      }
    >
      <form id="edit-brand-form" className="space-y-4" onSubmit={submit}>
        <Notice error={error} />
        <div>
          <label className="label" htmlFor="edit-brand-name">
            Brand name
          </label>
          <input
            id="edit-brand-name"
            className="input"
            required
            maxLength={SHORT_NAME_MAX_LENGTH}
            value={form.name}
            onChange={(event) => setForm({ ...form, name: event.target.value })}
            aria-invalid={fieldErrors.name ? true : undefined}
            aria-describedby={fieldErrors.name ? 'edit-brand-name-error' : undefined}
          />
          <div id="edit-brand-name-error"><FieldError message={fieldErrors.name} /></div>
        </div>
        <label className="flex items-center gap-2 text-sm text-ink-soft">
          <input
            type="checkbox"
            checked={form.active ?? true}
            onChange={(event) => setForm({ ...form, active: event.target.checked })}
          />
          Brand is active
        </label>
      </form>
    </Modal>
  );
}

function AssignEmployeeModal({
  brandId,
  employees,
  processes,
  onClose,
  onCreated,
}: {
  brandId: number;
  employees: Employee[];
  processes: Process[];
  onClose: () => void;
  onCreated: () => void;
}) {
  const [employeeId, setEmployeeId] = useState(employees[0]?.id ?? 0);
  const [processId, setProcessId] = useState(processes[0]?.id ?? 0);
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
    if (!isValidId(processId)) {
      errors.processId = 'Process is required';
    }
    if (!isValidId(brandId)) {
      errors.brandId = 'Brand is required';
    }
    setFieldErrors(errors);
    if (Object.keys(errors).length > 0) {
      return;
    }
    setSubmitting(true);
    setError(null);
    try {
      await api.post<Assignment>('/assignments', { employeeId, brandId, processId });
      onCreated();
    } catch (submitError) {
      setError(submitError);
      setFieldErrors(serverFieldErrors(submitError, ['employeeId', 'brandId', 'processId']));
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <Modal
      eyebrow="Brand registry / Assignment"
      title="Assign an employee"
      onClose={onClose}
      footer={
        <div className="flex items-center justify-between gap-3">
          <p className="font-mono text-[9px] uppercase tracking-[0.16em] text-ink-muted">
            Unique per employee / brand / process
          </p>
          <button type="submit" form="assign-form" className="btn-primary" disabled={submitting}>
            {submitting ? 'Assigning' : 'Create assignment'}
          </button>
        </div>
      }
    >
      <form id="assign-form" className="space-y-4" onSubmit={submit}>
        <Notice error={error} />
        <div>
          <label className="label" htmlFor="assign-employee">
            Employee
          </label>
          <select
            id="assign-employee"
            className="input"
            required
            value={employeeId}
            onChange={(event) => setEmployeeId(Number(event.target.value))}
            aria-invalid={fieldErrors.employeeId ? true : undefined}
          >
            {employees.map((employee) => (
              <option key={employee.id} value={employee.id}>
                {employee.name} · {employee.podName}
              </option>
            ))}
          </select>
          <div id="assign-employee-error"><FieldError message={fieldErrors.employeeId} /></div>
        </div>
        <div>
          <label className="label" htmlFor="assign-process">
            Process
          </label>
          <select
            id="assign-process"
            className="input"
            required
            value={processId}
            onChange={(event) => setProcessId(Number(event.target.value))}
            aria-invalid={fieldErrors.processId ? true : undefined}
          >
            {processes.map((process) => (
              <option key={process.id} value={process.id}>
                {process.name}
              </option>
            ))}
          </select>
          <div id="assign-process-error"><FieldError message={fieldErrors.processId} /></div>
        </div>
        {employees.length === 0 && (
          <EmptyState
            title="No employees visible"
            body="Your access scope does not expose any employees to assign."
          />
        )}
      </form>
    </Modal>
  );
}
