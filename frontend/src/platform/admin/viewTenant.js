import { useEffect, useState } from "react";

// While a platform admin looks at one tenant read-only, the tenant is remembered here
// (per browser tab). httpClient adds the X-View-Tenant-Id header and blocks any write.
const KEY = "viewTenant";
const EVENT = "viewtenant-change";

export function getViewTenant() {
  try {
    const v = sessionStorage.getItem(KEY);
    return v ? JSON.parse(v) : null;
  } catch {
    return null;
  }
}

export function setViewTenant(value) {
  try { sessionStorage.setItem(KEY, JSON.stringify(value)); } catch { /* ignore */ }
  window.dispatchEvent(new Event(EVENT));
}

export function clearViewTenant() {
  try { sessionStorage.removeItem(KEY); } catch { /* ignore */ }
  window.dispatchEvent(new Event(EVENT));
}

export function useViewTenant() {
  const [value, setValue] = useState(getViewTenant);
  useEffect(() => {
    const handler = () => setValue(getViewTenant());
    window.addEventListener(EVENT, handler);
    return () => window.removeEventListener(EVENT, handler);
  }, []);
  return value;
}

/** Opens the read-only support view of a tenant. `rows` (all tenants) feeds Previous / Next. */
export function startViewing(navigate, tenant, rows) {
  setViewTenant({ id: tenant.id, name: tenant.name, list: rows.map((r) => ({ id: r.id, name: r.name })) });
  navigate("/dashboard");
}
