import { useEffect, useMemo, useState, type FormEvent } from 'react';
import { api } from '../api/apiClient';
import { useAuth } from '../context/AuthContext';
import { FieldError, LoadingBlock, Modal, Notice, PageHeader } from '../components/ui';
import type { PublicHoliday, PublicHolidayInput } from '../types';
import { HOLIDAY_NAME_MAX_LENGTH, isBlank, isValidIsoDate, serverFieldErrors, type FieldErrors } from '../lib/validation';

function todayIso(): string {
  const now = new Date();
  const month = String(now.getMonth() + 1).padStart(2, '0');
  const day = String(now.getDate()).padStart(2, '0');
  return `${now.getFullYear()}-${month}-${day}`;
}

function formatDate(value: string): string {
  const parsed = new Date(`${value}T00:00:00Z`);
  if (Number.isNaN(parsed.getTime())) {
    return value;
  }
  return parsed.toLocaleDateString('en-GB', {
    weekday: 'short',
    day: '2-digit',
    month: 'short',
    year: 'numeric',
    timeZone: 'UTC',
  });
}

export function HolidaysPage() {
  const { user } = useAuth();
  const [holidays, setHolidays] = useState<PublicHoliday[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<unknown>(null);
  const [createOpen, setCreateOpen] = useState(false);
  const [editing, setEditing] = useState<PublicHoliday | null>(null);
  const [deleting, setDeleting] = useState<PublicHoliday | null>(null);

  const isAdmin = user?.role === 'ADMIN';

  const load = async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await api.get<PublicHoliday[]>('/public-holidays');
      setHolidays(data);
    } catch (loadError) {
      setError(loadError);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    void load();
  }, []);

  const today = todayIso();
  const upcoming = useMemo(() => holidays.filter((holiday) => holiday.date >= today), [holidays, today]);
  const past = holidays.length - upcoming.length;
  const nextHoliday = upcoming[0] ?? null;

  return (
    <div>
      <PageHeader
        eyebrow="Calendar register / Public holidays"
        title="Public holidays"
        description="Published holiday dates close brands on the EXCEPT_HOLIDAYS and SUN_HOLIDAY_OFF calendars. All roles can read the register; only admins can change it."
        actions={
          isAdmin ? (
            <button type="button" className="btn-primary" onClick={() => setCreateOpen(true)}>
              Add holiday
            </button>
          ) : undefined
        }
        meta={
          <div className="flex flex-wrap gap-6">
            <div>
              <p className="font-mono text-[9px] uppercase tracking-[0.2em] text-ink-muted">
                Published dates
              </p>
              <p className="mt-1 font-mono text-3xl tracking-tight">
                {String(holidays.length).padStart(2, '0')}
              </p>
            </div>
            <div>
              <p className="font-mono text-[9px] uppercase tracking-[0.2em] text-ink-muted">
                Upcoming
              </p>
              <p className="mt-1 font-mono text-3xl tracking-tight text-teal-deep">
                {String(upcoming.length).padStart(2, '0')}
              </p>
            </div>
            <div>
              <p className="font-mono text-[9px] uppercase tracking-[0.2em] text-ink-muted">
                Next closure
              </p>
              <p className="mt-1 font-mono text-sm tracking-tight text-ink">
                {nextHoliday ? nextHoliday.date : 'None scheduled'}
              </p>
            </div>
          </div>
        }
      />

      <Notice error={error} />

      {loading ? (
        <LoadingBlock label="Loading holiday register" />
      ) : (
        <div className="grid gap-5 lg:grid-cols-[1fr_310px]">
          <section className="overflow-hidden border border-line bg-paper-card">
            <div className="flex flex-wrap items-center justify-between gap-2 border-b border-line px-5 py-4">
              <div>
                <p className="eyebrow">Holiday register</p>
                <h2 className="mt-1 font-sans text-lg font-semibold tracking-tight">
                  Published dates
                </h2>
              </div>
              <p className="font-mono text-[9px] uppercase tracking-[0.16em] text-ink-muted">
                Ordered by date
              </p>
            </div>

            {holidays.length === 0 ? (
              <div className="px-5 py-10 text-center">
                <p className="font-sans text-sm font-medium text-ink">No holidays published</p>
                <p className="mx-auto mt-1 max-w-md text-sm text-ink-muted">
                  Holiday-based calendars will treat every date as a working day until the register
                  is populated.
                </p>
              </div>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full min-w-[560px] border-collapse text-sm">
                  <thead>
                    <tr className="table-head">
                      <th scope="col" className="px-5 py-3">
                        Date
                      </th>
                      <th scope="col" className="px-5 py-3">
                        Holiday
                      </th>
                      <th scope="col" className="px-5 py-3">
                        Timing
                      </th>
                      <th scope="col" className="px-5 py-3 text-right">
                        {isAdmin ? 'Manage' : 'Record'}
                      </th>
                    </tr>
                  </thead>
                  <tbody>
                    {holidays.map((holiday) => {
                      const isPast = holiday.date < today;
                      return (
                        <tr key={holiday.id} className="table-row">
                          <td className="whitespace-nowrap px-5 py-3.5 font-mono text-[11px] text-ink">
                            {formatDate(holiday.date)}
                          </td>
                          <td className="px-5 py-3.5 font-medium text-ink">{holiday.name}</td>
                          <td className="px-5 py-3.5">
                            <span
                              className={`font-mono text-[9px] uppercase tracking-[0.14em] ${
                                isPast ? 'text-ink-muted' : 'text-teal-deep'
                              }`}
                            >
                              {isPast ? 'Past' : 'Upcoming'}
                            </span>
                          </td>
                          <td className="px-5 py-3.5 text-right">
                            {isAdmin ? (
                              <div className="flex justify-end gap-1.5">
                                <button
                                  type="button"
                                  className="btn-ghost min-h-8 px-3 py-1 text-[10px]"
                                  onClick={() => setEditing(holiday)}
                                >
                                  Edit
                                </button>
                                <button
                                  type="button"
                                  className="btn-danger min-h-8 px-3 py-1 text-[10px]"
                                  onClick={() => setDeleting(holiday)}
                                >
                                  Delete
                                </button>
                              </div>
                            ) : (
                              <span className="font-mono text-[9px] uppercase tracking-[0.14em] text-ink-muted">
                                #{String(holiday.id).padStart(4, '0')}
                              </span>
                            )}
                          </td>
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              </div>
            )}

            <div className="border-t border-line bg-paper/60 px-5 py-3">
              <p className="font-mono text-[9px] uppercase tracking-[0.16em] text-ink-muted">
                {past} past · {upcoming.length} upcoming · one holiday per date
              </p>
            </div>
          </section>

          <aside className="space-y-4">
            <div className="panel px-5 py-5">
              <p className="eyebrow">Access</p>
              <p className="mt-2 text-sm leading-6 text-ink-muted">
                {isAdmin
                  ? 'Admins maintain the register. Changes take effect for every brand using a holiday-based calendar.'
                  : 'The register is read-only for your role. Admins publish and update holiday dates.'}
              </p>
              <div className="mt-3 space-y-1.5">
                {['DAYS_365', 'EXCEPT_HOLIDAYS', 'SUN_HOLIDAY_OFF'].map((calendar) => (
                  <div
                    key={calendar}
                    className="flex items-center justify-between border border-line/70 px-2.5 py-1.5"
                  >
                    <span className="font-mono text-[10px] uppercase tracking-[0.12em]">{calendar}</span>
                    <span className="font-mono text-[9px] uppercase tracking-[0.1em] text-ink-muted">
                      {calendar === 'DAYS_365' ? 'Ignores' : 'Uses'}
                    </span>
                  </div>
                ))}
              </div>
            </div>
            <div className="border border-line bg-paper-card px-5 py-5">
              <p className="eyebrow">Calendar semantics</p>
              <ul className="mt-3 space-y-3 text-sm leading-5 text-ink-muted">
                <li className="flex gap-2">
                  <span className="mt-1.5 status-dot flex-none bg-teal" />
                  DAYS_365 operates every calendar day.
                </li>
                <li className="flex gap-2">
                  <span className="mt-1.5 status-dot flex-none bg-teal" />
                  EXCEPT_HOLIDAYS closes on published holiday dates.
                </li>
                <li className="flex gap-2">
                  <span className="mt-1.5 status-dot flex-none bg-teal" />
                  SUN_HOLIDAY_OFF closes on Sundays and holiday dates.
                </li>
              </ul>
            </div>
          </aside>
        </div>
      )}

      {isAdmin && createOpen && (
        <HolidayModal
          onClose={() => setCreateOpen(false)}
          onSaved={() => {
            setCreateOpen(false);
            void load();
          }}
        />
      )}

      {isAdmin && editing && (
        <HolidayModal
          holiday={editing}
          onClose={() => setEditing(null)}
          onSaved={() => {
            setEditing(null);
            void load();
          }}
        />
      )}

      {isAdmin && deleting && (
        <DeleteHolidayModal
          holiday={deleting}
          onClose={() => setDeleting(null)}
          onDeleted={() => {
            setDeleting(null);
            void load();
          }}
        />
      )}
    </div>
  );
}

function HolidayModal({
  holiday,
  onClose,
  onSaved,
}: {
  holiday?: PublicHoliday;
  onClose: () => void;
  onSaved: () => void;
}) {
  const isEdit = Boolean(holiday);
  const [form, setForm] = useState<PublicHolidayInput>({
    name: holiday?.name ?? '',
    date: holiday?.date ?? '',
  });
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
      errors.name = 'Holiday name is required';
    } else if (form.name.trim().length > HOLIDAY_NAME_MAX_LENGTH) {
      errors.name = `Holiday name must be at most ${HOLIDAY_NAME_MAX_LENGTH} characters`;
    }
    if (isBlank(form.date) || !isValidIsoDate(form.date)) {
      errors.date = 'Enter a valid date';
    }
    setFieldErrors(errors);
    if (Object.keys(errors).length > 0) {
      return;
    }
    setSubmitting(true);
    setError(null);
    const payload: PublicHolidayInput = { name: form.name.trim(), date: form.date };
    try {
      if (holiday) {
        await api.put<PublicHoliday>(`/public-holidays/${holiday.id}`, payload);
      } else {
        await api.post<PublicHoliday>('/public-holidays', payload);
      }
      onSaved();
    } catch (submitError) {
      setError(submitError);
      setFieldErrors(serverFieldErrors(submitError, ['name', 'date']));
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <Modal
      eyebrow="Calendar register / Holiday"
      title={isEdit ? `Edit ${holiday?.name}` : 'Publish a holiday'}
      onClose={onClose}
      footer={
        <div className="flex items-center justify-between gap-3">
          <p className="font-mono text-[9px] uppercase tracking-[0.16em] text-ink-muted">
            One holiday per date
          </p>
          <button
            type="submit"
            form="holiday-form"
            className="btn-primary"
            disabled={submitting}
          >
            {submitting ? 'Saving' : isEdit ? 'Save changes' : 'Publish holiday'}
          </button>
        </div>
      }
    >
      <form id="holiday-form" className="space-y-4" onSubmit={submit}>
        <Notice error={error} />
        <div>
          <label className="label" htmlFor="holiday-name">
            Holiday name
          </label>
          <input
            id="holiday-name"
            className="input"
            required
            maxLength={HOLIDAY_NAME_MAX_LENGTH}
            value={form.name}
            onChange={(event) => setForm({ ...form, name: event.target.value })}
            aria-invalid={fieldErrors.name ? true : undefined}
            aria-describedby={fieldErrors.name ? 'holiday-name-error' : undefined}
          />
          <div id="holiday-name-error"><FieldError message={fieldErrors.name} /></div>
        </div>
        <div>
          <label className="label" htmlFor="holiday-date">
            Date
          </label>
          <input
            id="holiday-date"
            type="date"
            className="input"
            required
            value={form.date}
            onChange={(event) => setForm({ ...form, date: event.target.value })}
            aria-invalid={fieldErrors.date ? true : undefined}
            aria-describedby={fieldErrors.date ? 'holiday-date-error' : undefined}
          />
          <div id="holiday-date-error"><FieldError message={fieldErrors.date} /></div>
        </div>
        <p className="text-sm leading-6 text-ink-muted">
          Publishing a date that already exists returns a 409 from the API. Edit the existing record
          instead.
        </p>
      </form>
    </Modal>
  );
}

function DeleteHolidayModal({
  holiday,
  onClose,
  onDeleted,
}: {
  holiday: PublicHoliday;
  onClose: () => void;
  onDeleted: () => void;
}) {
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<unknown>(null);

  async function remove() {
    setSubmitting(true);
    setError(null);
    try {
      await api.delete(`/public-holidays/${holiday.id}`);
      onDeleted();
    } catch (deleteError) {
      setError(deleteError);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <Modal
      eyebrow="Calendar register / Confirm"
      title="Remove this holiday?"
      onClose={onClose}
      footer={
        <div className="flex items-center justify-between gap-3">
          <p className="font-mono text-[9px] uppercase tracking-[0.16em] text-ink-muted">
            Brands reopen on this date
          </p>
          <div className="flex gap-2">
            <button type="button" className="btn-ghost" onClick={onClose}>
              Cancel
            </button>
            <button type="button" className="btn-danger" disabled={submitting} onClick={() => void remove()}>
              {submitting ? 'Removing' : 'Remove holiday'}
            </button>
          </div>
        </div>
      }
    >
      <Notice error={error} />
      <p className="text-sm leading-6 text-ink-soft">
        {holiday.name} on {formatDate(holiday.date)} will be removed from the published register.
        Holiday-based calendars will then treat that date as a working day.
      </p>
    </Modal>
  );
}
