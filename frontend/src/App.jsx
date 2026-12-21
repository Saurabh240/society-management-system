import { Routes, Route, Navigate } from "react-router-dom";
import { ToastContainer } from "react-toastify";
import "react-toastify/dist/ReactToastify.css";
import LoginPage from "./platform/auth/LoginPage";
import SignUpPage from "./platform/auth/SignUpPage";
import ResetPasswordPage from "./platform/auth/ResetPasswordPage";
import ProtectedRoute from "./platform/routing/ProtectedRoute";
import DashboardRoot from "./platform/dashboard/DashboardRoot";
import DashboardHome from "./platform/dashboard/DashboardHome";
import TenantList from "./platform/tenant/TenantList";
import MaintenancePage from "./platform/admin/MaintenancePage";
import SubscriptionList from "./platform/tenant/SubscriptionList";
import { associationRoutes } from "./modules/associations/routes";
import { ownershipRoutes } from "./modules/ownership/routes";
import { communicationRoutes } from "./modules/communication/routes";
import {accountingRoutes} from "./modules/accounting/routes";
import { settingsRoutes } from "./modules/settings/routes";
import { applicationSettingsRoutes } from "./modules/settings/pages/appSettingsRoutes";
import { maintenanceRoutes } from "./modules/maintenance/routes";
import { helpRoutes } from "./modules/help/routes";
import LandingPage from "./platform/landing/LandingPage";
import LegalPage from "./platform/legal/LegalPage";
import BookDemoPage from "./platform/demo/BookDemoPage";
import DemoRequestsPage from "./platform/demo/DemoRequestsPage";
import PlanSelectionPage from "./platform/subscription/PlanSelectionPage";
import { taskRoutes } from "./modules/tasks/routes";
import { financialReportRoutes } from "./modules/reports/routes";

export default function App() {
  return (
    <>
      <ToastContainer position="bottom-right" autoClose={3000} />

      <Routes>

        <Route path="/" element={<LandingPage />} />
        <Route path="/login" element={<LoginPage />} />
        <Route path="/signup" element={<SignUpPage />} />
        <Route path="/book-demo" element={<BookDemoPage />} />
        <Route path="/reset-password" element={<ResetPasswordPage />} />
        <Route path="/legal/:page" element={<LegalPage />} />
        <Route
          path="/plan-selection"
          element={
            <ProtectedRoute>
              <PlanSelectionPage />
            </ProtectedRoute>
          }
        />

        <Route
          path="/dashboard"
          element={
            <ProtectedRoute>
              <DashboardRoot />
            </ProtectedRoute>
          }
        >
          <Route index element={<DashboardHome />} />

          {/* Tenant routes — platform admin only */}
          <Route
            path="tenants"
            element={
              <ProtectedRoute allowedRoles={["PLATFORM_ADMIN"]}>
                <TenantList />
              </ProtectedRoute>
            }
          />
          {/* Subscriptions — platform admin only (add/edit tenant and users are popups / Settings) */}
          <Route
            path="subscriptions"
            element={
              <ProtectedRoute allowedRoles={["PLATFORM_ADMIN"]}>
                <SubscriptionList />
              </ProtectedRoute>
            }
          />

          <Route
            path="maintenance-notices"
            element={
              <ProtectedRoute allowedRoles={["PLATFORM_ADMIN"]}>
                <MaintenancePage />
              </ProtectedRoute>
            }
          />

          <Route
            path="demo-requests"
            element={
              <ProtectedRoute allowedRoles={["PLATFORM_ADMIN"]}>
                <DemoRequestsPage />
              </ProtectedRoute>
            }
          />

          {/* Association routes */}
          {associationRoutes}

          {/* Ownership Account routes */}
          {ownershipRoutes}
          
          {/* Communication routes */}
           {communicationRoutes}

           {/* accounting routes */ }

           {accountingRoutes}
            
            {/*maintenance routes*/}
            { maintenanceRoutes }

          {/* Settings */}
          {settingsRoutes}
          {applicationSettingsRoutes}
            {/* Help */}
            {helpRoutes}
            {/* Tasks */}
            {taskRoutes}
            {/* Reports */}
            {financialReportRoutes}

        </Route>

      </Routes>
    </>
  );
}