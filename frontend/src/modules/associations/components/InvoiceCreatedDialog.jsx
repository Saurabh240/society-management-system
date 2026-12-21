import { useState } from "react";
import { Mail, Download, X } from "lucide-react";
import { toast } from "react-toastify";
import Button from "@/components/ui/Button";
import { downloadInvoicePdf, emailInvoice } from "../unitLedgerApi";

const Row = ({ checked, onChange, icon, label }) => (
  <label className="flex items-center gap-3 border border-gray-300 rounded px-4 py-3 cursor-pointer hover:bg-gray-50">
    <input type="checkbox" checked={checked} onChange={(e) => onChange(e.target.checked)} />
    {icon}
    <span className="text-sm text-gray-900">{label}</span>
  </label>
);

/** Shown after an invoice is created: optionally e-mail it to the unit owner(s) and/or download the PDF. */
export default function InvoiceCreatedDialog({ unitId, invoiceId, onClose }) {
  const [email, setEmail] = useState(false);
  const [download, setDownload] = useState(false);
  const [busy, setBusy] = useState(false);

  const proceed = async () => {
    setBusy(true);
    try {
      if (email) {
        try {
          const sent = await emailInvoice(unitId, invoiceId);
          toast.success(`Invoice emailed to ${sent.length} owner${sent.length === 1 ? "" : "s"}`);
        } catch (e) {
          toast.error(e?.response?.data?.message || e?.response?.data?.error || "Could not email the invoice");
        }
      }
      if (download) {
        try { await downloadInvoicePdf(unitId, invoiceId); }
        catch { toast.error("Could not download the invoice"); }
      }
    } finally {
      setBusy(false);
      onClose();
    }
  };

  return (
    <div className="fixed inset-0 z-10000 flex items-center justify-center bg-black/40 px-4">
      <div className="bg-white rounded-xl shadow-xl w-full max-w-lg">
        <div className="flex items-center justify-between px-6 py-4 border-b border-gray-200">
          <h3 className="font-bold text-gray-900">Invoice Created</h3>
          <button onClick={onClose} aria-label="Close" className="text-gray-400 hover:text-gray-600"><X size={20} /></button>
        </div>
        <div className="px-6 py-5 space-y-3">
          <p className="text-sm text-gray-700">Your invoice has been created successfully. Select what you would like to do:</p>
          <Row checked={email} onChange={setEmail} icon={<Mail size={16} />} label="Send Email to Unit Owner(s)" />
          <Row checked={download} onChange={setDownload} icon={<Download size={16} />} label="Download Invoice" />
        </div>
        <div className="flex justify-end gap-3 px-6 py-4 border-t border-gray-200">
          <Button variant="outline" size="sm" onClick={onClose} disabled={busy}>Skip &amp; View Ledger</Button>
          <Button variant="primary" size="sm" onClick={proceed} loading={busy}>Continue</Button>
        </div>
      </div>
    </div>
  );
}
