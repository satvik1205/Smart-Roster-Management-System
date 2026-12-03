import { memo, useCallback, useEffect, useMemo, useState, type FormEvent } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { api } from '../api/apiClient';
import { CapacityBar } from '../components/CapacityBar';
import { ConflictPanel, type PendingFix } from '../components/ConflictPanel';
import { ManualEditDialog } from '../components/ManualEditDialog';
import { MonthPicker } from '../components/MonthPicker';
import { SimulateChangePanel } from '../components/SimulateChangePanel';
import { EmptyState, LoadingBlock, Modal, Notice, PageHeader } from '../components/ui';
import { useAuth } from '../context/AuthContext';
import { useDebounce } from '../hooks/useDebounce';
import {
  dayNumber,
  formatDay,
  initials,
  isSunday,
  monthDays,
  monthKeyId,
  monthLabel,
  parseMonthKey,
  weekdayShort,
  type MonthKey,
} from '../lib/roster';
import type {
  ProcessName,
  PublishResult,
  RosterConflict,
  RosterCoverage,
  RosterEditResult,
  RosterEntry,
  RosterMonth,
} from '../types';

export function CompanyRosterPage() {
  const { user } = useAuth();
  const isAdmin = user?.role === 'ADMIN';
  const [searchParams, setSearchParams] = useSearchParams();
  const monthParam = searchParams.get('month');
  const month = useMemo(() => parseMonthKey(monthParam), [monthParam]);
  const monthId = monthKeyId(month);

  const [data, setData] = useState<RosterMonth | null>(null);
  const [conflicts, setConflicts] = useState<RosterConflict[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<unknown>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [busy, setBusy] = useState<'revalidate' | null>(null);
  const [fixing, setFixing] = useState<PendingFix | null>(null);
  const [publishOpen, setPublishOpen] = useState(false);
  const [brandFilter, setBrandFilter] = useState<number | 'all'>('all');
  const [processFilter, setProcessFilter] = useState<ProcessName | 'all'>('all');
  const [query, setQuery] = useState('');
  const debouncedQuery = useDebounce(query);
  const [conflictOnly, setConflictOnly] = useState(false);
  const [editingEntry, setEditingEntry] = useState<RosterEntry | null>(null);

  const refresh = useCallback(async () => {
    const [monthResult, conflictResult] = await Promise.all([
      api.get<RosterMonth>(`/rosters/${month.year}/${month.month}`),
      api.get<RosterConflict[]>(`/rosters/${month.year}/${month.month}/conflicts`),
    ]);
    setData(monthResult);
    setConflicts(conflictResult);
  }, [month.year, month.month]);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    setNotice(null);
    try {
      await refresh();
    } catch (loadError) {
      setData(null);
      setConflicts([]);
      setError(loadError);
    } finally {
      setLoading(false);
    }
  }, [refresh]);

  useEffect(() => {
    void load();
  }, [load]);

  const days = useMemo(() => monthDays(month), [month.year, month.month]);

  const brandOptions = useMemo(() => {
    const seen = new Map<number, string>();
    for (const row of data?.coverage ?? []) {
      seen.set(row.brandId, row.brandName);
    }
    return [...seen.entries()].sort((left, right) => left[1].localeCompare(right[1]));
  }, [data]);

  const processOptions = useMemo(() => {
    const seen = new Set<ProcessName>();
    for (const row of data?.coverage ?? []) {
      seen.add(row.processName);
    }
    return [...seen];
  }, [data]);

  const slotEntries = useMemo(() => {
    const map = new Map<string, Map<string, RosterEntry[]>>();
    for (const entry of data?.entries ?? []) {
      const key = `${entry.brandId}:${entry.processId}`;
      let byDate = map.get(key);
      if (!byDate) {
        byDate = new Map<string, RosterEntry[]>();
        map.set(key, byDate);
      }
      const list = byDate.get(entry.workDate) ?? [];
      list.push(entry);
      byDate.set(entry.workDate, list);
    }
    return map;
  }, [data]);

  const conflictIndex = useMemo(() => {
    const map = new Map<string, { high: number; low: number }>();
    for (const conflict of conflicts) {
      if (conflict.brandId === null || conflict.processId === null) {
        continue;
      }
      const key = `${conflict.brandId}:${conflict.processId}:${conflict.workDate}`;
      const current = map.get(key) ?? { high: 0, low: 0 };
      if (conflict.severity === 'HIGH') {
        current.high += 1;
      } else {
        current.low += 1;
      }
      map.set(key, current);
    }
    return map;
  }, [conflicts]);

  const rows = useMemo(() => {
    if (!data) {
      return [];
    }
    return data.coverage
      .filter((row) => brandFilter === 'all' || row.brandId === brandFilter)
      .filter((row) => processFilter === 'all' || row.processName === processFilter)
      .filter((row) => !conflictOnly || row.conflictCount > 0)
      .filter(
        (row) =>
          debouncedQuery.trim().length === 0 ||
          row.brandName.toLowerCase().includes(debouncedQuery.trim().toLowerCase()),
      )
      .map((row) => ({
        coverage: row,
        cells: days.map(
          (day) => slotEntries.get(`${row.brandId}:${row.processId}`)?.get(day) ?? [],
        ),
        marks: days.map((day) =>
          conflictIndex.get(`${row.brandId}:${row.processId}:${day}`),
        ),
      }));
  }, [data, brandFilter, processFilter, conflictOnly, debouncedQuery, days, slotEntries, conflictIndex]);

  const totalRequired = data?.coverage.reduce((total, row) => total + row.requiredSlots, 0) ?? 0;
  const totalScheduled = data?.coverage.reduce((total, row) => total + row.scheduledSlots, 0) ?? 0;
  const coveragePercent =
    totalRequired > 0 ? Math.round((totalScheduled * 1000) / totalRequired) / 10 : 100;

  function selectMonth(next: MonthKey) {
    setBrandFilter('all');
    setProcessFilter('all');
    setQuery('');
    setConflictOnly(false);
    setSearchParams({ month: monthKeyId(next) });
  }

  const revalidate = useCallback(async () => {
    setBusy('revalidate');
    setError(null);
    setNotice(null);
    try {
      const result = await api.post<RosterConflict[]>(
        `/rosters/${month.year}/${month.month}/revalidate`,
      );
      await refresh();
      const high = result.filter((conflict) => conflict.severity === 'HIGH').length;
      setNotice(
        `Revalidation complete: ${result.length} open ${
          result.length === 1 ? 'conflict' : 'conflicts'
        }, ${high} high.`,
      );
    } catch (revalidateError) {
      setError(revalidateError);
    } finally {
      setBusy(null);
    }
  }, [month.year, month.month, refresh]);

  const fixConflict = useCallback(
    async (conflict: RosterConflict, employeeId: number) => {
      setFixing({ conflictId: conflict.id, employeeId });
      setError(null);
      setNotice(null);
      try {
        await api.post<RosterMonth>(
          `/rosters/${month.year}/${month.month}/conflicts/${conflict.id}/fix`,
          { employeeId },
        );
        await refresh();
        setNotice(`Backup assigned for ${formatDay(conflict.workDate)}. Coverage recalculated.`);
      } catch (fixError) {
        setError(fixError);
      } finally {
        setFixing(null);
      }
    },
    [month.year, month.month, refresh],
  );

  const handleFixConflict = useCallback(
    (conflict: RosterConflict, employeeId: number) => {
      void fixConflict(conflict, employeeId);
    },
    [fixConflict],
  );

  const handleEditEntry = useCallback((entry: RosterEntry) => {
    setEditingEntry(entry);
  }, []);

  const handlePublished = useCallback(
    (result: PublishResult) => {
      setPublishOpen(false);
      setNotice(
        `Published ${result.entriesPublished} entries for ${monthLabel(month)}${
          result.overridden ? ' with an explicit override' : ''
        }.`,
      );
      void refresh().catch((refreshError: unknown) => setError(refreshError));
    },
    [month, refresh],
  );

  const handleEdited = useCallback(
    (result: RosterEditResult) => {
      setEditingEntry(null);
      setNotice(
        `Entry updated for ${result.entry.employeeName} on ${formatDay(result.entry.workDate)}. ` +
          `${result.conflictCount} open ${
            result.conflictCount === 1 ? 'conflict' : 'conflicts'
          }, ${result.highConflictCount} high.`,
      );
      void refresh().catch((refreshError: unknown) => setError(refreshError));
    },
    [refresh],
  );

  const handleSimulatedEdit = useCallback(
    (result: RosterEditResult) => {
      setNotice(
        `Backup assigned for ${formatDay(result.entry.workDate)}. ` +
          `${result.highConflictCount} high-severity ${
            result.highConflictCount === 1 ? 'conflict remains' : 'conflicts remain'
          } in the month.`,
      );
      void refresh().catch((refreshError: unknown) => setError(refreshError));
    },
    [refresh],
  );

  const exportCsv = useCallback(() => {
    if (!data || data.entries.length === 0) {
      return;
    }
    downloadRosterCsv(`roster-${monthId}.csv`, data.entries);
  }, [data, monthId]);

  const generated = data?.generated ?? false;
  const published = data?.published ?? false;

  return (
    <div>
      <PageHeader
        eyebrow="Roster planning / Company roster"
        title="Assignment grid"
        description="Every brand and process for the selected month. Cells show assigned employees by initials; the side panel revalidates coverage, rule and overlap findings."
        actions={
          <>
            <button
              type="button"
              className="btn-ghost"
              onClick={exportCsv}
              disabled={!data || data.entries.length === 0}
            >
              Export CSV
            </button>
            <Link className="btn-ghost" to={`/roster/pods?month=${monthId}`}>
              Pod view
            </Link>
            <Link className="btn-ghost" to={`/roster/brands?month=${monthId}`}>
              Brand view
            </Link>
            <Link className="btn-ghost" to={`/roster/processes?month=${monthId}`}>
              Process view
            </Link>
            {isAdmin && (
              <Link className="btn-ghost" to={`/roster/generate?month=${monthId}`}>
                {generated ? 'Regenerate' : 'Generate draft'}
              </Link>
            )}
            {isAdmin && generated && (
              <>
                <button
                  type="button"
                  className="btn-ghost"
                  disabled={busy !== null}
                  onClick={() => void revalidate()}
                >
                  {busy === 'revalidate' ? 'Revalidating' : 'Revalidate'}
                </button>
                <button
                  type="button"
                  className="btn-primary"
                  onClick={() => setPublishOpen(true)}
                >
                  {published ? 'Republish' : 'Publish'}
                </button>
              </>
            )}
            {!isAdmin && (
              <Link className="btn-ghost" to={`/roster/coverage?month=${monthId}`}>
                Coverage report
              </Link>
            )}
          </>
        }
        meta={
          <div className="flex flex-wrap items-end justify-between gap-4">
            <MonthPicker value={month} onChange={selectMonth} />
            <div className="flex flex-wrap items-center gap-2 pb-1">
              <span
                className={`chip ${
                  published
                    ? 'border-teal/30 bg-teal-soft text-teal-deep'
                    : generated
                      ? 'border-amber/30 bg-amber-soft text-amber'
                      : ''
                }`}
              >
                {published ? 'Published' : generated ? 'Draft' : 'Not generated'}
              </span>
              <span className="chip">{data?.entries.length ?? 0} entries</span>
              <span className="chip">{coveragePercent}% coverage</span>
              <span
                className={`chip ${
                  (data?.highConflictCount ?? 0) > 0 ? 'border-rust/30 bg-rust-soft text-rust' : ''
                }`}
              >
                {data?.highConflictCount ?? 0} high conflicts
              </span>
            </div>
          </div>
        }
      />

      <Notice error={error} message={notice} />

      {loading ? (
        <LoadingBlock label="Loading company roster" />
      ) : !data ? null : !generated ? (
        <section className="panel px-5 py-5">
          <EmptyState
            title={`No ${monthLabel(month)} draft`}
            body="This month has no roster entries. Generate a draft from assignments, operating rules, approved leave and weekly availability."
          />
          <div className="mt-5 flex flex-wrap gap-2">
            <Link className="btn-primary" to={`/roster/generate?month=${monthId}`}>
              Open generation
            </Link>
            <Link className="btn-ghost" to={`/roster/coverage?month=${monthId}`}>
              Read coverage
            </Link>
          </div>
        </section>
      ) : (
        <div className="grid gap-5 xl:grid-cols-[minmax(0,1fr)_22rem]">
          <div className="min-w-0">
            <div className="mb-4 flex flex-wrap items-end justify-between gap-3 border border-line bg-paper-card px-4 py-3">
              <div className="flex flex-wrap items-end gap-3">
                <div>
                  <label className="label" htmlFor="roster-search">
                    Search
                  </label>
                  <input
                    id="roster-search"
                    className="input h-10 min-h-10 py-0"
                    placeholder="Filter by brand"
                    value={query}
                    onChange={(event) => setQuery(event.target.value)}
                  />
                </div>
                <div>
                  <label className="label" htmlFor="roster-brand-filter">
                    Brand
                  </label>
                  <select
                    id="roster-brand-filter"
                    className="input h-10 min-h-10 py-0"
                    value={brandFilter === 'all' ? 'all' : String(brandFilter)}
                    onChange={(event) =>
                      setBrandFilter(
                        event.target.value === 'all' ? 'all' : Number(event.target.value),
                      )
                    }
                  >
                    <option value="all">All brands</option>
                    {brandOptions.map(([brandId, brandName]) => (
                      <option key={brandId} value={brandId}>
                        {brandName}
                      </option>
                    ))}
                  </select>
                </div>
                <div>
                  <label className="label" htmlFor="roster-process-filter">
                    Process
                  </label>
                  <select
                    id="roster-process-filter"
                    className="input h-10 min-h-10 py-0"
                    value={processFilter}
                    onChange={(event) =>
                      setProcessFilter(event.target.value as ProcessName | 'all')
                    }
                  >
                    <option value="all">All processes</option>
                    {processOptions.map((processName) => (
                      <option key={processName} value={processName}>
                        {processName}
                      </option>
                    ))}
                  </select>
                </div>
                <label className="flex min-h-10 cursor-pointer items-center gap-2 border border-line bg-paper px-3 font-mono text-[10px] uppercase tracking-[0.12em] text-ink-muted">
                  <input
                    type="checkbox"
                    className="h-3.5 w-3.5 accent-teal"
                    checked={conflictOnly}
                    onChange={(event) => setConflictOnly(event.target.checked)}
                  />
                  Rows with conflicts
                </label>
              </div>
              <p className="font-mono text-[9px] uppercase tracking-[0.14em] text-ink-muted">
                {rows.length} of {data.coverage.length} rows
              </p>
            </div>

            <section className="panel overflow-hidden">
              <div className="flex flex-wrap items-start justify-between gap-2 border-b border-line px-4 py-3.5">
                <div>
                  <p className="eyebrow">Assignment grid</p>
                  <p className="mt-1 font-sans text-sm font-medium tracking-tight text-ink">
                    {monthLabel(month)} · {data.entries.length} placements
                  </p>
                </div>
                <p className="font-mono text-[9px] uppercase tracking-[0.14em] text-ink-muted">
                  {isAdmin ? 'Initials · click a placement to edit' : 'Initials · hover for names'}
                </p>
              </div>

              {rows.length === 0 ? (
                <div className="px-4 py-6">
                  <EmptyState
                    title="No rows match this filter"
                    body="Clear the brand, process or conflict filters to see the month again."
                  />
                </div>
              ) : (
                <div className="max-h-[70vh] overflow-auto">
                  <table className="w-full border-collapse text-left">
                    <thead>
                      <tr>
                        <th
                          scope="col"
                          className="sticky left-0 top-0 z-30 min-w-[16rem] border-b border-r border-line bg-paper-deep px-3 py-2 text-left font-mono text-[9px] uppercase tracking-[0.16em] text-ink-muted"
                        >
                          Brand / process
                        </th>
                        {days.map((day) => (
                          <th
                            key={day}
                            scope="col"
                            className={`sticky top-0 z-20 min-w-[2.45rem] border-b border-line px-1 py-1.5 text-center font-mono ${
                              isSunday(day)
                                ? 'bg-paper text-ink-muted'
                                : 'bg-paper-deep text-ink-muted'
                            }`}
                          >
                            <span className="block text-[8px] uppercase tracking-[0.08em]">
                              {weekdayShort(day)}
                            </span>
                            <span className="block text-[10px] text-ink">{dayNumber(day)}</span>
                          </th>
                        ))}
                      </tr>
                    </thead>
                    <tbody>
                      {rows.map(({ coverage: row, cells, marks }) => (
                        <RosterRow
                          key={`${row.brandId}-${row.processId}`}
                          coverage={row}
                          cells={cells}
                          marks={marks}
                          days={days}
                          isAdmin={isAdmin}
                          onEdit={handleEditEntry}
                        />
                      ))}
                    </tbody>
                  </table>
                </div>
              )}

              <div className="flex flex-wrap items-center justify-between gap-2 border-t border-line bg-paper/60 px-4 py-2.5">
                <p className="font-mono text-[9px] uppercase tracking-[0.14em] text-ink-muted">
                  {totalScheduled} of {totalRequired} slots filled · {coveragePercent}% coverage
                </p>
                <p className="font-mono text-[9px] uppercase tracking-[0.14em] text-ink-muted">
                  Rust cell marks a high conflict · tinted column is Sunday
                </p>
              </div>
            </section>
          </div>

          <aside className="space-y-4 xl:sticky xl:top-20 xl:self-start">
            <ConflictPanel
              conflicts={conflicts}
              canFix={isAdmin}
              fixing={fixing}
              onFix={handleFixConflict}
            />
            {isAdmin && (
              <SimulateChangePanel
                month={month}
                entries={data.entries}
                onApplied={handleSimulatedEdit}
              />
            )}
            <section className="panel px-4 py-4">
              <p className="eyebrow">Reading the grid</p>
              <ul className="mt-3 space-y-2.5 text-sm leading-5 text-ink-muted">
                <li className="flex gap-2">
                  <span className="mt-1.5 status-dot flex-none bg-teal" />
                  Initials are employees assigned to that brand / process on the day.
                </li>
                <li className="flex gap-2">
                  <span className="mt-1.5 status-dot flex-none bg-amber" />
                  Amber marks a LOW conflict; rust marks a HIGH conflict.
                </li>
                <li className="flex gap-2">
                  <span className="mt-1.5 status-dot flex-none bg-ink-muted/50" />
                  Sunday columns are tinted for calendar context; the bar shows filled seats
                  against the operating minimum.
                </li>
              </ul>
              <Link
                className="btn-ghost mt-4 w-full justify-between"
                to={`/roster/coverage?month=${monthId}`}
              >
                <span>Open coverage report</span>
                <span className="font-mono text-[9px] text-ink-muted">08</span>
              </Link>
            </section>
          </aside>
        </div>
      )}

      {isAdmin && editingEntry && (
        <ManualEditDialog
          entry={editingEntry}
          onClose={() => setEditingEntry(null)}
          onSaved={handleEdited}
        />
      )}

      {publishOpen && data && (
        <PublishModal
          month={month}
          conflictCount={data.conflictCount}
          highConflictCount={data.highConflictCount}
          onClose={() => setPublishOpen(false)}
          onPublished={handlePublished}
        />
      )}
    </div>
  );
}

