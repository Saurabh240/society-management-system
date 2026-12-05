import React, { useState, useEffect, useCallback, useRef } from "react";
import { useParams, useNavigate } from "react-router-dom";
import { ChevronLeft, MoreHorizontal, X } from "lucide-react";
import { toast } from "react-toastify";
import { getUnitById } from "../unitApi";
import {
  getRecurringTransactions,
  createRecurringTransaction,
  endRecurringTransaction,
  getCoaAccounts,
} from "../unitLedgerApi";
import { getBankAccounts } from "@/modules/accounting/api/accountingApi";

const TYPES = {
  CHARGE:  { label: "Charge",  add: "Add recurring charge",  accountLabel: "Income account",  hint: "Creates an invoice for the owner on each date." },
  PAYMENT: { label: "Payment", add: "Add recurring payment", accountLabel: "Deposit to",      hint: "Records a payment against open invoices (up to what is owed)." },
  CREDIT:  { label: "Credit",  add: "Add recurring credit",  accountLabel: "Income account",  hint: "Lowers what the owner owes, e.g. a discount. No money moves." },
};

const FREQUENCIES = [
  { value: "WEEKLY", label: "Weekly" },
  { value: "MONTHLY", label: "Monthly" },
  { value: "QUARTERLY", label: "Quarterly" },
  { value: "SEMI_ANNUALLY", label: "Every 6 months" },
  { value: "ANNUALLY", label: "Annually" },
];
const FREQ_LABEL = Object.fromEntries(FREQUENCIES.map((f) => [f.value, f.label]));

