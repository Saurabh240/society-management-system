import { useCallback, useEffect, useState } from "react";
import { useNavigate, useSearchParams } from "react-router-dom";
import { Eye, Pencil, Plus } from "lucide-react";
import { listTenants } from "../admin/platformApi";
import { startViewing } from "../admin/viewTenant";
import { Gate, usePlatformMe } from "../admin/PlatformContext";
import { PButton, PModal, PageTitle, Pill, td, th } from "../admin/ui";
import TenantModal from "../admin/TenantModal";

function TrialCell({ row }) {
  if (row.trialStatus === "TRIAL") return <Pill tone="gray">FREE</Pill>;
  if (row.trialStatus === "PAID") return <span>Paid</span>;
  if (row.trialStatus === "EXPIRED") return <Pill tone="red">EXPIRED</Pill>;
  return <span className="text-neutral-500">Free plan</span>;
}

function Content() {
  const navigate = useNavigate();
  const [params, setParams] = useSearchParams();
  const { can } = usePlatformMe();
  const canEdit = can("tenants", "edit");

  const [rows, setRows] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [modal, setModal] = useState(null);   // { tenant? }
  const [created, setCreated] = useState(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError("");
    try {
      setRows(await listTenants());
    } catch (e) {
      setError(e.message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => { load(); }, [load]);

  // "+ Create Tenant" on the dashboard lands here with ?add=1
  useEffect(() => {
    if (params.get("add") === "1") {
      if (canEdit) setModal({});
      setParams({}, { replace: true });
    }
  }, [params, setParams, canEdit]);

  const saved = (result, editing) => {
    setModal(null);
    if (!editing && result && result.emailSent === false) setCreated(result);
    load();
  };

  return (
    <div>
      <PageTitle title="Tenants">
        <PButton variant="outline" onClick={() => navigate("/dashboard/demo-requests")}>Demo Requests</PButton>
        {canEdit && (
          <PButton onClick={() => setModal({})}>
            <Plus size={14} /> Add Tenant
          </PButton>
        )}
      </PageTitle>

      {error && <p className="text-sm text-red-600 mb-4">{error}</p>}

      <div className="bg-white border border-neutral-200 rounded-sm overflow-x-auto">
        <table className="w-full min-w-[760px]">
          <thead className="bg-neutral-100 border-b border-neutral-200">
            <tr>
              <th className={th}>Tenant Name</th>
              <th className={th}>Subdomain</th>
              <th className={th}>Trial Status</th>
              <th className={th}>Days Remaining</th>
              <th className={th}>Status</th>
              <th className={th}>Actions</th>
            </tr>
          </thead>
          <tbody>
            {loading && (
              <tr><td colSpan={6} className="px-4 py-8 text-center text-sm text-neutral-500">Loading tenants...</td></tr>
            )}
            {!loading && rows.length === 0 && (
              <tr><td colSpan={6} className="px-4 py-8 text-center text-sm text-neutral-500">No tenants yet.</td></tr>
            )}
            {rows.map((r) => (
              <tr key={r.id} className="border-b border-neutral-200 last:border-0">
                <td className={td}>
                  <button type="button" className="text-blue-700 hover:underline text-left"
                          onClick={() => startViewing(navigate, r, rows)}>
                    {r.name}
                  </button>
                </td>
                <td className={td}>{r.subdomain}</td>
                <td className={td}><TrialCell row={r} /></td>
                <td className={td}>
                  {r.trialStatus === "TRIAL" ? `${r.daysRemaining} day${r.daysRemaining === 1 ? "" : "s"}` : "—"}
                </td>
                <td className={td}>
                  <Pill tone={r.status === "ACTIVE" ? "neutral" : "red"}>
                    {r.status === "ACTIVE" ? "Active" : r.status === "SUSPENDED" ? "Suspended" : "Inactive"}
                  </Pill>
                </td>
                <td className={td}>
                  <div className="flex items-center gap-4 text-xs">
                    <button type="button" className="inline-flex items-center gap-1.5 hover:underline"
                            onClick={() => startViewing(navigate, r, rows)}>
                      <Eye size={14} /> View
                    </button>
                    {canEdit && (
                      <button type="button" className="inline-flex items-center gap-1.5 hover:underline"
                              onClick={() => setModal({ tenant: r })}>
                        <Pencil size={14} /> Edit
                      </button>
                    )}
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {modal && <TenantModal tenant={modal.tenant} onClose={() => setModal(null)} onSaved={saved} />}

      {created && (
        <PModal title="Tenant created" onClose={() => setCreated(null)}
                footer={<PButton onClick={() => setCreated(null)}>Done</PButton>}>
          <p className="text-sm text-neutral-800">
            {created.tenant.name} was created, but the invitation e-mail could not be sent. Give these sign-in details
            to the tenant admin:
          </p>
          <div className="bg-neutral-100 border border-neutral-200 rounded-sm p-3 text-sm space-y-1 break-all">
            <p><span className="text-neutral-500">Email:</span> {created.tenant.adminEmail}</p>
            <p><span className="text-neutral-500">Temporary password:</span> {created.tempPassword}</p>
            <p><span className="text-neutral-500">Set-password link:</span> {created.inviteLink}</p>
          </div>
        </PModal>
      )}
    </div>
  );
}

export default function TenantList() {
  return (
    <Gate menu="tenants">
      <Content />
    </Gate>
  );
}
