import { useEffect, useMemo, useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api/apiClient';
import { useAuth } from '../context/AuthContext';
import { EmptyState, LoadingBlock, Modal, Notice, PageHeader, StatusTag } from '../components/ui';
import type { Employee, EmployeeInput, Pod } from '../types';

export function EmployeesPage() {
  const { user } = useAuth();
  const [employees, setEmployees] = useState<Employee[]>([]);
  const [pods, setPods] = useState<Pod[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<unknown>(null);
  const [query, setQuery] = useState('');
  const [podFilter, setPodFilter] = useState<number | 'all'>('all');
  const [createOpen, setCreateOpen] = useState(false);

  const load = async () => {
    setLoading(true);
    setError(null);
    try {
      const [employeeData, podData] = await Promise.all([
        api.get<Employee[]>('/employees'),
        api.get<Pod[]>('/pods'),
      ]);
      setEmployees(employeeData);
      setPods(podData);
    } catch (loadError) {
      setError(loadError);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    void load();
  }, []);

  const filtered = useMemo(() => {
    const needle = query.trim().toLowerCase();
    return employees.filter((employee) => {
      const matchesPod = podFilter === 'all' || employee.podId === podFilter;
      const matchesQuery =
        needle.length === 0 ||
        employee.name.toLowerCase().includes(needle) ||
        employee.email.toLowerCase().includes(needle);
      return matchesPod && matchesQuery;
    });
  }, [employees, podFilter, query]);

  const podCounts = useMemo(() => {
    return pods.map((pod) => ({
      pod,
      count: employees.filter((employee) => employee.podId === pod.id && employee.active).length,
    }));
  }, [employees, pods]);

  const activeCount = employees.filter((employee) => employee.active).length;
  const totalCount = Math.max(employees.length, 1);
  const isAdmin = user?.role === 'ADMIN';

  return (
    <div>
      <PageHeader
        eyebrow="People ledger / Master data"
        title={user?.role === 'EMPLOYEE' ? 'Your employee record' : 'Employees'}
        description="Role-scoped records for every person on the roster. Pod leads see their pod; employees see themselves."
        actions={
          isAdmin ? (
            <button type="button" className="btn-primary" onClick={() => setCreateOpen(true)}>
              Add employee
            </button>
          ) : undefined
        }
        meta={
          <div className="flex flex-wrap items-end justify-between gap-6">
            <div className="flex items-end gap-8">
              <div>
                <p className="font-mono text-[9px] uppercase tracking-[0.2em] text-ink-muted">
                  Visible records
                </p>
                <p className="mt-1 font-mono text-3xl font-medium tracking-tight text-ink">
                  {String(employees.length).padStart(2, '0')}
                </p>
              </div>
              <div>
                <p className="font-mono text-[9px] uppercase tracking-[0.2em] text-ink-muted">
                  Active
                </p>
                <p className="mt-1 font-mono text-3xl font-medium tracking-tight text-teal-deep">
                  {String(activeCount).padStart(2, '0')}
                </p>
              </div>
              <div>
                <p className="font-mono text-[9px] uppercase tracking-[0.2em] text-ink-muted">
                  Pods
                </p>
                <p className="mt-1 font-mono text-3xl font-medium tracking-tight text-ink">
                  {String(podCounts.filter((entry) => entry.count > 0).length).padStart(2, '0')}
                </p>
              </div>
            </div>

            <div className="min-w-[260px] max-w-md flex-1">
              <div className="mb-2 flex items-center justify-between">
                <p className="font-mono text-[9px] uppercase tracking-[0.2em] text-ink-muted">
                  Pod distribution
                </p>
                <p className="font-mono text-[9px] uppercase tracking-[0.18em] text-ink-muted">
                  {podCounts.reduce((total, entry) => total + entry.count, 0)} assigned
                </p>
              </div>
              <div className="flex h-2 w-full overflow-hidden bg-paper-deep" aria-hidden="true">
                {podCounts.map(({ pod, count }, index) => (
                  <span
                    key={pod.id}
                    className="h-full border-r border-paper last:border-r-0"
                    style={{
                      width: `${(count / totalCount) * 100}%`,
                      backgroundColor: index % 2 === 0 ? '#0f766e' : '#4f948d',
                      opacity: index % 3 === 2 ? 0.72 : 1,
                    }}
                  />
                ))}
              </div>
              <div className="mt-2 flex flex-wrap gap-x-4 gap-y-1">
                {podCounts.map(({ pod, count }) => (
                  <span key={pod.id} className="font-mono text-[9px] uppercase tracking-[0.1em] text-ink-muted">
                    {pod.name} <span className="text-ink">{count}</span>
                  </span>
                ))}
              </div>
            </div>
          </div>
        }
      />

      <Notice error={error} />

      <div className="mb-4 flex flex-col gap-3 border border-line bg-paper-card px-4 py-3 sm:flex-row sm:items-center sm:justify-between">
        <div className="flex flex-1 flex-col gap-3 sm:flex-row sm:items-center">
          <label className="sr-only" htmlFor="employee-search">
            Search employees
          </label>
          <input
            id="employee-search"
            className="input h-9 max-w-xs text-xs"
            placeholder="Search name or email"
            value={query}
            onChange={(event) => setQuery(event.target.value)}
          />
          <label className="sr-only" htmlFor="pod-filter">
            Filter by pod
          </label>
          <select
            id="pod-filter"
            className="input h-9 max-w-[180px] text-xs"
            value={podFilter}
            onChange={(event) =>
              setPodFilter(event.target.value === 'all' ? 'all' : Number(event.target.value))
            }
          >
            <option value="all">All pods</option>
            {pods.map((pod) => (
              <option key={pod.id} value={pod.id}>
                {pod.name}
              </option>
            ))}
          </select>
        </div>
        <p className="font-mono text-[9px] uppercase tracking-[0.16em] text-ink-muted">
          {filtered.length} of {employees.length} shown
        </p>
      </div>

      {loading ? (
        <LoadingBlock label="Loading people ledger" />
      ) : filtered.length === 0 ? (
        <EmptyState
          title="No employees match this view"
          body="Adjust the pod filter or search term. Access scope still applies to every result."
        />
      ) : (
        <div className="overflow-hidden border border-line bg-paper-card">
          <div className="overflow-x-auto">
            <table className="w-full min-w-[720px] border-collapse text-sm">
              <thead>
                <tr className="table-head">
                  <th scope="col" className="w-14 px-4 py-3">
                    No.
                  </th>
                  <th scope="col" className="px-4 py-3">
                    Employee
                  </th>
                  <th scope="col" className="px-4 py-3">
                    Pod
                  </th>
                  <th scope="col" className="px-4 py-3">
                    User ID
                  </th>
                  <th scope="col" className="px-4 py-3">
                    Status
                  </th>
                  <th scope="col" className="px-4 py-3 text-right">
                    Record
                  </th>
                </tr>
              </thead>
              <tbody>
                {filtered.map((employee, index) => (
                  <tr key={employee.id} className="table-row">
                    <td className="px-4 py-3.5 font-mono text-[10px] tracking-[0.12em] text-ink-muted">
                      {String(index + 1).padStart(2, '0')}
                    </td>
                    <td className="px-4 py-3.5">
                      <Link
                        to={`/employees/${employee.id}`}
                        className="group flex flex-col focus-visible:outline-none"
                      >
                        <span className="font-medium text-ink group-hover:text-teal-deep">
                          {employee.name}
                        </span>
                        <span className="mt-0.5 font-mono text-[10px] tracking-[0.04em] text-ink-muted">
                          {employee.email}
                        </span>
                      </Link>
                    </td>
                    <td className="px-4 py-3.5">
                      <span className="chip">{employee.podName}</span>
                    </td>
                    <td className="px-4 py-3.5 font-mono text-[11px] text-ink-muted">
                      #{String(employee.userId).padStart(4, '0')}
                    </td>
                    <td className="px-4 py-3.5">
                      <StatusTag active={employee.active} />
                    </td>
                    <td className="px-4 py-3.5 text-right">
                      <Link
                        to={`/employees/${employee.id}`}
                        className="font-mono text-[10px] uppercase tracking-[0.14em] text-teal-deep underline decoration-teal/30 underline-offset-4 hover:decoration-teal"
                      >
                        Open
                      </Link>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <div className="flex flex-wrap items-center justify-between gap-2 border-t border-line bg-paper/60 px-4 py-3">
            <p className="font-mono text-[9px] uppercase tracking-[0.16em] text-ink-muted">
              Employee ID / name / pod / status
            </p>
            <p className="font-mono text-[9px] uppercase tracking-[0.16em] text-ink-muted">
              Sorted by name
            </p>
          </div>
        </div>
      )}

      {createOpen && (
        <CreateEmployeeModal
          pods={pods}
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

function CreateEmployeeModal({
  pods,
  onClose,
  onCreated,
}: {
  pods: Pod[];
  onClose: () => void;
  onCreated: () => void;
}) {
  const [form, setForm] = useState<EmployeeInput>({
    email: '',
    password: '',
    name: '',
    podId: pods[0]?.id ?? 0,
    active: true,
  });
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<unknown>(null);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setSubmitting(true);
    setError(null);
    try {
      await api.post<Employee>('/employees', form);
      onCreated();
    } catch (submitError) {
      setError(submitError);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <Modal
      eyebrow="People ledger / New record"
      title="Add an employee"
      onClose={onClose}
      footer={
        <div className="flex items-center justify-between gap-3">
          <p className="font-mono text-[9px] uppercase tracking-[0.16em] text-ink-muted">
            Creates user + employee record
          </p>
          <button type="submit" form="create-employee-form" className="btn-primary" disabled={submitting}>
            {submitting ? 'Saving' : 'Create employee'}
          </button>
        </div>
      }
    >
      <form id="create-employee-form" className="space-y-4" onSubmit={submit}>
        <Notice error={error} />
        <div>
          <label className="label" htmlFor="create-name">
            Full name
          </label>
          <input
            id="create-name"
            className="input"
            required
            value={form.name}
            onChange={(event) => setForm({ ...form, name: event.target.value })}
          />
        </div>
        <div>
          <label className="label" htmlFor="create-email">
            Work email
          </label>
          <input
            id="create-email"
            type="email"
            className="input"
            required
            value={form.email}
            onChange={(event) => setForm({ ...form, email: event.target.value })}
          />
        </div>
        <div>
          <label className="label" htmlFor="create-password">
            Initial password
          </label>
          <input
            id="create-password"
            type="password"
            className="input"
            minLength={8}
            required
            value={form.password}
            onChange={(event) => setForm({ ...form, password: event.target.value })}
          />
        </div>
        <div>
          <label className="label" htmlFor="create-pod">
            Pod
          </label>
          <select
            id="create-pod"
            className="input"
            value={form.podId}
            onChange={(event) => setForm({ ...form, podId: Number(event.target.value) })}
          >
            {pods.map((pod) => (
              <option key={pod.id} value={pod.id}>
                {pod.name}
              </option>
            ))}
          </select>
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
