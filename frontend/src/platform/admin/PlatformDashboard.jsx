import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import { Plus } from "lucide-react";
import { getPlatformStats } from "./platformApi";
import { Gate, usePlatformMe } from "./PlatformContext";
import { PButton, PageTitle } from "./ui";

function StatBox({ label, value }) {
  return (
    <div className="bg-white border border-neutral-200 rounded-sm px-5 py-4">
      <p className="text-xs text-neutral-700">{label}</p>
      <p className="text-3xl text-neutral-900 mt-2">{value ?? "—"}</p>
    </div>
  );
}

function Content() {
  const navigate = useNavigate();
  const { can } = usePlatformMe();
  const [stats, setStats] = useState(null);
  const [error, setError] = useState("");

  useEffect(() => {
    getPlatformStats().then(setStats).catch((e) => setError(e.message));
  }, []);

  return (
    <div>
      <PageTitle title="Dashboard">
        {can("tenants", "edit") && (
          <PButton onClick={() => navigate("/dashboard/tenants?add=1")}>
            <Plus size={14} /> Create Tenant
          </PButton>
        )}
      </PageTitle>

      {error && <p className="text-sm text-red-600 mb-4">{error}</p>}

      <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-4 gap-4">
        <StatBox label="Total Tenants" value={stats?.totalTenants} />
        <StatBox label="Active Tenants" value={stats?.activeTenants} />
        <StatBox label="Trial Tenants" value={stats?.trialTenants} />
        <StatBox label="Expired Trials" value={stats?.expiredTrials} />
      </div>
    </div>
  );
}

export default function PlatformDashboard() {
  return (
    <Gate menu="dashboard">
      <Content />
    </Gate>
  );
}
