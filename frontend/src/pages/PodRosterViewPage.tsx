import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link, useParams, useSearchParams } from 'react-router-dom';
import { api } from '../api/apiClient';
import { ConflictPanel } from '../components/ConflictPanel';
import { ManualEditDialog } from '../components/ManualEditDialog';
import { MonthPicker } from '../components/MonthPicker';
import { RosterDayGrid } from '../components/RosterDayGrid';
import { LoadingBlock, Notice, PageHeader, StatusTag } from '../components/ui';
import { useAuth } from '../context/AuthContext';
import {
  initials,
  monthDays,
  monthKeyId,
  monthLabel,
  parseMonthKey,
  type MonthKey,
} from '../lib/roster';
import type { Employee, Pod, RosterEditResult, RosterPodView, RosterEntry } from '../types';

/**
 * Pod-scoped planning view. Admins can open any pod; a pod lead opens only the
 * pod they lead and an employee only their own pod. The API enforces the same
 * scope, so a direct URL to another pod returns 403.
 */
export function PodRosterViewPage() {
  const { user } = useAuth();
  const isAdmin = user?.role === 'ADMIN';
  const params = useParams();
  const podId = params.podId ? Number(params.podId) : null;
  const [searchParams, setSearchParams] = useSearchParams();
  const month = parseMonthKey(searchParams.get('month'));

  const [pods, setPods] = useState<Pod[]>([]);
  const [ownPodId, setOwnPodId] = useState<number | null>(null);
  const [view, setView] = useState<RosterPodView | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<unknown>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [editing, setEditing] = useState<RosterEntry | null>(null);

  useEffect(() => {
    let cancelled = false;
    async function loadScope() {
      try {
        const podData = await api.get<Pod[]>('/pods');
        let memberPodId: number | null = null;
        if (user?.role === 'EMPLOYEE' && user.employeeId) {
          const self = await api.get<Employee>(`/employees/${user.employeeId}`);
          memberPodId = self.podId;
        }
        if (!cancelled) {
          setPods(podData);
          setOwnPodId(memberPodId);
        }
      } catch (scopeError) {
        if (!cancelled) {
          setError(scopeError);
        }
      }
    }
    void loadScope();
    return () => {
      cancelled = true;
    };
  }, [user?.role, user?.employeeId]);

  const accessiblePods = useMemo(() => {
    if (!user) {
      return [];
    }
    if (user.role === 'ADMIN') {
      return pods;
    }
    if (user.role === 'POD_LEAD') {
      return pods.filter((pod) => pod.podLeadId === user.id);
    }
    return pods.filter((pod) => pod.id === ownPodId);
  }, [pods, ownPodId, user]);

  const loadView = useCallback(async () => {
    if (podId === null || Number.isNaN(podId)) {
      setView(null);
      setLoading(false);
      return;
    }
    setLoading(true);
    setError(null);
    setNotice(null);
    try {
      setView(
        await api.get<RosterPodView>(`/rosters/${month.year}/${month.month}/pods/${podId}`),
      );
    } catch (loadError) {
      setView(null);
      setError(loadError);
    } finally {
      setLoading(false);
    }
  }, [month.year, month.month, podId]);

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
    return view.members.map((member) => ({
      key: String(member.employeeId),
      label: member.employeeName,
      meta: member.active ? member.email : `${member.email} · inactive`,
      entries: view.entries.filter((entry) => entry.employeeId === member.employeeId),
    }));
  }, [view]);

  const monthId = monthKeyId(month);

  return (
    <div>
      <PageHeader
        eyebrow="Roster planning / Pod view"
        title={view ? `${view.podName} pod` : 'Pod planning'}
        description="A pod-scoped read of the month. The panel shows only the people, placements and conflicts this pod can see; administrators can click any placement to edit it."
        actions={
          <>
            <Link className="btn-ghost" to={`/roster?month=${monthId}`}>
              Company grid
            </Link>
            <Link className="btn-ghost" to={`/roster/brands?month=${monthId}`}>
              Brand view
            </Link>
          </>
        }
        meta={
          <div className="flex flex-wrap items-end justify-between gap-4">
            <MonthPicker value={month} onChange={selectMonth} />
            <div className="flex flex-wrap items-center gap-2 pb-1">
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
              <span className="chip">{view?.entries.length ?? 0} placements</span>
              <span
                className={`chip ${
                  (view?.highConflictCount ?? 0) > 0
                    ? 'border-rust/30 bg-rust-soft text-rust'
                    : ''
                }`}
              >
                {view?.highConflictCount ?? 0} high conflicts
              </span>
              <span className="chip">{monthLabel(month)}</span>
            </div>
          </div>
        }
      />

      <Notice error={error} message={notice} />

      {podId === null ? (
        <section className="panel overflow-hidden">
          <div className="border-b border-line px-4 py-3.5">
            <p className="eyebrow">Scoped directory</p>
            <p className="mt-1 font-sans text-sm font-medium tracking-tight text-ink">
              {accessiblePods.length} {accessiblePods.length === 1 ? 'pod' : 'pods'} in your scope
            </p>
          </div>
          {accessiblePods.length === 0 ? (
            <p className="px-4 py-6 text-sm text-ink-muted">
              No pods are visible to this account yet. Ask an administrator to attach you to a pod.
            </p>
          ) : (
            <ul className="divide-y divide-line/60">
              {accessiblePods.map((pod) => (
                <li key={pod.id} className="flex flex-wrap items-center justify-between gap-3 px-4 py-3.5">
                  <div>
                    <p className="font-sans text-sm font-semibold text-ink">{pod.name}</p>
                    <p className="mt-0.5 font-mono text-[9px] uppercase tracking-[0.12em] text-ink-muted">
                      Lead · {pod.podLeadEmail}
                    </p>
                  </div>
                  <Link className="btn-ghost" to={`/roster/pods/${pod.id}?month=${monthId}`}>
                    Open pod
                  </Link>
                </li>
              ))}
            </ul>
          )}
        </section>
      ) : loading ? (
        <LoadingBlock label="Loading pod roster" />
      ) : !view ? null : (
        <div className="grid gap-5 xl:grid-cols-[minmax(0,1fr)_21rem]">
          <div className="min-w-0">
            <section className="panel overflow-hidden">
              <div className="flex flex-wrap items-start justify-between gap-2 border-b border-line px-4 py-3.5">
                <div>
                  <p className="eyebrow">Pod grid</p>
                  <p className="mt-1 font-sans text-sm font-medium tracking-tight text-ink">
                    {view.members.length} members · {view.entries.length} placements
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
                renderEntry={(entry) => initials(entry.brandName)}
                emptyTitle="No members in this pod"
                emptyBody="Pod members appear once an employee is attached to this pod."
              />
              <div className="flex flex-wrap items-center justify-between gap-2 border-t border-line bg-paper/60 px-4 py-2.5">
                <p className="font-mono text-[9px] uppercase tracking-[0.14em] text-ink-muted">
                  Brand initials shown · hover a cell for employee, brand and process
                </p>
                <p className="font-mono text-[9px] uppercase tracking-[0.14em] text-ink-muted">
                  Scope enforced by the API
                </p>
              </div>
            </section>
          </div>

          <aside className="space-y-4 xl:sticky xl:top-20 xl:self-start">
            <ConflictPanel
              conflicts={view.conflicts}
              canFix={false}
              fixing={null}
              onFix={() => undefined}
              title="Pod conflicts"
            />
            <section className="panel px-4 py-4">
              <p className="eyebrow">Pod lead</p>
              <p className="mt-1 font-mono text-[11px] text-ink">{view.podLeadEmail}</p>
              <p className="mt-3 eyebrow">Members</p>
              <ul className="mt-2 divide-y divide-line/60">
                {view.members.map((member) => (
                  <li key={member.employeeId} className="flex items-center justify-between gap-2 py-2">
                    <div className="min-w-0">
                      <p className="truncate text-sm text-ink">{member.employeeName}</p>
                      <p className="truncate font-mono text-[9px] uppercase tracking-[0.1em] text-ink-muted">
                        {member.email}
                      </p>
                    </div>
                    <StatusTag active={member.active} />
                  </li>
                ))}
              </ul>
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
