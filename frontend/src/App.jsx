import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import ProtectedRoute from './components/ProtectedRoute.jsx';
import { AuthProvider, useAuth } from './context/AuthContext.jsx';
import AppLayout from './layouts/AppLayout.jsx';
import AdminAnalyticsPage from './pages/admin/AdminAnalyticsPage.jsx';
import AdminAuditPage from './pages/admin/AdminAuditPage.jsx';
import AdminDepartmentsPage from './pages/admin/AdminDepartmentsPage.jsx';
import AdminDoctorsPage from './pages/admin/AdminDoctorsPage.jsx';
import AdminHospitalsPage from './pages/admin/AdminHospitalsPage.jsx';
import AdminUsersPage from './pages/admin/AdminUsersPage.jsx';
import DoctorAppointmentsPage from './pages/doctor/DoctorAppointmentsPage.jsx';
import DoctorQueuePage from './pages/doctor/DoctorQueuePage.jsx';
import DoctorServiceOrdersPage from './pages/doctor/DoctorServiceOrdersPage.jsx';
import ForbiddenPage from './pages/ForbiddenPage.jsx';
import KioskPage from './pages/KioskPage.jsx';
import LandingPage from './pages/LandingPage.jsx';
import LoginPage from './pages/LoginPage.jsx';
import NotFoundPage from './pages/NotFoundPage.jsx';
import NotificationsPage from './pages/NotificationsPage.jsx';
import FindCarePage from './pages/patient/FindCarePage.jsx';
import PatientAppointmentsPage from './pages/patient/PatientAppointmentsPage.jsx';
import PatientDashboardPage from './pages/patient/PatientDashboardPage.jsx';
import PatientProfilePage from './pages/patient/PatientProfilePage.jsx';
import PatientServiceTokensPage from './pages/patient/PatientServiceTokensPage.jsx';
import PatientTokensPage from './pages/patient/PatientTokensPage.jsx';
import PortalPlaceholderPage from './pages/PortalPlaceholderPage.jsx';
import QueueDisplayPage from './pages/QueueDisplayPage.jsx';
import ReceptionAppointmentsPage from './pages/reception/ReceptionAppointmentsPage.jsx';
import ReceptionCheckInPage from './pages/reception/ReceptionCheckInPage.jsx';
import ReceptionQueuePage from './pages/reception/ReceptionQueuePage.jsx';
import RegisterPage from './pages/RegisterPage.jsx';
import ServiceQueueConsolePage from './pages/services/ServiceQueueConsolePage.jsx';
import ServiceQueueDisplayPage from './pages/ServiceQueueDisplayPage.jsx';
import { roleHome } from './utils/roleHome.js';

function DashboardRedirect() {
  const { isAuthenticated, user } = useAuth();
  if (!isAuthenticated) {
    return <Navigate to="/login" replace />;
  }
  return <Navigate to={roleHome(user.role)} replace />;
}

