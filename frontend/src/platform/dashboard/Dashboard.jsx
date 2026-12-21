import { Outlet, useNavigate } from "react-router-dom";
import UnitLimitBanner from "../subscription/UnitLimitBanner";
import { useState, useRef, useEffect } from "react";
import Sidebar from "../layout/Sidebar";
import { clearStorage } from "../../shared/utils/storage";
import { ChevronDown } from "lucide-react";
import Footer from "../layout/Footer";
import ViewTenantBanner from "../admin/ViewTenantBanner";
import GlobalSearch from "../search/GlobalSearch";
import MaintenanceBanner from "../maintenance/MaintenanceBanner";

const Dashboard = ({ viewTenant = null }) => {
  const navigate = useNavigate();
  const dropdownRef = useRef(null);
  const [open, setOpen] = useState(false);
  const role = localStorage.getItem("role") || "User";
  const displayName = viewTenant ? "Platform Admin" : role;

  const handleLogout = () => {
    clearStorage();

    navigate("/login", { replace: true });
  };

  useEffect(() => {
    const handleClickOutside = (event) => {
      if (dropdownRef.current && !dropdownRef.current.contains(event.target)) {
        setOpen(false);
      }
    };
    document.addEventListener("mousedown", handleClickOutside);
    return () => document.removeEventListener("mousedown", handleClickOutside);
  }, []);

  return (
    <div className="flex h-screen bg-gray-100 overflow-hidden">
      <Sidebar viewMode={!!viewTenant} />

      <div className="flex-1 flex flex-col min-w-0">
        {/* HEADER */}
        <header className="h-16 bg-white shadow flex items-center justify-between px-4 md:px-6 shrink-0">
          {/* Left: spacer on mobile to avoid hamburger overlap */}
          <h1 className="text-base md:text-xl font-semibold text-gray-800 pl-12 md:pl-0 shrink-0">
            {viewTenant ? "PLATFORM ADMIN" : "Welcome"}
          </h1>

          {/* Global search */}
          <div className="hidden sm:flex flex-1 justify-center px-4 min-w-0">
            <GlobalSearch />
          </div>

          {/* Profile Dropdown */}
          <div className="relative" ref={dropdownRef}>
            <div
              onClick={() => setOpen(!open)}
              className="flex items-center gap-2 cursor-pointer"
            >
              <div
  className="w-8 h-8 md:w-9 md:h-9 rounded-full text-white flex items-center justify-center font-semibold text-sm"
  style={{ backgroundColor: "var(--color-primary)" }}
>
  {displayName.charAt(0)}
</div>
              <div className="hidden sm:flex flex-col text-sm">
                <span className="font-medium text-gray-800">{displayName}</span>
              </div>
              <ChevronDown size={16} className="text-gray-500" />
            </div>

            {open && (
              <div className="absolute right-0 mt-2 w-44 bg-white border rounded-lg shadow-md py-2 z-50">
                <button
                  onClick={handleLogout}
                  className="w-full text-left px-4 py-2 text-sm hover:bg-gray-100"
                >
                  Logout
                </button>
              </div>
            )}
          </div>
        </header>

        {/* Platform admin looking at this tenant read-only */}
        {viewTenant && <ViewTenantBanner />}

        {/* Scheduled maintenance notices from the platform admin */}
        {!viewTenant && <MaintenanceBanner />}

        {/* Unit limit banner — shows for FREE plan when near/at limit */}
        {!viewTenant && <UnitLimitBanner />}

        {/* Main content —  */}
        <main className="flex-1 overflow-y-auto p-4 md:p-6 pb-20 md:pb-6">
          <Outlet />
        </main>
        <Footer />
      </div>
    </div>
  );
};

export default Dashboard;