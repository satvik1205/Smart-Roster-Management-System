/**
 * Shared form-validation helpers (Phase 1). Client-side checks are explicit and
 * field-specific; server `fieldErrors` from the API are merged back in where
 * possible. These mirror the backend Jakarta constraints but never replace
 * them — the API remains authoritative.
 */

export type FieldErrors = Record<string, string>;

export const PASSWORD_MIN_LENGTH = 8;
export const PASSWORD_MAX_LENGTH = 100;
export const EMAIL_MAX_LENGTH = 160;

export const NAME_MAX_LENGTH = 120;
export const SHORT_NAME_MAX_LENGTH = 80;
export const HOLIDAY_NAME_MAX_LENGTH = 120;
export const NOTE_MAX_LENGTH = 500;
export const OVERRIDE_REASON_MAX_LENGTH = 500;
export const HEADCOUNT_MIN = 0;
export const HEADCOUNT_MAX = 999;
export const MAX_WEEKLY_OFF_DAYS = 2;

/** Proper email shape (single @, non-empty local/domain, dotted TLD). */
const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const ISO_DATE_PATTERN = /^\d{4}-\d{2}-\d{2}$/;

export function isBlank(value: string | null | undefined): boolean {
  return value == null || value.trim().length === 0;
}

export function trimValue(value: string): string {
  return value.trim();
}

export function isValidEmail(value: string): boolean {
  const email = value.trim();
  return email.length > 0 && email.length <= EMAIL_MAX_LENGTH && EMAIL_PATTERN.test(email);
}

/** Field-specific message for a password, or null when it satisfies policy. */
export function passwordError(value: string): string | null {
  if (value.length === 0) {
    return 'Password is required';
  }
  if (value.length < PASSWORD_MIN_LENGTH) {
    return `Password must be at least ${PASSWORD_MIN_LENGTH} characters`;
  }
  if (value.length > PASSWORD_MAX_LENGTH) {
    return `Password must be at most ${PASSWORD_MAX_LENGTH} characters`;
  }
  if (!/[A-Z]/.test(value)) {
    return 'Password must include an uppercase letter';
  }
  if (!/[a-z]/.test(value)) {
    return 'Password must include a lowercase letter';
  }
  if (!/[0-9]/.test(value)) {
    return 'Password must include a number';
  }
  if (!/[^A-Za-z0-9\s]/.test(value)) {
    return 'Password must include a special character';
  }
  return null;
}

export function isValidPassword(value: string): boolean {
  return passwordError(value) === null;
}

/** True for a real `YYYY-MM-DD` calendar date. */
export function isValidIsoDate(value: string): boolean {
  if (!ISO_DATE_PATTERN.test(value)) {
    return false;
  }
  const date = new Date(`${value}T00:00:00Z`);
  if (Number.isNaN(date.getTime())) {
    return false;
  }
  return date.toISOString().slice(0, 10) === value;
}

/** True when end is on or after start (both must be valid ISO dates). */
export function isValidDateRange(start: string, end: string): boolean {
  if (!isValidIsoDate(start) || !isValidIsoDate(end)) {
    return false;
  }
  return end >= start;
}

/** A positive integer id (selects submit strings). */
export function isValidId(value: string | number | null | undefined): boolean {
  if (value === null || value === undefined || value === '') {
    return false;
  }
  const numeric = typeof value === 'number' ? value : Number(value);
  return Number.isInteger(numeric) && numeric > 0;
}

/** A whole number within an inclusive range; empty / non-numeric is invalid. */
export function isValidIntegerInRange(
  value: string | number | null | undefined,
  min: number,
  max: number,
): boolean {
  if (value === null || value === undefined || value === '') {
    return false;
  }
  if (typeof value === 'string' && value.trim() === '') {
    return false;
  }
  const numeric = typeof value === 'number' ? value : Number(value);
  return Number.isInteger(numeric) && numeric >= min && numeric <= max;
}

/** Pull server `fieldErrors`, keeping only keys we know how to place inline. */
export function serverFieldErrors(error: unknown, knownFields?: string[]): FieldErrors {
  if (typeof error !== 'object' || error === null) {
    return {};
  }
  const fieldErrors = (error as { fieldErrors?: Record<string, string> }).fieldErrors;
  if (!fieldErrors) {
    return {};
  }
  const result: FieldErrors = {};
  for (const [field, message] of Object.entries(fieldErrors)) {
    if (!knownFields || knownFields.includes(field)) {
      result[field] = message;
    }
  }
  return result;
}
