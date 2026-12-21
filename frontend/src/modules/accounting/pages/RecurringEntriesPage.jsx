import { useCallback, useEffect, useMemo, useState } from "react";
import { useNavigate } from "react-router-dom";
import { toast } from "react-toastify";
import { Pause, Play, Trash2 } from "lucide-react";
import {
  getRecurringEntries, pauseRecurringEntry, resumeRecurringEntry, deleteRecurringEntry,
} from "../api/recurringEntriesApi";
import { getVendors } from "../api/accountingApi";
import { getAssociations } from "@/modules/associations/associationApi";
import { fmtDate } from "@/shared/utils/dates";

const inputCls = "w-full border border-gray-300 rounded px-3 py-2 text-sm bg-white focus:outline-none focus:ring-1 focus:ring-gray-500";
const FREQ = { WEEKLY: "Weekly", MONTHLY: "Monthly", QUARTERLY: "Quarterly", SEMI_ANNUALLY: "Semi-annually", ANNUALLY: "Annually" };
const money = (n) => new Intl.NumberFormat("en-US", { style: "currency", currency: "USD" }).format(n ?? 0);
const list = (res) => res?.data?.data || res?.data?.content || (Array.isArray(res?.data) ? res.data : []);

export default function RecurringEntriesPage() {
  const navigate = useNavigate();
  const [entries, setEntries] = useState([]);
  const [filter, setFilter] = useState("");
  const [assocs, setAssocs] = useState([]);
  const [vendors, setVendors] = useState([]);

  const load = useCallback(() => {
    getRecurringEntries(filter).then(setEntries).catch(() => toast.error("Could not load recurring transactions"));
  }, [filter]);

  useEffect(() => { load(); }, [load]);

  useEffect(() => {
    Promise.all([getAssociations(), getVendors()])
      .then(([a, v]) => { setAssocs(list(a)); setVendors(list(v)); })
      .catch(() => toast.error("Could not load associations and vendors"));
  }, []);

  const assocName = useMemo(() => Object.fromEntries(assocs.map((a) => [a.id, a.name])), [assocs]);
  const vendorName = useMemo(() => Object.fromEntries(vendors.map((v) => [v.id, v.companyName || `${v.firstName || ""} ${v.lastName || ""}`.trim()])), [vendors]);

  const act = async (fn, e, msg) => {
    try { await fn(e.id); toast.success(msg); load(); }
    catch (err) { toast.error(err?.response?.data?.message || "Action failed"); }
  };

  return (
    <div className="max-w-6xl">
      <div className="flex items-center justify-between mb-4">
        <h1 className="text-2xl font-semibold text-gray-900">Recurring Transactions</h1>
        <div className="flex gap-2">
          <button onClick={() => navigate("/dashboard/accounting/recurring/new/bill")} className="px-4 py-2 text-sm bg-[var(--color-primary)] text-white rounded hover:bg-[var(--color-primary-hover)]">+ Recurring Bill</button>
          <button onClick={() => navigate("/dashboard/accounting/recurring/new/journal")} className="px-4 py-2 text-sm border border-gray-300 rounded bg-white hover:bg-gray-50">+ Recurring Journal Entry</button>
        </div>
      </div>
      <p className="text-sm text-gray-600 mb-3">
        Each occurrence is created automatically on its date and appears under Bills or in the Journal / General Ledger.
      </p>

      <select className={`${inputCls} max-w-xs mb-3`} value={filter} onChange={(e) => setFilter(e.target.value)}>
        <option value="">All types</option>
        <option value="BILL">Recurring bills</option>
        <option value="JOURNAL">Recurring journal entries</option>
      </select>

      <div className="bg-white border border-gray-300 rounded overflow-x-auto">
        <table className="w-full text-sm">
          <thead className="bg-gray-50 border-b border-gray-300">
            <tr className="text-left text-gray-600">
              <th className="px-4 py-3">Type</th><th className="px-4 py-3">Association</th><th className="px-4 py-3">Description</th>
              <th className="px-4 py-3 text-right">Amount</th><th className="px-4 py-3">Frequency</th>
              <th className="px-4 py-3">Next date</th><th className="px-4 py-3">Status</th><th className="px-4 py-3 text-right">Actions</th>
            </tr>
          </thead>
          <tbody>
            {entries.length === 0 && <tr><td colSpan={8} className="px-4 py-8 text-center text-gray-500">No recurring transactions yet.</td></tr>}
            {entries.map((e) => (
              <tr key={e.id} className="border-b border-gray-100 last:border-0">
                <td className="px-4 py-3">{e.kind === "BILL" ? "Bill" : "Journal Entry"}</td>
                <td className="px-4 py-3">{assocName[e.associationId] || "—"}</td>
                <td className="px-4 py-3">
                  {e.memo || "—"}
                  {e.kind === "BILL" && vendorName[e.vendorId] && <div className="text-xs text-gray-500">{vendorName[e.vendorId]}</div>}
                  {e.lastError && <div className="text-xs text-red-600">Last run failed: {e.lastError}</div>}
                </td>
                <td className="px-4 py-3 text-right">{money(e.amount)}</td>
                <td className="px-4 py-3">{FREQ[e.frequency] || e.frequency}</td>
                <td className="px-4 py-3">{e.status === "ENDED" ? "—" : fmtDate(e.nextDate)}</td>
                <td className="px-4 py-3">{e.status === "ACTIVE" ? "Active" : e.status === "PAUSED" ? "Paused" : "Ended"}</td>
                <td className="px-4 py-3">
                  <div className="flex justify-end gap-3">
                    {e.status === "ACTIVE" && <button title="Pause" onClick={() => act(pauseRecurringEntry, e, "Paused")}><Pause size={16} /></button>}
                    {e.status === "PAUSED" && <button title="Resume" onClick={() => act(resumeRecurringEntry, e, "Resumed")}><Play size={16} /></button>}
                    <button title="Delete" className="text-red-600" onClick={() => act(deleteRecurringEntry, e, "Deleted")}><Trash2 size={16} /></button>
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

    </div>
  );
}
