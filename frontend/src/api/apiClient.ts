const BASE_URL = (import.meta.env.VITE_API_BASE_URL ?? '/api/v1').replace(/\/$/, '');
const ACCESS_KEY = 'roster.accessToken';
const REFRESH_KEY = 'roster.refreshToken';
const SLOW_REQUEST_THRESHOLD_MS = 5000;
const REQUEST_TIMEOUT_MS = 60000;
export const AUTH_EXPIRED_EVENT = 'roster:auth-expired';
export const SERVER_WAKE_EVENT = 'roster:server-wake';

export interface ServerWakeDetail {
  active: boolean;
}

let activeSlowRequests = 0;

function emitServerWake(active: boolean): void {
  if (typeof window === 'undefined') {
    return;
  }
  window.dispatchEvent(
    new CustomEvent<ServerWakeDetail>(SERVER_WAKE_EVENT, { detail: { active } }),
  );
}

/**
 * Starts a five-second timer for a pending request. If the request is still in
 * flight when the timer fires, the cold-start notice becomes visible until the
 * last slow request settles.
 */
function watchSlowRequest(): () => void {
  if (typeof window === 'undefined') {
    return () => undefined;
  }
  let stopped = false;
  let elapsed = false;
  const timer = window.setTimeout(() => {
    elapsed = true;
    activeSlowRequests += 1;
    console.info('Waking up server... the first request after idle can take up to a minute.');
    emitServerWake(true);
  }, SLOW_REQUEST_THRESHOLD_MS);

  return () => {
    if (stopped) {
      return;
    }
    stopped = true;
    window.clearTimeout(timer);
    if (elapsed) {
      activeSlowRequests = Math.max(0, activeSlowRequests - 1);
      if (activeSlowRequests === 0) {
        emitServerWake(false);
      }
    }
  };
}

export class ApiError extends Error {
  status: number;
  code: string;
  fieldErrors?: Record<string, string>;

  constructor(status: number, code: string, message: string, fieldErrors?: Record<string, string>) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.code = code;
    this.fieldErrors = fieldErrors;
  }
}

interface ErrorBody {
  status?: number;
  code?: string;
  message?: string;
  fieldErrors?: Record<string, string>;
}

interface RequestOptions extends RequestInit {
  skipAuth?: boolean;
}

let refreshPromise: Promise<boolean> | null = null;

export function getAccessToken(): string | null {
  return localStorage.getItem(ACCESS_KEY);
}

export function getRefreshToken(): string | null {
  return localStorage.getItem(REFRESH_KEY);
}

export function setTokens(accessToken: string, refreshToken: string): void {
  localStorage.setItem(ACCESS_KEY, accessToken);
  localStorage.setItem(REFRESH_KEY, refreshToken);
}

export function clearTokens(): void {
  localStorage.removeItem(ACCESS_KEY);
  localStorage.removeItem(REFRESH_KEY);
}

function isAbortError(error: unknown): boolean {
  return (
    (error instanceof DOMException && error.name === 'AbortError') ||
    (error instanceof Error && error.name === 'AbortError')
  );
}

/**
 * Render's free tier can take up to a minute to wake a sleeping service, so
 * requests are allowed 60 seconds before aborting. The UI separately shows a
 * cold-start notice after five seconds.
 */
async function fetchWithTimeout(input: string, init: RequestInit = {}): Promise<Response> {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), REQUEST_TIMEOUT_MS);
  try {
    return await fetch(input, { ...init, signal: controller.signal });
  } finally {
    clearTimeout(timer);
  }
}

async function performRefresh(): Promise<boolean> {
  const refreshToken = getRefreshToken();
  if (!refreshToken) {
    return false;
  }
  const stopSlowWatch = watchSlowRequest();
  try {
    const response = await fetchWithTimeout(`${BASE_URL}/auth/refresh`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
      body: JSON.stringify({ refreshToken }),
    });
    if (!response.ok) {
      return false;
    }
    const data = (await response.json()) as { accessToken: string; refreshToken: string };
    setTokens(data.accessToken, data.refreshToken);
    return true;
  } catch {
    return false;
  } finally {
    stopSlowWatch();
  }
}

async function refreshOnce(): Promise<boolean> {
  if (!refreshPromise) {
    refreshPromise = performRefresh().finally(() => {
      refreshPromise = null;
    });
  }
  return refreshPromise;
}

async function parseBody(response: Response): Promise<unknown> {
  const text = await response.text();
  if (!text) {
    return undefined;
  }
  const contentType = response.headers.get('content-type') ?? '';
  if (contentType.includes('application/json')) {
    try {
      return JSON.parse(text);
    } catch {
      return text;
    }
  }
  return text;
}

async function request<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const isTokenPath = path === '/auth/login' || path === '/auth/refresh';
  const headers = new Headers(options.headers);
  headers.set('Accept', 'application/json');
  if (options.body && !(options.body instanceof FormData) && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }

  const accessToken = getAccessToken();
  if (accessToken && !options.skipAuth) {
    headers.set('Authorization', `Bearer ${accessToken}`);
  }

  const stopSlowWatch = watchSlowRequest();
  let response: Response;
  try {
    response = await fetchWithTimeout(`${BASE_URL}${path}`, { ...options, headers });
  } catch (error) {
    stopSlowWatch();
    if (isAbortError(error)) {
      throw new ApiError(
        0,
        'REQUEST_TIMEOUT',
        'The roster service did not respond within 60 seconds. It may still be waking up; please try again.',
      );
    }
    throw new ApiError(0, 'NETWORK_ERROR', 'Cannot reach the roster service. Check your connection.');
  }
  stopSlowWatch();

  if (response.status === 401 && !isTokenPath && !options.skipAuth) {
    const refreshed = await refreshOnce();
    if (refreshed) {
      return request<T>(path, { ...options, skipAuth: false });
    }
    clearTokens();
    window.dispatchEvent(new Event(AUTH_EXPIRED_EVENT));
  }

  const body = await parseBody(response);
  if (!response.ok) {
    const error = (body ?? {}) as ErrorBody;
    throw new ApiError(
      response.status,
      error.code ?? 'REQUEST_FAILED',
      error.message ?? `Request failed with status ${response.status}`,
      error.fieldErrors,
    );
  }
  return body as T;
}

function jsonBody(payload: unknown): BodyInit {
  return JSON.stringify(payload);
}

export const api = {
  get: <T>(path: string) => request<T>(path, { method: 'GET' }),
  post: <T>(path: string, payload?: unknown) =>
    request<T>(path, {
      method: 'POST',
      body: payload === undefined ? undefined : jsonBody(payload),
    }),
  put: <T>(path: string, payload: unknown) =>
    request<T>(path, { method: 'PUT', body: jsonBody(payload) }),
  patch: <T>(path: string, payload: unknown) =>
    request<T>(path, { method: 'PATCH', body: jsonBody(payload) }),
  delete: <T = void>(path: string) => request<T>(path, { method: 'DELETE' }),
  baseUrl: BASE_URL,
};
