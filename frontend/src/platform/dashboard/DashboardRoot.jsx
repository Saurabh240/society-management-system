import Dashboard from "./Dashboard";
import PlatformLayout from "../admin/PlatformLayout";
import { useViewTenant } from "../admin/viewTenant";

/**
 * /dashboard layout. Tenant users get the tenant layout. A platform admin gets the platform
 * admin console, or the tenant layout (read-only) while looking at one tenant.
 */
export default function DashboardRoot() {
  const role = localStorage.getItem("role");
  const view = useViewTenant();

  if (role === "PLATFORM_ADMIN" && !view) return <PlatformLayout />;

  const viewing = role === "PLATFORM_ADMIN" ? view : null;
  // key: a different tenant starts a fresh layout (menu, modules, cached data)
  return <Dashboard key={viewing ? `view-${viewing.id}` : "tenant"} viewTenant={viewing} />;
}
