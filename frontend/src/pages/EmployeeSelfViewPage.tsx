import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { api } from '../api/apiClient';
import { EmptyState, LoadingBlock, Notice, PageHeader } from '../components/ui';
import { useAuth } from '../context/AuthContext';
import { formatDay, formatTimestamp, pluralize } from '../lib/roster';
import type { EmployeeSchedule, EmployeeScheduleDay } from '../types';

function pad(value: number): string {
  return String(value).padStart(2, '0');
}

function todayIso(): string {
  const now = new Date();
  return `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`;
}

function shiftIso(iso: string, days: number): string {
  const date = new Date(`${iso}T00:00:00Z`);
  date.setUTCDate(date.getUTCDate() + days);
  return date.toISOString().slice(0, 10);
}

function weekStart(iso: string): string {
  const date = new Date(`${iso}T00:00:00Z`);
  return shiftIso(iso, -date.getUTCDay());
}

function isIsoDate(value: string | null): boolean {
  return Boolean(value && /^\d{4}-\d{2}-\d{2}$/.test(value));
}

/**
 * Personal seven-day heatmap. The employee sees their own week; admins and pod
 * leads can point it at a person in their scope through the employeeId query.
 * The backend owns the scope check, so an out-of-scope id surfaces as a 403.
 */
