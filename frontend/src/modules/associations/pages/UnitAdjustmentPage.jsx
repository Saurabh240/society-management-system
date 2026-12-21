import { useEffect, useState } from "react";
import { useNavigate, useParams } from "react-router-dom";
import { ChevronLeft } from "lucide-react";
import { toast } from "react-toastify";
import { getUnitById } from "../unitApi";
import { getUnitLedgerSummary, issueUnitCredit, issueUnitRefund } from "../unitLedgerApi";
import { getBankAccounts } from "@/modules/accounting/api/accountingApi";
import { todayISO } from "@/shared/utils/dates";

const inputCls = "w-full border border-gray-300 rounded px-3 py-2 text-sm bg-white focus:outline-none focus:ring-1 focus:ring-gray-500";
const money = (n) => new Intl.NumberFormat("en-US", { style: "currency", currency: "USD" }).format(n ?? 0);
const unwrap = (r) => r?.data?.data ?? r?.data;

const CONFIG = {
  credit: {
    title: "Issue Credit", noun: "Credit", button: "Issue Credit",
    sub: "Credits reduce the outstanding balance on this unit ledger.",
    note: null,
    reasons: ["Account adjustment", "Billing error", "Goodwill credit", "Other"],
    notesPh: "Add supporting details for this credit",
    refPh: "Optional internal reference",
  },
  refund: {
    title: "Issue Refund", noun: "Refund", button: "Issue Refund",
    sub: "Record money returned to the owner and add it to the unit ledger.",
    note: "A refund records money returned and increases the ledger balance by the refund amount.",
    reasons: ["Overpayment refund", "Move-out refund", "Billing error", "Other"],
    notesPh: "Add supporting details for this refund",
    refPh: "Optional check or transaction reference",
  },
};
const METHODS = ["Original payment method", "Check", "ACH / Bank transfer", "Cash"];

