import { useCallback, useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import { Eye, Pencil } from "lucide-react";
import { listSubscriptions, listTenants } from "../admin/platformApi";
import { Gate, usePlatformMe } from "../admin/PlatformContext";
import { startViewing } from "../admin/viewTenant";
import { PLAN_LABEL, PageTitle, Pill, td, th } from "../admin/ui";
import SubscriptionModal from "./SubscriptionModal";

function Content() {
  const navigate = useNavigate();
  const { can } = usePlatformMe();
  const canEdit = can("subscriptions", "edit");

  const [rows, setRows] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [editing, setEditing] = useState(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError("");
    try {
      setRows(await listSubscriptions());
    } catch (e) {
      setError(e.message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => { load(); }, [load]);

  // The tenant view needs the full tenant list for its Previous / Next buttons.
  const view = async (row) => {
    let list = rows.map((r) => ({ id: r.tenantId, name: r.tenantName }));
    try {
      const all = await listTenants();
      list = all.map((t) => ({ id: t.id, name: t.name }));
    } catch { /* the subscription list is a good enough fallback */ }
    startViewing(navigate, { id: row.tenantId, name: row.tenantName }, list);
  };

  return (
    <div>
      <PageTitle title="Subscriptions" />
      {error && <p className="text-sm text-red-600 mb-4">{error}</p>}

      <div className="bg-white border border-neutral-200 rounded-sm overflow-x-auto">
        <table className="w-full min-w-[720px]">
          <thead className="bg-neutral-100 border-b border-neutral-200">
            <tr>
              <th className={th}>Tenant</th>
              <th className={th}>Current Plan</th>
              <th className={th}>Unit Limit</th>
              <th className={th}>Units Used</th>
              <th className={th}>Status</th>
              <th className={th}>Actions</th>
            </tr>
          </thead>
          <tbody>
            {loading && (
              <tr><td colSpan={6} className="px-4 py-8 text-center text-sm text-neutral-500">Loading subscriptions...</td></tr>
            )}
            {!loading && rows.length === 0 && (
              <tr><td colSpan={6} className="px-4 py-8 text-center text-sm text-neutral-500">No subscriptions yet.</td></tr>
            )}
            {rows.map((r) => (
              <tr key={r.tenantId} className="border-b border-neutral-200 last:border-0">
                <td className={td}>
                  <button type="button" className="text-blue-700 hover:underline text-left" onClick={() => view(r)}>
                    {r.tenantName}
                  </button>
                </td>
                <td className={td}>
                  <span className="mr-2">{PLAN_LABEL[r.plan] || r.plan}</span>
                  {r.onTrial && <Pill tone="gray">Free Trial</Pill>}
                </td>
                <td className={td}>{r.unitLimit}</td>
                <td className={td}>{r.unitsUsed}</td>
                <td className={td}>
                  <Pill tone={r.status === "ACTIVE" ? "neutral" : "red"}>
                    {r.status === "ACTIVE" ? "Active" : r.status === "SUSPENDED" ? "Suspended" : "Inactive"}
                  </Pill>
                </td>
                <td className={td}>
                  <div className="flex items-center gap-4 text-xs">
                    <button type="button" className="inline-flex items-center gap-1.5 hover:underline" onClick={() => view(r)}>
                      <Eye size={14} /> View
                    </button>
                    {canEdit && (
                      <button type="button" className="inline-flex items-center gap-1.5 hover:underline"
                              onClick={() => setEditing(r)}>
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

      {editing && (
        <SubscriptionModal row={editing} onClose={() => setEditing(null)}
                           onSaved={() => { setEditing(null); load(); }} />
      )}
    </div>
  );
}

export default function SubscriptionList() {
  return (
    <Gate menu="subscriptions">
      <Content />
    </Gate>
  );
}
