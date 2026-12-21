import { useEffect, useState } from "react";
import { useNavigate, useParams } from "react-router-dom";
import { ArrowLeft } from "lucide-react";
import { toast } from "react-toastify";
import { createRecurringEntry } from "../api/recurringEntriesApi";
import { getCoaList, getVendors } from "../api/accountingApi";
import { getAssociations } from "@/modules/associations/associationApi";
import { todayISO } from "@/shared/utils/dates";

const inputCls = "w-full border border-gray-300 rounded px-3 py-2 text-sm bg-white focus:outline-none focus:ring-1 focus:ring-gray-500";
const FREQ = { WEEKLY: "Weekly", MONTHLY: "Monthly", QUARTERLY: "Quarterly", SEMI_ANNUALLY: "Semi-annually", ANNUALLY: "Annually" };
const list = (res) => res?.data?.data || res?.data?.content || (Array.isArray(res?.data) ? res.data : []);

const Field = ({ label, children }) => (
  <div>
    <label className="block text-sm text-gray-800 mb-1">{label}</label>
    {children}
  </div>
);

/** Page for adding a recurring bill (kind = bill) or recurring journal entry (kind = journal). */
export default function RecurringEntryFormPage() {
  const { kind: kindParam } = useParams();
  const kind = kindParam === "journal" ? "JOURNAL" : "BILL";
  const navigate = useNavigate();
  const back = () => navigate("/dashboard/accounting/recurring");

  const [assocs, setAssocs] = useState([]);
  const [vendors, setVendors] = useState([]);
  const [accounts, setAccounts] = useState([]);
  const [saving, setSaving] = useState(false);
  const [f, setF] = useState({
    associationId: "", vendorId: "", expenseAccountId: "", debitAccountId: "", creditAccountId: "",
    amount: "", memo: "", dueDays: "30", frequency: "MONTHLY", startDate: todayISO(),
    endType: "NEVER", occurrences: "", endDate: "",
  });
  const set = (k) => (e) => setF((x) => ({ ...x, [k]: e.target.value }));

  useEffect(() => {
    Promise.all([getAssociations(), getVendors(), getCoaList("", "", 0, 500)])
      .then(([a, v, c]) => { setAssocs(list(a)); setVendors(list(v)); setAccounts(list(c)); })
      .catch(() => toast.error("Could not load the form data"));
  }, []);

  const typeOf = (a) => String(a.accountType || a.type || a.category || "").toUpperCase();
  const expenseAccounts = accounts.filter((a) => typeOf(a).startsWith("EXPENSE"));
  const vendorLabel = (v) => v.companyName || `${v.firstName || ""} ${v.lastName || ""}`.trim() || v.id;
  const acctLabel = (a) => `${a.accountCode} - ${a.accountName}`;

  const submit = async (e) => {
    e.preventDefault();
    if (!f.associationId) return toast.error("Association is required");
    if (!(Number(f.amount) > 0)) return toast.error("Amount must be greater than zero");
    if (!f.startDate) return toast.error("Start date is required");
    if (kind === "BILL" && (!f.vendorId || !f.expenseAccountId)) return toast.error("Vendor and expense account are required");
    if (kind === "JOURNAL" && (!f.debitAccountId || !f.creditAccountId)) return toast.error("Debit and credit accounts are required");
    if (f.endType === "AFTER_OCCURRENCES" && !(Number(f.occurrences) >= 1)) return toast.error("Enter the number of occurrences");
    if (f.endType === "ON_DATE" && !f.endDate) return toast.error("Enter the end date");
    setSaving(true);
    try {
      await createRecurringEntry({
        kind, associationId: Number(f.associationId),
        vendorId: f.vendorId ? Number(f.vendorId) : null,
        expenseAccountId: f.expenseAccountId ? Number(f.expenseAccountId) : null,
        debitAccountId: f.debitAccountId ? Number(f.debitAccountId) : null,
        creditAccountId: f.creditAccountId ? Number(f.creditAccountId) : null,
        amount: Number(f.amount), memo: f.memo, dueDays: Number(f.dueDays || 30),
        frequency: f.frequency, startDate: f.startDate, endType: f.endType,
        occurrences: f.endType === "AFTER_OCCURRENCES" ? Number(f.occurrences) : null,
        endDate: f.endType === "ON_DATE" ? f.endDate : null,
      });
      toast.success(kind === "BILL" ? "Recurring bill created" : "Recurring journal entry created");
      back();
    } catch (err) {
      toast.error(err?.response?.data?.message || "Could not save");
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="max-w-3xl">
      <button onClick={back} className="flex items-center gap-1 text-sm text-gray-600 hover:text-gray-900 mb-3">
        <ArrowLeft size={14} /> Back to Recurring Transactions
      </button>
      <h1 className="text-2xl font-semibold text-gray-900 mb-4">
        {kind === "BILL" ? "Add Recurring Bill" : "Add Recurring Journal Entry"}
      </h1>

      <form onSubmit={submit} className="bg-white border border-gray-300 rounded p-6 space-y-5">
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-5">
          <Field label="Association *">
            <select className={inputCls} value={f.associationId} onChange={set("associationId")}>
              <option value="">Select association</option>
              {assocs.map((a) => <option key={a.id} value={a.id}>{a.name}</option>)}
            </select>
          </Field>
          <Field label="Amount *">
            <input type="number" step="0.01" min="0" className={inputCls} value={f.amount} onChange={set("amount")} />
          </Field>

          {kind === "BILL" ? (
            <>
              <Field label="Vendor *">
                <select className={inputCls} value={f.vendorId} onChange={set("vendorId")}>
                  <option value="">Select vendor</option>
                  {vendors.map((v) => <option key={v.id} value={v.id}>{vendorLabel(v)}</option>)}
                </select>
              </Field>
              <Field label="Expense Account *">
                <select className={inputCls} value={f.expenseAccountId} onChange={set("expenseAccountId")}>
                  <option value="">Select account</option>
                  {expenseAccounts.map((a) => <option key={a.id} value={a.id}>{acctLabel(a)}</option>)}
                </select>
              </Field>
              <Field label="Due (days after bill date)">
                <input type="number" min="0" className={inputCls} value={f.dueDays} onChange={set("dueDays")} />
              </Field>
            </>
          ) : (
            <>
              <Field label="Debit Account *">
                <select className={inputCls} value={f.debitAccountId} onChange={set("debitAccountId")}>
                  <option value="">Select account</option>
                  {accounts.map((a) => <option key={a.id} value={a.id}>{acctLabel(a)}</option>)}
                </select>
              </Field>
              <Field label="Credit Account *">
                <select className={inputCls} value={f.creditAccountId} onChange={set("creditAccountId")}>
                  <option value="">Select account</option>
                  {accounts.map((a) => <option key={a.id} value={a.id}>{acctLabel(a)}</option>)}
                </select>
              </Field>
            </>
          )}
        </div>

        <Field label="Description / Memo">
          <input className={inputCls} maxLength={500} value={f.memo} onChange={set("memo")} />
        </Field>

        <div className="border-t border-gray-200 pt-5">
          <div className="text-sm text-gray-800 mb-3">Recurrence Settings</div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-5">
            <Field label="Frequency *">
              <select className={inputCls} value={f.frequency} onChange={set("frequency")}>
                {Object.entries(FREQ).map(([k, l]) => <option key={k} value={k}>{l}</option>)}
              </select>
            </Field>
            <Field label="Start Date *">
              <input type="date" className={inputCls} value={f.startDate} onChange={set("startDate")} />
            </Field>
            <Field label="Ends">
              <select className={inputCls} value={f.endType} onChange={set("endType")}>
                <option value="NEVER">Never</option>
                <option value="AFTER_OCCURRENCES">After a number of times</option>
                <option value="ON_DATE">On a date</option>
              </select>
            </Field>
            {f.endType === "AFTER_OCCURRENCES" && (
              <Field label="Occurrences">
                <input type="number" min="1" className={inputCls} value={f.occurrences} onChange={set("occurrences")} />
              </Field>
            )}
            {f.endType === "ON_DATE" && (
              <Field label="End Date">
                <input type="date" className={inputCls} value={f.endDate} onChange={set("endDate")} />
              </Field>
            )}
          </div>
          <p className="text-xs text-gray-500 mt-3">
            Each occurrence is created automatically on its date and appears under {kind === "BILL" ? "Bills" : "the General Ledger / Journal Entries"}.
          </p>
        </div>

        <div className="flex justify-end gap-3 pt-2 border-t border-gray-200">
          <button type="button" onClick={back} className="px-5 py-2 text-sm border border-gray-300 rounded hover:bg-gray-50">Cancel</button>
          <button type="submit" disabled={saving} className="px-5 py-2 text-sm bg-[var(--color-primary)] text-white rounded hover:bg-[var(--color-primary-hover)] disabled:opacity-60">
            {saving ? "Saving..." : "Save"}
          </button>
        </div>
      </form>
    </div>
  );
}