interface RosterCellMarks {
  high: number;
  low: number;
}

const RosterCell = memo(function RosterCell({
  day,
  cell,
  marks,
  isAdmin,
  onEdit,
}: {
  day: string;
  cell: RosterEntry[];
  marks?: RosterCellMarks;
  isAdmin: boolean;
  onEdit: (entry: RosterEntry) => void;
}) {
  const cellLabel =
    cell.length > 0 ? cell.map((entry) => entry.employeeName).join(', ') : 'No placement';
  const sunday = isSunday(day);

  return (
    <td
      title={cellLabel}
      className={`border-l border-line/40 px-0.5 py-1.5 text-center align-middle ${
        sunday ? 'bg-paper/70' : ''
      } ${marks && marks.high > 0 ? 'bg-rust-soft/50' : ''}`}
    >
      <div className="flex flex-wrap items-center justify-center gap-0.5">
        {cell.map((entry) => (
          <button
            key={entry.id}
            type="button"
            disabled={!isAdmin}
            title={
              isAdmin
                ? `${entry.employeeName} · ${entry.podName} · click to edit`
                : `${entry.employeeName} · ${entry.podName}`
            }
            onClick={() => onEdit(entry)}
            className={`inline-flex h-5 min-w-[1.4rem] items-center justify-center border border-line bg-paper px-1 font-mono text-[8px] text-ink ${
              isAdmin ? 'hover:border-teal hover:text-teal-deep' : ''
            }`}
          >
            {initials(entry.employeeName)}
          </button>
        ))}
        {cell.length === 0 && (
          <span className="font-mono text-[9px] text-ink-muted/40">·</span>
        )}
      </div>
      {marks && marks.high + marks.low > 0 && (
        <span
          className={`mt-0.5 block font-mono text-[7px] uppercase tracking-[0.08em] ${
            marks.high > 0 ? 'text-rust' : 'text-amber'
          }`}
        >
          {marks.high > 0 ? 'High' : 'Low'}
        </span>
      )}
    </td>
  );
});

