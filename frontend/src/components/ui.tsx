import { useEffect, type ReactNode } from 'react';
import { ApiError } from '../api/apiClient';

export function PageHeader({
  eyebrow,
  title,
  description,
  actions,
  meta,
}: {
  eyebrow: string;
  title: string;
  description?: string;
  actions?: ReactNode;
  meta?: ReactNode;
}) {
  return (
    <header className="mb-7 border-b border-line pb-6">
      <div className="flex flex-wrap items-start justify-between gap-5">
        <div className="max-w-2xl">
          <p className="eyebrow">{eyebrow}</p>
          <h1 className="mt-2 font-sans text-3xl font-semibold tracking-tightest text-ink md:text-[2.35rem]">
            {title}
          </h1>
          {description && (
            <p className="mt-2 max-w-xl text-sm leading-6 text-ink-muted">{description}</p>
          )}
        </div>
        {actions && <div className="flex flex-wrap items-center gap-2">{actions}</div>}
      </div>
      {meta && <div className="mt-5">{meta}</div>}
    </header>
  );
}

export function FieldError({ message }: { message?: string | null }) {
  if (!message) {
    return null;
  }
  return (
    <p role="alert" className="mt-1 text-xs leading-4 text-rust">
      {message}
    </p>
  );
}

export function Notice({ error, message }: { error?: unknown; message?: string | null }) {
  if (!error && !message) {
    return null;
  }
  const apiError = error instanceof ApiError ? error : null;
  const text = message ?? apiError?.message ?? (error instanceof Error ? error.message : null);

  return (
    <div
      role={error ? 'alert' : 'status'}
      className={`mb-5 border px-4 py-3 text-sm ${
        error ? 'border-rust/30 bg-rust-soft text-rust' : 'border-teal/30 bg-teal-soft text-teal-deep'
      }`}
    >
      <div className="flex items-start gap-2">
        <span className="mt-1.5 status-dot flex-none bg-current" aria-hidden="true" />
        <div>
          <p className="font-medium">{text}</p>
          {apiError?.code && (
            <p className="mt-1 font-mono text-[10px] uppercase tracking-[0.16em] opacity-70">
              {apiError.code}
            </p>
          )}
          {apiError?.fieldErrors && (
            <ul className="mt-2 space-y-1 font-mono text-[10px] uppercase tracking-[0.08em]">
              {Object.entries(apiError.fieldErrors).map(([field, fieldMessage]) => (
                <li key={field}>
                  {field}: {fieldMessage}
                </li>
              ))}
            </ul>
          )}
        </div>
      </div>
    </div>
  );
}

export function Modal({
  title,
  eyebrow,
  onClose,
  children,
  footer,
}: {
  title: string;
  eyebrow: string;
  onClose: () => void;
  children: ReactNode;
  footer?: ReactNode;
}) {
  useEffect(() => {
    const handleKey = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        onClose();
      }
    };
    window.addEventListener('keydown', handleKey);
    return () => window.removeEventListener('keydown', handleKey);
  }, [onClose]);

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4">
      <button
        type="button"
        aria-label="Close dialog"
        className="absolute inset-0 bg-ink/50"
        onClick={onClose}
      />
      <div
        role="dialog"
        aria-modal="true"
        aria-labelledby="dialog-title"
        className="relative z-10 max-h-[90vh] w-full max-w-xl overflow-y-auto border border-line bg-paper-card shadow-panel animate-rise"
      >
        <div className="flex items-start justify-between gap-4 border-b border-line px-6 py-5">
          <div>
            <p className="eyebrow">{eyebrow}</p>
            <h2 id="dialog-title" className="mt-1 font-sans text-xl font-semibold tracking-tight">
              {title}
            </h2>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="border border-line px-2 py-1 font-mono text-[10px] uppercase tracking-[0.14em] text-ink-muted hover:border-ink hover:text-ink"
          >
            Close
          </button>
        </div>
        <div className="px-6 py-5">{children}</div>
        {footer && <div className="border-t border-line bg-paper/60 px-6 py-4">{footer}</div>}
      </div>
    </div>
  );
}

export function EmptyState({ title, body }: { title: string; body: string }) {
  return (
    <div className="border border-dashed border-line bg-paper/60 px-6 py-12 text-center">
      <p className="font-sans text-sm font-medium text-ink">{title}</p>
      <p className="mx-auto mt-1 max-w-md text-sm text-ink-muted">{body}</p>
    </div>
  );
}

export function LoadingBlock({ label = 'Loading records' }: { label?: string }) {
  return (
    <div className="flex items-center gap-3 border border-line bg-paper-card px-5 py-8">
      <span className="status-dot animate-pulse bg-teal" />
      <span className="font-mono text-[10px] uppercase tracking-[0.18em] text-ink-muted">{label}</span>
    </div>
  );
}

export function StatusTag({ active }: { active: boolean }) {
  return (
    <span className="inline-flex items-center gap-1.5 font-mono text-[10px] uppercase tracking-[0.12em]">
      <span className={`status-dot ${active ? 'bg-teal' : 'bg-ink-muted/50'}`} />
      <span className={active ? 'text-teal-deep' : 'text-ink-muted'}>{active ? 'Active' : 'Inactive'}</span>
    </span>
  );
}
