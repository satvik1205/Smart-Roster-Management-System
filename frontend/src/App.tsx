import { Navigate, Route, Routes } from 'react-router-dom';
import { ProtectedRoute } from './components/ProtectedRoute';
import { useAuth } from './context/AuthContext';
import { AppLayout } from './layouts/AppLayout';
import { BrandCoveragePage } from './pages/BrandCoveragePage';
import { BrandDetailPage } from './pages/BrandDetailPage';
import { BrandRosterViewPage } from './pages/BrandRosterViewPage';
import { BrandsPage } from './pages/BrandsPage';
import { CompanyRosterPage } from './pages/CompanyRosterPage';
import { EmployeeDetailPage } from './pages/EmployeeDetailPage';
import { EmployeeSelfViewPage } from './pages/EmployeeSelfViewPage';
import { EmployeesPage } from './pages/EmployeesPage';
import { HolidaysPage } from './pages/HolidaysPage';
import { LoginPage } from './pages/LoginPage';
import { PodRosterViewPage } from './pages/PodRosterViewPage';
import { PodsPage } from './pages/PodsPage';
import { ProcessesPage } from './pages/ProcessesPage';
import { ProcessRosterViewPage } from './pages/ProcessRosterViewPage';
import { RosterGeneratePage } from './pages/RosterGeneratePage';

function HomeRedirect() {
  const { user } = useAuth();
  if (user?.role === 'EMPLOYEE' && user.employeeId) {
    return <Navigate to={`/employees/${user.employeeId}`} replace />;
  }
  return <Navigate to="/employees" replace />;
}

export function App() {
  return (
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
  );
}