const RosterRow = memo(
  function RosterRow({
    coverage,
    cells,
    marks,
    days,
    isAdmin,
    onEdit,
  }: {
    coverage: RosterCoverage;
    cells: RosterEntry[][];
    marks: Array<RosterCellMarks | undefined>;
    days: string[];
    isAdmin: boolean;
    onEdit: (entry: RosterEntry) => void;
  }) {
    return (
      <tr className="border-b border-line/60">
        <th
          scope="row"
          className="sticky left-0 z-10 min-w-[16rem] border-r border-line bg-paper-card px-3 py-2.5 text-left align-top font-normal"
        >
          <div className="flex items-center justify-between gap-2">
            <span className="truncate font-sans text-xs font-semibold text-ink">
              {coverage.brandName}
            </span>
            <span className="chip min-h-0 py-0.5">{coverage.processName}</span>
          </div>
          <div className="mt-1.5">
            <CapacityBar scheduled={coverage.scheduledSlots} required={coverage.requiredSlots} />
          </div>
          <div className="mt-1 flex items-center justify-between gap-2 font-mono text-[9px] uppercase tracking-[0.1em] text-ink-muted">
            <span>{coverage.calendarType}</span>
            <span
              className={
                coverage.highConflictCount > 0
                  ? 'text-rust'
                  : coverage.conflictCount > 0
                    ? 'text-amber'
                    : 'text-ink-muted'
              }
            >
              {coverage.conflictCount} conflicts
            </span>
          </div>
        </th>
        {cells.map((cell, index) => (
          <RosterCell
            key={days[index]}
            day={days[index]}
            cell={cell}
            marks={marks[index]}
            isAdmin={isAdmin}
            onEdit={onEdit}
          />
        ))}
      </tr>
    );
  },
  (previous, next) =>
    previous.isAdmin === next.isAdmin &&
    previous.onEdit === next.onEdit &&
    previous.days === next.days &&
    sameCoverage(previous.coverage, next.coverage) &&
    sameCells(previous.cells, next.cells) &&
    sameMarks(previous.marks, next.marks),
);

