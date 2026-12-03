import { useEffect, useMemo, useState, type FormEvent } from 'react';
import { api } from '../api/apiClient';
import { useAuth } from '../context/AuthContext';
import { EmptyState, FieldError, LoadingBlock, Modal, Notice, PageHeader } from '../components/ui';
import type { Assignment, Employee, Pod, PodInput } from '../types';
import { SHORT_NAME_MAX_LENGTH, isBlank, isValidId, serverFieldErrors, type FieldErrors } from '../lib/validation';

interface PodView {
  pod: Pod;
  employees: Employee[];
  assignments: Assignment[];
  brandCount: number;
}

interface LeadOption {
  id: number;
  email: string;
  podName: string;
}

export function PodsPage() {
  const { user } = useAuth();
  const [pods, setPods] = useState<Pod[]>([]);
  const [employees, setEmployees] = useState<Employee[]>([]);
  const [assignments, setAssignments] = useState<Assignment[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<unknown>(null);
  const [createOpen, setCreateOpen] = useState(false);
  const [editing, setEditing] = useState<Pod | null>(null);

  const load = async () => {
    setLoading(true);
    setError(null);
    try {
      const [podData, employeeData, assignmentData] = await Promise.all([
        api.get<Pod[]>('/pods'),
        api.get<Employee[]>('/employees'),
        api.get<Assignment[]>('/assignments'),
      ]);
      setPods(podData);
      setEmployees(employeeData);
      setAssignments(assignmentData);
    } catch (loadError) {
      setError(loadError);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    void load();
  }, []);

  const views = useMemo<PodView[]>(() => {
    return pods.map((pod) => {
      const podEmployees = employees.filter((employee) => employee.podId === pod.id);
      const podAssignments = assignments.filter((assignment) => assignment.podId === pod.id);
      return {
        pod,
        employees: podEmployees,
        assignments: podAssignments,
        brandCount: new Set(podAssignments.map((assignment) => assignment.brandId)).size,
      };
    });
  }, [assignments, employees, pods]);

  const leads = useMemo<LeadOption[]>(
    () =>
      pods.map((pod) => ({
        id: pod.podLeadId,
        email: pod.podLeadEmail,
        podName: pod.name,
      })),
    [pods],
  );

  const activePeople = employees.filter((employee) => employee.active).length;
  const coveredPods = views.filter((view) => view.assignments.length > 0).length;
  const largestPod = views.reduce((max, view) => Math.max(max, view.employees.length), 0);
  const isAdmin = user?.role === 'ADMIN';

  return (
    <div>
      <PageHeader
        eyebrow="Pod directory / Master data"
        title="Pods"
        description="Five delivery pods, each anchored to a single pod lead. People, brands and assignments roll up per pod inside your access scope."
        actions={
          isAdmin ? (
            <button type="button" className="btn-primary" onClick={() => setCreateOpen(true)}>
              Add pod
            </button>
          ) : undefined
        }
        meta={
          <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
            <Metric label="Pods" value={pods.length} />
            <Metric label="Visible people" value={employees.length} accent />
            <Metric label="Active people" value={activePeople} />
            <Metric label="Pods with work" value={coveredPods} accent />
          </div>
        }
      />

      <Notice error={error} />

      {loading ? (
        <LoadingBlock label="Loading pod directory" />
      ) : views.length === 0 ? (
        <EmptyState
          title="No pods on the roster"
          body="An administrator creates pods and assigns one pod lead to each before employees can be placed."
        />
      ) : (
        <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
          {views.map((view, index) => (
            <PodCard
              key={view.pod.id}
              view={view}
              index={index}
              largestPod={largestPod}
              onEdit={isAdmin ? () => setEditing(view.pod) : undefined}
            />
          ))}
        </div>
      )}

      <section className="mt-6 border border-line bg-paper-card">
        <div className="grid gap-0 sm:grid-cols-3">
          <div className="border-b border-line px-5 py-4 sm:border-b-0 sm:border-r">
            <p className="eyebrow">One lead per pod</p>
            <p className="mt-2 text-sm leading-6 text-ink-muted">
              A pod lead account can own exactly one pod. The API rejects a second assignment rather
              than silently moving the lead.
            </p>
          </div>
          <div className="border-b border-line px-5 py-4 sm:border-b-0 sm:border-r">
            <p className="eyebrow">Counting scope</p>
            <p className="mt-2 text-sm leading-6 text-ink-muted">
              {user?.role === 'EMPLOYEE'
                ? 'Only your own employee record and assignments are counted. Other pods read as empty here.'
                : user?.role === 'POD_LEAD'
                  ? 'Your pod is counted in full. Other pods expose their name and lead only.'
                  : 'Every pod is counted across the complete roster.'}
            </p>
          </div>
          <div className="px-5 py-4">
            <p className="eyebrow">Create precondition</p>
            <p className="mt-2 text-sm leading-6 text-ink-muted">
              New pods need an unassigned pod lead account. Seeded leads already own the five demo
              pods, so the API will report a conflict instead of double-booking one.
            </p>
          </div>
        </div>
      </section>

      {isAdmin && createOpen && (
        <PodFormModal
          leads={leads}
          onClose={() => setCreateOpen(false)}
          onSaved={() => {
            setCreateOpen(false);
            void load();
          }}
        />
      )}

      {isAdmin && editing && (
        <PodFormModal
          pod={editing}
          leads={leads}
          onClose={() => setEditing(null)}
          onSaved={() => {
            setEditing(null);
            void load();
          }}
        />
      )}
    </div>
  );
}

function Metric({ label, value, accent }: { label: string; value: number; accent?: boolean }) {
  return (
    <div className="border border-line bg-paper-card px-4 py-3">
      <p className="font-mono text-[9px] uppercase tracking-[0.18em] text-ink-muted">{label}</p>
      <p
        className={`mt-1 font-mono text-2xl tracking-tight ${
          accent ? 'text-teal-deep' : 'text-ink'
        }`}
      >
        {String(value).padStart(2, '0')}
      </p>
    </div>
  );
}

function PodCard({
  view,
  index,
  largestPod,
  onEdit,
}: {
  view: PodView;
  index: number;
  largestPod: number;
  onEdit?: () => void;
}) {
  const width = largestPod === 0 ? 0 : (view.employees.length / largestPod) * 100;
  const activeCount = view.employees.filter((employee) => employee.active).length;

  return (
    <article className="flex flex-col border border-line bg-paper-card transition-colors hover:border-ink/40">
      <div className="flex items-start justify-between border-b border-line px-5 py-4">
        <div className="min-w-0">
          <p className="font-mono text-[9px] uppercase tracking-[0.2em] text-ink-muted">
            P-{String(index + 1).padStart(2, '0')}
          </p>
          <h2 className="mt-1 font-sans text-xl font-semibold tracking-tight text-ink">
            {view.pod.name}
          </h2>
          <p className="mt-1 truncate font-mono text-[10px] tracking-[0.04em] text-ink-muted">
            Lead · {view.pod.podLeadEmail}
          </p>
        </div>
        <span className="chip flex-none">Pod</span>
      </div>

      <div className="flex-1 px-5 py-4">
        <div className="flex items-end justify-between">
          <div>
            <p className="font-mono text-[9px] uppercase tracking-[0.18em] text-ink-muted">
              Visible people
            </p>
            <p className="mt-1 font-mono text-3xl tracking-tight text-ink">
              {String(view.employees.length).padStart(2, '0')}
            </p>
          </div>
          <div className="text-right">
            <p className="font-mono text-[9px] uppercase tracking-[0.18em] text-ink-muted">
              Assignments
            </p>
            <p className="mt-1 font-mono text-xl tracking-tight text-teal-deep">
              {String(view.assignments.length).padStart(2, '0')}
            </p>
          </div>
        </div>

        <div className="mt-4 h-1.5 w-full bg-paper-deep" aria-hidden="true">
          <div className="h-full bg-teal" style={{ width: `${width}%` }} />
        </div>

        <dl className="mt-4 grid grid-cols-3 gap-2 border-t border-line/70 pt-3">
          <div>
            <dt className="font-mono text-[9px] uppercase tracking-[0.14em] text-ink-muted">Active</dt>
            <dd className="mt-0.5 font-mono text-sm text-ink">{String(activeCount).padStart(2, '0')}</dd>
          </div>
          <div>
            <dt className="font-mono text-[9px] uppercase tracking-[0.14em] text-ink-muted">Brands</dt>
            <dd className="mt-0.5 font-mono text-sm text-ink">
              {String(view.brandCount).padStart(2, '0')}
            </dd>
          </div>
          <div>
            <dt className="font-mono text-[9px] uppercase tracking-[0.14em] text-ink-muted">Lead</dt>
            <dd className="mt-0.5 font-mono text-sm text-ink">
              #{String(view.pod.podLeadId).padStart(3, '0')}
            </dd>
          </div>
        </dl>
      </div>

      <div className="flex items-center justify-between border-t border-line bg-paper/60 px-5 py-3">
        <p className="font-mono text-[9px] uppercase tracking-[0.16em] text-ink-muted">
          {view.employees.length === 0
            ? 'No visible people'
            : `${view.employees.length} ${view.employees.length === 1 ? 'person' : 'people'} in scope`}
        </p>
        {onEdit ? (
          <button
            type="button"
            onClick={onEdit}
            className="font-mono text-[9px] uppercase tracking-[0.16em] text-teal-deep underline decoration-teal/30 underline-offset-4 hover:decoration-teal"
          >
            Edit pod
          </button>
        ) : (
          <span className="font-mono text-[9px] uppercase tracking-[0.16em] text-ink-muted">
            Read only
          </span>
        )}
      </div>
    </article>
  );
}

function PodFormModal({
  pod,
  leads,
  onClose,
  onSaved,
}: {
  pod?: Pod;
  leads: LeadOption[];
  onClose: () => void;
  onSaved: () => void;
}) {
  const isEdit = pod !== undefined;
  const initialLeadId = pod?.podLeadId ?? leads[0]?.id ?? 0;
  const [name, setName] = useState(pod?.name ?? '');
  const [podLeadId, setPodLeadId] = useState(initialLeadId);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<unknown>(null);
  const [fieldErrors, setFieldErrors] = useState<FieldErrors>({});

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (submitting) {
      return;
    }
    const errors: FieldErrors = {};
    if (isBlank(name)) {
      errors.name = 'Pod name is required';
    } else if (name.trim().length > SHORT_NAME_MAX_LENGTH) {
      errors.name = `Pod name must be at most ${SHORT_NAME_MAX_LENGTH} characters`;
    }
    if (!isValidId(podLeadId)) {
      errors.podLeadId = 'Pod lead is required';
    }
    setFieldErrors(errors);
    if (Object.keys(errors).length > 0) {
      return;
    }
    setSubmitting(true);
    setError(null);
    const payload: PodInput = { name: name.trim(), podLeadId };
    try {
      if (isEdit) {
        await api.put<Pod>(`/pods/${pod.id}`, payload);
      } else {
        await api.post<Pod>('/pods', payload);
      }
      onSaved();
    } catch (submitError) {
      setError(submitError);
      setFieldErrors(serverFieldErrors(submitError, ['name', 'podLeadId']));
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <Modal
      eyebrow={isEdit ? 'Pod directory / Edit' : 'Pod directory / New record'}
      title={isEdit ? `Edit ${pod.name}` : 'Add a pod'}
      onClose={onClose}
      footer={
        <div className="flex items-center justify-between gap-3">
          <p className="font-mono text-[9px] uppercase tracking-[0.16em] text-ink-muted">
            One lead per pod
          </p>
          <button
            type="submit"
            form="pod-form"
            className="btn-primary"
            disabled={submitting || podLeadId === 0}
          >
            {submitting ? 'Saving' : isEdit ? 'Save changes' : 'Create pod'}
          </button>
        </div>
      }
    >
      <form id="pod-form" className="space-y-4" onSubmit={submit}>
        <Notice error={error} />
        <div>
          <label className="label" htmlFor="pod-name">
            Pod name
          </label>
          <input
            id="pod-name"
            className="input"
            required
            maxLength={SHORT_NAME_MAX_LENGTH}
            value={name}
            onChange={(event) => setName(event.target.value)}
            aria-invalid={fieldErrors.name ? true : undefined}
            aria-describedby={fieldErrors.name ? 'pod-name-error' : undefined}
          />
          <div id="pod-name-error"><FieldError message={fieldErrors.name} /></div>
        </div>
        <div>
          <label className="label" htmlFor="pod-lead">
            Pod lead
          </label>
          <select
            id="pod-lead"
            className="input"
            required
            value={podLeadId}
            onChange={(event) => setPodLeadId(Number(event.target.value))}
          >
            {leads.length === 0 && <option value={0}>No pod lead accounts found</option>}
            {leads.map((lead) => (
              <option key={lead.id} value={lead.id}>
                {lead.email} · leads {lead.podName}
              </option>
            ))}
          </select>
          <div id="pod-lead-error"><FieldError message={fieldErrors.podLeadId} /></div>
          <p className="mt-2 text-xs leading-5 text-ink-muted">
            The list is built from the pod directory. A lead already attached to another pod is
            rejected by the API with a conflict, so a second pod cannot quietly take over the
            account.
          </p>
        </div>
      </form>
    </Modal>
  );
}
