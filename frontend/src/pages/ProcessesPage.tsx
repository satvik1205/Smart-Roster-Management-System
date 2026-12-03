import { useEffect, useMemo, useState, type FormEvent } from 'react';
import { api } from '../api/apiClient';
import { useAuth } from '../context/AuthContext';
import { FieldError, LoadingBlock, Modal, Notice, PageHeader } from '../components/ui';
import type { Assignment, Process, ProcessName } from '../types';
import { serverFieldErrors, type FieldErrors } from '../lib/validation';

const processDescriptions: Record<ProcessName, string> = {
  CS: 'Customer support',
  ACC: 'Account management',
  RETENTION: 'Retention desk',
  NDR: 'Non-delivery resolution',
  OPS: 'Operations support',
};

const canonicalProcesses: ProcessName[] = ['CS', 'ACC', 'RETENTION', 'NDR', 'OPS'];

export function ProcessesPage() {
  const { user } = useAuth();
  const [processes, setProcesses] = useState<Process[]>([]);
  const [assignments, setAssignments] = useState<Assignment[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<unknown>(null);
  const [createOpen, setCreateOpen] = useState(false);

  const load = async () => {
    setLoading(true);
    setError(null);
    try {
      const [processData, assignmentData] = await Promise.all([
        api.get<Process[]>('/processes'),
        api.get<Assignment[]>('/assignments'),
      ]);
      setProcesses(processData);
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

  const rows = useMemo(() => {
    return processes.map((process) => {
      const rowsForProcess = assignments.filter((assignment) => assignment.processId === process.id);
      return {
        process,
        assignments: rowsForProcess.length,
        employees: new Set(rowsForProcess.map((assignment) => assignment.employeeId)).size,
        brands: new Set(rowsForProcess.map((assignment) => assignment.brandId)).size,
      };
    });
  }, [assignments, processes]);

  const missing = canonicalProcesses.filter(
    (name) => !processes.some((process) => process.name === name),
  );
  const isAdmin = user?.role === 'ADMIN';

  return (
    <div>
      <PageHeader
        eyebrow="Process catalogue / Master data"
        title="Processes"
        description="The five operating processes that structure every brand assignment. Names are canonical: CS, ACC, RETENTION, NDR and OPS."
        actions={
          isAdmin ? (
            <button
              type="button"
              className="btn-primary"
              onClick={() => setCreateOpen(true)}
              disabled={missing.length === 0}
            >
              Add process
            </button>
          ) : undefined
        }
        meta={
          <div className="flex flex-wrap gap-6">
            <div>
              <p className="font-mono text-[9px] uppercase tracking-[0.2em] text-ink-muted">
                Canonical processes
              </p>
              <p className="mt-1 font-mono text-3xl tracking-tight">05</p>
            </div>
            <div>
              <p className="font-mono text-[9px] uppercase tracking-[0.2em] text-ink-muted">
                Visible assignments
              </p>
              <p className="mt-1 font-mono text-3xl tracking-tight text-teal-deep">
                {String(assignments.length).padStart(2, '0')}
              </p>
            </div>
          </div>
        }
      />

      <Notice error={error} />

      {loading ? (
        <LoadingBlock label="Loading process catalogue" />
      ) : (
        <div className="grid gap-5 lg:grid-cols-[1fr_310px]">
          <section className="overflow-hidden border border-line bg-paper-card">
            <div className="border-b border-line px-5 py-4">
              <p className="eyebrow">Canonical register</p>
              <h2 className="mt-1 font-sans text-lg font-semibold tracking-tight">
                Process definitions
              </h2>
            </div>
            <ul className="divide-y divide-line/70">
              {rows.map((row, index) => (
                <li key={row.process.id} className="grid gap-3 px-5 py-5 sm:grid-cols-[48px_1fr_auto] sm:items-center">
                  <p className="font-mono text-[10px] tracking-[0.16em] text-ink-muted">
                    P-{String(index + 1).padStart(2, '0')}
                  </p>
                  <div>
                    <div className="flex flex-wrap items-center gap-2">
                      <p className="font-mono text-sm font-semibold uppercase tracking-[0.12em] text-ink">
                        {row.process.name}
                      </p>
                      <span className="chip">{processDescriptions[row.process.name]}</span>
                    </div>
                    <p className="mt-1 font-mono text-[10px] uppercase tracking-[0.1em] text-ink-muted">
                      {row.brands} brands · {row.employees} employees · {row.assignments} assignments
                    </p>
                  </div>
                  <div className="flex items-center gap-2 sm:justify-end">
                    <span className={`h-1.5 w-10 ${row.assignments > 0 ? 'bg-teal' : 'bg-line'}`} aria-hidden="true" />
                    <span className="font-mono text-[10px] text-ink-muted">
                      {String(row.assignments).padStart(2, '0')}
                    </span>
                  </div>
                </li>
              ))}
            </ul>
          </section>

          <aside className="space-y-4">
            <div className="border border-line bg-paper-card px-5 py-5">
              <p className="eyebrow">Enum contract</p>
              <p className="mt-2 text-sm leading-6 text-ink-muted">
                Process names are a closed set. The API accepts only these five values, and each is
                unique in the catalogue.
              </p>
              <div className="mt-3 space-y-1.5">
                {canonicalProcesses.map((name) => (
                  <div key={name} className="flex items-center justify-between border border-line/70 px-2.5 py-1.5">
                    <span className="font-mono text-[10px] uppercase tracking-[0.12em]">{name}</span>
                    <span className="font-mono text-[9px] uppercase tracking-[0.1em] text-teal-deep">
                      {processes.some((process) => process.name === name) ? 'Seeded' : 'Available'}
                    </span>
                  </div>
                ))}
              </div>
            </div>

            <div className="border border-line bg-paper-card px-5 py-5">
              <p className="eyebrow">Coverage note</p>
              <p className="mt-2 text-sm leading-6 text-ink-muted">
                {user?.role === 'EMPLOYEE'
                  ? 'Counts reflect only assignments inside your access scope.'
                  : 'Counts reflect the assignments visible to your role, not the whole company.'}
              </p>
            </div>
          </aside>
        </div>
      )}

      {isAdmin && createOpen && (
        <CreateProcessModal
          missing={missing}
          onClose={() => setCreateOpen(false)}
          onCreated={() => {
            setCreateOpen(false);
            void load();
          }}
        />
      )}
    </div>
  );
}

function CreateProcessModal({
  missing,
  onClose,
  onCreated,
}: {
  missing: ProcessName[];
  onClose: () => void;
  onCreated: () => void;
}) {
  const [name, setName] = useState<ProcessName>(missing[0] ?? 'CS');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<unknown>(null);
  const [fieldErrors, setFieldErrors] = useState<FieldErrors>({});

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (submitting) {
      return;
    }
    const valid = canonicalProcesses.includes(name) && missing.includes(name);
    setFieldErrors(valid ? {} : { name: 'Select a process to add' });
    if (!valid) {
      return;
    }
    setSubmitting(true);
    setError(null);
    try {
      await api.post<Process>('/processes', { name });
      onCreated();
    } catch (submitError) {
      setError(submitError);
      setFieldErrors(serverFieldErrors(submitError, ['name']));
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <Modal
      eyebrow="Process catalogue / New record"
      title="Add a process"
      onClose={onClose}
      footer={
        <div className="flex items-center justify-between gap-3">
          <p className="font-mono text-[9px] uppercase tracking-[0.16em] text-ink-muted">
            Closed enum
          </p>
          <button type="submit" form="create-process-form" className="btn-primary" disabled={submitting}>
            {submitting ? 'Saving' : 'Create process'}
          </button>
        </div>
      }
    >
      <form id="create-process-form" className="space-y-4" onSubmit={submit}>
        <Notice error={error} />
        <div>
          <label className="label" htmlFor="process-name">
            Process name
          </label>
          <select
            id="process-name"
            className="input"
            required
            value={name}
            onChange={(event) => setName(event.target.value as ProcessName)}
            aria-invalid={fieldErrors.name ? true : undefined}
          >
            {missing.map((option) => (
              <option key={option} value={option}>
                {option} · {processDescriptions[option]}
              </option>
            ))}
          </select>
          <div id="process-name-error"><FieldError message={fieldErrors.name} /></div>
        </div>
        <p className="text-sm leading-6 text-ink-muted">
          All five canonical processes may already exist. In that case the API returns a conflict
          instead of creating a duplicate.
        </p>
      </form>
    </Modal>
  );
}