function sameCoverage(left: RosterCoverage, right: RosterCoverage): boolean {
  return (
    left === right ||
    (left.brandId === right.brandId &&
      left.brandName === right.brandName &&
      left.processId === right.processId &&
      left.processName === right.processName &&
      left.calendarType === right.calendarType &&
      left.minHeadcount === right.minHeadcount &&
      left.openDays === right.openDays &&
      left.requiredSlots === right.requiredSlots &&
      left.scheduledSlots === right.scheduledSlots &&
      left.coveragePercent === right.coveragePercent &&
      left.conflictCount === right.conflictCount &&
      left.highConflictCount === right.highConflictCount)
  );
}

function sameCells(left: RosterEntry[][], right: RosterEntry[][]): boolean {
  if (left === right) {
    return true;
  }
  if (left.length !== right.length) {
    return false;
  }
  for (let index = 0; index < left.length; index += 1) {
    const leftCell = left[index];
    const rightCell = right[index];
    if (leftCell.length !== rightCell.length) {
      return false;
    }
    for (let entry = 0; entry < leftCell.length; entry += 1) {
      if (leftCell[entry].id !== rightCell[entry].id) {
        return false;
      }
    }
  }
  return true;
}

function sameMarks(
  left: Array<RosterCellMarks | undefined>,
  right: Array<RosterCellMarks | undefined>,
): boolean {
  if (left === right) {
    return true;
  }
  if (left.length !== right.length) {
    return false;
  }
  for (let index = 0; index < left.length; index += 1) {
    const leftMark = left[index];
    const rightMark = right[index];
    if ((leftMark?.high ?? 0) !== (rightMark?.high ?? 0)) {
      return false;
    }
    if ((leftMark?.low ?? 0) !== (rightMark?.low ?? 0)) {
      return false;
    }
  }
  return true;
}