export function EmployeeSelfViewPage() {
  const { user } = useAuth();
  const [searchParams, setSearchParams] = useSearchParams();

  const requestedId = searchParams.get('employeeId');
  const employeeId =
    user?.employeeId ?? (requestedId && Number.isFinite(Number(requestedId)) ? Number(requestedId) : null);
  const requestedStart = searchParams.get('start');
  const start = isIsoDate(requestedStart) ? weekStart(requestedStart as string) : weekStart(todayIso());

  const [schedule, setSchedule] = useState<EmployeeSchedule | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<unknown>(null);

  const load = useCallback(async () => {
    if (employeeId === null) {
      setSchedule(null);
      setLoading(false);
      return;
    }
    setLoading(true);
    setError(null);
    try {
      setSchedule(
        await api.get<EmployeeSchedule>(`/employees/${employeeId}/schedule?start=${start}`),
      );
    } catch (loadError) {
      setSchedule(null);
      setError(loadError);
    } finally {
      setLoading(false);
    }
  }, [employeeId, start]);

  useEffect(() => {
    void load();
  }, [load]);

  const days = useMemo(() => schedule?.days ?? [], [schedule]);
  const scheduledDays = days.filter((day) => day.scheduled).length;
  const leaveDays = days.filter((day) => day.onApprovedLeave).length;
  const offDays = days.filter((day) => day.weeklyOff).length;
  const freeDays = days.filter(
    (day) => !day.scheduled && !day.onApprovedLeave && !day.weeklyOff,
  ).length;

  function moveWeek(delta: number) {
    const next = shiftIso(start, delta * 7);
    const params: Record<string, string> = { start: next };
    if (!user?.employeeId && employeeId !== null) {
      params.employeeId = String(employeeId);
    }
    setSearchParams(params);
  }

  return (
    <div>
      <PageHeader
        eyebrow="Roster planning / My week"
        title={schedule ? schedule.employeeName : 'My week'}
        description="A seven-day heatmap of one person's roster: approved leave, weekly off, scheduled placements and free days. The week is the window the roster engine actually booked, not a separate plan."
        actions={
          <>
            {employeeId !== null && (
              <Link className="btn-ghost" to={`/employees/${employeeId}`}>
                Profile
              </Link>
            )}
            <Link className="btn-ghost" to="/roster">
              Company grid
            </Link>
          </>
        }
        meta={
          <div className="flex flex-wrap items-end justify-between gap-4">
            <div>
              <span className="label">Week of</span>
              <div className="flex items-stretch">
                <button
                  type="button"
                  className="btn-ghost min-h-11 border-r-0 px-3 text-[10px]"
                  onClick={() => moveWeek(-1)}
                  aria-label="Previous week"
                >
                  Prev
                </button>
                <input
                  type="date"
                  className="input w-[10.5rem] border-x-0 text-center font-mono text-[12px]"
                  value={start}
                  aria-label="Week start"
                  onChange={(event) => {
                    if (event.target.value) {
                      const params: Record<string, string> = {
                        start: weekStart(event.target.value),
                      };
                      if (!user?.employeeId && employeeId !== null) {
                        params.employeeId = String(employeeId);
                      }
                      setSearchParams(params);
                    }
                  }}
                />
                <button
                  type="button"
                  className="btn-ghost min-h-11 border-l-0 px-3 text-[10px]"
                  onClick={() => moveWeek(1)}
                  aria-label="Next week"
                >
                  Next
                </button>
              </div>
            </div>
            <div className="flex flex-wrap items-center gap-2 pb-1">
              <span className="chip border-teal/30 bg-teal-soft text-teal-deep">
                {scheduledDays} scheduled
              </span>
              <span className="chip border-rust/30 bg-rust-soft text-rust">{leaveDays} on leave</span>
              <span className="chip">{offDays} weekly off</span>
              <span className="chip">{freeDays} free</span>
              {schedule && (
                <span className="chip font-mono">
                  {schedule.podName} · #{String(schedule.employeeId).padStart(3, '0')}
                </span>
              )}
            </div>
          </div>
        }
      />

      <Notice error={error} />

      {employeeId === null ? (
        <EmptyState
          title="No employee record attached"
          body="This account has no linked employee. Open an employee from the directory to read a week, or ask an administrator to link the login."
        />
      ) : loading ? (
        <LoadingBlock label="Loading the week" />
      ) : !schedule ? null : (
        <>
          <section className="panel overflow-hidden">
            <div className="flex flex-wrap items-start justify-between gap-2 border-b border-line px-4 py-3.5">
              <div>
                <p className="eyebrow">Seven-day heatmap</p>
                <p className="mt-1 font-sans text-sm font-medium tracking-tight text-ink">
                  {formatDay(schedule.startDate)} → {formatDay(schedule.endDate)}
                </p>
              </div>
              <p className="font-mono text-[9px] uppercase tracking-[0.14em] text-ink-muted">
                Teal scheduled · rust on leave · deep paper weekly off
              </p>
            </div>

            <div className="grid grid-cols-2 gap-2 p-4 sm:grid-cols-4 xl:grid-cols-7">
              {days.map((day) => (
                <DayTile key={day.date} day={day} />
              ))}
            </div>

            <div className="flex flex-wrap items-center gap-4 border-t border-line bg-paper/60 px-4 py-2.5">
              <Legend className="bg-teal-soft border-teal/40" label="Scheduled" />
              <Legend className="bg-rust-soft border-rust/30" label="Approved leave" />
              <Legend className="bg-paper-deep border-line" label="Weekly off" />
              <Legend className="bg-paper-card border-line" label="Free" />
            </div>
          </section>

          <div className="mt-5 grid gap-5 xl:grid-cols-[minmax(0,1fr)_21rem]">
            <section className="panel overflow-hidden">
              <div className="border-b border-line px-4 py-3.5">
                <p className="eyebrow">Placements this week</p>
                <p className="mt-1 font-sans text-sm font-medium tracking-tight text-ink">
                  {days.reduce((total, day) => total + day.entries.length, 0)} placements across{' '}
                  {scheduledDays} scheduled {pluralize(scheduledDays, 'day')}
                </p>
              </div>
              {days.every((day) => day.entries.length === 0) ? (
                <div className="px-4 py-6">
                  <EmptyState
                    title="No roster placements this week"
                    body="Either the month has not been generated or this person is off for the whole window."
                  />
                </div>
              ) : (
                <ul className="divide-y divide-line/60">
                  {days
                    .filter((day) => day.entries.length > 0)
                    .map((day) => (
                      <li key={day.date} className="px-4 py-3.5">
                        <div className="flex flex-wrap items-baseline justify-between gap-2">
                          <p className="font-mono text-[10px] uppercase tracking-[0.12em] text-ink-muted">
                            {formatDay(day.date)}
                          </p>
                          {day.onApprovedLeave && (
                            <span className="chip border-rust/30 bg-rust-soft text-rust">
                              Approved leave
                            </span>
                          )}
                        </div>
                        <ul className="mt-2 space-y-1.5">
                          {day.entries.map((entry) => (
                            <li
                              key={entry.id}
                              className="flex flex-wrap items-center justify-between gap-2 border border-line bg-paper px-3 py-2"
                            >
                              <div className="min-w-0">
                                <p className="truncate text-sm text-ink">
                                  {entry.brandName}{' '}
                                  <span className="ml-1 font-mono text-[9px] uppercase tracking-[0.1em] text-ink-muted">
                                    {entry.processName}
                                  </span>
                                </p>
                                <p className="font-mono text-[9px] uppercase tracking-[0.1em] text-ink-muted">
                                  Pod · {entry.podName}
                                </p>
                              </div>
                              <span
                                className={`chip ${
                                  entry.overrideReason
                                    ? 'border-amber/30 bg-amber-soft text-amber'
                                    : ''
                                }`}
                              >
                                {entry.overrideReason ? 'Manual override' : 'Generated'}
                              </span>
                            </li>
                          ))}
                        </ul>
                      </li>
                    ))}
                </ul>
              )}
            </section>

            <aside className="space-y-4 xl:sticky xl:top-20 xl:self-start">
              <section className="panel px-4 py-4">
                <p className="eyebrow">Reading the heatmap</p>
                <ul className="mt-3 space-y-2.5 text-sm leading-5 text-ink-muted">
                  <li>Scheduled days come from the published or draft roster for the week.</li>
                  <li>Approved leave is taken from the leave register and blocks generation.</li>
                  <li>Weekly off is the availability pattern, not a request.</li>
                  <li>Free days are neither off, on leave, nor rostered.</li>
                </ul>
              </section>
              <section className="panel px-4 py-4">
                <p className="eyebrow">Week scope</p>
                <dl className="mt-3 space-y-2 text-sm">
                  <Row label="Employee" value={schedule.employeeName} />
                  <Row label="Pod" value={schedule.podName} />
                  <Row label="Start" value={formatDay(schedule.startDate)} />
                  <Row label="End" value={formatDay(schedule.endDate)} />
                </dl>
                {schedule.days.some((day) => day.entries.some((entry) => entry.lastEditedAt)) && (
                  <p className="mt-3 border-t border-line pt-3 font-mono text-[9px] uppercase tracking-[0.12em] text-ink-muted">
                    Latest edit ·{' '}
                    {formatTimestamp(
                      schedule.days
                        .flatMap((day) => day.entries)
                        .map((entry) => entry.lastEditedAt)
                        .filter((value): value is string => Boolean(value))
                        .sort()
                        .at(-1) ?? null,
                    )}
                  </p>
                )}
              </section>
            </aside>
          </div>
        </>
      )}
    </div>
  );
}

