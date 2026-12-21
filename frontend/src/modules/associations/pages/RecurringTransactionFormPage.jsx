import { useEffect, useState } from "react";
import { useNavigate, useParams, useSearchParams } from "react-router-dom";
import { ChevronLeft } from "lucide-react";
import { toast } from "react-toastify";
import { getUnitById } from "../unitApi";
import {
  getRecurringTransactions,
  createRecurringTransaction,
  updateRecurringTransaction,
  postNextRecurringTransaction,
  getCoaAccounts,
} from "../unitLedgerApi";
import { getBankAccounts } from "@/modules/accounting/api/accountingApi";
import { todayISO } from "@/shared/utils/dates";

const TYPES = {
  CHARGE: { title: "Recurring Charge", hint: "Creates an invoice for the owner on each date.", accountLabel: "Income Account", descLabel: "Description", descPlaceholder: "Monthly association assessment" },
  PAYMENT: { title: "Recurring Payment", hint: "Records a payment against open invoices (up to what is owed).", accountLabel: "Deposit To", descLabel: "Description", descPlaceholder: "Monthly auto-pay" },
  CREDIT: { title: "Recurring Credit", hint: "Lowers what the owner owes, e.g. a discount. No money moves.", accountLabel: "Income Account", descLabel: "Description", descPlaceholder: "Early-payment discount" },
};
const FREQUENCIES = [
  { value: "WEEKLY", label: "Weekly" },
  { value: "MONTHLY", label: "Monthly" },
  { value: "QUARTERLY", label: "Quarterly" },
  { value: "SEMI_ANNUALLY", label: "Every 6 months" },
  { value: "ANNUALLY", label: "Annually" },
];
const errMsg = (e) => e?.response?.data?.message || e?.response?.data?.error || e?.message || "Something went wrong";

