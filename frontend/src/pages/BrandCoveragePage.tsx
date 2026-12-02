import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { api } from '../api/apiClient';
import { CapacityBar } from '../components/CapacityBar';
import { MonthPicker } from '../components/MonthPicker';
import { EmptyState, LoadingBlock, Notice, PageHeader } from '../components/ui';
import {
  monthKeyId,
  monthLabel,
  parseMonthKey,
  pluralize,
  type MonthKey,
} from '../lib/roster';
import type { RosterMonth } from '../types';

export function BrandCoveragePage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const month = parseMonthKey(searchParams.get('month'));
  const [data, setData] = useState<RosterMonth | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<unknown>(null);
  const [belowTargetOnly, setBelowTargetOnly] = useState(false);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setData(await api.get<RosterMonth>(`/rosters/${month.year}/${month.month}`));
    } catch (loadError) {
      setData(null);
      setError(loadError);
    } finally {
      setLoading(false);
    }
  }, [month.year, month.month]);

  useEffect(() => {
    void load();
  }, [load]);

  function selectMonth(next: MonthKey) {
    setBelowTargetOnly(false);
    setSearchParams({ month: monthKeyId(next) });
  }

  const totals = useMemo(() => {
    const coverage = data?.coverage ?? [];
    const required = coverage.reduce((total, row) => total + row.requiredSlots, 0);
    const scheduled = coverage.reduce((total, row) => total + row.scheduledSlots, 0);
    const atRisk = coverage.filter(
      (row) => row.coveragePercent < 100 || row.highConflictCount > 0,
    );
    return {
      required,
      scheduled,
      atRisk,
      percent: required > 0 ? Math.round((scheduled * 1000) / required) / 10 : 100,
    };
  }, [data]);

  const rows = useMemo(() => {
    const coverage = data?.coverage ?? [];
    if (!belowTargetOnly) {
      return coverage;
    }
    return coverage.filter(
      (row) => row.coveragePercent < 100 || row.highConflictCount > 0,
    );
  }, [data, belowTargetOnly]);

  const generated = data?.generated ?? false;

  return (
    <div>
      <PageHeader
        eyebrow="Roster planning / Coverage"
        title="Brand coverage"
        description="Minimum headcount multiplied by open days gives the required slots. Scheduled entries fill them; coverage and conflicts are reported per brand and process."
        actions={
          <>
            <Link className="btn-ghost" to={`/roster?month=${monthKeyId(month)}`}>
              Open roster grid
            </Link>
            <Link className="btn-ghost" to={`/roster/generate?month=${monthKeyId(month)}`}>
              {generated ? 'Regenerate' : 'Generate draft'}
            </Link>
          </>
        }
        meta={
          <div className="flex flex-wrap items-end justify-between gap-4">
            <MonthPicker value={month} onChange={selectMonth} />
            <div className="flex flex-wrap items-center gap-2 pb-1">
              <span
                className={`chip ${
                  totals.percent >= 100
                    ? 'border-teal/30 bg-teal-soft text-teal-deep'
                    : 'border-amber/30 bg-amber-soft text-amber'
                }`}
              >
                {totals.percent}% coverage
              </span>
              <span className="chip">
                {totals.scheduled} / {totals.required} slots
              </span>
              <span
                className={`chip ${
                  (data?.highConflictCount ?? 0) > 0
                    ? 'border-rust/30 bg-rust-soft text-rust'
                    : ''
                }`}
              >
                {data?.highConflictCount ?? 0} high conflicts
              </span>
              <span className="chip">{monthLabel(month)}</span>
            </div>
          </div>
        }
      />

      <Notice error={error} />

      {loading ? (
        <LoadingBlock label="Calculating coverage" />
      ) : !data || data.coverage.length === 0 ? (
        <section className="panel px-5 py-5">
          <EmptyState
            title={`No coverage rows for ${monthLabel(month)}`}
            body="Coverage appears once a brand has an operating rule with a minimum headcount or the month has scheduled entries."
          />
          <div className="mt-5 flex flex-wrap gap-2">
            <Link className="btn-primary" to={`/roster/generate?month=${monthKeyId(month)}`}>
              Open generation
            </Link>
            <Link className="btn-ghost" to={`/roster?month=${monthKeyId(month)}`}>
              Open roster grid
            </Link>
          </div>
        </section>
      ) : (
        <div className="grid gap-5 lg:grid-cols-[minmax(0,1fr)_20rem]">
          <div className="min-w-0 space-y-5">
            <div className="grid gap-3 sm:grid-cols-4">
              <CoverageStat
                label="Required slots"
                value={String(totals.required)}
                detail="Minimum × open days"
              />
              <CoverageStat
                label="Scheduled"
                value={String(totals.scheduled)}
                detail={`${data.entries.length} ${pluralize(data.entries.length, 'entry', 'entries')}`}
              />
              <CoverageStat
                label="Coverage"
                value={`${totals.percent}%`}
                detail={totals.percent >= 100 ? 'At or above target' : 'Below target'}
                tone={totals.percent >= 100 ? 'teal' : 'amber'}
              />
              <CoverageStat
                label="Rows at risk"
                value={String(totals.atRisk.length)}
                detail={`of ${data.coverage.length} brand-process rows`}
                tone={totals.atRisk.length > 0 ? 'rust' : 'teal'}
              />
            </div>

            <section className="panel overflow-hidden">
              <div className="flex flex-wrap items-center justify-between gap-3 border-b border-line px-4 py-3.5">
                <div>
                  <p className="eyebrow">Coverage by brand</p>
                  <p className="mt-1 font-sans text-sm font-medium tracking-tight text-ink">
                    {rows.length} of {data.coverage.length} rows
                  </p>
                </div>
                <label className="flex min-h-10 cursor-pointer items-center gap-2 border border-line bg-paper px-3 font-mono text-[10px] uppercase tracking-[0.12em] text-ink-muted">
                  <input
                    type="checkbox"
                    className="h-3.5 w-3.5 accent-teal"
                    checked={belowTargetOnly}
                    onChange={(event) => setBelowTargetOnly(event.target.checked)}
                  />
                  Only below target
                </label>
              </div>

              {rows.length === 0 ? (
                <div className="px-4 py-6">
                  <EmptyState
                    title="Every row is at target"
                    body="All brand-process rows meet their minimum headcount with no high conflicts. Clear the filter to see the full report."
                  />
                </div>
              ) : (
                <div className="overflow-x-auto">
                  <table className="w-full border-collapse text-left text-sm">
                    <thead>
                      <tr className="table-head">
                        <th scope="col" className="px-4 py-3">
                          Brand / process
                        </th>
                        <th scope="col" className="px-3 py-3">
                          Calendar
                        </th>
                        <th scope="col" className="px-3 py-3 text-right">
                          Min
                        </th>
                        <th scope="col" className="px-3 py-3 text-right">
                          Open
                        </th>
                        <th scope="col" className="px-3 py-3 text-right">
                          Required
                        </th>
                        <th scope="col" className="px-3 py-3 text-right">
                          Filled
                        </th>
                        <th scope="col" className="min-w-[9rem] px-3 py-3">
                          Coverage
                        </th>
                        <th scope="col" className="px-4 py-3 text-right">
                          Conflicts
                        </th>
                      </tr>
                    </thead>
                    <tbody>
                      {rows.map((row) => (
                        <tr
                          key={`${row.brandId}-${row.processId}`}
                          className={`table-row ${
                            row.coveragePercent < 100 ? 'bg-amber-soft/20' : ''
                          }`}
                        >
                          <td className="px-4 py-3">
                            <span className="block font-sans text-sm font-semibold text-ink">
                              {row.brandName}
                            </span>
                            <span className="chip mt-1 min-h-0 py-0.5">{row.processName}</span>
                          </td>
                          <td className="whitespace-nowrap px-3 py-3 font-mono text-[10px] uppercase tracking-[0.1em] text-ink-muted">
                            {row.calendarType}
                          </td>
                          <td className="px-3 py-3 text-right font-mono text-[11px] text-ink">
                            {row.minHeadcount}
                          </td>
                          <td className="px-3 py-3 text-right font-mono text-[11px] text-ink">
                            {row.openDays}
                          </td>
                          <td className="px-3 py-3 text-right font-mono text-[11px] text-ink">
                            {row.requiredSlots}
                          </td>
                          <td className="px-3 py-3 text-right font-mono text-[11px] text-ink">
                            {row.scheduledSlots}
                          </td>
                          <td className="px-3 py-3">
                            <CapacityBar
                              scheduled={row.scheduledSlots}
                              required={row.requiredSlots}
                            />
                          </td>
                          <td className="px-4 py-3 text-right">
                            {row.conflictCount === 0 ? (
                              <span className="font-mono text-[10px] uppercase tracking-[0.12em] text-ink-muted">
                                None
                              </span>
                            ) : (
                              <>
                                <span
                                  className={`block font-mono text-[10px] uppercase tracking-[0.12em] ${
                                    row.highConflictCount > 0 ? 'text-rust' : 'text-amber'
                                  }`}
                                >
                                  {row.highConflictCount} high
                                </span>
                                <span className="mt-0.5 block font-mono text-[9px] uppercase tracking-[0.1em] text-ink-muted">
                                  {row.conflictCount} total
                                </span>
                              </>
                            )}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}

              <div className="flex flex-wrap items-center justify-between gap-2 border-t border-line bg-paper/60 px-4 py-2.5">
                <p className="font-mono text-[9px] uppercase tracking-[0.14em] text-ink-muted">
                  Required = minimum headcount × open days
                </p>
                <p className="font-mono text-[9px] uppercase tracking-[0.14em] text-ink-muted">
                  Coverage is capped at 100%
                </p>
              </div>
            </section>
          </div>

          <aside className="space-y-4">
            <section className="panel px-4 py-4">
              <div className="flex items-center justify-between gap-2">
                <p className="eyebrow">At risk</p>
                <span className="font-mono text-[9px] uppercase tracking-[0.14em] text-ink-muted">
                  Lowest first
                </span>
              </div>
              {totals.atRisk.length === 0 ? (
                <p className="mt-2 text-sm leading-6 text-ink-muted">
                  Every brand-process row meets its target with no high conflicts.
                </p>
              ) : (
                <ul className="mt-3 space-y-3">
                  {[...totals.atRisk]
                    .sort((left, right) => left.coveragePercent - right.coveragePercent)
                    .slice(0, 6)
                    .map((row) => (
                      <li key={`${row.brandId}-${row.processId}`}>
                        <div className="flex items-center justify-between gap-2">
                          <span className="truncate font-sans text-xs font-medium text-ink">
                            {row.brandName}
                            <span className="ml-1 font-mono text-[9px] uppercase tracking-[0.1em] text-ink-muted">
                              {row.processName}
                            </span>
                          </span>
                          <span
                            className={`font-mono text-[10px] ${
                              row.coveragePercent < 100 ? 'text-amber' : 'text-teal-deep'
                            }`}
                          >
                            {row.coveragePercent}%
                          </span>
                        </div>
                        <div className="mt-1">
                          <CapacityBar
                            scheduled={row.scheduledSlots}
                            required={row.requiredSlots}
                            showLabel={false}
                          />
                        </div>
                      </li>
                    ))}
                </ul>
              )}
            </section>

            <section className="panel px-4 py-4">
              <p className="eyebrow">How coverage is counted</p>
              <ul className="mt-3 space-y-2.5 text-sm leading-5 text-ink-muted">
                <li className="flex gap-2">
                  <span className="mt-1.5 status-dot flex-none bg-teal" />
                  Open days follow the brand calendar: DAYS_365, EXCEPT_HOLIDAYS or
                  SUN_HOLIDAY_OFF.
                </li>
                <li className="flex gap-2">
                  <span className="mt-1.5 status-dot flex-none bg-teal" />
                  Required slots are the minimum headcount for each process on each open day.
                </li>
                <li className="flex gap-2">
                  <span className="mt-1.5 status-dot flex-none bg-amber" />
                  Filled slots count roster entries. Above-target rows still show 100%.
                </li>
                <li className="flex gap-2">
                  <span className="mt-1.5 status-dot flex-none bg-rust" />
                  Conflicts are counted against the brand-process row for this month.
                </li>
              </ul>
            </section>
          </aside>
        </div>
      )}
    </div>
  );
}

function CoverageStat({
  label,
  value,
  detail,
  tone = 'ink',
}: {
  label: string;
  value: string;
  detail: string;
  tone?: 'ink' | 'teal' | 'amber' | 'rust';
}) {
  const valueTone =
    tone === 'teal'
      ? 'text-teal-deep'
      : tone === 'amber'
        ? 'text-amber'
        : tone === 'rust'
          ? 'text-rust'
          : 'text-ink';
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
