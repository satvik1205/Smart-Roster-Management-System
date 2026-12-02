import type { ConflictType } from '../types';

export interface MonthKey {
  year: number;
  month: number;
}

const MONTH_NAMES = [
  'January',
  'February',
  'March',
  'April',
  'May',
  'June',
  'July',
  'August',
  'September',
  'October',
  'November',
  'December',
];

const WEEKDAY_SHORT = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'];

export const conflictTypeLabels: Record<ConflictType, string> = {
  NO_AVAILABLE_EMPLOYEE: 'No available employee',
  INSUFFICIENT_COVERAGE: 'Insufficient coverage',
  OVERLAP: 'Double booking',
  RULE_VIOLATED: 'Rule violated',
  PREFERENCE_VIOLATED: 'Preference violated',
  COVERAGE_GAP: 'Coverage gap',
};

function pad(value: number): string {
  return String(value).padStart(2, '0');
}

export function currentMonthKey(): MonthKey {
  const now = new Date();
  return { year: now.getFullYear(), month: now.getMonth() + 1 };
}

export function parseMonthKey(value: string | null | undefined): MonthKey {
  if (value) {
    const match = /^(\d{4})-(\d{2})$/.exec(value);
    if (match) {
      const year = Number(match[1]);
      const month = Number(match[2]);
      if (year >= 2000 && year <= 2100 && month >= 1 && month <= 12) {
        return { year, month };
      }
    }
  }
  return currentMonthKey();
}

export function monthKeyId(key: MonthKey): string {
  return `${key.year}-${pad(key.month)}`;
}

export function shiftMonth(key: MonthKey, delta: number): MonthKey {
  const shifted = new Date(Date.UTC(key.year, key.month - 1 + delta, 1));
  return { year: shifted.getUTCFullYear(), month: shifted.getUTCMonth() + 1 };
}

export function monthLabel(key: MonthKey): string {
  return `${MONTH_NAMES[key.month - 1]} ${key.year}`;
}

export function monthDays(key: MonthKey): string[] {
  const total = new Date(Date.UTC(key.year, key.month, 0)).getUTCDate();
  const days: string[] = [];
  for (let day = 1; day <= total; day++) {
    days.push(`${key.year}-${pad(key.month)}-${pad(day)}`);
  }
  return days;
}

function utcDate(iso: string): Date {
  return new Date(`${iso}T00:00:00Z`);
}

export function dayNumber(iso: string): string {
  return iso.slice(8, 10);
}

export function weekdayShort(iso: string): string {
  return WEEKDAY_SHORT[utcDate(iso).getUTCDay()];
}

export function isSunday(iso: string): boolean {
  return utcDate(iso).getUTCDay() === 0;
}

export function formatDay(iso: string): string {
  return utcDate(iso).toLocaleDateString('en-GB', {
    weekday: 'short',
    day: '2-digit',
    month: 'short',
    timeZone: 'UTC',
  });
}

export function formatDate(iso: string): string {
  return utcDate(iso).toLocaleDateString('en-GB', {
    day: '2-digit',
    month: 'short',
    year: 'numeric',
    timeZone: 'UTC',
  });
}

export function formatTimestamp(iso: string | null): string {
  if (!iso) {
    return 'Not recorded';
  }
  const parsed = new Date(iso);
  if (Number.isNaN(parsed.getTime())) {
    return 'Not recorded';
  }
  return parsed.toLocaleString('en-GB', {
    day: '2-digit',
    month: 'short',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  });
}

export function initials(name: string): string {
  const parts = name.trim().split(/\s+/).filter(Boolean);
  if (parts.length === 0) {
    return '—';
  }
  if (parts.length === 1) {
    return parts[0].slice(0, 2).toUpperCase();
  }
  return `${parts[0][0]}${parts[parts.length - 1][0]}`.toUpperCase();
}

export function conflictTypeLabel(type: ConflictType): string {
  return conflictTypeLabels[type];
}

export function pluralize(count: number, singular: string, plural?: string): string {
  return count === 1 ? singular : (plural ?? `${singular}s`);
}
