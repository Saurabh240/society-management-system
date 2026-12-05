// src/modules/settings/routes.jsx

import React from "react";
import { Route, Navigate } from "react-router-dom";

import SettingsLayout from "./pages/SettingsPage";
import AccountTab from "./components/AccountTab";
import UsersTab from "./components/UsersTab";
import RolesTab   from "./components/RolesTab";
import BillingTab from "./components/BillingTab";
import PlatformSettings from "../../platform/admin/PlatformSettings";
import { useViewTenant } from "../../platform/admin/viewTenant";


/* eslint-disable react-refresh/only-export-components */
const Placeholder = ({ label }) => (
  <div className="text-gray-400 italic py-4">{label} coming soon...</div>
);

// The platform admin has its own Settings (profile, password, users, roles);
// while viewing a tenant read-only it sees that tenant's Settings instead.
const usePlatformSettings = () => {
  const view = useViewTenant();
  return localStorage.getItem("role") === "PLATFORM_ADMIN" && !view;
};
const SettingsRoot = () => (usePlatformSettings() ? <PlatformSettings /> : <SettingsLayout />);
const SettingsIndex = () => (usePlatformSettings() ? null : <Navigate to="account" replace />);

export const settingsRoutes = (
  <Route path="settings" element={<SettingsRoot />}>
    {/* Default redirect /settings/account */}
    <Route index element={<SettingsIndex />} />

    <Route path="account" element={<AccountTab />} />
    <Route path="users" element={<UsersTab />} />
    <Route path="roles"   element={<RolesTab />} />
    <Route path="billing" element={<BillingTab />} />
  </Route>
);