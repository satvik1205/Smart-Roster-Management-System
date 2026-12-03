import { useState, type FormEvent } from 'react';
import { Navigate, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { FieldError, Notice } from '../components/ui';
import { isBlank, isValidEmail, serverFieldErrors, type FieldErrors } from '../lib/validation';

const demoAccounts = [
  { label: 'Admin', email: 'admin@datastraw.test', password: 'Admin@123' },
  { label: 'Pod lead', email: 'lead1@datastraw.test', password: 'Lead@123' },
  { label: 'Employee', email: 'emp1@datastraw.test', password: 'Emp@123' },
];

export function LoginPage() {
  const { user, loading, login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<unknown>(null);
  const [showPassword, setShowPassword] = useState(false);
  const [fieldErrors, setFieldErrors] = useState<FieldErrors>({});

  if (!loading && user) {
    const home =
      user.role === 'EMPLOYEE' && user.employeeId ? `/employees/${user.employeeId}` : '/employees';
    return <Navigate to={home} replace />;
  }

  const from = (location.state as { from?: string } | null)?.from;

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (submitting) {
      return;
    }
    const errors: FieldErrors = {};
    const trimmedEmail = email.trim();
    if (isBlank(trimmedEmail)) {
      errors.email = 'Email is required';
    } else if (!isValidEmail(trimmedEmail)) {
      errors.email = 'Enter a valid email address';
    }
    if (isBlank(password)) {
      errors.password = 'Password is required';
    }
    setFieldErrors(errors);
    if (Object.keys(errors).length > 0) {
      return;
    }
    setSubmitting(true);
    setError(null);
    try {
      const signedIn = await login(trimmedEmail, password);
      const fallback =
        signedIn.role === 'EMPLOYEE' && signedIn.employeeId
          ? `/employees/${signedIn.employeeId}`
          : '/employees';
      navigate(from ?? fallback, { replace: true });
    } catch (loginError) {
      setError(loginError);
      setFieldErrors((current) => ({
        ...current,
        ...serverFieldErrors(loginError, ['email', 'password']),
      }));
    } finally {
      setSubmitting(false);
    }
  }

  function useDemoAccount(account: (typeof demoAccounts)[number]) {
    setEmail(account.email);
    setPassword(account.password);
    setError(null);
  }

  return (
    <div className="min-h-screen bg-paper lg:grid lg:grid-cols-[1.08fr_0.92fr]">
      <section className="relative flex min-h-[42vh] flex-col justify-between overflow-hidden bg-ink px-7 py-8 text-paper lg:min-h-screen lg:px-14 lg:py-11">
        <div className="hairline-grid absolute inset-0 opacity-[0.14]" aria-hidden="true" />
        <div className="relative">
          <div className="flex items-center gap-3">
            <span className="flex h-10 w-10 items-center justify-center border border-teal">
              <span className="grid grid-cols-3 gap-0.5" aria-hidden="true">
                <span className="h-1.5 w-1.5 bg-teal" />
                <span className="h-1.5 w-1.5 bg-paper/25" />
                <span className="h-1.5 w-1.5 bg-teal" />
                <span className="h-1.5 w-1.5 bg-paper/25" />
                <span className="h-1.5 w-1.5 bg-teal" />
                <span className="h-1.5 w-1.5 bg-paper/25" />
                <span className="h-1.5 w-1.5 bg-teal" />
                <span className="h-1.5 w-1.5 bg-paper/25" />
                <span className="h-1.5 w-1.5 bg-teal" />
              </span>
            </span>
            <div>
              <p className="font-sans text-base font-semibold tracking-tight">Datastraw</p>
              <p className="font-mono text-[9px] uppercase tracking-[0.26em] text-paper/40">
                Smart Roster
              </p>
            </div>
          </div>

          <div className="mt-14 max-w-xl lg:mt-24">
            <p className="font-mono text-[10px] uppercase tracking-[0.26em] text-teal">
              Operations desk / Phase 01
            </p>
            <h1 className="mt-5 font-sans text-4xl font-semibold leading-[1.02] tracking-tightest text-paper sm:text-5xl lg:text-[4.15rem]">
              A roster that
              <br />
              knows its people.
            </h1>
            <p className="mt-6 max-w-md text-sm leading-6 text-paper/55">
              One source of truth for pods, brands, processes and assignments. Access is scoped to
              the person, not the page.
            </p>
          </div>
        </div>

        <div className="relative mt-10 grid max-w-lg grid-cols-3 border-t border-white/15 pt-5">
          {[
            ['30', 'Employees'],
            ['08', 'Brands'],
            ['05', 'Pods'],
          ].map(([value, label]) => (
            <div key={label} className="border-r border-white/10 pr-4 last:border-r-0 last:pl-4">
              <p className="font-mono text-xl text-paper">{value}</p>
              <p className="mt-1 font-mono text-[9px] uppercase tracking-[0.18em] text-paper/35">
                {label}
              </p>
            </div>
          ))}
        </div>
      </section>

      <section className="flex items-center justify-center px-6 py-12 lg:px-16">
        <div className="w-full max-w-md">
          <div className="flex items-center justify-between border-b border-line pb-3">
            <p className="font-mono text-[10px] uppercase tracking-[0.22em] text-ink-muted">
              Authentication
            </p>
            <p className="font-mono text-[10px] uppercase tracking-[0.22em] text-ink-muted">01 / 04</p>
          </div>

          <h2 className="mt-8 font-sans text-2xl font-semibold tracking-tight text-ink">
            Sign in to the roster
          </h2>
          <p className="mt-2 text-sm text-ink-muted">
            Use the credentials issued for your role. Sessions expire automatically.
          </p>

          <form className="mt-8 space-y-5" onSubmit={handleSubmit} noValidate>
            <Notice error={error} />

            <div>
              <label className="label" htmlFor="email">
                Work email
              </label>
              <input
                id="email"
                name="email"
                type="email"
                autoComplete="username"
                required
                className="input"
                placeholder="name@datastraw.test"
                value={email}
                onChange={(event) => setEmail(event.target.value)}
                aria-invalid={fieldErrors.email ? true : undefined}
                aria-describedby={fieldErrors.email ? 'email-error' : undefined}
              />
              <div id="email-error"><FieldError message={fieldErrors.email} /></div>
            </div>

            <div>
              <div className="flex items-center justify-between">
                <label className="label" htmlFor="password">
                  Password
                </label>
                <button
                  type="button"
                  className="mb-1.5 font-mono text-[9px] uppercase tracking-[0.16em] text-ink-muted underline decoration-line underline-offset-4 hover:text-teal"
                  onClick={() => setShowPassword((shown) => !shown)}
                  aria-pressed={showPassword}
                >
                  {showPassword ? 'Hide' : 'Show'}
                </button>
              </div>
              <input
                id="password"
                name="password"
                type={showPassword ? 'text' : 'password'}
                autoComplete="current-password"
                required
                className="input"
                placeholder="Enter password"
                value={password}
                onChange={(event) => setPassword(event.target.value)}
                aria-invalid={fieldErrors.password ? true : undefined}
                aria-describedby={fieldErrors.password ? 'password-error' : undefined}
              />
              <div id="password-error"><FieldError message={fieldErrors.password} /></div>
            </div>

            <button type="submit" className="btn-primary w-full" disabled={submitting}>
              {submitting ? 'Verifying' : 'Enter workspace'}
            </button>
          </form>

          <div className="mt-9 border-t border-line pt-5">
            <p className="font-mono text-[9px] uppercase tracking-[0.18em] text-ink-muted">
              Demo sign-ins
            </p>
            <div className="mt-3 flex flex-wrap gap-2">
              {demoAccounts.map((account) => (
                <button
                  key={account.label}
                  type="button"
                  onClick={() => useDemoAccount(account)}
                  className="border border-line bg-paper-card px-3 py-2 font-mono text-[10px] uppercase tracking-[0.14em] text-ink-soft transition-colors hover:border-teal hover:text-teal-deep"
                >
                  {account.label}
                </button>
              ))}
            </div>
            <p className="mt-3 text-xs leading-5 text-ink-muted">
              Demo buttons fill the form only. Credentials never leave this browser until submit.
            </p>
          </div>
        </div>
      </section>
    </div>
  );
}