function downloadRosterCsv(fileName: string, entries: RosterEntry[]) {
  const header = ['Date', 'Employee Name', 'Brand', 'Process', 'Status'];
  const rows = [...entries]
    .sort(
      (left, right) =>
        left.workDate.localeCompare(right.workDate) ||
        left.brandName.localeCompare(right.brandName) ||
        left.employeeName.localeCompare(right.employeeName),
    )
    .map((entry) => [
      entry.workDate,
      entry.employeeName,
      entry.brandName,
      entry.processName,
      entry.published ? 'Published' : 'Draft',
    ]);
  const csv = [header, ...rows].map((row) => row.map(csvCell).join(',')).join('\r\n');
  const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = fileName;
  link.style.display = 'none';
  document.body.appendChild(link);
  link.click();
  document.body.removeChild(link);
  URL.revokeObjectURL(url);
}

function csvCell(value: string): string {
  return /[",\r\n]/.test(value) ? `"${value.replace(/"/g, '""')}"` : value;
}

function PublishModal({
  month,
  conflictCount,
  highConflictCount,
  onClose,
  onPublished,
}: {
  month: MonthKey;
  conflictCount: number;
  highConflictCount: number;
  onClose: () => void;
  onPublished: (result: PublishResult) => void;
}) {
  const [override, setOverride] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<unknown>(null);
  const requiresOverride = highConflictCount > 0;

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (submitting || blocked) {
      return;
    }
    setSubmitting(true);
    setError(null);
    try {
      const result = await api.post<PublishResult>(
        `/rosters/${month.year}/${month.month}/publish`,
        { override: requiresOverride ? override : false },
      );
      onPublished(result);
    } catch (publishError) {
      setError(publishError);
    } finally {
      setSubmitting(false);
    }
  }

  const blocked = requiresOverride && !override;

  return (
    <Modal
      eyebrow="Roster planning / Publish"
      title={`Publish ${monthLabel(month)}?`}
      onClose={onClose}
      footer={
        <div className="flex flex-wrap items-center justify-between gap-3">
          <p className="font-mono text-[9px] uppercase tracking-[0.14em] text-ink-muted">
            {requiresOverride ? 'Override is recorded' : 'No high conflicts'}
          </p>
          <div className="flex gap-2">
            <button type="button" className="btn-ghost" onClick={onClose}>
              Cancel
            </button>
            <button
              type="submit"
              form="publish-form"
              className="btn-primary"
              disabled={submitting || blocked}
            >
              {submitting
                ? 'Publishing'
                : requiresOverride
                  ? 'Publish with override'
                  : 'Publish roster'}
            </button>
          </div>
        </div>
      }
    >
      <form id="publish-form" className="space-y-4" onSubmit={submit}>
        <Notice error={error} />
        <p className="text-sm leading-6 text-ink-soft">
          Publishing marks every entry in this month as the visible roster. The API revalidates
          coverage first, so master-data changes made after generation still gate the publish.
        </p>
        <div className="grid grid-cols-2 gap-3">
          <div className="border border-line bg-paper/60 px-3 py-3">
            <p className="eyebrow">Open conflicts</p>
            <p className="mt-1 font-mono text-xl text-ink">{conflictCount}</p>
          </div>
          <div className="border border-rust/30 bg-rust-soft px-3 py-3">
            <p className="eyebrow text-rust/80">High severity</p>
            <p className="mt-1 font-mono text-xl text-rust">{highConflictCount}</p>
          </div>
        </div>
        {requiresOverride ? (
          <label className="flex cursor-pointer items-start gap-3 border border-rust/30 bg-rust-soft px-3 py-3">
            <input
              type="checkbox"
              className="mt-0.5 h-4 w-4 accent-rust"
              checked={override}
              onChange={(event) => setOverride(event.target.checked)}
            />
            <span className="text-sm leading-5 text-rust">
              I understand this roster keeps {highConflictCount} HIGH{' '}
              {highConflictCount === 1 ? 'conflict' : 'conflicts'} and want to publish with an
              explicit admin override.
            </span>
          </label>
        ) : (
          <p className="border border-teal/30 bg-teal-soft px-3 py-3 text-sm leading-5 text-teal-deep">
            No HIGH conflicts are recorded, so this month can publish without an override.
          </p>
        )}
      </form>
    </Modal>
  );
}
