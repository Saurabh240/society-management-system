import { useEffect, useRef, useState } from "react";
import ReactDOM from "react-dom";
import { X } from "lucide-react";
import { toast } from "react-toastify";
import Button from "@/components/ui/Button";
import { fmtDate } from "@/shared/utils/dates";
import { getInvoiceDetail, downloadInvoicePdf } from "../unitLedgerApi";

const money = (v) => `$${Number(v || 0).toFixed(2)}`;

const STATUS_STYLE = {
  PAID: "bg-green-100 text-green-800",
  PARTIALLY_PAID: "bg-blue-100 text-blue-800",
  OVERDUE: "bg-red-100 text-red-800",
  UNPAID: "bg-amber-100 text-amber-800",
};
const statusLabel = (s) => {
  const t = String(s || "UNPAID").replace("_", " ").toLowerCase();
  return t.charAt(0).toUpperCase() + t.slice(1);
};

/** View Invoice dialog opened from a unit-ledger row. */
export default function InvoiceViewModal({ unitId, invoiceId, onClose, onSendEmail }) {
  const closeRef = useRef(onClose);
  closeRef.current = onClose;
  const [inv, setInv] = useState(null);
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    let off = false;
    getInvoiceDetail(unitId, invoiceId)
      .then((d) => { if (!off) setInv(d); })
      .catch((e) => {
        toast.error(e.response?.data?.message || "Could not load the invoice");
        closeRef.current();
      });
    return () => { off = true; };
  }, [unitId, invoiceId]);

  const download = async () => {
    setBusy(true);
    try {
      await downloadInvoicePdf(unitId, invoiceId, `${inv?.invoiceNumber || `INV-${invoiceId}`}.pdf`);
    } catch {
      toast.error("Could not download the invoice");
    } finally {
      setBusy(false);
    }
  };

  const Field = ({ label, children }) => (
    <div>
      <div className="text-xs font-semibold text-gray-500 uppercase tracking-wider mb-1">{label}</div>
      <div className="text-sm text-gray-900">{children || "—"}</div>
    </div>
  );

  return ReactDOM.createPortal(
    <>
      <div className="fixed inset-0 z-9999 bg-black/40" onClick={onClose} />
      <div className="fixed inset-0 z-10000 flex items-center justify-center px-4 pointer-events-none">
        <div className="bg-white rounded-xl shadow-2xl w-full max-w-2xl flex flex-col pointer-events-auto" style={{ maxHeight: "90vh" }}>
          <div className="flex items-center justify-between px-6 py-4 border-b border-gray-200">
            <h3 className="text-lg font-semibold text-gray-900">{inv?.invoiceNumber || "Invoice"}</h3>
            <button onClick={onClose} className="text-gray-400 hover:text-gray-600"><X size={20} /></button>
          </div>

          {!inv ? (
            <div className="p-10 text-center text-gray-500 italic">Loading…</div>
          ) : (
            <div className="flex-1 overflow-y-auto px-6 py-5 space-y-6">
              <div>
                <span className={`inline-block px-3 py-1 rounded-full text-xs font-semibold ${STATUS_STYLE[inv.status] || STATUS_STYLE.UNPAID}`}>
                  {statusLabel(inv.status)}
                </span>
              </div>

              <div className="grid grid-cols-2 gap-x-8 gap-y-4">
                <Field label="Association">{inv.associationName}</Field>
                <Field label="Unit">{`Unit ${inv.unitNumber}`}</Field>
                <Field label="Address">{inv.address}</Field>
                <Field label="Invoice date">{fmtDate(inv.invoiceDate)}</Field>
                <Field label="Due date">{fmtDate(inv.dueDate)}</Field>
              </div>

              <div>
                <h4 className="text-sm font-semibold text-gray-900 mb-2">Line items</h4>
                <div className="border border-gray-200 rounded-lg overflow-hidden">
                  <table className="w-full text-sm">
                    <thead className="bg-gray-50 text-xs uppercase text-gray-500">
                      <tr>
                        <th className="text-left px-4 py-2 font-semibold">Description</th>
                        <th className="text-left px-4 py-2 font-semibold">Account</th>
                        <th className="text-right px-4 py-2 font-semibold">Amount</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-gray-100">
                      {inv.lineItems.map((l) => (
                        <tr key={l.id}>
                          <td className="px-4 py-2">{l.description}</td>
                          <td className="px-4 py-2 text-gray-600">{l.incomeAccountName}</td>
                          <td className="px-4 py-2 text-right">{money(l.amount)}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              </div>

              <div className="bg-gray-50 border border-gray-200 rounded-lg p-4 text-sm space-y-2">
                <div className="flex justify-between"><span className="text-gray-600">Earlier charges</span><span>{money(inv.earlierCharges)}</span></div>
                <div className="flex justify-between"><span className="text-gray-600">Payments received</span><span>-{money(inv.paymentsReceived)}</span></div>
                <div className="flex justify-between"><span className="text-gray-600">Credit before invoice</span><span>{money(inv.creditBefore)}</span></div>
                <div className="flex justify-between"><span className="text-gray-600">This invoice</span><span>{money(inv.totalAmount)}</span></div>
                <div className="flex justify-between font-semibold border-t border-gray-200 pt-2"><span>Balance due</span><span>{money(inv.balanceDue)}</span></div>
                <p className="text-xs text-gray-500 pt-1">Account balance captured when this invoice was created.</p>
              </div>

              {inv.notes && <Field label="Notes">{inv.notes}</Field>}
            </div>
          )}

          <div className="flex justify-end gap-3 px-6 py-4 border-t border-gray-200">
            <Button variant="outline" size="sm" onClick={onClose}>Close</Button>
            <Button variant="outline" size="sm" onClick={download} disabled={!inv || busy}>Prepare / Download</Button>
            <Button variant="primary" size="sm" onClick={() => onSendEmail(invoiceId)} disabled={!inv}>Send by Email</Button>
          </div>
        </div>
      </div>
    </>,
    document.body
  );
}
