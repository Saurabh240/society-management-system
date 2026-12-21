import { useState } from "react";
import useModules from "../subscription/useModules";
import useMyAccess from "@/modules/settings/hooks/useMyAccess";
import { NavLink, useLocation } from "react-router-dom";
import {
  Home,
  Users,
  Building2,
  Settings,
  DoorOpen,
  CreditCard,
  Mail,
  Wallet,
  X,
  Menu,
  HelpCircle,
  FileText,
  CalendarCheck,
  CheckSquare,
} from "lucide-react";

const linkClass = ({ isActive }) =>
    `flex items-center gap-3 px-4 py-3 rounded-lg text-[15px] whitespace-nowrap transition ${
        isActive ? "bg-white font-semibold" : "text-white hover:bg-white/10"
    }`;

const subLinkClass = ({ isActive }) =>
    `flex items-center gap-2 px-4 py-2 ml-8 rounded-md text-[14px] whitespace-nowrap transition ${
        isActive ? "bg-white font-medium" : "text-white/90 hover:bg-white/10"
    }`;

const activeStyle = ({ isActive }) =>
    isActive ? { color: "var(--color-primary)" } : {};

function NavContent({ role, accountingOpen, reportsOpen, tasksOpen, onLinkClick }) {
  const { isOn: moduleOn, communicationOn: commOn } = useModules();
  const { can } = useMyAccess(role);
  const isOn = (m) => moduleOn(m) && (m !== "associations" || can("associations") || can("units") || can("owners"))
      && (m !== "accounting" || can("accounting") || can("coa") || can("ledger") || can("banking") || can("bills") || can("budgets"))
      && (m !== "maintenance" || can("maintenance"))
      && (m !== "reports" || can("reports") || can("financialReports"));
  const communicationOn = commOn && can("communication");
  return (
      <>
        {can("dashboard") && (
        <NavLink to="/dashboard" end className={linkClass} style={activeStyle} onClick={onLinkClick}>
          <Home size={18} /> Dashboard
        </NavLink>
        )}

        {role === "PLATFORM_ADMIN" && (
            <>
              <NavLink to="/dashboard/tenants" className={linkClass} style={activeStyle} onClick={onLinkClick}>
                <Users size={18} /> Tenants
              </NavLink>
              <NavLink to="/dashboard/users" className={linkClass} style={activeStyle} onClick={onLinkClick}>
                <Users size={18} /> Users
              </NavLink>
              <NavLink to="/dashboard/demo-requests" className={linkClass} style={activeStyle} onClick={onLinkClick}>
                <CalendarCheck size={18} /> Demo Requests
              </NavLink>
            </>
        )}

        {/* MANAGER and VIEWER used to get an empty sidebar; the backend enforces
          who may change data, so the navigation is shown to all tenant roles. */}
        {["TENANT_ADMIN", "MANAGER", "VIEWER"].includes(role) && (
            <>
              {/* Associations */}
              {isOn("associations") && (<>
              {can("associations") && (
              <NavLink to="/dashboard/associations" end className={linkClass} style={activeStyle} onClick={onLinkClick}>
                <Building2 size={18} /> Associations
              </NavLink>
              )}
              {can("units") && (
              <NavLink to="/dashboard/associations/units" className={subLinkClass} style={activeStyle} onClick={onLinkClick}>
                <DoorOpen size={16} /> Association Units
              </NavLink>
              )}
              {can("owners") && (
              <NavLink to="/dashboard/associations/accounts" className={subLinkClass} style={activeStyle} onClick={onLinkClick}>
                <CreditCard size={16} /> Ownership Accounts
              </NavLink>
              )}
              </>)}

              {/* Accounting */}
              {isOn("accounting") && (<div>
                <NavLink to="/dashboard/accounting/overview" className={linkClass} style={activeStyle}>
                  <Wallet size={18} /> Accounting
                </NavLink>
                {accountingOpen && (
                    <div className="mt-1 space-y-1">
                      {can("coa") && <NavLink to="/dashboard/accounting/chart-of-accounts" className={subLinkClass} style={activeStyle} onClick={onLinkClick}>Chart of Accounts</NavLink>}
                      {can("ledger") && <NavLink to="/dashboard/accounting/general-ledger"    className={subLinkClass} style={activeStyle} onClick={onLinkClick}>General Ledger</NavLink>}
                      {can("ledger") && <NavLink to="/dashboard/accounting/recurring"         className={subLinkClass} style={activeStyle} onClick={onLinkClick}>Recurring Transactions</NavLink>}
                      {can("banking") && <NavLink to="/dashboard/accounting/banking"           className={subLinkClass} style={activeStyle} onClick={onLinkClick}>Banking</NavLink>}
                      {can("bills") && <NavLink to="/dashboard/accounting/bills"             className={subLinkClass} style={activeStyle} onClick={onLinkClick}>Bills</NavLink>}
                      {can("budgets") && <NavLink to="/dashboard/accounting/budgets"           className={subLinkClass} style={activeStyle} onClick={onLinkClick}>Budgets</NavLink>}
                    </div>
                )}
              </div>)}

              {/* Communication */}
              {communicationOn && (
              <NavLink to="/dashboard/communication" className={linkClass} style={activeStyle} onClick={onLinkClick}>
                <Mail size={18} /> Communication
              </NavLink>
              )}

              {/* Maintenance */}
              {isOn("maintenance") && (
              <NavLink to="/dashboard/maintenance" className={linkClass} style={activeStyle} onClick={onLinkClick}>
                <Building2 size={18} /> Maintenance
              </NavLink>
              )}

              {/* Tasks */}
              {isOn("tasks") && (
                <div>
                  <NavLink to="/dashboard/tasks" end className={linkClass} style={activeStyle} onClick={onLinkClick}>
                    <CheckSquare size={18} /> Tasks
                  </NavLink>
                  {tasksOpen && (
                    <div className="mt-1 space-y-1">
                      <NavLink to="/dashboard/tasks/add"           className={subLinkClass} style={activeStyle} onClick={onLinkClick}>Add Task</NavLink>
                      <NavLink to="/dashboard/tasks/recurring/add" className={subLinkClass} style={activeStyle} onClick={onLinkClick}>Add Recurring Task</NavLink>
                      <NavLink to="/dashboard/tasks/categories"    className={subLinkClass} style={activeStyle} onClick={onLinkClick}>Manage Categories</NavLink>
                    </div>
                  )}
                </div>
              )}

              {/* Reports — inside nav, above Settings/Help */}
              {isOn("reports") && (<div>
                <NavLink to="/dashboard/reports" className={linkClass} style={activeStyle}>
                  <FileText size={18} /> Reports
                </NavLink>
                {reportsOpen && (
                    <div className="mt-1 space-y-1">
                      {/* Association sub-link — navigates to association reports index */}
                      {can("reports") && <NavLink to="/dashboard/reports/association" className={subLinkClass} style={activeStyle} onClick={onLinkClick}>
                        Association
                      </NavLink>}
                      {/* Financial sub-link — navigates to financial reports index */}
                      {can("financialReports") && <NavLink to="/dashboard/reports/financial"   className={subLinkClass} style={activeStyle} onClick={onLinkClick}>
                        Financial
                      </NavLink>}
                    </div>
                )}
              </div>)}
            </>
        )}
      </>
  );
}

