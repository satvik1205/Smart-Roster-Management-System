import { useState } from 'react';
import { NavLink, Outlet, useLocation } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { useTheme } from '../context/ThemeContext';
import type { Role } from '../types';

interface NavItem {
  to: string;
  label: string;
  index: string;
  roles: Role[];
}

const roleLabel: Record<Role, string> = {
  ADMIN: 'Administrator',
  POD_LEAD: 'Pod lead',
  EMPLOYEE: 'Employee',
};

function initials(email: string): string {
  const local = email.split('@')[0];
  return local.slice(0, 2).toUpperCase();
}

export function AppLayout() {
  const { user, logout } = useAuth();
  const { theme, toggleTheme } = useTheme();
  const location = useLocation();
  const [mobileOpen, setMobileOpen] = useState(false);

  if (!user) {
    return null;
  }

  const navItems: NavItem[] = [
    {
      to: user.role === 'EMPLOYEE' && user.employeeId ? `/employees/${user.employeeId}` : '/employees',
      label: user.role === 'EMPLOYEE' ? 'My profile' : 'Employees',
      index: '01',
      roles: ['ADMIN', 'POD_LEAD', 'EMPLOYEE'],
    },
    { to: '/brands', label: 'Brands', index: '02', roles: ['ADMIN', 'POD_LEAD', 'EMPLOYEE'] },
    { to: '/processes', label: 'Processes', index: '03', roles: ['ADMIN', 'POD_LEAD', 'EMPLOYEE'] },
    { to: '/pods', label: 'Pods', index: '04', roles: ['ADMIN', 'POD_LEAD', 'EMPLOYEE'] },
    { to: '/holidays', label: 'Holidays', index: '05', roles: ['ADMIN', 'POD_LEAD', 'EMPLOYEE'] },
    { to: '/roster', label: 'Company roster', index: '06', roles: ['ADMIN', 'POD_LEAD', 'EMPLOYEE'] },
    { to: '/roster/generate', label: 'Generate', index: '07', roles: ['ADMIN', 'POD_LEAD', 'EMPLOYEE'] },
    { to: '/roster/coverage', label: 'Coverage', index: '08', roles: ['ADMIN', 'POD_LEAD', 'EMPLOYEE'] },
    { to: '/roster/pods', label: 'Pod view', index: '09', roles: ['ADMIN', 'POD_LEAD', 'EMPLOYEE'] },
    { to: '/roster/brands', label: 'Brand view', index: '10', roles: ['ADMIN', 'POD_LEAD', 'EMPLOYEE'] },
    { to: '/roster/processes', label: 'Process view', index: '11', roles: ['ADMIN', 'POD_LEAD', 'EMPLOYEE'] },
    { to: '/roster/me', label: 'My week', index: '12', roles: ['ADMIN', 'POD_LEAD', 'EMPLOYEE'] },
  ];

  const visibleItems = navItems.filter((item) => item.roles.includes(user.role));
  const sectionLabel = location.pathname.startsWith('/roster')
    ? 'Roster planning'
    : location.pathname.startsWith('/brands')
      ? 'Brand registry'
      : location.pathname.startsWith('/processes')
        ? 'Process catalogue'
        : location.pathname.startsWith('/pods')
          ? 'Pod directory'
          : location.pathname.startsWith('/holidays')
            ? 'Calendar register'
            : 'People ledger';

  const isActive = (item: NavItem) => {
    if (item.to === '/employees' || item.to === '/roster') {
      return location.pathname === item.to;
    }
    return location.pathname.startsWith(item.to);
  };

  return (
    <div className="min-h-screen bg-paper dark:bg-zinc-950">
      <aside className="fixed inset-y-0 left-0 z-40 hidden w-64 flex-col bg-ink text-paper dark:bg-zinc-950 md:flex">
        <div className="border-b border-white/10 px-6 py-6">
          <div className="flex items-center gap-3">
            <BrandMark />
            <div>
              <p className="font-sans text-sm font-semibold tracking-tight text-paper">Datastraw</p>
              <p className="font-mono text-[9px] uppercase tracking-[0.24em] text-paper/40">
                Roster control
              </p>
            </div>
          </div>
        </div>

        <nav className="flex-1 py-4" aria-label="Primary navigation">
          <p className="px-6 pb-3 font-mono text-[9px] uppercase tracking-[0.24em] text-paper/30">
            Workspace
          </p>
          {visibleItems.map((item) => (
            <NavLink
              key={item.to}
              to={item.to}
              onClick={() => setMobileOpen(false)}
              className={`side-link ${isActive(item) ? 'side-link-active' : ''}`}
              aria-current={isActive(item) ? 'page' : undefined}
            >
              <span className="flex items-center gap-3">
                <span className="text-[9px] tracking-[0.2em] text-paper/30">{item.index}</span>
                {item.label}
              </span>
              <span aria-hidden="true" className="text-paper/20">
                /
              </span>
            </NavLink>
          ))}
        </nav>

        <div className="border-t border-white/10 px-6 py-5">
          <div className="flex items-center gap-3">
            <span className="flex h-8 w-8 items-center justify-center border border-white/15 font-mono text-[10px] text-paper/70">
              {initials(user.email)}
            </span>
            <div className="min-w-0">
              <p className="truncate font-sans text-xs font-medium text-paper/90">{user.email}</p>
              <p className="font-mono text-[9px] uppercase tracking-[0.18em] text-teal">
                {roleLabel[user.role]}
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={() => void logout()}
            className="mt-4 w-full border border-white/15 px-3 py-2 font-mono text-[10px] uppercase tracking-[0.18em] text-paper/60 transition-colors hover:border-teal hover:text-paper"
          >
            Logout
          </button>
        </div>
      </aside>

      <div className="md:pl-64">
        <header className="sticky top-0 z-30 border-b border-line bg-paper/95 backdrop-blur dark:border-zinc-800 dark:bg-zinc-950/95">
          <div className="flex h-16 items-center justify-between gap-4 px-5 md:px-8">
            <div className="flex items-center gap-3">
              <button
                type="button"
                className="border border-line px-2 py-1 font-mono text-[10px] uppercase tracking-[0.16em] text-ink-muted md:hidden"
                onClick={() => setMobileOpen((open) => !open)}
                aria-expanded={mobileOpen}
                aria-controls="mobile-navigation"
              >
                Menu
              </button>
              <div>
                <p className="font-mono text-[9px] uppercase tracking-[0.22em] text-ink-muted">
                  {sectionLabel}
                </p>
                <p className="font-sans text-sm font-medium tracking-tight text-ink">
                  Roster operations
                </p>
              </div>
            </div>

            <div className="flex items-center gap-4">
              <button
                type="button"
                onClick={toggleTheme}
                aria-label={theme === 'dark' ? 'Switch to light theme' : 'Switch to dark theme'}
                aria-pressed={theme === 'dark'}
                title={theme === 'dark' ? 'Switch to light theme' : 'Switch to dark theme'}
                className="flex h-9 w-9 items-center justify-center border border-line text-ink-muted transition-colors hover:border-teal hover:text-teal-deep dark:border-zinc-700 dark:text-zinc-400 dark:hover:border-teal dark:hover:text-teal"
              >
                {theme === 'dark' ? <SunIcon /> : <MoonIcon />}
              </button>
              <button
                type="button"
                onClick={() => void logout()}
                className="flex h-9 items-center border border-line px-2.5 font-mono text-[9px] uppercase tracking-[0.16em] text-ink-muted transition-colors hover:border-rust hover:text-rust dark:border-zinc-700 dark:text-zinc-400 dark:hover:border-rust dark:hover:text-rust sm:px-3 sm:text-[10px]"
              >
                Logout
              </button>
              <span className="hidden font-mono text-[10px] uppercase tracking-[0.16em] text-ink-muted sm:inline">
                {new Intl.DateTimeFormat('en-GB', {
                  day: '2-digit',
                  month: 'short',
                  year: 'numeric',
                }).format(new Date())}
              </span>
              <div className="flex items-center gap-2 border-l border-line pl-4">
                <span className="status-dot bg-teal" />
                <span className="hidden font-mono text-[10px] uppercase tracking-[0.14em] text-ink-muted sm:inline">
                  {roleLabel[user.role]}
                </span>
              </div>
            </div>
          </div>

          {mobileOpen && (
            <nav
              id="mobile-navigation"
              aria-label="Mobile navigation"
              className="border-t border-line bg-ink px-4 py-3 dark:border-zinc-800 dark:bg-zinc-950 md:hidden"
            >
              {visibleItems.map((item) => (
                <NavLink
                  key={item.to}
                  to={item.to}
                  onClick={() => setMobileOpen(false)}
                  className={({ isActive: active }) =>
                    `flex items-center justify-between px-3 py-2.5 font-mono text-[11px] uppercase tracking-[0.16em] ${
                      active ? 'bg-white/10 text-paper' : 'text-paper/60'
                    }`
                  }
                >
                  <span>
                    <span className="mr-3 text-[9px] text-paper/30">{item.index}</span>
                    {item.label}
                  </span>
                </NavLink>
              ))}
              <button
                type="button"
                onClick={() => void logout()}
                className="mt-2 w-full border border-white/15 px-3 py-2 font-mono text-[10px] uppercase tracking-[0.18em] text-paper/60"
              >
                Logout
              </button>
            </nav>
          )}
        </header>

        <main className="px-5 py-7 md:px-8 md:py-9">
          <Outlet />
        </main>

        <footer className="border-t border-line px-5 py-4 dark:border-zinc-800 md:px-8">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <p className="font-mono text-[9px] uppercase tracking-[0.18em] text-ink-muted">
              Datastraw / Smart Roster / Phase 5
            </p>
            <p className="font-mono text-[9px] uppercase tracking-[0.18em] text-ink-muted">
              Live views, manual edits & change handling
            </p>
          </div>
        </footer>
      </div>
    </div>
  );
}

