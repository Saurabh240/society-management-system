import { useEffect, useState } from "react";
import { Building2, CreditCard, Mail, Wrench } from "lucide-react";
import { useNavigate } from "react-router-dom";
import PlatformDashboard from "../admin/PlatformDashboard";
import { getTenantSummary } from "../admin/platformApi";
import { useViewTenant } from "../admin/viewTenant";

const StatCard = ({ icon: Icon, title, description, onClick }) => (
  <div
    onClick={onClick}
    className="bg-white rounded-xl shadow-sm border border-gray-200 p-6 flex items-start gap-4 cursor-pointer hover:shadow-md transition-shadow"
  >
    <div
      className="w-12 h-12 rounded-lg flex items-center justify-center shrink-0"
      style={{ backgroundColor: "var(--color-primary)", opacity: 0.9 }}
    >
      <Icon size={22} className="text-white" />
    </div>
    <div>
      <h3 className="font-semibold text-gray-900">{title}</h3>
      <p className="text-sm text-gray-500 mt-1">{description}</p>
    </div>
  </div>
);

const money = (v) =>
  new Intl.NumberFormat("en-US", { style: "currency", currency: "USD", maximumFractionDigits: 0 }).format(v ?? 0);

const fmtDate = (iso) => {
  if (!iso) return "—";
  const d = new Date(iso);
  const p = (n) => String(n).padStart(2, "0");
  return `${p(d.getMonth() + 1)}/${p(d.getDate())}/${d.getFullYear()}`;
};

function NumberCard({ label, value }) {
  return (
    <div className="bg-white border border-gray-200 rounded-lg px-5 py-4">
      <p className="text-sm text-gray-600">{label}</p>
      <p className="text-3xl font-semibold text-gray-900 mt-2">{value ?? "—"}</p>
    </div>
  );
}

/** Numbers + recent activity of the tenant that is signed in (or being viewed read-only). */
function TenantDashboard({ viewing }) {
  const navigate = useNavigate();
  const [summary, setSummary] = useState(null);
  const [error, setError] = useState("");

  // The layout is re-created (key) for every tenant that is viewed, so this runs again per tenant.
  useEffect(() => {
    getTenantSummary().then(setSummary).catch((e) => setError(e.message));
  }, []);

  return (
    <div className="space-y-6">
      <h2 className="text-2xl font-bold text-gray-800">Dashboard</h2>

      {error && <p className="text-sm text-red-600">{error}</p>}

      <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-4 gap-4">
        <NumberCard label="Total Associations" value={summary?.associations} />
        <NumberCard label="Total Units" value={summary?.units} />
        <NumberCard label="Outstanding Balances" value={summary ? money(summary.outstandingBalances) : undefined} />
        <NumberCard label="Active Maintenance" value={summary?.activeMaintenance} />
      </div>

      <div>
        <h3 className="text-lg text-gray-800 mb-3">Recent Activity</h3>
        <div className="bg-white border border-gray-200 rounded-lg overflow-x-auto">
          <table className="w-full min-w-[520px] text-sm">
            <thead className="bg-gray-50 border-b border-gray-200">
              <tr>
                <th className="text-left font-medium text-gray-600 px-4 py-3 w-36">Date</th>
                <th className="text-left font-medium text-gray-600 px-4 py-3">Activity</th>
                <th className="text-left font-medium text-gray-600 px-4 py-3 w-48">User</th>
              </tr>
            </thead>
            <tbody>
              {summary && summary.recentActivity.length === 0 && (
                <tr><td colSpan={3} className="px-4 py-6 text-center text-gray-500">No activity yet.</td></tr>
              )}
              {(summary?.recentActivity || []).map((a, i) => (
                <tr key={i} className="border-b border-gray-100 last:border-0">
                  <td className="px-4 py-3 text-gray-700">{fmtDate(a.date)}</td>
                  <td className="px-4 py-3 text-gray-800">{a.activity}</td>
                  <td className="px-4 py-3 text-gray-700">{a.user}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      {!viewing && (
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
          <StatCard
            icon={Building2}
            title="Associations"
            description="Manage your associations and units"
            onClick={() => navigate("/dashboard/associations")}
          />
          <StatCard
            icon={CreditCard}
            title="Accounting"
            description="View financials, bills, and ledger"
            onClick={() => navigate("/dashboard/accounting/overview")}
          />
          <StatCard
            icon={Mail}
            title="Communication"
            description="Send emails and messages to owners"
            onClick={() => navigate("/dashboard/communication")}
          />
          <StatCard
            icon={Wrench}
            title="Maintenance"
            description="Track and manage maintenance requests"
            onClick={() => navigate("/dashboard/maintenance")}
          />
        </div>
      )}
    </div>
  );
}

export default function DashboardHome() {
  const role = localStorage.getItem("role") || "User";
  const view = useViewTenant();

  if (role === "PLATFORM_ADMIN") {
    return view ? <TenantDashboard viewing /> : <PlatformDashboard />;
  }
  return <TenantDashboard />;
}
