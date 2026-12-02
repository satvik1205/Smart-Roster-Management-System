import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link, useParams, useSearchParams } from 'react-router-dom';
import { api } from '../api/apiClient';
import { CapacityBar } from '../components/CapacityBar';
import { ConflictPanel } from '../components/ConflictPanel';
import { ManualEditDialog } from '../components/ManualEditDialog';
import { MonthPicker } from '../components/MonthPicker';
import { RosterDayGrid } from '../components/RosterDayGrid';
import { LoadingBlock, Notice, PageHeader } from '../components/ui';
import { useAuth } from '../context/AuthContext';
import {
  monthDays,
  monthKeyId,
  parseMonthKey,
  type MonthKey,
} from '../lib/roster';
import type { Brand, RosterBrandView, RosterEditResult, RosterEntry } from '../types';

/**
 * Brand-scoped planning view. Brand and process reads are open to every
 * authenticated user; manual edits remain an admin action.
 */
export function BrandRosterViewPage() {
  const { user } = useAuth();
  const isAdmin = user?.role === 'ADMIN';
  const params = useParams();
  const brandId = params.brandId ? Number(params.brandId) : null;
  const [searchParams, setSearchParams] = useSearchParams();
  const month = parseMonthKey(searchParams.get('month'));

  const [brands, setBrands] = useState<Brand[]>([]);
  const [view, setView] = useState<RosterBrandView | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<unknown>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [editing, setEditing] = useState<RosterEntry | null>(null);

  useEffect(() => {
    let cancelled = false;
    async function loadBrands() {
      try {
        const data = await api.get<Brand[]>('/brands');
        if (!cancelled) {
          setBrands(data.filter((brand) => brand.active));
        }
      } catch (loadError) {
        if (!cancelled) {
          setError(loadError);
        }
      }
    }
    void loadBrands();
    return () => {
      cancelled = true;
    };
  }, []);

  const loadView = useCallback(async () => {
    if (brandId === null || Number.isNaN(brandId)) {
      setView(null);
      setLoading(false);
      return;
    }
    setLoading(true);
    setError(null);
    setNotice(null);
    try {
      setView(
        await api.get<RosterBrandView>(
          `/rosters/${month.year}/${month.month}/brands/${brandId}`,
        ),
      );
    } catch (loadError) {
      setView(null);
      setError(loadError);
    } finally {
      setLoading(false);
    }
  }, [month.year, month.month, brandId]);

  useEffect(() => {
    void loadView();
  }, [loadView]);

  function selectMonth(next: MonthKey) {
    setSearchParams({ month: monthKeyId(next) });
  }

  function handleSaved(result: RosterEditResult) {
    setEditing(null);
    setNotice(
      `Entry updated. ${result.highConflictCount} high-severity ${
        result.highConflictCount === 1 ? 'conflict remains' : 'conflicts remain'
      } in the month.`,
    );
    void loadView();
  }

  const days = useMemo(() => monthDays(month), [month.year, month.month]);
  const rows = useMemo(() => {
    if (!view) {
      return [];
    }
    return view.coverage.map((row) => ({
      key: `${row.brandId}-${row.processId}`,
      label: row.processName,
      meta: `${row.minHeadcount} min · ${row.scheduledSlots}/${row.requiredSlots} filled · ${row.openDays} open days`,
      entries: view.entries.filter((entry) => entry.processId === row.processId),
    }));
  }, [view]);

  const totals = useMemo(() => {
    const coverage = view?.coverage ?? [];
    const required = coverage.reduce((total, row) => total + row.requiredSlots, 0);
    const scheduled = coverage.reduce((total, row) => total + row.scheduledSlots, 0);
    return {
      required,
      scheduled,
      percent: required > 0 ? Math.round((scheduled * 1000) / required) / 10 : 100,
    };
  }, [view]);

  const monthId = monthKeyId(month);

  return (
    <div>
      <PageHeader
        eyebrow="Roster planning / Brand view"
        title={view ? view.brandName : 'Brand planning'}
        description="One brand across all of its processes for the month. Rows are processes, columns are days, and the coverage summary compares scheduled seats with the operating minimum."
        actions={
          <>
            <Link className="btn-ghost" to={`/roster?month=${monthId}`}>
              Company grid
            </Link>
            <Link className="btn-ghost" to={`/roster/processes?month=${monthId}`}>
              Process view
            </Link>
          </>
        }
        meta={
          <div className="flex flex-wrap items-end justify-between gap-4">
            <MonthPicker value={month} onChange={selectMonth} />
            <div className="flex flex-wrap items-center gap-2 pb-1">
              <span className="chip">{view?.calendarType ?? '—'}</span>
              <span
                className={`chip ${
                  view?.published
                    ? 'border-teal/30 bg-teal-soft text-teal-deep'
                    : view?.generated
                      ? 'border-amber/30 bg-amber-soft text-amber'
                      : ''
                }`}
              >
                {view?.published ? 'Published' : view?.generated ? 'Draft' : 'Not generated'}
              </span>
              <span className="chip">
                {totals.scheduled} / {totals.required} slots · {totals.percent}%
              </span>
              <span
                className={`chip ${
                  (view?.highConflictCount ?? 0) > 0
                    ? 'border-rust/30 bg-rust-soft text-rust'
                    : ''
                }`}
              >
                {view?.highConflictCount ?? 0} high conflicts
              </span>
            </div>
          </div>
        }
      />

      <Notice error={error} message={notice} />

      {brandId === null ? (
        <section className="panel overflow-hidden">
          <div className="border-b border-line px-4 py-3.5">
            <p className="eyebrow">Brand directory</p>
            <p className="mt-1 font-sans text-sm font-medium tracking-tight text-ink">
              {brands.length} active {brands.length === 1 ? 'brand' : 'brands'}
            </p>
          </div>
          <ul className="divide-y divide-line/60">
            {brands.map((brand) => (
              <li key={brand.id} className="flex flex-wrap items-center justify-between gap-3 px-4 py-3.5">
                <p className="font-sans text-sm font-semibold text-ink">{brand.name}</p>
                <Link className="btn-ghost" to={`/roster/brands/${brand.id}?month=${monthId}`}>
                  Open brand
                </Link>
              </li>
            ))}
          </ul>
        </section>
      ) : loading ? (
        <LoadingBlock label="Loading brand roster" />
      ) : !view ? null : (
        <div className="grid gap-5 xl:grid-cols-[minmax(0,1fr)_21rem]">
          <div className="min-w-0 space-y-5">
            <div className="grid gap-3 sm:grid-cols-3">
              <ViewStat label="Required slots" value={String(totals.required)} detail="Minimum × open days" />
              <ViewStat label="Scheduled" value={String(totals.scheduled)} detail={`${view.entries.length} placements`} />
              <ViewStat
                label="Coverage"
                value={`${totals.percent}%`}
                detail={totals.percent >= 100 ? 'At or above target' : 'Below target'}
                tone={totals.percent >= 100 ? 'teal' : 'amber'}
              />
            </div>

            <section className="panel overflow-hidden">
              <div className="flex flex-wrap items-start justify-between gap-2 border-b border-line px-4 py-3.5">
                <div>
                  <p className="eyebrow">Brand grid</p>
                  <p className="mt-1 font-sans text-sm font-medium tracking-tight text-ink">
                    {view.coverage.length} process rows · {view.entries.length} placements
                  </p>
                </div>
                <p className="font-mono text-[9px] uppercase tracking-[0.14em] text-ink-muted">
                  {isAdmin ? 'Click a placement to edit' : 'Read-only planning view'}
                </p>
              </div>
              <RosterDayGrid
                days={days}
                rows={rows}
                canEdit={isAdmin}
                onEdit={(entry) => setEditing(entry)}
                emptyTitle="No process coverage for this brand"
                emptyBody="Add operating rules or assignments so the brand has schedules to plan."
              />
              <div className="border-t border-line bg-paper/60 px-4 py-2.5">
                <p className="font-mono text-[9px] uppercase tracking-[0.14em] text-ink-muted">
                  Employee initials shown · hover a cell for employee and process
                </p>
              </div>
            </section>

            <section className="panel overflow-hidden">
              <div className="border-b border-line px-4 py-3.5">
                <p className="eyebrow">Process coverage</p>
              </div>
              <ul className="divide-y divide-line/60">
                {view.coverage.map((row) => (
                  <li key={`${row.brandId}-${row.processId}`} className="px-4 py-3">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <span className="font-sans text-sm font-medium text-ink">
                        {row.processName}
                        <span className="ml-2 font-mono text-[9px] uppercase tracking-[0.1em] text-ink-muted">
                          min {row.minHeadcount} · {row.openDays} open days
                        </span>
                      </span>
                      <span
                        className={`font-mono text-[10px] uppercase tracking-[0.12em] ${
                          row.highConflictCount > 0 ? 'text-rust' : 'text-ink-muted'
                        }`}
                      >
                        {row.conflictCount} conflicts
                      </span>
                    </div>
                    <div className="mt-1.5">
                      <CapacityBar scheduled={row.scheduledSlots} required={row.requiredSlots} />
                    </div>
                  </li>
                ))}
              </ul>
            </section>
          </div>

          <aside className="space-y-4 xl:sticky xl:top-20 xl:self-start">
            <ConflictPanel
              conflicts={view.conflicts}
              canFix={false}
              fixing={null}
              onFix={() => undefined}
              title="Brand conflicts"
            />
            <section className="panel px-4 py-4">
              <p className="eyebrow">Calendar</p>
              <p className="mt-2 text-sm leading-6 text-ink-muted">
                {view.calendarType === 'DAYS_365'
                  ? 'Open every day, including Sundays and public holidays.'
                  : view.calendarType === 'EXCEPT_HOLIDAYS'
                    ? 'Open daily except public holidays.'
                    : 'Open daily except Sundays and public holidays.'}
              </p>
            </section>
          </aside>
        </div>
      )}

      {isAdmin && editing && (
        <ManualEditDialog
          entry={editing}
          onClose={() => setEditing(null)}
          onSaved={handleSaved}
        />
      )}
    </div>
  );
}

function ViewStat({
  label,
  value,
  detail,
  tone = 'ink',
}: {
  label: string;
  value: string;
  detail: string;
  tone?: 'ink' | 'teal' | 'amber';
}) {
  const valueTone =
    tone === 'teal' ? 'text-teal-deep' : tone === 'amber' ? 'text-amber' : 'text-ink';
  return (
    <div className="border border-line bg-paper-card px-3.5 py-3">
      <p className="eyebrow">{label}</p>
      <p className={`mt-1.5 font-mono text-2xl tracking-tight ${valueTone}`}>{value}</p>
      <p className="mt-1 font-mono text-[9px] uppercase tracking-[0.12em] text-ink-muted">
        {detail}
      </p>
    </div>
  );
}
