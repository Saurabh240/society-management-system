import { useCallback, useEffect, useState } from "react";
import { toast } from "react-toastify";
import { listDemoRequests, updateDemoRequest, createDemoAccount } from "./demoApi";

const STATUS_STYLE = {
  NEW:          "bg-blue-50 text-blue-700",
  CONTACTED:    "bg-amber-50 text-amber-700",
  DEMO_CREATED: "bg-green-50 text-green-700",
  EXPIRED:      "bg-gray-100 text-gray-600",
  CLOSED:       "bg-red-50 text-red-700",
};
const STATUS_LABEL = { NEW: "New", CONTACTED: "Contacted", DEMO_CREATED: "Demo live", EXPIRED: "Expired", CLOSED: "Closed" };
const STATUSES = ["NEW", "CONTACTED", "CLOSED"];

const fmt = (iso) => (iso ? new Date(iso).toLocaleString() : "-");
// <input type="datetime-local"> <-> ISO
const toLocalInput = (iso) => {
  if (!iso) return "";
  const d = new Date(iso);
  const pad = (n) => String(n).padStart(2, "0");
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
};

const errMsg = (e, fallback) => e.response?.data?.message || e.response?.data?.error || fallback;

export default function DemoRequestsPage() {
  const [rows, setRows] = useState([]);
  const [loading, setLoading] = useState(true);
  const [filter, setFilter] = useState("ALL");
  const [selected, setSelected] = useState(null);
  const [form, setForm] = useState({ status: "NEW", demoDate: "", adminNotes: "" });
  const [days, setDays] = useState(15);
  const [busy, setBusy] = useState(false);
  const [result, setResult] = useState(null); // credentials dialog

  const load = useCallback(async () => {
    setLoading(true);
    try {
      setRows(await listDemoRequests());
    } catch (e) {
      toast.error(errMsg(e, "Could not load demo requests"));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => { load(); }, [load]);

  const open = (r) => {
    setSelected(r);
    setForm({ status: r.status, demoDate: toLocalInput(r.demoDate), adminNotes: r.adminNotes || "" });
  };

  const save = async () => {
    setBusy(true);
    try {
      const updated = await updateDemoRequest(selected.id, {
        status: form.status,
        demoDate: form.demoDate ? new Date(form.demoDate).toISOString() : null,
        adminNotes: form.adminNotes,
      });
      toast.success("Saved");
      setSelected(updated);
      load();
    } catch (e) {
      toast.error(errMsg(e, "Could not save"));
    } finally {
      setBusy(false);
    }
  };

  const approve = async () => {
    setBusy(true);
    try {
      const out = await createDemoAccount(selected.id, Number(days) || 15);
      setResult(out);
      setSelected(null);
      load();
    } catch (e) {
      toast.error(errMsg(e, "Could not create the demo account"));
    } finally {
      setBusy(false);
    }
  };

  const shown = rows.filter((r) => filter === "ALL" || r.status === filter);
  const input = "w-full border border-gray-300 rounded-md px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-[var(--color-primary)]";
  const canApprove = selected && (selected.status === "NEW" || selected.status === "CONTACTED") && !selected.tenantId;

  return (
    <div className="p-6">
      <div className="flex flex-wrap items-center justify-between gap-3 mb-4">
        <h2 className="text-2xl font-semibold text-gray-900">Demo Requests</h2>
        <select value={filter} onChange={(e) => setFilter(e.target.value)} className="border border-gray-300 rounded-md px-3 py-2 text-sm bg-white">
          <option value="ALL">All</option>
          {Object.keys(STATUS_LABEL).map((s) => <option key={s} value={s}>{STATUS_LABEL[s]}</option>)}
        </select>
      </div>

      <div className="bg-white border border-gray-300 rounded-xl shadow-sm overflow-x-auto">
        <table className="w-full text-sm">
          <thead style={{ backgroundColor: "#a9c3f7" }}>
            <tr className="text-left text-xs font-bold uppercase text-gray-800">
              <th className="p-3">Received</th><th className="p-3">Name</th><th className="p-3">Company</th>
              <th className="p-3">Email / Phone</th><th className="p-3">Units</th><th className="p-3">Demo date</th><th className="p-3">Status</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-gray-200">
            {loading ? (
              <tr><td colSpan={7} className="p-8 text-center text-gray-400">Loading...</td></tr>
            ) : shown.length === 0 ? (
              <tr><td colSpan={7} className="p-8 text-center text-gray-500">No demo requests.</td></tr>
            ) : shown.map((r) => (
              <tr key={r.id} onClick={() => open(r)} className="hover:bg-gray-50 cursor-pointer">
                <td className="p-3 whitespace-nowrap">{fmt(r.createdAt)}</td>
                <td className="p-3 font-medium">{r.name}</td>
                <td className="p-3">{r.companyName}</td>
                <td className="p-3">{r.email}<div className="text-xs text-gray-500">{r.phone}</div></td>
                <td className="p-3">{r.unitCount ?? "-"}</td>
                <td className="p-3 whitespace-nowrap">{fmt(r.demoDate)}</td>
                <td className="p-3"><span className={`px-2 py-0.5 rounded-full text-xs font-semibold ${STATUS_STYLE[r.status]}`}>{STATUS_LABEL[r.status]}</span></td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {/* Detail dialog */}
      {selected && (
        <div className="fixed inset-0 bg-black/40 z-50 flex items-center justify-center p-4" onClick={() => !busy && setSelected(null)}>
          <div className="bg-white rounded-xl shadow-xl w-full max-w-lg max-h-[90vh] overflow-y-auto p-6 space-y-4" onClick={(e) => e.stopPropagation()}>
            <h3 className="text-lg font-bold">{selected.companyName}</h3>
            <div className="text-sm text-gray-700 space-y-1">
              <div><span className="text-gray-500">Contact:</span> {selected.name}</div>
              <div><span className="text-gray-500">Email:</span> {selected.email}</div>
              <div><span className="text-gray-500">Phone:</span> {selected.phone || "-"}</div>
              <div><span className="text-gray-500">Units:</span> {selected.unitCount ?? "-"}</div>
              {selected.message && <div className="bg-gray-50 rounded-md p-2 mt-2">{selected.message}</div>}
            </div>

            <div>
              <label className="block text-sm font-medium text-gray-700 mb-1">Status</label>
              <select className={input} value={form.status} onChange={(e) => setForm((f) => ({ ...f, status: e.target.value }))}
                disabled={selected.status === "DEMO_CREATED" || selected.status === "EXPIRED"}>
                {(STATUSES.includes(form.status) ? STATUSES : [form.status]).map((s) => <option key={s} value={s}>{STATUS_LABEL[s]}</option>)}
              </select>
            </div>
            <div>
              <label className="block text-sm font-medium text-gray-700 mb-1">Demo date</label>
              <input type="datetime-local" className={input} value={form.demoDate} onChange={(e) => setForm((f) => ({ ...f, demoDate: e.target.value }))} />
            </div>
            <div>
              <label className="block text-sm font-medium text-gray-700 mb-1">Notes</label>
              <textarea rows={3} className={input} value={form.adminNotes} onChange={(e) => setForm((f) => ({ ...f, adminNotes: e.target.value }))} />
            </div>

            {canApprove && (
              <div className="border-t pt-4">
                <p className="text-sm text-gray-600 mb-2">
                  Approving creates a demo account filled with test data and emails the login to {selected.email}.
                  After the trial the test data is deleted and the account disabled; the contact details above are kept.
                </p>
                <div className="flex items-center gap-2 mb-3">
                  <label className="text-sm text-gray-700">Demo length (days)</label>
                  <input type="number" min={1} max={60} value={days} onChange={(e) => setDays(e.target.value)} className="w-20 border border-gray-300 rounded-md px-2 py-1 text-sm" />
                </div>
                <button onClick={approve} disabled={busy} className="px-4 py-2 rounded-lg text-white text-sm font-semibold bg-green-600 hover:bg-green-700 disabled:opacity-60">
                  {busy ? "Working..." : "Approve & create demo account"}
                </button>
              </div>
            )}

            <div className="flex justify-end gap-3 pt-2">
              <button onClick={() => setSelected(null)} disabled={busy} className="px-4 py-2 text-sm rounded-lg border border-gray-300">Close</button>
              <button onClick={save} disabled={busy} className="px-4 py-2 text-sm rounded-lg bg-[var(--color-primary)] text-white disabled:opacity-60">Save</button>
            </div>
          </div>
        </div>
      )}

      {/* Credentials dialog */}
      {result && (
        <div className="fixed inset-0 bg-black/40 z-50 flex items-center justify-center p-4">
          <div className="bg-white rounded-xl shadow-xl w-full max-w-md p-6 space-y-3">
            <h3 className="text-lg font-bold">Demo account ready</h3>
            <p className="text-sm text-gray-600">
              {result.emailSent
                ? "The login details were emailed to the customer. They are shown here once in case you need them."
                : "The email could NOT be sent. Pass these details on to the customer yourself."}
            </p>
            <div className="bg-gray-50 rounded-md p-3 text-sm space-y-1 break-all">
              <div><span className="text-gray-500">Company:</span> {result.tenantName}</div>
              <div><span className="text-gray-500">Login:</span> {result.loginEmail}</div>
              <div><span className="text-gray-500">Temporary password:</span> <code>{result.temporaryPassword}</code></div>
              {result.setPasswordLink && <div><span className="text-gray-500">Set-password link:</span> {result.setPasswordLink}</div>}
              <div><span className="text-gray-500">Expires:</span> {fmt(result.expiresAt)}</div>
            </div>
            <div className="flex justify-end">
              <button onClick={() => setResult(null)} className="px-4 py-2 text-sm rounded-lg bg-[var(--color-primary)] text-white">Done</button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