const todayISO = () => {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
};
const money = (n) => `$${Number(n || 0).toLocaleString("en-US", { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
const fmtDate = (iso) => {
  if (!iso) return "—";
  const [y, m, d] = iso.split("-");
  return `${Number(m)}/${Number(d)}/${y}`;
};
const extractError = (err) =>
  err?.response?.data?.error || err?.response?.data?.message || err?.message || "An unexpected error occurred";

const durationText = (r) => {
  if (r.endType === "AFTER_OCCURRENCES") return `End after ${r.occurrences} occurrence${r.occurrences === 1 ? "" : "s"}`;
  if (r.endType === "ON_DATE") return `Until ${fmtDate(r.endDate)}`;
  return "Until I end it";
};
const postingText = (r) =>
  r.postDaysInAdvance === 0 ? "Post on the date" : `Post ${r.postDaysInAdvance} day${r.postDaysInAdvance === 1 ? "" : "s"} in advance`;

const TYPE_BADGE = {
  CHARGE:  "bg-orange-100 text-orange-800",
  PAYMENT: "bg-green-100 text-green-800",
  CREDIT:  "bg-blue-100 text-blue-800",
};

const blankForm = () => ({
  accountId: "",
  memo: "",
  amount: "",
  frequency: "MONTHLY",
  startDate: todayISO(),
  endType: "NEVER",
  occurrences: "12",
  endDate: "",
  postDaysInAdvance: "15",
});

export default function UnitRecurringTransactionsPage() {
  const { associationId, unitId } = useParams();
  const navigate = useNavigate();

  const [unit, setUnit] = useState(null);
  const [rows, setRows] = useState([]);
  const [loading, setLoading] = useState(true);
  const [incomeAccounts, setIncomeAccounts] = useState([]);
  const [bankAccounts, setBankAccounts] = useState([]);

  const [modalType, setModalType] = useState(null); // CHARGE | PAYMENT | CREDIT
  const [form, setForm] = useState(blankForm());
  const [saving, setSaving] = useState(false);

  const [menuId, setMenuId] = useState(null);
  const [endTarget, setEndTarget] = useState(null);
  const [ending, setEnding] = useState(false);
  const menuRef = useRef(null);

  const unitPath = `/dashboard/associations/${associationId}/units/${unitId}`;

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const res = await getRecurringTransactions(unitId);
      setRows(res.data?.data ?? res.data ?? []);
    } catch (err) {
      toast.error(extractError(err));
    } finally {
      setLoading(false);
    }
  }, [unitId]);

  useEffect(() => {
    load();
    getUnitById(unitId).then((r) => setUnit(r.data?.data || r.data)).catch(() => {});
    getCoaAccounts()
      .then((r) => setIncomeAccounts((r.data?.content ?? []).filter((a) => a.accountType === "INCOME")))
      .catch(() => {});
    getBankAccounts(associationId)
      .then((r) => {
        const list = r.data?.data || r.data?.content || (Array.isArray(r.data) ? r.data : []);
        setBankAccounts(list);
      })
      .catch(() => {});
  }, [unitId, associationId, load]);

  // close the row menu on outside click
  useEffect(() => {
    const onDoc = (e) => { if (menuRef.current && !menuRef.current.contains(e.target)) setMenuId(null); };
    document.addEventListener("mousedown", onDoc);
    return () => document.removeEventListener("mousedown", onDoc);
  }, []);

  const openModal = (type) => {
    const f = blankForm();
    if (type === "PAYMENT" && bankAccounts.length === 1) f.accountId = String(bankAccounts[0].id);
    setForm(f);
    setModalType(type);
  };

  const set = (k) => (e) => setForm((f) => ({ ...f, [k]: e.target.value }));

  const submit = async () => {
    const amount = parseFloat(form.amount);
    if (!form.accountId) return toast.error(modalType === "PAYMENT" ? "Select a bank account" : "Select an income account");
    if (!Number.isFinite(amount) || amount <= 0) return toast.error("Amount must be greater than zero");
    if (!form.startDate) return toast.error("First transaction date is required");
    if (form.startDate < todayISO()) return toast.error("The first transaction date cannot be in the past");
    if (form.endType === "AFTER_OCCURRENCES" && !(parseInt(form.occurrences, 10) >= 1)) return toast.error("Enter how many occurrences");
    if (form.endType === "ON_DATE" && (!form.endDate || form.endDate < form.startDate)) return toast.error("Pick an end date on or after the first date");
    const advance = parseInt(form.postDaysInAdvance, 10);
    if (!(advance >= 0 && advance <= 90)) return toast.error("Days in advance must be between 0 and 90");

    setSaving(true);
    try {
      await createRecurringTransaction(unitId, {
        type: modalType,
        incomeAccountId: modalType === "PAYMENT" ? null : Number(form.accountId),
        bankAccountId: modalType === "PAYMENT" ? Number(form.accountId) : null,
        memo: form.memo.trim() || null,
        amount,
        frequency: form.frequency,
        startDate: form.startDate,
        endType: form.endType,
        occurrences: form.endType === "AFTER_OCCURRENCES" ? parseInt(form.occurrences, 10) : null,
        endDate: form.endType === "ON_DATE" ? form.endDate : null,
        postDaysInAdvance: advance,
      });
      toast.success("Recurring " + TYPES[modalType].label.toLowerCase() + " scheduled");
      setModalType(null);
      load();
    } catch (err) {
      toast.error(extractError(err));
    } finally {
      setSaving(false);
    }
  };

  const confirmEnd = async () => {
    setEnding(true);
    try {
      await endRecurringTransaction(unitId, endTarget.id);
      toast.success("Recurring transaction ended");
      setEndTarget(null);
      load();
    } catch (err) {
      toast.error(extractError(err));
    } finally {
      setEnding(false);
    }
  };

  const input = "w-full border border-gray-300 rounded-md px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-gray-800";
  const labelCls = "block text-sm font-medium text-gray-700 mb-1";
  const hasEnded = rows.some((r) => r.status === "ENDED");
  const accountOptions = modalType === "PAYMENT"
    ? bankAccounts.map((b) => ({ id: b.id, name: b.bankAccountName || b.accountName || b.name || `Account ${b.id}` }))
    : incomeAccounts.map((a) => ({ id: a.id, name: a.accountName }));

  return (
    <div className="p-6 max-w-7xl mx-auto text-gray-800">
      <button onClick={() => navigate(unitPath)} className="flex items-center gap-1 text-sm text-gray-500 hover:text-gray-800 mb-3">
        <ChevronLeft size={16} /> Back to unit{unit ? ` ${unit.unitNumber}` : ""}
      </button>

      <div className="flex flex-wrap items-end justify-between gap-4 mb-5">
        <div>
          <h1 className="text-2xl font-bold">Recurring transactions</h1>
          <p className="text-sm text-gray-500 mt-1">
            {unit ? `Unit ${unit.unitNumber} · ` : ""}Charges, payments and credits that post automatically on a schedule.
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          <button onClick={() => openModal("CHARGE")}
            className="px-4 py-2 rounded-md text-sm font-semibold text-white hover:opacity-90"
            style={{ backgroundColor: "var(--color-primary)" }}>
            Add recurring charge
          </button>
          <button onClick={() => openModal("PAYMENT")}
            className="px-4 py-2 rounded-md text-sm font-semibold border border-gray-300 bg-white hover:bg-gray-50">
            Add recurring payment
          </button>
          <button onClick={() => openModal("CREDIT")}
            className="px-4 py-2 rounded-md text-sm font-semibold border border-gray-300 bg-white hover:bg-gray-50">
            Add recurring credit
          </button>
        </div>
      </div>

      <div className="bg-white border border-gray-300 rounded-xl shadow-sm overflow-x-auto">
        <div className="px-5 py-3 text-sm text-gray-500 border-b border-gray-200">
          {loading ? "Loading..." : `${rows.length} match${rows.length === 1 ? "" : "es"}`}
        </div>
        <table className="w-full text-sm">
          <thead className="bg-gray-100">
            <tr className="text-left text-xs font-bold uppercase text-gray-700">
              <th className="p-4">Next date</th>
              <th className="p-4">Type</th>
              <th className="p-4">Account</th>
              <th className="p-4">Memo</th>
              <th className="p-4">Frequency</th>
              <th className="p-4">Duration</th>
              <th className="p-4">Posting day</th>
              <th className="p-4 text-right">Amount</th>
              <th className="p-4 w-12" />
            </tr>
          </thead>
          <tbody className="divide-y divide-gray-200">
            {!loading && rows.length === 0 && (
              <tr><td colSpan={9} className="p-10 text-center text-gray-500">
                No recurring transactions yet. Use the buttons above to schedule a charge, payment or credit.
              </td></tr>
            )}
            {rows.map((r) => {
              const ended = r.status === "ENDED";
              const failed = (r.lastRunMessage || "").startsWith("FAILED");
              return (
                <tr key={r.id} className={ended ? "text-gray-400" : "hover:bg-gray-50"}>
                  <td className="p-4 whitespace-nowrap">
                    <span className={ended ? "line-through" : ""}>{fmtDate(r.nextDate)}</span>
                  </td>
                  <td className="p-4 whitespace-nowrap">
                    <span className={`inline-block px-2.5 py-1 rounded-full text-[10px] font-bold uppercase ${ended ? "bg-gray-100 text-gray-500" : TYPE_BADGE[r.type]}`}>
                      {TYPES[r.type].label}
                    </span>
                  </td>
                  <td className="p-4">{r.accountName || "—"}</td>
                  <td className="p-4">
                    {r.memo || "—"}
                    {r.lastRunMessage && (
                      <div className={`text-xs mt-0.5 ${failed ? "text-red-600" : "text-gray-400"}`} title={r.lastRunMessage}>
                        {r.lastRunMessage.length > 60 ? r.lastRunMessage.slice(0, 60) + "…" : r.lastRunMessage}
                      </div>
                    )}
                  </td>
                  <td className="p-4 whitespace-nowrap">{FREQ_LABEL[r.frequency]}</td>
                  <td className="p-4">
                    {durationText(r)}
                    {r.endType === "AFTER_OCCURRENCES" && (
                      <div className="text-xs text-gray-400">{r.occurrencesPosted} of {r.occurrences} posted</div>
                    )}
                  </td>
                  <td className="p-4 whitespace-nowrap">{postingText(r)}</td>
                  <td className="p-4 text-right whitespace-nowrap font-medium">{money(r.amount)}</td>
                  <td className="p-4 relative">
                    {!ended && (
                      <div ref={menuId === r.id ? menuRef : null}>
                        <button onClick={() => setMenuId(menuId === r.id ? null : r.id)}
                          className="p-1.5 rounded-full border border-gray-300 text-gray-500 hover:bg-gray-100" aria-label="Actions">
                          <MoreHorizontal size={16} />
                        </button>
                        {menuId === r.id && (
                          <div className="absolute right-4 top-12 z-20 w-56 bg-white border border-gray-200 rounded-lg shadow-lg py-1">
                            <button onClick={() => { setMenuId(null); setEndTarget(r); }}
                              className="w-full text-left px-4 py-2 text-sm text-red-600 hover:bg-gray-50">
                              End this recurring transaction
                            </button>
                          </div>
                        )}
                      </div>
                    )}
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>
      {hasEnded && (
        <p className="text-sm text-gray-600 mt-3">
          Recurring transactions with crossed-out "Next date" values have finished and will not post again.
        </p>
      )}

      {/* ── Add dialog ── */}
      {modalType && (
        <div className="fixed inset-0 z-50 bg-black/40 flex items-center justify-center p-4" onClick={() => !saving && setModalType(null)}>
          <div className="bg-white rounded-xl shadow-xl w-full max-w-lg max-h-[92vh] overflow-y-auto" onClick={(e) => e.stopPropagation()}>
            <div className="flex items-start justify-between p-5 border-b border-gray-200">
              <div>
                <h2 className="text-lg font-bold">{TYPES[modalType].add}</h2>
                <p className="text-sm text-gray-500 mt-0.5">{TYPES[modalType].hint}</p>
              </div>
              <button onClick={() => setModalType(null)} className="text-gray-400 hover:text-gray-700"><X size={20} /></button>
            </div>

            <div className="p-5 space-y-4">
              <div>
                <label className={labelCls}>{TYPES[modalType].accountLabel} *</label>
                <select className={input + " bg-white"} value={form.accountId} onChange={set("accountId")}>
                  <option value="">Select…</option>
                  {accountOptions.map((a) => <option key={a.id} value={a.id}>{a.name}</option>)}
                </select>
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div>
                  <label className={labelCls}>Amount *</label>
                  <input type="number" min="0" step="0.01" className={input} value={form.amount} onChange={set("amount")} placeholder="0.00" />
                </div>
                <div>
                  <label className={labelCls}>Memo</label>
                  <input className={input} value={form.memo} onChange={set("memo")} maxLength={255}
                    placeholder={modalType === "CHARGE" ? "Association fee" : ""} />
                </div>
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div>
                  <label className={labelCls}>Frequency *</label>
                  <select className={input + " bg-white"} value={form.frequency} onChange={set("frequency")}>
                    {FREQUENCIES.map((f) => <option key={f.value} value={f.value}>{f.label}</option>)}
                  </select>
                </div>
                <div>
                  <label className={labelCls}>First transaction date *</label>
                  <input type="date" min={todayISO()} className={input} value={form.startDate} onChange={set("startDate")} />
                </div>
              </div>

              <div>
                <label className={labelCls}>Duration *</label>
                <select className={input + " bg-white"} value={form.endType} onChange={set("endType")}>
                  <option value="NEVER">Until I end it</option>
                  <option value="AFTER_OCCURRENCES">End after a number of occurrences</option>
                  <option value="ON_DATE">End on a date</option>
                </select>
                {form.endType === "AFTER_OCCURRENCES" && (
                  <input type="number" min="1" className={input + " mt-2"} value={form.occurrences} onChange={set("occurrences")} placeholder="Number of occurrences" />
                )}
                {form.endType === "ON_DATE" && (
                  <input type="date" min={form.startDate} className={input + " mt-2"} value={form.endDate} onChange={set("endDate")} />
                )}
              </div>

              <div>
                <label className={labelCls}>Create the transaction this many days in advance</label>
                <input type="number" min="0" max="90" className={input} value={form.postDaysInAdvance} onChange={set("postDaysInAdvance")} />
                <p className="text-xs text-gray-500 mt-1">
                  It is booked under the transaction date, but appears on the ledger this many days earlier. Use 0 to post on the date itself.
                </p>
              </div>
            </div>

            <div className="flex justify-end gap-3 p-5 border-t border-gray-200">
              <button onClick={() => setModalType(null)} disabled={saving}
                className="px-4 py-2 text-sm rounded-md border border-gray-300 hover:bg-gray-50">Cancel</button>
              <button onClick={submit} disabled={saving}
                className="px-4 py-2 text-sm rounded-md text-white font-semibold disabled:opacity-60"
                style={{ backgroundColor: "var(--color-primary)" }}>
                {saving ? "Saving..." : "Save"}
              </button>
            </div>
          </div>
        </div>
      )}

      {/* ── End confirmation ── */}
      {endTarget && (
        <div className="fixed inset-0 z-50 bg-black/40 flex items-center justify-center p-4" onClick={() => !ending && setEndTarget(null)}>
          <div className="bg-white rounded-xl shadow-xl w-full max-w-md p-6" onClick={(e) => e.stopPropagation()}>
            <h2 className="text-lg font-bold mb-2">End this recurring {TYPES[endTarget.type].label.toLowerCase()}?</h2>
            <p className="text-sm text-gray-600 mb-5">
              {money(endTarget.amount)} {FREQ_LABEL[endTarget.frequency].toLowerCase()} will stop posting. Anything already posted stays on the ledger.
            </p>
            <div className="flex justify-end gap-3">
              <button onClick={() => setEndTarget(null)} disabled={ending} className="px-4 py-2 text-sm rounded-md border border-gray-300 hover:bg-gray-50">Keep it</button>
              <button onClick={confirmEnd} disabled={ending} className="px-4 py-2 text-sm rounded-md bg-red-600 text-white font-semibold hover:bg-red-700 disabled:opacity-60">
                {ending ? "Ending..." : "End it"}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
