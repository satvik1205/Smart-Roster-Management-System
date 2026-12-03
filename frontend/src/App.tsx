import { lazy, Suspense } from 'react';
import { Navigate, Route, Routes } from 'react-router-dom';
import { ProtectedRoute } from './components/ProtectedRoute';
import { ServerWakeToast } from './components/ServerWakeToast';
import { useAuth } from './context/AuthContext';
import { AppLayout } from './layouts/AppLayout';

const LoginPage = lazy(() =>
  import('./pages/LoginPage').then((module) => ({ default: module.LoginPage })),
);
const EmployeesPage = lazy(() =>
  import('./pages/EmployeesPage').then((module) => ({ default: module.EmployeesPage })),
);
const EmployeeDetailPage = lazy(() =>
  import('./pages/EmployeeDetailPage').then((module) => ({ default: module.EmployeeDetailPage })),
);
const BrandsPage = lazy(() =>
  import('./pages/BrandsPage').then((module) => ({ default: module.BrandsPage })),
);
const BrandDetailPage = lazy(() =>
  import('./pages/BrandDetailPage').then((module) => ({ default: module.BrandDetailPage })),
);
const ProcessesPage = lazy(() =>
  import('./pages/ProcessesPage').then((module) => ({ default: module.ProcessesPage })),
);
const PodsPage = lazy(() =>
  import('./pages/PodsPage').then((module) => ({ default: module.PodsPage })),
);
const HolidaysPage = lazy(() =>
  import('./pages/HolidaysPage').then((module) => ({ default: module.HolidaysPage })),
);
const CompanyRosterPage = lazy(() =>
  import('./pages/CompanyRosterPage').then((module) => ({
    default: module.CompanyRosterPage,
  })),
);
const RosterGeneratePage = lazy(() =>
  import('./pages/RosterGeneratePage').then((module) => ({
    default: module.RosterGeneratePage,
  })),
);
const BrandCoveragePage = lazy(() =>
  import('./pages/BrandCoveragePage').then((module) => ({
    default: module.BrandCoveragePage,
  })),
);
const PodRosterViewPage = lazy(() =>
  import('./pages/PodRosterViewPage').then((module) => ({
    default: module.PodRosterViewPage,
  })),
);
const BrandRosterViewPage = lazy(() =>
  import('./pages/BrandRosterViewPage').then((module) => ({
    default: module.BrandRosterViewPage,
  })),
);
const ProcessRosterViewPage = lazy(() =>
  import('./pages/ProcessRosterViewPage').then((module) => ({
    default: module.ProcessRosterViewPage,
  })),
);
const EmployeeSelfViewPage = lazy(() =>
  import('./pages/EmployeeSelfViewPage').then((module) => ({
    default: module.EmployeeSelfViewPage,
  })),
);

function HomeRedirect() {
  const { user } = useAuth();
  if (user?.role === 'EMPLOYEE' && user.employeeId) {
    return <Navigate to={`/employees/${user.employeeId}`} replace />;
  }
  return <Navigate to="/employees" replace />;
}

function RouteSkeleton() {
  return (
    <div
      role="status"
      aria-live="polite"
      aria-label="Loading page"
      className="mx-auto max-w-6xl px-4 py-10 md:px-8"
    >
      <div className="h-3 w-40 animate-pulse bg-line/70" />
      <div className="mt-4 h-8 w-72 max-w-full animate-pulse bg-line" />
      <div className="mt-3 h-4 w-full max-w-xl animate-pulse bg-line/60" />
      <div className="mt-8 grid gap-3 sm:grid-cols-3">
        <div className="h-20 animate-pulse border border-line bg-paper-card" />
        <div className="h-20 animate-pulse border border-line bg-paper-card" />
        <div className="h-20 animate-pulse border border-line bg-paper-card" />
      </div>
      <div className="mt-6 h-72 animate-pulse border border-line bg-paper-card" />
      <span className="sr-only">Loading page</span>
    </div>
  );
}

export function App() {
  return (
    <>
      <Suspense fallback={<RouteSkeleton />}>
        <Routes>
          <Route path="/login" element={<LoginPage />} />
          <Route element={<ProtectedRoute />}>
            <Route element={<AppLayout />}>
              <Route index element={<HomeRedirect />} />
              <Route path="employees" element={<EmployeesPage />} />
              <Route path="employees/:id" element={<EmployeeDetailPage />} />
              <Route path="brands" element={<BrandsPage />} />
              <Route path="brands/:id" element={<BrandDetailPage />} />
              <Route path="processes" element={<ProcessesPage />} />
              <Route path="pods" element={<PodsPage />} />
              <Route path="holidays" element={<HolidaysPage />} />
              <Route path="roster" element={<CompanyRosterPage />} />
              <Route path="roster/generate" element={<RosterGeneratePage />} />
              <Route path="roster/coverage" element={<BrandCoveragePage />} />
              <Route path="roster/pods" element={<PodRosterViewPage />} />
              <Route path="roster/pods/:podId" element={<PodRosterViewPage />} />
              <Route path="roster/brands" element={<BrandRosterViewPage />} />
              <Route path="roster/brands/:brandId" element={<BrandRosterViewPage />} />
              <Route path="roster/processes" element={<ProcessRosterViewPage />} />
              <Route path="roster/processes/:processId" element={<ProcessRosterViewPage />} />
              <Route path="roster/me" element={<EmployeeSelfViewPage />} />
            </Route>
          </Route>
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </Suspense>
      <ServerWakeToast />
    </>
  );
}