const Sidebar = ({ viewMode = false }) => {
  // A platform admin viewing a tenant sees that tenant's menu (read-only).
  const role = viewMode ? "VIEWER" : localStorage.getItem("role");
  const [mobileOpen, setMobileOpen] = useState(false);
  const location = useLocation();

  const accountingOpen = location.pathname.startsWith("/dashboard/accounting");
  const reportsOpen    = location.pathname.startsWith("/dashboard/reports");
  const tasksOpen      = location.pathname.startsWith("/dashboard/tasks");

  return (
      <>
        {/* ── DESKTOP SIDEBAR ─────────────────────────────────────────────── */}
        <div
            className="hidden md:flex h-screen w-64 text-white flex-col justify-between sticky top-0"
            style={{ backgroundColor: "var(--color-primary)" }}
        >
          <div>
            <div className="h-16 flex items-center justify-center text-xl font-bold border-b border-white/20">
              GSTechSystem
            </div>
            <nav className="p-4 space-y-1 overflow-y-auto max-h-[calc(100vh-8rem)]">
              <NavContent role={role} accountingOpen={accountingOpen} reportsOpen={reportsOpen} tasksOpen={tasksOpen} onLinkClick={undefined} />
            </nav>
          </div>

          {/* Bottom — Help + Settings */}
          <div className="p-4 border-t border-white/20 space-y-1">
            <NavLink to="/dashboard/help" className={linkClass} style={activeStyle}>
              <HelpCircle size={18} /> Help
            </NavLink>
            <NavLink to="/dashboard/settings" className={linkClass} style={activeStyle}>
              <Settings size={18} /> Settings
            </NavLink>
            <div className="mt-1 space-y-1">
              <NavLink to="/dashboard/application-settings" end className={subLinkClass} style={activeStyle}>Application Settings</NavLink>
              <NavLink to="/dashboard/application-settings/notifications" className={subLinkClass} style={activeStyle}>Notification Settings</NavLink>
            </div>
          </div>
        </div>

        {/* ── MOBILE BUTTON ───────────────────────────────────────────────── */}
        <button
            onClick={() => setMobileOpen(true)}
            className="md:hidden fixed top-4 left-4 z-40 text-white p-2 rounded-lg shadow-lg"
            style={{ backgroundColor: "var(--color-primary)" }}
        >
          <Menu size={20} />
        </button>

        {/* ── MOBILE SIDEBAR ──────────────────────────────────────────────── */}
        {mobileOpen && (
            <>
              <div className="fixed inset-0 bg-black/50 z-40" onClick={() => setMobileOpen(false)} />
              <div
                  className="fixed top-0 left-0 h-full w-64 text-white z-50 flex flex-col justify-between shadow-2xl overflow-y-auto"
                  style={{ backgroundColor: "var(--color-primary)" }}
              >
                <div>
                  <div className="h-16 flex items-center justify-between px-4 border-b border-white/20">
                    <span className="font-bold text-lg">GSTechSystem</span>
                    <button onClick={() => setMobileOpen(false)}><X size={20} /></button>
                  </div>
                  <nav className="p-4 space-y-1">
                    <NavContent role={role} accountingOpen={accountingOpen} reportsOpen={reportsOpen} tasksOpen={tasksOpen} onLinkClick={() => setMobileOpen(false)} />
                  </nav>
                </div>
                <div className="p-4 border-t border-white/20 space-y-1">
                  <NavLink to="/dashboard/help" className={linkClass} style={activeStyle} onClick={() => setMobileOpen(false)}>
                    <HelpCircle size={18} /> Help
                  </NavLink>
                  <NavLink to="/dashboard/settings" className={linkClass} style={activeStyle} onClick={() => setMobileOpen(false)}>
                    <Settings size={18} /> Settings
                  </NavLink>
                  <NavLink to="/dashboard/application-settings" end className={subLinkClass} style={activeStyle} onClick={() => setMobileOpen(false)}>Application Settings</NavLink>
                  <NavLink to="/dashboard/application-settings/notifications" className={subLinkClass} style={activeStyle} onClick={() => setMobileOpen(false)}>Notification Settings</NavLink>
                </div>
              </div>
            </>
        )}
      </>
  );
};

export default Sidebar;