function DayTile({ day }: { day: EmployeeScheduleDay }) {
  const tone = day.onApprovedLeave
    ? 'border-rust/40 bg-rust-soft'
    : day.weeklyOff
      ? 'border-line bg-paper-deep'
      : day.scheduled
        ? 'border-teal/40 bg-teal-soft'
        : 'border-line bg-paper-card';
  const status = day.onApprovedLeave
    ? 'On leave'
    : day.weeklyOff
      ? 'Weekly off'
      : day.scheduled
        ? 'Scheduled'
        : 'Free';
  const statusTone = day.onApprovedLeave
    ? 'text-rust'
    : day.scheduled
      ? 'text-teal-deep'
      : 'text-ink-muted';

  return (
    <article className={`border ${tone} px-3 py-3`}>
      <p className="font-mono text-[9px] uppercase tracking-[0.14em] text-ink-muted">
        {formatDay(day.date)}
      </p>
      <p className={`mt-1 font-mono text-[10px] uppercase tracking-[0.12em] ${statusTone}`}>
        {status}
      </p>
      <div className="mt-2 space-y-1">
        {day.entries.length === 0 ? (
          <p className="font-mono text-[9px] uppercase tracking-[0.1em] text-ink-muted/70">
            No placement
          </p>
        ) : (
          day.entries.map((entry) => (
            <p key={entry.id} className="truncate text-xs leading-5 text-ink">
              {entry.brandName}
              <span className="ml-1 font-mono text-[8px] uppercase tracking-[0.08em] text-ink-muted">
                {entry.processName}
              </span>
            </p>
          ))
        )}
      </div>
    </article>
  );
}

function Legend({ className, label }: { className: string; label: string }) {
  return (
    <span className="flex items-center gap-1.5 font-mono text-[9px] uppercase tracking-[0.12em] text-ink-muted">
      <span className={`inline-block h-3 w-3 border ${className}`} />
      {label}
    </span>
  );
}

function Row({ label, value }: { label: string; value: string }) {
  return (
    <div className="flex items-baseline justify-between gap-3">
      <dt className="font-mono text-[9px] uppercase tracking-[0.12em] text-ink-muted">{label}</dt>
      <dd className="truncate text-right text-ink">{value}</dd>
    </div>
  );
}
