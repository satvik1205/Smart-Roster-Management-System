import { useCallback, useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { api } from '../api/apiClient';
import { CapacityBar } from '../components/CapacityBar';
import { MonthPicker } from '../components/MonthPicker';
import { LoadingBlock, Notice, PageHeader } from '../components/ui';
import { useAuth } from '../context/AuthContext';
import {
  formatTimestamp,
  monthKeyId,
  monthLabel,
  parseMonthKey,
  type MonthKey,
} from '../lib/roster';
import type { RosterMonth } from '../types';

export function RosterGeneratePage() {
  const { user } = useAuth();
  const isAdmin = user?.role === 'ADMIN';
  const [searchParams, setSearchParams] = useSearchParams();
  const month = parseMonthKey(searchParams.get('month'));
  const [monthData, setMonthData] = useState<RosterMonth | null>(null);
  const [loading, setLoading] = useState(true);
  const [generating, setGenerating] = useState(false);
  const [error, setError] = useState<unknown>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const loadMonth = useCallback(async () => {
    setLoading(true);
    setError(null);
    setNotice(null);
    try {
      setMonthData(
        await api.get<RosterMonth>(`/rosters/${month.year}/${month.month}`),
      );
    } catch (loadError) {
      setMonthData(null);
      setError(loadError);
    } finally {
      setLoading(false);
    }
  }, [month.year, month.month]);

  useEffect(() => {
    void loadMonth();
  }, [loadMonth]);

  function selectMonth(next: MonthKey) {
    setSearchParams({ month: monthKeyId(next) });
  }

  async function generate() {
    if (generating) {
      return;
    }
    setGenerating(true);
    setError(null);
    setNotice(null);
    try {
      const result = await api.post<RosterMonth>('/rosters/generate', {
        year: month.year,
        month: month.month,
      });
      setMonthData(result);
      setNotice(
        `Draft generated with ${result.entries.length} entries and ${
          result.highConflictCount
        } high-severity ${result.highConflictCount === 1 ? 'conflict' : 'conflicts'}.`,
      );
    } catch (generateError) {
      setError(generateError);
    } finally {
      setGenerating(false);
    }
  }

  const generated = monthData?.generated ?? false;
  const published = monthData?.published ?? false;

  return (
    <div>
      <PageHeader
        eyebrow="Roster planning / Generate"
        title="Build the month draft"
        description="The engine reads operating calendars, approved leave, weekly availability and assignments, then fills every brand-process seat without booking an employee twice on the same day."
        actions={
          <>
            <Link className="btn-ghost" to={`/roster?month=${monthKeyId(month)}`}>
              Open roster grid
            </Link>
            <Link className="btn-ghost" to={`/roster/coverage?month=${monthKeyId(month)}`}>
              Coverage report
            </Link>
          </>
        }
        meta={
          <div className="flex flex-wrap items-end gap-4">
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
              {generated && (
                <>
                  <span className="chip">{monthData?.entries.length ?? 0} entries</span>
                  <span className="chip">{monthData?.conflictCount ?? 0} conflicts</span>
                  <span className="chip border-rust/30 bg-rust-soft text-rust">
                    {monthData?.highConflictCount ?? 0} high
                  </span>
                </>
              )}
            </div>
          </div>
        }
      />

      <div className="grid gap-5 lg:grid-cols-[minmax(0,1.55fr)_minmax(0,1fr)]">
        <section className="panel">
          <div className="flex flex-wrap items-start justify-between gap-3 border-b border-line px-5 py-4">
            <div>
              <p className="eyebrow">Generation run</p>
              <p className="mt-1 font-sans text-base font-medium tracking-tight text-ink">
                {monthLabel(month)}
              </p>
            </div>
            <span className="font-mono text-[9px] uppercase tracking-[0.16em] text-ink-muted">
              Deterministic · fairness ordered
            </span>
          </div>

          <div className="space-y-5 px-5 py-5">
            <Notice error={error} message={notice} />

            {loading ? (
              <LoadingBlock label="Reading roster period" />
            ) : (
              <>
                <div className="grid gap-3 sm:grid-cols-3">
                  <Stat
                    label="Scheduled entries"
                    value={String(monthData?.entries.length ?? 0)}
                    detail={generated ? 'Draft placements' : 'No draft yet'}
                  />
                  <Stat
                    label="Coverage slots"
                    value={String(
                      monthData?.coverage.reduce(
                        (total, row) => total + row.scheduledSlots,
                        0,
                      ) ?? 0,
                    )}
                    detail="Filled across brands"
                  />
                  <Stat
                    label="High conflicts"
                    value={String(monthData?.highConflictCount ?? 0)}
                    detail={
                      (monthData?.highConflictCount ?? 0) > 0
                        ? 'Publish is blocked'
                        : 'Clear to publish'
                    }
                    tone={(monthData?.highConflictCount ?? 0) > 0 ? 'rust' : 'teal'}
                  />
                </div>

                {generated && monthData && (
                  <div className="border border-line bg-paper/60 px-4 py-3">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <span className="font-mono text-[9px] uppercase tracking-[0.14em] text-ink-muted">
                        Lowest coverage row
                      </span>
                      <span className="font-mono text-[9px] uppercase tracking-[0.14em] text-ink-muted">
                        {monthData.coverage.length} brand-process rows
                      </span>
                    </div>
                    {monthData.coverage.length > 0 ? (
                      <div className="mt-3 space-y-2.5">
                        {[...monthData.coverage]
                          .sort((left, right) => left.coveragePercent - right.coveragePercent)
                          .slice(0, 3)
                          .map((row) => (
                            <div key={`${row.brandId}-${row.processId}`}>
                              <div className="flex items-center justify-between gap-2">
                                <span className="truncate font-sans text-xs font-medium text-ink">
                                  {row.brandName}
                                  <span className="ml-1.5 font-mono text-[9px] uppercase tracking-[0.12em] text-ink-muted">
                                    {row.processName}
                                  </span>
                                </span>
                                {row.highConflictCount > 0 && (
                                  <span className="font-mono text-[9px] uppercase tracking-[0.12em] text-rust">
                                    {row.highConflictCount} high
                                  </span>
                                )}
                              </div>
                              <div className="mt-1">
                                <CapacityBar
                                  scheduled={row.scheduledSlots}
                                  required={row.requiredSlots}
                                />
                              </div>
                            </div>
                          ))}
                      </div>
                    ) : (
                      <p className="mt-2 text-sm leading-6 text-ink-muted">
                        No brand-process rows carry a minimum headcount in this period.
                      </p>
                    )}
                  </div>
                )}

                {isAdmin ? (
                  <div className="flex flex-wrap items-center gap-3">
                    <button
                      type="button"
                      className="btn-primary"
                      disabled={generating}
                      onClick={() => void generate()}
                    >
                      {generating
                        ? 'Generating draft'
                        : generated
                          ? 'Regenerate draft'
                          : 'Generate draft'}
                    </button>
                    {generated && (
                      <p className="max-w-sm text-xs leading-5 text-ink-muted">
                        Regenerating replaces every entry and conflict in this month and
                        returns the roster to an unpublished draft.
                      </p>
                    )}
                  </div>
                ) : (
                  <div className="border border-line bg-paper/60 px-4 py-3">
                    <p className="text-sm leading-6 text-ink-muted">
                      Generation is an admin action. You can read the draft and open the
                      coverage report for this month.
                    </p>
                    <Link
                      className="btn-ghost mt-3"
                      to={`/roster?month=${monthKeyId(month)}`}
                    >
                      View roster grid
                    </Link>
                  </div>
                )}

                {generated && monthData && (
                  <div className="flex flex-wrap items-center justify-between gap-2 border-t border-line pt-4">
                    <div>
                      <p className="font-mono text-[9px] uppercase tracking-[0.14em] text-ink-muted">
                        Generated
                      </p>
                      <p className="mt-0.5 font-mono text-[11px] text-ink-soft">
                        {formatTimestamp(monthData.generatedAt)}
                      </p>
                    </div>
                    {monthData.published && (
                      <div className="text-right">
                        <p className="font-mono text-[9px] uppercase tracking-[0.14em] text-ink-muted">
                          Published
                        </p>
                        <p className="mt-0.5 font-mono text-[11px] text-teal-deep">
                          {formatTimestamp(monthData.publishedAt)}
                        </p>
                      </div>
                    )}
                  </div>
                )}
              </>
            )}
          </div>
        </section>

        <div className="space-y-5">
          <section className="panel px-5 py-5">
            <p className="eyebrow">Engine sequence</p>
            <ul className="mt-3 space-y-3 text-sm leading-5 text-ink-muted">
              <EngineStep index="01" title="Open the calendar">
                Inactive brands are skipped. DAYS_365 stays open daily; EXCEPT_HOLIDAYS and
                SUN_HOLIDAY_OFF close on holidays and Sundays.
              </EngineStep>
              <EngineStep index="02" title="Filter the pool">
                Approved leave and weekly off days are excluded. Pending leave never blocks a
                placement.
              </EngineStep>
              <EngineStep index="03" title="Spread the load">
                Employees with the fewest month assignments go first, then the lowest employee
                id. A booking set prevents the same person appearing twice on a date.
              </EngineStep>
              <EngineStep index="04" title="Record the draft">
                Every site is revalidated. Coverage, rule and overlap conflicts are stored with
                the draft, ready for review.
              </EngineStep>
            </ul>
          </section>

          <section className="panel px-5 py-5">
            <p className="eyebrow">After generation</p>
            <p className="mt-2 text-sm leading-6 text-ink-muted">
              Revalidate whenever availability, leave, assignments or operating rules change.
              Publishing recalculates conflicts first and refuses HIGH findings unless an admin
              records an explicit override.
            </p>
            <div className="mt-4 grid gap-2">
              <Link className="btn-ghost justify-between" to={`/roster?month=${monthKeyId(month)}`}>
                <span>Review the grid</span>
                <span className="font-mono text-[9px] text-ink-muted">06</span>
              </Link>
              <Link
                className="btn-ghost justify-between"
                to={`/roster/coverage?month=${monthKeyId(month)}`}
              >
                <span>Read coverage</span>
                <span className="font-mono text-[9px] text-ink-muted">08</span>
              </Link>
            </div>
          </section>
        </div>
      </div>
    </div>
  );
}

function Stat({
  label,
  value,
  detail,
  tone = 'ink',
}: {
  label: string;
  value: string;
  detail: string;
  tone?: 'ink' | 'teal' | 'rust';
}) {
  const valueTone =
    tone === 'teal' ? 'text-teal-deep' : tone === 'rust' ? 'text-rust' : 'text-ink';
  return (
    <div className="border border-line bg-paper/60 px-3.5 py-3">
      <p className="eyebrow">{label}</p>
      <p className={`mt-1.5 font-mono text-2xl tracking-tight ${valueTone}`}>{value}</p>
      <p className="mt-1 font-mono text-[9px] uppercase tracking-[0.12em] text-ink-muted">
        {detail}
      </p>
    </div>
  );
}

function EngineStep({
  index,
  title,
  children,
}: {
  index: string;
  title: string;
  children: string;
}) {
  return (
    <li className="flex gap-3">
      <span className="mt-0.5 font-mono text-[9px] uppercase tracking-[0.14em] text-teal-deep">
        {index}
      </span>
      <span>
        <span className="block font-sans text-xs font-medium text-ink">{title}</span>
        <span className="mt-0.5 block">{children}</span>
      </span>
    </li>
  );
}
