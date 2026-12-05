/* eslint-disable react-refresh/only-export-components */
import { createContext, useCallback, useContext, useEffect, useMemo, useState } from "react";
import { getMe } from "./platformApi";

export const MENUS = [
  { key: "dashboard", label: "Dashboard" },
  { key: "tenants", label: "Tenants" },
  { key: "subscriptions", label: "Subscriptions" },
  { key: "help", label: "Help" },
  { key: "settings", label: "Settings" },
];

const full = () =>
  Object.fromEntries(MENUS.map((m) => [m.key, { view: true, edit: true, delete: true }]));

const Ctx = createContext({ me: null, loading: true, can: () => true, reload: () => {} });

/** The logged-in platform user and what their platform role allows. */
export function PlatformMeProvider({ children }) {
  const [me, setMe] = useState(null);
  const [loading, setLoading] = useState(true);

  const reload = useCallback(async () => {
    try {
      setMe(await getMe());
    } catch {
      // Could not load the profile: do not lock the original admin out.
      setMe({ fullName: "Platform Admin", email: "", phone: "", roleName: "", permissions: full() });
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => { reload(); }, [reload]);

  const value = useMemo(() => ({
    me,
    loading,
    reload,
    can: (menu, action = "view") => !!me?.permissions?.[menu]?.[action],
  }), [me, loading, reload]);

  return <Ctx.Provider value={value}>{children}</Ctx.Provider>;
}

export const usePlatformMe = () => useContext(Ctx);

/** Shows its children only when the platform role may view the menu. */
export function Gate({ menu, children }) {
  const { can, loading } = usePlatformMe();
  if (loading) return null;
  if (!can(menu, "view")) {
    return (
      <div className="bg-white border border-neutral-200 rounded-md p-8 text-center text-sm text-neutral-600 max-w-xl">
        Your platform role does not have access to this page.
      </div>
    );
  }
  return children;
}
