import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import { toast } from "react-toastify";
import { getApplicationSettings, saveApplicationSettings } from "../api/applicationSettingsApi";

const inputCls = "w-full border border-gray-300 rounded px-3 py-2 text-sm bg-white focus:outline-none focus:ring-1 focus:ring-gray-500 disabled:bg-gray-100 disabled:text-gray-400";

const BASES = [{ v: "ACCRUAL", l: "Accrual" }, { v: "CASH", l: "Cash" }];
const ALLOCATIONS = [{ v: "OLDEST_INVOICE", l: "Apply payment to the oldest invoice" }];

/** category: "ACCOUNTING" | "RESIDENT" */
export default function SettingsCategoryPage({ category }) {
  const navigate = useNavigate();
  const accounting = category === "ACCOUNTING";
  const title = accounting ? "Accounting Settings" : "Resident Settings";
  const [data, setData] = useState(null);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    getApplicationSettings(category)
      .then(setData)
      .catch((e) => toast.error(e?.response?.data?.message || "Could not load settings"));
  }, [category]);

  if (!data) return <div className="text-sm text-gray-400 py-10">Loading...</div>;

  const setDefault = (patch) => setData((d) => ({ ...d, ...patch }));
  const setOverride = (id, patch) =>
    setData((d) => ({ ...d, overrides: d.overrides.map((o) => (o.associationId === id ? { ...o, ...patch } : o)) }));

  const save = async () => {
    if (accounting && !data.fyEndDate) { toast.error("Financial year end date is required"); return; }
    setSaving(true);
    try {
      setData(await saveApplicationSettings(category, data));
      toast.success(`${title} saved`);
    } catch (e) {
      toast.error(e?.response?.data?.message || "Could not save settings");
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="max-w-4xl">
      <div className="bg-white border border-gray-300 rounded">
        <div className="px-6 py-4 border-b border-gray-300">
          <div className="text-base font-semibold text-gray-900">{title}</div>
          <div className="text-xs text-gray-500 mt-1">
            {accounting
              ? "Set the accounting defaults used by all associations unless an override is enabled."
              : "Control how resident payments are allocated to open invoices on the unit ledger."}
          </div>
        </div>

        <div className="px-6 py-5 grid grid-cols-1 md:grid-cols-2 gap-4 border-b border-gray-300">
          {accounting ? (
            <>
              <div>
                <label className="block text-sm text-gray-800 mb-1">Default Accounting Basis *</label>
                <select className={inputCls} value={data.accountingBasis} onChange={(e) => setDefault({ accountingBasis: e.target.value })}>
                  {BASES.map((b) => <option key={b.v} value={b.v}>{b.l}</option>)}
                </select>
              </div>
              <div>
                <label className="block text-sm text-gray-800 mb-1">Financial Year End Date *</label>
                <input type="date" className={inputCls} value={data.fyEndDate || ""} onChange={(e) => setDefault({ fyEndDate: e.target.value })} />
              </div>
            </>
          ) : (
            <div className="md:col-span-2 md:w-2/3">
              <label className="block text-sm text-gray-800 mb-1">Default Payment Allocation *</label>
              <select className={inputCls} value={data.paymentAllocation} onChange={(e) => setDefault({ paymentAllocation: e.target.value })}>
                {ALLOCATIONS.map((b) => <option key={b.v} value={b.v}>{b.l}</option>)}
              </select>
            </div>
          )}
        </div>

        <div className="px-6 py-4 border-b border-gray-300">
          <div className="text-sm font-semibold text-gray-900">Association Overrides</div>
          <div className="text-xs text-gray-500 mt-1">
            {accounting ? "Enable an override only when an association should not use the application defaults."
                        : "Enable an override when an association needs a different payment allocation rule."}
          </div>
        </div>

        {data.overrides.length === 0 && <div className="px-6 py-6 text-sm text-gray-400">No associations yet.</div>}
        {data.overrides.map((o) => (
          <div key={o.associationId} className="px-6 py-4 border-b border-gray-200 flex flex-col md:flex-row md:items-center justify-between gap-4">
            <label className="flex items-start gap-3 cursor-pointer">
              <input type="checkbox" className="mt-1" checked={o.enabled} onChange={(e) => setOverride(o.associationId, { enabled: e.target.checked })} />
              <span>
                <span className="block text-sm font-medium text-gray-900">{o.associationName}</span>
                <span className="block text-xs text-gray-500">{o.enabled ? "Uses override" : "Uses application defaults"}</span>
              </span>
            </label>
            <div className="flex gap-3">
              {accounting ? (
                <>
                  <div className="w-44">
                    <div className="text-xs text-gray-500 mb-0.5">Accounting Basis</div>
                    <select className={inputCls} disabled={!o.enabled} value={o.accountingBasis} onChange={(e) => setOverride(o.associationId, { accountingBasis: e.target.value })}>
                      {BASES.map((b) => <option key={b.v} value={b.v}>{b.l}</option>)}
                    </select>
                  </div>
                  <div className="w-44">
                    <div className="text-xs text-gray-500 mb-0.5">Financial Year End Date</div>
                    <input type="date" className={inputCls} disabled={!o.enabled} value={o.fyEndDate || ""} onChange={(e) => setOverride(o.associationId, { fyEndDate: e.target.value })} />
                  </div>
                </>
              ) : (
                <div className="w-72">
                  <div className="text-xs text-gray-500 mb-0.5">Payment Allocation</div>
                  <select className={inputCls} disabled={!o.enabled} value={o.paymentAllocation} onChange={(e) => setOverride(o.associationId, { paymentAllocation: e.target.value })}>
                    {ALLOCATIONS.map((b) => <option key={b.v} value={b.v}>{b.l.replace("Apply payment to", "Apply to")}</option>)}
                  </select>
                </div>
              )}
            </div>
          </div>
        ))}

        <div className="px-6 py-4 flex justify-end gap-3 bg-gray-50">
          <button onClick={() => navigate("/dashboard/application-settings")} className="px-5 py-2 text-sm border border-gray-300 rounded bg-white hover:bg-gray-100">Cancel</button>
          <button onClick={save} disabled={saving} className="px-5 py-2 text-sm bg-[var(--color-primary)] text-white rounded hover:bg-[var(--color-primary-hover)] disabled:opacity-60">
            {saving ? "Saving..." : `Save ${title}`}
          </button>
        </div>
      </div>
    </div>
  );
}
