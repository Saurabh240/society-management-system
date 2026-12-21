/* eslint-disable react-refresh/only-export-components */
import { Route, useNavigate } from "react-router-dom";
import ApplicationSettingsPage from "./ApplicationSettingsPage";
import SettingsCategoryPage from "./SettingsCategoryPage";
import TaskNotificationSettingsPage from "../../tasks/pages/TaskNotificationSettingsPage";

const Accounting = () => <SettingsCategoryPage category="ACCOUNTING" />;
const Resident = () => <SettingsCategoryPage category="RESIDENT" />;
const Notifications = () => {
  const navigate = useNavigate();
  return <TaskNotificationSettingsPage onBack={() => navigate("/dashboard/application-settings")} />;
};

export const applicationSettingsRoutes = (
  <>
    <Route path="application-settings" element={<ApplicationSettingsPage />} />
    <Route path="application-settings/accounting" element={<Accounting />} />
    <Route path="application-settings/resident" element={<Resident />} />
    <Route path="application-settings/notifications" element={<Notifications />} />
  </>
);