function SunIcon() {
  return (
    <svg
      width="16"
      height="16"
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.7"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
    >
      <circle cx="12" cy="12" r="4" />
      <path d="M12 2v2M12 20v2M4.93 4.93l1.41 1.41M17.66 17.66l1.41 1.41M2 12h2M20 12h2M4.93 19.07l1.41-1.41M17.66 6.34l1.41-1.41" />
    </svg>
  );
}

function MoonIcon() {
  return (
    <svg
      width="16"
      height="16"
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.7"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
    >
      <path d="M21 12.79A9 9 0 1 1 11.21 3 7 7 0 0 0 21 12.79Z" />
    </svg>
  );
}

function BrandMark() {
  return (
    <svg width="30" height="30" viewBox="0 0 30 30" role="img" aria-label="Datastraw roster mark">
      <rect x="0.5" y="0.5" width="29" height="29" fill="none" stroke="#0f766e" />
      <rect x="6" y="6" width="5" height="5" fill="#0f766e" />
      <rect x="13" y="6" width="5" height="5" fill="#f7f6f1" opacity="0.3" />
      <rect x="20" y="6" width="5" height="5" fill="#0f766e" />
      <rect x="6" y="13" width="5" height="5" fill="#f7f6f1" opacity="0.3" />
      <rect x="13" y="13" width="5" height="5" fill="#0f766e" />
      <rect x="20" y="13" width="5" height="5" fill="#f7f6f1" opacity="0.3" />
      <rect x="6" y="20" width="5" height="5" fill="#0f766e" />
      <rect x="13" y="20" width="5" height="5" fill="#f7f6f1" opacity="0.3" />
      <rect x="20" y="20" width="5" height="5" fill="#0f766e" />
    </svg>
  );
}
