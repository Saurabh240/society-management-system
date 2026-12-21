import { useEffect, useMemo, useState } from "react";
import { useNavigate, useParams } from "react-router-dom";
import { ArrowLeft } from "lucide-react";
import { toast } from "react-toastify";
import {
  getBillById, getBankAccounts, getOutstandingBills, payVendorBills, getVendors,
} from "../api/accountingApi";
import { getAssociations } from "@/modules/associations/associationApi";
import { fmtDate, todayISO } from "@/shared/utils/dates";

const fmt = (n) => new Intl.NumberFormat("en-US", { style: "currency", currency: "USD" }).format(n ?? 0);
const inputCls = "w-full border border-gray-300 rounded px-3 py-2 text-sm bg-white focus:outline-none focus:ring-1 focus:ring-gray-500";
const unwrap = (res) => res?.data?.data ?? res?.data;

const remainingOf = (b) => {
  const total = Number(b?.totalAmount || 0);
  const paid = Number(b?.amountPaid || b?.paidAmount || 0);
  return Math.max(0, b?.remainingBalance != null ? Number(b.remainingBalance) : total - paid);
};

export default function PayBillPage() {
  const { id } = useParams();
  const navigate = useNavigate();
  const [bill, setBill] = useState(null);
  const [vendorName, setVendorName] = useState("");
  const [associationName, setAssociationName] = useState("");
  const [banks, setBanks] = useState([]);
  const [others, setOthers] = useState([]); // vendor's other open bills (for payments larger than this bill)
  const [form, setForm] = useState({ paymentDate: todayISO(), amount: "", bankAccountId: "" });
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    (async () => {
      try {
        const b = unwrap(await getBillById(id));
        setBill(b);
        setForm((f) => ({ ...f, amount: String(remainingOf(b)) }));
        const [assocs, vendors, bankRes, outstanding] = await Promise.all([
          getAssociations().catch(() => null),
          getVendors().catch(() => null),
          getBankAccounts(b.associationId).catch(() => null),
          getOutstandingBills(b.vendorId, b.associationId).catch(() => null),
        ]);
        setAssociationName((unwrap(assocs) || []).find((a) => a.id === b.associationId)?.name || "");
        const v = (unwrap(vendors) || []).find((x) => x.id === b.vendorId);
        setVendorName(v ? (v.companyName || [v.firstName, v.lastName].filter(Boolean).join(" ")) : "");
        const accounts = (unwrap(bankRes)?.content || unwrap(bankRes) || []).filter((a) => a.active !== false);
        setBanks(accounts);
        const def = accounts.length === 1 ? accounts[0] : null;
        if (def) setForm((f) => ({ ...f, bankAccountId: String(def.id) }));
        setOthers((unwrap(outstanding) || []).filter((x) => x.id !== b.id));
      } catch {
        toast.error("Could not load the bill");
      }
    })();
  }, [id]);

  const thisRemaining = bill ? remainingOf(bill) : 0;
  const totalOutstanding = thisRemaining + others.reduce((s, o) => s + remainingOf(o), 0);
  const amt = Number(form.amount);

  const preview = useMemo(() => {
    if (!bill || !(amt > 0)) return [];
    let left = amt;
    const rows = [];
    for (const b of [bill, ...others]) {
      if (left <= 0.0000001) break;
      const rem = remainingOf(b);
      if (rem <= 0) continue;
      const apply = Math.min(left, rem);
      rows.push({ id: b.id, billNumber: b.billNumber, apply, full: apply >= rem - 0.005 });
      left -= apply;
    }
    return rows;
  }, [bill, others, amt]);

  const set = (k) => (e) => setForm((f) => ({ ...f, [k]: e.target.value }));

  const submit = async (e) => {
    e.preventDefault();
    if (!form.bankAccountId) return toast.error("Please select a bank account");
    if (!form.paymentDate) return toast.error("Please select a payment date");
    if (!(amt > 0)) return toast.error("Please enter a valid payment amount");
    if (amt > totalOutstanding + 0.005) {
      return toast.error(`Payment amount (${fmt(amt)}) cannot exceed the outstanding balance of ${fmt(totalOutstanding)}`);
    }
    setSaving(true);
    try {
      const res = await payVendorBills({
        vendorId: bill.vendorId,
        associationId: bill.associationId,
        firstBillId: bill.id,
        bankAccountId: Number(form.bankAccountId),
        paymentDate: form.paymentDate,
        amount: amt,
      });
      const allocations = unwrap(res)?.allocations || [];
      toast.success(`Payment of ${fmt(amt)} recorded${allocations.length > 1 ? ` across ${allocations.length} bills` : ""}.`);
      navigate("/dashboard/accounting/bills");
    } catch (err) {
      toast.error(err.response?.data?.error || err.response?.data?.message || "Payment failed");
    } finally {
      setSaving(false);
    }
  };

  if (!bill) return <div className="text-sm text-gray-400 py-10">Loading...</div>;

  const Info = ({ label, value }) => (
    <div>
      <div className="text-xs text-gray-500">{label}</div>
      <div className="text-sm text-gray-900">{value || "—"}</div>
    </div>
  );
  const expense = (bill.lineItems || []).map((l) => l.expenseAccountName).filter(Boolean).join(", ");
  const desc = bill.memo || (bill.lineItems || []).map((l) => l.description).filter(Boolean).join(", ");

  return (
    <div className="max-w-5xl">
      <button onClick={() => navigate("/dashboard/accounting/bills")} className="flex items-center gap-1 text-sm text-gray-600 hover:text-gray-900 mb-3">
        <ArrowLeft size={14} /> Back to Bills
      </button>
      <h1 className="text-2xl font-semibold text-gray-900 mb-4">Pay Bill</h1>

      <div className="bg-white border border-gray-300 rounded p-6 mb-5">
        <div className="text-sm font-medium text-gray-900 mb-3">Bill Information</div>
        <div className="grid grid-cols-2 md:grid-cols-4 gap-4">
          <Info label="Bill Number" value={bill.billNumber} />
          <Info label="Vendor" value={vendorName} />
          <Info label="Association" value={associationName} />
          <Info label="Bill Amount" value={fmt(bill.totalAmount)} />
          <Info label="Amount Paid" value={fmt(bill.amountPaid)} />
          <Info label="Outstanding" value={fmt(thisRemaining)} />
          <Info label="Due Date" value={fmtDate(bill.dueDate)} />
          <div />
          <div className="md:col-span-2"><Info label="Expense Account" value={expense} /></div>
          <div className="md:col-span-2"><Info label="Description" value={desc} /></div>
        </div>
      </div>

      <form onSubmit={submit} className="bg-white border border-gray-300 rounded p-6 space-y-5">
        <div className="text-sm font-medium text-gray-900">Payment Details</div>
        <div className="grid grid-cols-1 md:grid-cols-2 gap-5">
          <div>
            <label className="block text-sm text-gray-800 mb-1">Payment Date *</label>
            <input type="date" className={inputCls} value={form.paymentDate} onChange={set("paymentDate")} />
          </div>
          <div>
            <label className="block text-sm text-gray-800 mb-1">Payment Amount *</label>
            <input type="number" step="0.01" min="0.01" className={inputCls} value={form.amount} onChange={set("amount")} />
            <p className="text-xs text-gray-500 mt-1">
              Defaults to the full outstanding balance. Enter a smaller amount for a partial payment.
            </p>
            {amt > 0 && amt <= totalOutstanding + 0.005 && (
              <p className="text-xs text-gray-600 mt-1">
                Remaining on this bill after payment: {fmt(Math.max(0, thisRemaining - amt))}
              </p>
            )}
          </div>
          <div>
            <label className="block text-sm text-gray-800 mb-1">Bank Account *</label>
            <select className={inputCls} value={form.bankAccountId} onChange={set("bankAccountId")}>
              <option value="">-- Select Account --</option>
              {banks.map((b) => (
                <option key={b.id} value={b.id}>
                  {b.bankAccountName || b.accountName || b.name || `Account ${b.id}`}
                  {b.balance != null ? ` (Balance: ${fmt(b.balance)})` : ""}
                </option>
              ))}
            </select>
          </div>
        </div>

        {preview.length > 1 && (
          <div className="rounded border border-amber-200 bg-amber-50 p-3 text-xs text-amber-900 space-y-1">
            <div className="font-medium">This payment is larger than this bill and will also settle the vendor's other open bills:</div>
            {preview.map((r) => (
              <div key={r.id} className="flex justify-between">
                <span>Bill #{r.billNumber}</span>
                <span>{fmt(r.apply)} {r.full ? "(paid in full)" : "(partial)"}</span>
              </div>
            ))}
          </div>
        )}

        <div className="flex justify-end gap-3 pt-2 border-t border-gray-200">
          <button type="button" onClick={() => navigate("/dashboard/accounting/bills")} className="px-5 py-2 text-sm border border-gray-300 rounded hover:bg-gray-50">Cancel</button>
          <button type="submit" disabled={saving} className="px-5 py-2 text-sm bg-[var(--color-primary)] text-white rounded hover:bg-[var(--color-primary-hover)] disabled:opacity-60">
            {saving ? "Saving..." : "Confirm Payment"}
          </button>
        </div>
      </form>
    </div>
  );
}
