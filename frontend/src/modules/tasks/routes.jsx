import { Route } from "react-router-dom";
import TasksPage from "./pages/TasksPage";
import TaskFormPage from "./pages/TaskFormPage";
import RecurringTaskFormPage from "./pages/RecurringTaskFormPage";
import TaskCategoriesPage from "./pages/TaskCategoriesPage";
import TaskNotificationSettingsPage from "./pages/TaskNotificationSettingsPage";

export const taskRoutes = (
  <>
    <Route path="tasks" element={<TasksPage />} />
    <Route path="tasks/add" element={<TaskFormPage />} />
    <Route path="tasks/edit/:id" element={<TaskFormPage />} />
    <Route path="tasks/recurring/add" element={<RecurringTaskFormPage />} />
    <Route path="tasks/categories" element={<TaskCategoriesPage />} />
    <Route path="tasks/notifications" element={<TaskNotificationSettingsPage />} />
  </>
);
