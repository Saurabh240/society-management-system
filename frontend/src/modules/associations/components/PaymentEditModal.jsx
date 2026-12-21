import { useEffect, useState } from "react";
import ReactDOM from "react-dom";
import { X } from "lucide-react";
import { toast } from "react-toastify";
import Button from "@/components/ui/Button";
import Input from "@/components/ui/Input";
import Select from "@/components/ui/Select";
import { getBankAccounts } from "@/modules/accounting/api/accountingApi";
import { updateInvoicePayment } from "../unitLedgerApi";

/** Edit a payment row of the unit ledger. */
export default function PaymentEditModal({ unitId, associationId, entry, onClose, onSaved }) {
  const [banks, setBanks] = useState([]);
  const [form, setForm] = useState({
    amount: String(entry.amount ?? ""),
    paymentDate: String(entry.date || "").slice(0, 10),
    bankAccountId: "",
    memo: "",
  });
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    getBankAccounts(associationId)
      .then((res) => setBanks((res.data?.data || res.data?.content || res.data || []).filter((b) => b.active !== false)))
      .catch(() => toast.error("Failed to load bank accounts"));
  }, [associationId]);

  const save = async (e) => {
    e.preventDefault();
    const amount = Number(form.amount);
    if (!(amount > 0)) return toast.error("Enter a valid amount");
    if (!form.bankAccountId) return toast.error("Select the bank account");
    setSaving(true);
    try {
      await updateInvoicePayment(unitId, entry.paymentId, {
        amount,
        paymentDate: form.paymentDate,
        bankAccountId: Number(form.bankAccountId),
        memo: form.memo || "",
      });
      toast.success("Payment updated");
      onSaved();
    } catch (err) {
      toast.error(err.response?.data?.message || err.response?.data?.error || "Could not update the payment");
    } finally {
      setSaving(false);
    }
  };

  return ReactDOM.createPortal(
    <>
      <div className="fixed inset-0 z-9999 bg-black/40" />
      <div className="fixed inset-0 z-10000 flex items-center justify-center px-4">
        <form onSubmit={save} className="bg-white rounded-xl shadow-2xl w-full max-w-lg flex flex-col">
          <div className="flex items-center justify-between px-6 py-4 border-b border-gray-200">
            <h3 className="text-lg font-semibold text-gray-900">Edit Payment</h3>
            <button type="button" onClick={onClose} className="text-gray-400 hover:text-gray-600"><X size={20} /></button>
          </div>
          <div className="px-6 py-5 space-y-4">
            <Input label="Payment Amount ($)" type="number" step="0.01" min="0.01" required value={form.amount}
              onChange={(e) => setForm((f) => ({ ...f, amount: e.target.value }))} />
            <Input label="Payment Date" type="date" required value={form.paymentDate}
              onChange={(e) => setForm((f) => ({ ...f, paymentDate: e.target.value }))} />
            <Select label="Deposit to Account (Bank / Cash)" required value={form.bankAccountId}
              onChange={(e) => setForm((f) => ({ ...f, bankAccountId: e.target.value }))}
              options={[{ value: "", label: "-- Select Bank Account --" },
                ...banks.map((b) => ({ value: String(b.id), label: b.bankAccountName || b.accountName || b.name }))]} />
            <Input label="Memo (Optional)" value={form.memo} onChange={(e) => setForm((f) => ({ ...f, memo: e.target.value }))} />
          </div>
          <div className="flex justify-end gap-3 px-6 py-4 border-t border-gray-200">
            <Button variant="outline" size="sm" type="button" onClick={onClose}>Cancel</Button>
            <Button variant="primary" size="sm" type="submit" disabled={saving}>{saving ? "Saving..." : "Save Payment"}</Button>
          </div>
        </form>
      </div>
    </>,
    document.body
  );
}
