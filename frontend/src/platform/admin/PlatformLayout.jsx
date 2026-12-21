import { useEffect, useRef, useState } from "react";
import { NavLink, Outlet, useNavigate } from "react-router-dom";
import { Building2, ChevronDown, CreditCard, HelpCircle, LayoutDashboard, Settings, Wrench } from "lucide-react";
import { clearStorage } from "../../shared/utils/storage";
import { MENUS, PlatformMeProvider, usePlatformMe } from "./PlatformContext";

const ITEMS = {
  dashboard: { to: "/dashboard", label: "Dashboard", icon: LayoutDashboard, end: true },
  tenants: { to: "/dashboard/tenants", label: "Tenants", icon: Building2 },
  subscriptions: { to: "/dashboard/subscriptions", label: "Subscriptions", icon: CreditCard },
  help: { to: "/dashboard/help", label: "Help", icon: HelpCircle },
  settings: { to: "/dashboard/settings", label: "Settings", icon: Settings },
};

const linkCls = ({ isActive }) =>
  `flex items-center gap-3 px-4 py-3 text-[13px] border-b border-neutral-200 whitespace-nowrap transition ${
    isActive ? "bg-[var(--color-primary)] text-white" : "bg-neutral-100 text-neutral-800 hover:bg-neutral-200"
  }`;

function Shell() {
  const navigate = useNavigate();
  const { me, can } = usePlatformMe();
  const [open, setOpen] = useState(false);
  const ref = useRef(null);

  useEffect(() => {
    const onDown = (e) => ref.current && !ref.current.contains(e.target) && setOpen(false);
    document.addEventListener("mousedown", onDown);
    return () => document.removeEventListener("mousedown", onDown);
  }, []);

  const logout = () => {
    clearStorage();
    navigate("/login", { replace: true });
  };

  const visible = MENUS.filter((m) => can(m.key, "view"));

  return (
    <div className="h-screen flex flex-col bg-white overflow-hidden">
      {/* Header */}
      <header className="h-[60px] shrink-0 border-b border-neutral-200 bg-white flex items-center justify-between px-4 md:px-4">
        <span className="text-[17px] tracking-wide text-neutral-900">PLATFORM ADMIN</span>
        <div className="relative" ref={ref}>
          <button
            type="button"
            onClick={() => setOpen((o) => !o)}
            className="flex items-center gap-3 border border-neutral-300 rounded-sm px-3 py-2 text-xs text-neutral-900 bg-white"
          >
            {me?.fullName || "Platform Admin"}
            <ChevronDown size={14} />
          </button>
          {open && (
            <div className="absolute right-0 mt-1 w-48 bg-white border border-neutral-200 rounded-md shadow-md py-1 z-50">
              {me?.roleName && <p className="px-4 py-2 text-xs text-neutral-500 border-b border-neutral-100">{me.roleName}</p>}
              <button onClick={() => { setOpen(false); navigate("/dashboard/settings"); }}
                      className="w-full text-left px-4 py-2 text-sm hover:bg-neutral-100">
                My profile
              </button>
              <button onClick={logout} className="w-full text-left px-4 py-2 text-sm hover:bg-neutral-100">
                Logout
              </button>
            </div>
          )}
        </div>
      </header>

      <div className="flex-1 flex flex-col md:flex-row min-h-0">
        {/* Sidebar */}
        <nav className="md:w-56 shrink-0 md:border-r border-neutral-200 bg-neutral-100 md:overflow-y-auto flex md:block overflow-x-auto border-b md:border-b-0">
          {visible.map((m) => {
            const it = ITEMS[m.key];
            const Icon = it.icon;
            return (
              <NavLink key={m.key} to={it.to} end={it.end} className={linkCls}>
                <Icon size={15} /> {it.label}
              </NavLink>
            );
          })}
          {can("tenants", "view") && (
            <NavLink to="/dashboard/maintenance-notices" className={linkCls}>
              <Wrench size={15} /> Maintenance Notices
            </NavLink>
          )}
        </nav>

        {/* Content */}
        <main className="flex-1 overflow-y-auto bg-neutral-50 p-5 md:p-8">
          <div className="max-w-6xl">
            <Outlet />
          </div>
        </main>
      </div>
    </div>
  );
}

export default function PlatformLayout() {
  return (
    <PlatformMeProvider>
      <Shell />
    </PlatformMeProvider>
  );
}
