import { useCallback, useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import { toast } from "react-toastify";
import {
  getRecurringTransactions,
  endRecurringTransaction,
  pauseRecurringTransaction,
  resumeRecurringTransaction,
  postNextRecurringTransaction,
} from "../unitLedgerApi";
import { fmtDate } from "@/shared/utils/dates";

const FREQ_LABEL = {
  WEEKLY: "Weekly",
  MONTHLY: "Monthly",
  QUARTERLY: "Quarterly",
  SEMI_ANNUALLY: "Every 6 months",
  ANNUALLY: "Annually",
};
const TYPE_LABEL = { CHARGE: "Charge", PAYMENT: "Payment", CREDIT: "Credit" };
const STATUS_STYLE = {
  ACTIVE: "bg-green-50 text-green-700 border-green-300",
  PAUSED: "bg-amber-50 text-amber-700 border-amber-300",
  ENDED: "bg-gray-100 text-gray-500 border-gray-300",
};
const money = (n) => `$${Number(n || 0).toLocaleString("en-US", { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
const errMsg = (e) => e?.response?.data?.message || e?.response?.data?.error || e?.message || "Something went wrong";

/**
 * Recurring schedules for one unit, with Edit / Create next / Pause-Resume / Delete.
 * type = "CHARGE" | "PAYMENT" | "CREDIT" to show one kind, or omitted for all.
 */
export default function RecurringSection({ associationId, unitId, type, title, subtitle, addLabel, onChanged }) {
  const navigate = useNavigate();
  const [rows, setRows] = useState([]);
  const [loading, setLoading] = useState(true);
  const [confirm, setConfirm] = useState(null);
  const [busy, setBusy] = useState(false);

  const base = `/dashboard/associations/${associationId}/units/${unitId}/recurring`;

  const load = useCallback(async () => {
    try {
      const res = await getRecurringTransactions(unitId);
      const all = res.data?.data ?? res.data ?? [];
      setRows(type ? all.filter((r) => r.type === type) : all);
    } catch (e) {
      toast.error(errMsg(e));
    } finally {
      setLoading(false);
    }
  }, [unitId, type]);

  useEffect(() => { load(); }, [load]);

  const run = async (fn, okMsg) => {
    setBusy(true);
    try {
      await fn();
      toast.success(okMsg);
      await load();
      onChanged?.();
    } catch (e) {
      toast.error(errMsg(e));
    } finally {
      setBusy(false);
    }
  };

  const linkBtn = "px-3 py-1.5 text-sm text-gray-600 hover:text-gray-900 disabled:opacity-50";

  return (
    <div className="bg-white border border-gray-300 rounded-xl shadow-sm mb-8">
      <div className="flex flex-wrap items-center justify-between gap-3 p-5 border-b border-gray-200">
        <div>
          <h2 className="font-semibold text-gray-900">{title}</h2>
          {subtitle && <p className="text-xs text-gray-500 mt-0.5">{subtitle}</p>}
        </div>
        {addLabel && (
          <button
            type="button"
            onClick={() => navigate(`${base}/new?type=${type || "CHARGE"}`)}
            className="px-4 py-2 text-sm font-semibold border border-gray-300 rounded-md bg-white hover:bg-gray-50"
          >
            {addLabel}
          </button>
        )}
      </div>

      {loading ? (
        <div className="p-6 text-center text-sm text-gray-500">Loading…</div>
      ) : rows.length === 0 ? (
        <div className="p-6 text-center text-sm text-gray-500">
          No recurring {type ? TYPE_LABEL[type].toLowerCase() + "s" : "transactions"} have been configured for this unit.
        </div>
      ) : (
        <div className="divide-y divide-gray-200">
          {rows.map((r) => {
            const ended = r.status === "ENDED";
            return (
              <div key={r.id} className="flex flex-wrap items-center gap-x-8 gap-y-2 px-5 py-4">
                <div className="min-w-48 flex-1">
                  <div className="font-semibold text-gray-900">
                    {r.memo || `Recurring ${TYPE_LABEL[r.type].toLowerCase()}`}
                    {!type && (
                      <span className="ml-2 text-[10px] font-bold uppercase px-2 py-0.5 rounded-full bg-gray-100 text-gray-600">
                        {TYPE_LABEL[r.type]}
                      </span>
                    )}
                  </div>
                  <div className="text-xs text-gray-500">{r.accountName || "—"} · {FREQ_LABEL[r.frequency]}</div>
                  {r.lastRunMessage && (
                    <div className={`text-xs mt-0.5 ${r.lastRunMessage.startsWith("FAILED") ? "text-red-600" : "text-gray-400"}`}>
                      {r.lastRunMessage.length > 70 ? r.lastRunMessage.slice(0, 70) + "…" : r.lastRunMessage}
                    </div>
                  )}
                </div>
                <div>
                  <div className="text-xs text-gray-500">Amount</div>
                  <div className="font-medium">{money(r.amount)}</div>
                </div>
                <div>
                  <div className="text-xs text-gray-500">Next date</div>
                  <div className="font-medium">{ended ? "—" : fmtDate(r.nextDate)}</div>
                </div>
                <span className={`text-xs font-semibold px-2.5 py-1 rounded border ${STATUS_STYLE[r.status] || STATUS_STYLE.ACTIVE}`}>
                  {r.status === "ACTIVE" ? "Active" : r.status === "PAUSED" ? "Paused" : "Ended"}
                </span>
                {!ended && (
                  <div className="flex items-center ml-auto">
                    <button type="button" className={linkBtn} disabled={busy} onClick={() => navigate(`${base}/${r.id}/edit`)}>Edit</button>
                    {r.status === "ACTIVE" && (
                      <button
                        type="button"
                        disabled={busy}
                        onClick={() => run(() => postNextRecurringTransaction(unitId, r.id), "Next transaction created")}
                        className="px-3 py-1.5 text-sm font-medium border border-gray-300 rounded-md hover:bg-gray-50 disabled:opacity-50"
                      >
                        {r.type === "CHARGE" ? "Create Next Invoice" : r.type === "PAYMENT" ? "Post Next Payment" : "Post Next Credit"}
                      </button>
                    )}
                    {r.status === "ACTIVE" ? (
                      <button type="button" className={linkBtn} disabled={busy}
                        onClick={() => run(() => pauseRecurringTransaction(unitId, r.id), "Recurring transaction paused")}>Pause</button>
                    ) : (
                      <button type="button" className={linkBtn} disabled={busy}
                        onClick={() => run(() => resumeRecurringTransaction(unitId, r.id), "Recurring transaction resumed")}>Resume</button>
                    )}
                    <button type="button" className={linkBtn + " hover:text-red-600"} disabled={busy} onClick={() => setConfirm(r)}>Delete</button>
                  </div>
                )}
              </div>
            );
          })}
        </div>
      )}

      {confirm && (
        <div className="fixed inset-0 z-50 bg-black/40 flex items-center justify-center p-4" onClick={() => !busy && setConfirm(null)}>
          <div className="bg-white rounded-xl shadow-xl w-full max-w-md p-6" onClick={(e) => e.stopPropagation()}>
            <h3 className="text-lg font-bold mb-2">Delete this recurring {TYPE_LABEL[confirm.type].toLowerCase()}?</h3>
            <p className="text-sm text-gray-600 mb-5">
              It will stop posting. Anything already posted stays on the ledger.
            </p>
            <div className="flex justify-end gap-3">
              <button type="button" disabled={busy} onClick={() => setConfirm(null)} className="px-4 py-2 text-sm rounded-md border border-gray-300 hover:bg-gray-50">Cancel</button>
              <button
                type="button"
                disabled={busy}
                onClick={async () => {
                  const target = confirm;
                  setConfirm(null);
                  await run(() => endRecurringTransaction(unitId, target.id), "Recurring transaction deleted");
                }}
                className="px-4 py-2 text-sm rounded-md bg-red-600 text-white font-semibold hover:bg-red-700 disabled:opacity-60"
              >
                Delete
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