export default function RecurringTransactionFormPage() {
  const { associationId, unitId, rid } = useParams();
  const [search] = useSearchParams();
  const navigate = useNavigate();
  const editing = !!rid;

  const [type, setType] = useState(search.get("type") in TYPES ? search.get("type") : "CHARGE");
  const [unit, setUnit] = useState(null);
  const [incomeAccounts, setIncomeAccounts] = useState([]);
  const [bankAccounts, setBankAccounts] = useState([]);
  const [existing, setExisting] = useState(null);
  const [saving, setSaving] = useState(false);
  const [errors, setErrors] = useState({});
  const [form, setForm] = useState({
    memo: "", accountId: "", amount: "", frequency: "MONTHLY",
    startDate: todayISO(), endDate: "", paymentDueDays: "15", postDaysInAdvance: "0", createFirstNow: false,
  });

  const listPath = `/dashboard/associations/${associationId}/units/${unitId}/recurring`;
  const set = (k) => (e) => {
    setForm((f) => ({ ...f, [k]: e.target.type === "checkbox" ? e.target.checked : e.target.value }));
    setErrors((p) => ({ ...p, [k]: "" }));
  };

  useEffect(() => {
    getUnitById(unitId).then((r) => setUnit(r.data?.data || r.data)).catch(() => {});
    getCoaAccounts().then((r) => setIncomeAccounts((r.data?.content ?? []).filter((a) => a.accountType === "INCOME"))).catch(() => {});
    getBankAccounts(associationId).then((r) => setBankAccounts(r.data?.data || r.data?.content || (Array.isArray(r.data) ? r.data : []))).catch(() => {});
  }, [unitId, associationId]);

  useEffect(() => {
    if (!editing) return;
    getRecurringTransactions(unitId).then((r) => {
      const row = (r.data?.data ?? r.data ?? []).find((x) => String(x.id) === String(rid));
      if (!row) { toast.error("Recurring transaction not found"); navigate(listPath); return; }
      setExisting(row);
      setType(row.type);
      setForm((f) => ({
        ...f,
        memo: row.memo || "",
        accountId: String(row.accountId || ""),
        amount: String(row.amount ?? ""),
        frequency: row.frequency,
        startDate: row.startDate,
        endDate: row.endType === "ON_DATE" ? row.endDate || "" : "",
        paymentDueDays: String(row.paymentDueDays ?? 0),
        postDaysInAdvance: String(row.postDaysInAdvance ?? 0),
      }));
    }).catch((e) => toast.error(errMsg(e)));
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [editing, rid, unitId]);

  const accountOptions = type === "PAYMENT"
    ? bankAccounts.map((b) => ({ id: b.id, name: b.bankAccountName || b.accountName || b.name || `Account ${b.id}` }))
    : incomeAccounts.map((a) => ({ id: a.id, name: a.accountName }));

  const submit = async (e) => {
    e.preventDefault();
    const errs = {};
    const amount = parseFloat(form.amount);
    if (!form.memo.trim()) errs.memo = "Description is required";
    if (!form.accountId) errs.accountId = type === "PAYMENT" ? "Select a bank account" : "Select an income account";
    if (!Number.isFinite(amount) || amount <= 0) errs.amount = "Amount must be greater than zero";
    if (!form.startDate) errs.startDate = "Start date is required";
    const startLocked = editing && existing?.occurrencesPosted > 0;
    if (!editing && form.startDate && form.startDate < todayISO()) errs.startDate = "The start date cannot be in the past";
    if (form.endDate && form.startDate && form.endDate < form.startDate) errs.endDate = "End date cannot be before the start date";
    const advance = parseInt(form.postDaysInAdvance || "0", 10);
    if (!(advance >= 0 && advance <= 90)) errs.postDaysInAdvance = "Must be between 0 and 90";
    if (Object.keys(errs).length) {
      setErrors(errs);
      toast.error(Object.values(errs)[0] + (Object.keys(errs).length > 1 ? ` (and ${Object.keys(errs).length - 1} more)` : ""));
      return;
    }

    const payload = {
      type,
      incomeAccountId: type === "PAYMENT" ? null : Number(form.accountId),
      bankAccountId: type === "PAYMENT" ? Number(form.accountId) : null,
      memo: form.memo.trim(),
      amount,
      frequency: form.frequency,
      startDate: startLocked ? existing.startDate : form.startDate,
      endType: form.endDate ? "ON_DATE" : "NEVER",
      occurrences: null,
      endDate: form.endDate || null,
      postDaysInAdvance: advance,
      paymentDueDays: type === "CHARGE" ? parseInt(form.paymentDueDays || "0", 10) : 0,
    };

    setSaving(true);
    try {
      if (editing) {
        await updateRecurringTransaction(unitId, rid, payload);
        toast.success("Recurring transaction updated");
      } else {
        const res = await createRecurringTransaction(unitId, payload);
        const created = res.data?.data ?? res.data;
        if (form.createFirstNow && created?.id && created.occurrencesPosted === 0) {
          await postNextRecurringTransaction(unitId, created.id);
        }
        toast.success("Recurring " + TYPES[type].title.replace("Recurring ", "").toLowerCase() + " scheduled");
      }
      navigate(listPath);
    } catch (err) {
      toast.error(errMsg(err));
    } finally {
      setSaving(false);
    }
  };

  const field = "w-full border rounded-md px-3 py-2.5 text-sm focus:outline-none focus:ring-2 focus:ring-blue-900 bg-white";
  const cls = (k) => `${field} ${errors[k] ? "border-red-500 bg-red-50" : "border-gray-300"}`;
  const lbl = "block text-sm font-medium text-gray-700 mb-1.5";
  const Err = ({ k }) => (errors[k] ? <p className="text-xs text-red-600 mt-1">{errors[k]}</p> : null);
  const T = TYPES[type];
  const address = unit ? [unit.street, unit.city, [unit.state, unit.zipCode].filter(Boolean).join(" ")].filter(Boolean).join(", ") : "";

  return (
    <div className="p-6 max-w-5xl mx-auto text-gray-800">
      <button onClick={() => navigate(listPath)} className="flex items-center gap-1 text-sm text-blue-900 hover:underline mb-3">
        <ChevronLeft size={16} /> Back to recurring transactions
      </button>
      <h1 className="text-2xl font-bold mb-1">{editing ? "Edit" : "Add"} {T.title}</h1>
      <p className="text-sm text-gray-500 mb-6">{T.hint}</p>

      <form onSubmit={submit} className="bg-white border border-gray-300 rounded-xl shadow-sm p-8 space-y-8">
        <section>
          <h2 className="font-semibold mb-4">Unit Information</h2>
          <div className="grid grid-cols-1 md:grid-cols-3 gap-4 text-sm">
            <div><div className="text-xs text-gray-500">Association</div><div className="font-medium">{unit?.associationName || "—"}</div></div>
            <div><div className="text-xs text-gray-500">Unit Number</div><div className="font-medium">{unit?.unitNumber || "—"}</div></div>
            <div><div className="text-xs text-gray-500">Address</div><div className="font-medium">{address || "—"}</div></div>
          </div>
        </section>

        <section className="border-t border-gray-200 pt-6">
          <h2 className="font-semibold mb-4">{type === "CHARGE" ? "Charge" : type === "PAYMENT" ? "Payment" : "Credit"} Details</h2>
          <div className="grid grid-cols-1 md:grid-cols-2 gap-5">
            <div>
              <label className={lbl}>{T.descLabel} *</label>
              <input className={cls("memo")} value={form.memo} onChange={set("memo")} maxLength={255} placeholder={T.descPlaceholder} />
              <Err k="memo" />
            </div>
            <div>
              <label className={lbl}>{T.accountLabel} *</label>
              <select className={cls("accountId")} value={form.accountId} onChange={set("accountId")}>
                <option value="">Select account</option>
                {accountOptions.map((a) => <option key={a.id} value={a.id}>{a.name}</option>)}
              </select>
              <Err k="accountId" />
            </div>
            <div>
              <label className={lbl}>Amount *</label>
              <input type="number" min="0" step="0.01" className={cls("amount")} value={form.amount} onChange={set("amount")} placeholder="0.00" />
              <Err k="amount" />
            </div>
            <div>
              <label className={lbl}>Frequency *</label>
              <select className={cls("frequency")} value={form.frequency} onChange={set("frequency")}>
                {FREQUENCIES.map((f) => <option key={f.value} value={f.value}>{f.label}</option>)}
              </select>
            </div>
          </div>
        </section>

        <section className="border-t border-gray-200 pt-6">
          <h2 className="font-semibold mb-4">Schedule</h2>
          <div className="grid grid-cols-1 md:grid-cols-3 gap-5">
            <div>
              <label className={lbl}>Start Date *</label>
              <input type="date" className={cls("startDate")} value={form.startDate} onChange={set("startDate")}
                disabled={editing && existing?.occurrencesPosted > 0} min={editing ? undefined : todayISO()} />
              <Err k="startDate" />
            </div>
            <div>
              <label className={lbl}>End Date (Optional)</label>
              <input type="date" className={cls("endDate")} value={form.endDate} min={form.startDate} onChange={set("endDate")} />
              <Err k="endDate" />
            </div>
            {type === "CHARGE" ? (
              <div>
                <label className={lbl}>Payment Due After *</label>
                <div className="flex items-center gap-2">
                  <input type="number" min="0" className={cls("paymentDueDays")} value={form.paymentDueDays} onChange={set("paymentDueDays")} />
                  <span className="text-sm text-gray-500">days</span>
                </div>
              </div>
            ) : <div />}
            <div className="md:col-span-3">
              <label className={lbl}>Create the transaction this many days in advance</label>
              <input type="number" min="0" max="90" className={cls("postDaysInAdvance") + " md:w-1/3"} value={form.postDaysInAdvance} onChange={set("postDaysInAdvance")} />
              <p className="text-xs text-gray-500 mt-1">It is booked under its date but appears on the ledger this many days earlier. Use 0 to post on the date itself.</p>
              <Err k="postDaysInAdvance" />
            </div>
          </div>
        </section>

        {!editing && (
          <label className="flex items-start gap-3 bg-gray-50 border border-gray-200 rounded-lg p-4 cursor-pointer">
            <input type="checkbox" className="mt-1 h-4 w-4" checked={form.createFirstNow} onChange={set("createFirstNow")} />
            <span>
              <span className="block font-medium text-gray-900">
                Create the first {type === "CHARGE" ? "invoice" : type === "PAYMENT" ? "payment" : "credit"} now
              </span>
              <span className="block text-xs text-gray-500">Posts the first one using the start date and schedules the following ones.</span>
            </span>
          </label>
        )}

        <div className="flex gap-3 pt-2">
          <button type="submit" disabled={saving} className="px-6 py-2.5 rounded-md text-sm font-semibold text-white disabled:opacity-60" style={{ backgroundColor: "var(--color-primary)" }}>
            {saving ? "Saving…" : editing ? "Save Changes" : "Save"}
          </button>
          <button type="button" onClick={() => navigate(listPath)} className="px-6 py-2.5 rounded-md text-sm font-semibold border border-gray-300 hover:bg-gray-50">Cancel</button>
        </div>
      </form>
    </div>
  );
}
