import { useEffect, useMemo, useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api/apiClient';
import { useAuth } from '../context/AuthContext';
import { useDebounce } from '../hooks/useDebounce';
import { EmptyState, FieldError, LoadingBlock, Modal, Notice, PageHeader, StatusTag } from '../components/ui';
import type { Assignment, Brand, BrandInput, Process } from '../types';
import { SHORT_NAME_MAX_LENGTH, isBlank, serverFieldErrors, type FieldErrors } from '../lib/validation';

interface BrandView {
  brand: Brand;
  employeeCount: number;
  assignments: Assignment[];
}

export function BrandsPage() {
  const { user } = useAuth();
  const [brands, setBrands] = useState<Brand[]>([]);
  const [assignments, setAssignments] = useState<Assignment[]>([]);
  const [processes, setProcesses] = useState<Process[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<unknown>(null);
  const [query, setQuery] = useState('');
  const debouncedQuery = useDebounce(query);
  const [createOpen, setCreateOpen] = useState(false);

  const load = async () => {
    setLoading(true);
    setError(null);
    try {
      const [brandData, assignmentData, processData] = await Promise.all([
        api.get<Brand[]>('/brands'),
        api.get<Assignment[]>('/assignments'),
        api.get<Process[]>('/processes'),
      ]);
      setBrands(brandData);
      setAssignments(assignmentData);
      setProcesses(processData);
    } catch (loadError) {
      setError(loadError);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    void load();
  }, []);

  const brandViews = useMemo<BrandView[]>(() => {
    return brands.map((brand) => {
      const brandAssignments = assignments.filter((assignment) => assignment.brandId === brand.id);
      const employeeCount = new Set(brandAssignments.map((assignment) => assignment.employeeId)).size;
      return { brand, employeeCount, assignments: brandAssignments };
    });
  }, [assignments, brands]);

  const singleResource = brandViews.filter((view) => view.employeeCount === 1).length;
  const multiResource = brandViews.filter((view) => view.employeeCount > 1).length;
  const unassigned = brandViews.filter((view) => view.employeeCount === 0).length;
  const filteredViews = useMemo(() => {
    const needle = debouncedQuery.trim().toLowerCase();
    if (needle.length === 0) {
      return brandViews;
    }
    return brandViews.filter((view) => view.brand.name.toLowerCase().includes(needle));
  }, [brandViews, debouncedQuery]);
  const isAdmin = user?.role === 'ADMIN';

  return (
    <div>
      <PageHeader
        eyebrow="Brand registry / Master data"
        title="Brands"
        description="Every brand with its visible assignment footprint. Single-resource brands depend on one person; multi-resource brands spread the process load."
        actions={
          isAdmin ? (
            <button type="button" className="btn-primary" onClick={() => setCreateOpen(true)}>
              Add brand
            </button>
          ) : undefined
        }
        meta={
          <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
            <Metric label="Brands" value={brands.length} />
            <Metric label="Single-resource" value={singleResource} accent />
            <Metric label="Multi-resource" value={multiResource} accent />
            <Metric label="Unassigned" value={unassigned} />
          </div>
        }
      />

      <Notice error={error} />

      <div className="mb-4 flex flex-col gap-3 border border-line bg-paper-card px-4 py-3 sm:flex-row sm:items-center sm:justify-between">
        <div className="flex flex-1 items-center">
          <label className="sr-only" htmlFor="brand-search">
            Search brands
          </label>
          <input
            id="brand-search"
            className="input h-9 max-w-xs text-xs"
            placeholder="Search brand name"
            value={query}
            onChange={(event) => setQuery(event.target.value)}
          />
        </div>
        <p className="font-mono text-[9px] uppercase tracking-[0.16em] text-ink-muted">
          {filteredViews.length} of {brands.length} shown
        </p>
      </div>

      {loading ? (
        <LoadingBlock label="Loading brand registry" />
      ) : filteredViews.length === 0 ? (
        <EmptyState
          title="No brands match this view"
          body="Adjust the search term. Access scope still applies to every result."
        />
      ) : (
        <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
          {filteredViews.map((view, index) => (
            <BrandCard
              key={view.brand.id}
              view={view}
              index={index}
              processes={processes}
              visibleScope={user?.role === 'ADMIN' || user?.role === 'POD_LEAD' ? 'all' : 'own'}
            />
          ))}
        </div>
      )}

      <section className="mt-6 border border-line bg-paper-card">
        <div className="grid gap-0 sm:grid-cols-3">
          <div className="border-b border-line px-5 py-4 sm:border-b-0 sm:border-r">
            <p className="eyebrow">Reading the cards</p>
            <p className="mt-2 text-sm leading-6 text-ink-muted">
              The five-mark strip shows which processes have at least one visible assignment. Hollow
              marks are uncovered.
            </p>
          </div>
          <div className="border-b border-line px-5 py-4 sm:border-b-0 sm:border-r">
            <p className="eyebrow">Resource model</p>
            <p className="mt-2 text-sm leading-6 text-ink-muted">
              One employee across all processes is single-resource. More than one employee is
              multi-resource, with process-level splits.
            </p>
          </div>
          <div className="px-5 py-4">
            <p className="eyebrow">Access scope</p>
            <p className="mt-2 text-sm leading-6 text-ink-muted">
              {user?.role === 'EMPLOYEE'
                ? 'You are seeing your own assignment footprint only. Other rows are hidden by the API, not just the UI.'
                : 'Pod leads see assignments for their pod. Admins see the complete registry.'}
            </p>
          </div>
        </div>
      </section>

      {isAdmin && createOpen && (
        <CreateBrandModal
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

function BrandCard({
  view,
  index,
  processes,
  visibleScope,
}: {
  view: BrandView;
  index: number;
  processes: Process[];
  visibleScope: 'all' | 'own';
}) {
  const covered = new Set(view.assignments.map((assignment) => assignment.processName));
  const split = view.employeeCount > 1 ? 'Multi-resource' : view.employeeCount === 1 ? 'Single-resource' : 'Unassigned';

  return (
    <article className="group relative border border-line bg-paper-card transition-colors hover:border-ink/40">
      <div className="flex items-start justify-between border-b border-line px-5 py-4">
        <div>
          <p className="font-mono text-[9px] uppercase tracking-[0.2em] text-ink-muted">
            B-{String(index + 1).padStart(2, '0')}
          </p>
          <h2 className="mt-1 font-sans text-xl font-semibold tracking-tight text-ink">
            <Link to={`/brands/${view.brand.id}`} className="hover:text-teal-deep">
              {view.brand.name}
            </Link>
          </h2>
        </div>
        <StatusTag active={view.brand.active} />
      </div>

      <div className="px-5 py-4">
        <div className="flex items-end justify-between">
          <div>
            <p className="font-mono text-[9px] uppercase tracking-[0.18em] text-ink-muted">
              {split}
            </p>
            <p className="mt-1 font-mono text-3xl tracking-tight text-ink">
              {String(view.employeeCount).padStart(2, '0')}
              <span className="ml-1 font-sans text-[10px] uppercase tracking-[0.14em] text-ink-muted">
                {view.employeeCount === 1 ? 'person' : 'people'}
              </span>
            </p>
          </div>
          <p className="max-w-[110px] text-right font-mono text-[9px] uppercase leading-4 tracking-[0.12em] text-ink-muted">
            {visibleScope === 'own' ? 'Visible to you' : 'Visible scope'}
          </p>
        </div>

        <div className="mt-5 grid grid-cols-5 gap-1.5" aria-label="Process coverage">
          {processes.map((process) => {
            const active = covered.has(process.name);
            return (
              <div key={process.id} className="text-center">
                <div
                  className={`mx-auto flex h-7 w-full items-center justify-center border ${
                    active ? 'border-teal bg-teal text-paper' : 'border-line bg-paper text-ink-muted/40'
                  }`}
                  title={`${process.name}: ${active ? 'covered' : 'not covered'}`}
                >
                  <span className="font-mono text-[8px] tracking-[0.08em]">{process.name}</span>
                </div>
              </div>
            );
          })}
        </div>
      </div>

      <div className="flex items-center justify-between border-t border-line bg-paper/60 px-5 py-3">
        <p className="font-mono text-[9px] uppercase tracking-[0.16em] text-ink-muted">
          {covered.size}/5 processes
        </p>
        <Link
          to={`/brands/${view.brand.id}`}
          className="font-mono text-[9px] uppercase tracking-[0.16em] text-teal-deep underline decoration-teal/30 underline-offset-4 hover:decoration-teal"
        >
          Open registry
        </Link>
      </div>
    </article>
  );
}

function CreateBrandModal({ onClose, onCreated }: { onClose: () => void; onCreated: () => void }) {
  const [form, setForm] = useState<BrandInput>({ name: '', active: true });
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
      await api.post<Brand>('/brands', { ...form, name: form.name.trim() });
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
      eyebrow="Brand registry / New record"
      title="Add a brand"
      onClose={onClose}
      footer={
        <div className="flex items-center justify-between gap-3">
          <p className="font-mono text-[9px] uppercase tracking-[0.16em] text-ink-muted">
            Visible to every role
          </p>
          <button type="submit" form="create-brand-form" className="btn-primary" disabled={submitting}>
            {submitting ? 'Saving' : 'Create brand'}
          </button>
        </div>
      }
    >
      <form id="create-brand-form" className="space-y-4" onSubmit={submit}>
        <Notice error={error} />
        <div>
          <label className="label" htmlFor="brand-name">
            Brand name
          </label>
          <input
            id="brand-name"
            className="input"
            required
            maxLength={SHORT_NAME_MAX_LENGTH}
            value={form.name}
            onChange={(event) => setForm({ ...form, name: event.target.value })}
            aria-invalid={fieldErrors.name ? true : undefined}
            aria-describedby={fieldErrors.name ? 'brand-name-error' : undefined}
          />
          <div id="brand-name-error"><FieldError message={fieldErrors.name} /></div>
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