export default function UnitAdjustmentPage({ mode }) {
  const cfg = CONFIG[mode];
  const { associationId, unitId } = useParams();
  const navigate = useNavigate();
  const back = () => navigate(`/dashboard/associations/${associationId}/units/${unitId}/ledger`);

  const [unit, setUnit] = useState(null);
  const [balance, setBalance] = useState(0);
  const [banks, setBanks] = useState([]);
  const [saving, setSaving] = useState(false);
  const [f, setF] = useState({
    date: todayISO(), amount: "", reason: cfg.reasons[0], refundMethod: METHODS[0],
    bankAccountId: "", referenceNumber: "", notes: "",
  });
  const set = (k) => (e) => setF((x) => ({ ...x, [k]: e.target.value }));

  useEffect(() => {
    getUnitById(unitId).then((r) => setUnit(unwrap(r))).catch(() => toast.error("Could not load the unit"));
    getUnitLedgerSummary(unitId).then((r) => setBalance(unwrap(r)?.currentBalance ?? 0)).catch(() => {});
    if (mode === "refund") {
      getBankAccounts(associationId).then((r) => {
        const all = unwrap(r)?.content || unwrap(r) || [];
        const active = all.filter((b) => b.active !== false);
        setBanks(active);
        if (active.length === 1) setF((x) => ({ ...x, bankAccountId: String(active[0].id) }));
      }).catch(() => {});
    }
  }, [unitId, associationId, mode]);

  const submit = async (e) => {
    e.preventDefault();
    if (!f.date) return toast.error(`${cfg.noun} date is required`);
    if (!(Number(f.amount) > 0)) return toast.error(`${cfg.noun} amount must be greater than zero`);
    if (mode === "refund" && !f.bankAccountId) return toast.error("Choose the bank account the refund is paid from");
    setSaving(true);
    try {
      const body = {
        date: f.date, amount: Number(f.amount), reason: f.reason,
        referenceNumber: f.referenceNumber, notes: f.notes,
        ...(mode === "refund" ? { refundMethod: f.refundMethod, bankAccountId: Number(f.bankAccountId) } : {}),
      };
      await (mode === "credit" ? issueUnitCredit(unitId, body) : issueUnitRefund(unitId, body));
      toast.success(`${cfg.noun} recorded`);
      back();
    } catch (err) {
      toast.error(err?.response?.data?.message || err?.response?.data?.error || `Could not issue the ${cfg.noun.toLowerCase()}`);
    } finally {
      setSaving(false);
    }
  };

  const L = ({ children }) => <label className="block text-sm text-gray-800 mb-1">{children}</label>;

  return (
    <div className="max-w-5xl">
      <button onClick={back} className="flex items-center gap-1 text-sm text-gray-600 hover:text-gray-900 mb-3">
        <ChevronLeft size={14} /> Back to Unit {unit?.unitNumber || ""} Ledger
      </button>
      <h1 className="text-2xl font-semibold text-gray-900 mb-4">{cfg.title}</h1>

      <div className="flex flex-col lg:flex-row gap-5 items-start">
        <form onSubmit={submit} className="bg-white border border-gray-300 rounded p-6 w-full lg:w-[540px] space-y-5">
          <div className="border-b border-gray-200 pb-3">
            <div className="text-sm text-gray-900">{cfg.noun} details</div>
            <div className="text-xs text-gray-500">{cfg.sub}</div>
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div><L>{cfg.noun} Date *</L><input type="date" className={inputCls} value={f.date} onChange={set("date")} /></div>
            <div><L>{cfg.noun} Amount *</L><input type="number" step="0.01" min="0" placeholder="0.00" className={inputCls} value={f.amount} onChange={set("amount")} /></div>
            <div>
              <L>Reason *</L>
              <select className={inputCls} value={f.reason} onChange={set("reason")}>
                {cfg.reasons.map((r) => <option key={r}>{r}</option>)}
              </select>
            </div>
            {mode === "refund" && (
              <div>
                <L>Refund Method *</L>
                <select className={inputCls} value={f.refundMethod} onChange={set("refundMethod")}>
                  {METHODS.map((r) => <option key={r}>{r}</option>)}
                </select>
              </div>
            )}
          </div>
          {mode === "refund" && (
            <div>
              <L>Refund From (Bank Account) *</L>
              <select className={inputCls} value={f.bankAccountId} onChange={set("bankAccountId")}>
                <option value="">-- Select Account --</option>
                {banks.map((b) => <option key={b.id} value={b.id}>{b.bankAccountName || b.name || `Account ${b.id}`}</option>)}
              </select>
            </div>
          )}
          <div><L>Reference Number</L><input className={inputCls} placeholder={cfg.refPh} value={f.referenceNumber} onChange={set("referenceNumber")} /></div>
          <div><L>Notes</L><textarea rows={4} className={inputCls} placeholder={cfg.notesPh} value={f.notes} onChange={set("notes")} /></div>
          <div className="flex justify-end gap-3 border-t border-gray-200 pt-4">
            <button type="button" onClick={back} className="px-5 py-2 text-sm border border-gray-300 rounded hover:bg-gray-50">Cancel</button>
            <button type="submit" disabled={saving} className="px-5 py-2 text-sm bg-[var(--color-primary)] text-white rounded hover:bg-[var(--color-primary-hover)] disabled:opacity-60">
              {saving ? "Saving..." : cfg.button}
            </button>
          </div>
        </form>

        <div className="bg-white border border-gray-300 rounded p-5 w-full lg:w-72">
          <div className="text-[10px] tracking-widest text-gray-500 uppercase mb-2">Unit Summary</div>
          <div className="text-lg text-gray-900">Unit {unit?.unitNumber}</div>
          <div className="text-sm text-gray-600">{unit?.associationName}</div>
          <hr className="my-4" />
          <div className="text-xs text-gray-500">Owner</div>
          <div className="text-sm text-gray-900 mb-3">{(unit?.ownerNames || []).join(", ") || "—"}</div>
          <div className="text-xs text-gray-500">Current balance</div>
          <div className="text-lg text-gray-900">{money(balance)}</div>
          {cfg.note && <><hr className="my-4" /><div className="text-xs text-gray-500">{cfg.note}</div></>}
        </div>
      </div>
    </div>
  );
}