export default function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <Routes>
          <Route path="/" element={<LandingPage />} />
          <Route path="/login" element={<LoginPage />} />
          <Route path="/register" element={<RegisterPage />} />
          <Route path="/forbidden" element={<ForbiddenPage />} />
          <Route path="/kiosk" element={<KioskPage />} />
          <Route path="/queue-display" element={<QueueDisplayPage />} />
          <Route path="/service-display" element={<ServiceQueueDisplayPage />} />
          <Route path="/dashboard" element={<DashboardRedirect />} />

          <Route
            element={(
              <ProtectedRoute>
                <AppLayout />
              </ProtectedRoute>
            )}
          >
            <Route
              path="/patient"
              element={(
                <ProtectedRoute roles={['PATIENT']}>
                  <PatientDashboardPage />
                </ProtectedRoute>
              )}
            />
            <Route
              path="/patient/find-care"
              element={(
                <ProtectedRoute roles={['PATIENT']}>
                  <FindCarePage />
                </ProtectedRoute>
              )}
            />
            <Route
              path="/patient/appointments"
              element={(
                <ProtectedRoute roles={['PATIENT']}>
                  <PatientAppointmentsPage />
                </ProtectedRoute>
              )}
            />
            <Route
              path="/patient/tokens"
              element={(
                <ProtectedRoute roles={['PATIENT']}>
                  <PatientTokensPage />
                </ProtectedRoute>
              )}
            />
            <Route
              path="/patient/service-tokens"
              element={(
                <ProtectedRoute roles={['PATIENT']}>
                  <PatientServiceTokensPage />
                </ProtectedRoute>
              )}
            />
            <Route
              path="/patient/profile"
              element={(
                <ProtectedRoute roles={['PATIENT']}>
                  <PatientProfilePage />
                </ProtectedRoute>
              )}
            />
            <Route
              path="/admin/users"
              element={(
                <ProtectedRoute roles={['ADMIN']}>
                  <AdminUsersPage />
                </ProtectedRoute>
              )}
            />
            <Route
              path="/admin/hospitals"
              element={(
                <ProtectedRoute roles={['ADMIN']}>
                  <AdminHospitalsPage />
                </ProtectedRoute>
              )}
            />
            <Route
              path="/admin/departments"
              element={(
                <ProtectedRoute roles={['ADMIN']}>
                  <AdminDepartmentsPage />
                </ProtectedRoute>
              )}
            />
            <Route
              path="/admin/doctors"
              element={(
                <ProtectedRoute roles={['ADMIN']}>
                  <AdminDoctorsPage />
                </ProtectedRoute>
              )}
            />
            <Route
              path="/admin/audit-logs"
              element={(
                <ProtectedRoute roles={['ADMIN']}>
                  <AdminAuditPage />
                </ProtectedRoute>
              )}
            />
            <Route
              path="/admin/analytics"
              element={(
                <ProtectedRoute roles={['ADMIN']}>
                  <AdminAnalyticsPage />
                </ProtectedRoute>
              )}
            />
            <Route
              path="/doctor/appointments"
              element={(
                <ProtectedRoute roles={['DOCTOR']}>
                  <DoctorAppointmentsPage />
                </ProtectedRoute>
              )}
            />
            <Route
              path="/doctor/queue"
              element={(
                <ProtectedRoute roles={['DOCTOR']}>
                  <DoctorQueuePage />
                </ProtectedRoute>
              )}
            />
            <Route
              path="/doctor/service-orders"
              element={(
                <ProtectedRoute roles={['DOCTOR']}>
                  <DoctorServiceOrdersPage />
                </ProtectedRoute>
              )}
            />
            <Route
              path="/reception/appointments"
              element={(
                <ProtectedRoute roles={['RECEPTIONIST']}>
                  <ReceptionAppointmentsPage />
                </ProtectedRoute>
              )}
            />
            <Route
              path="/reception/check-in"
              element={(
                <ProtectedRoute roles={['RECEPTIONIST']}>
                  <ReceptionCheckInPage />
                </ProtectedRoute>
              )}
            />
            <Route
              path="/reception/queue"
              element={(
                <ProtectedRoute roles={['RECEPTIONIST']}>
                  <ReceptionQueuePage />
                </ProtectedRoute>
              )}
            />
            <Route
              path="/lab/queue"
              element={(
                <ProtectedRoute roles={['LAB_STAFF']}>
                  <ServiceQueueConsolePage key="lab" serviceType="LABORATORY" />
                </ProtectedRoute>
              )}
            />
            <Route
              path="/pharmacy/queue"
              element={(
                <ProtectedRoute roles={['PHARMACY_STAFF']}>
                  <ServiceQueueConsolePage key="pharmacy" serviceType="PHARMACY" />
                </ProtectedRoute>
              )}
            />
            <Route path="/notifications" element={<NotificationsPage />} />
            <Route path="/portal" element={<PortalPlaceholderPage />} />
          </Route>

          <Route path="*" element={<NotFoundPage />} />
        </Routes>
      </BrowserRouter>
    </AuthProvider>
  );
}
