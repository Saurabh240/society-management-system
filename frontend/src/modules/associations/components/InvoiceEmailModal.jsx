import { useEffect, useRef, useState } from "react";
import ReactDOM from "react-dom";
import { X, Paperclip } from "lucide-react";
import { toast } from "react-toastify";
import Button from "@/components/ui/Button";
import Input from "@/components/ui/Input";
import { getInvoiceEmailDraft, emailInvoice } from "../unitLedgerApi";

const textareaCls =
  "w-full border border-gray-300 rounded-lg px-4 py-2.5 text-sm bg-white placeholder:text-gray-400 focus:outline-none focus:ring-2 focus:ring-blue-900 resize-y transition-all duration-200";

/** Create-Email style dialog, pre-filled for an invoice, with the invoice PDF attached. */
export default function InvoiceEmailModal({ unitId, invoiceId, onClose, onSent }) {
  const closeRef = useRef(onClose);
  closeRef.current = onClose;
  const [recipients, setRecipients] = useState([]);
  const [extra, setExtra] = useState("");
  const [subject, setSubject] = useState("");
  const [message, setMessage] = useState("");
  const [attachment, setAttachment] = useState(null);
  const [sending, setSending] = useState(false);

  useEffect(() => {
    let off = false;
    getInvoiceEmailDraft(unitId, invoiceId)
      .then((d) => {
        if (off) return;
        setRecipients(d.recipients || []);
        setSubject(d.subject || "");
        setMessage(d.message || "");
        setAttachment({ name: d.attachmentName, bytes: d.attachmentBytes });
      })
      .catch((e) => {
        toast.error(e.response?.data?.message || "Could not prepare the email");
        closeRef.current();
      });
    return () => { off = true; };
  }, [unitId, invoiceId]);

  const addExtra = () => {
    const v = extra.trim();
    if (!v) return;
    if (!/^\S+@\S+\.\S+$/.test(v)) return toast.error("Enter a valid email address");
    if (!recipients.some((r) => r.email.toLowerCase() === v.toLowerCase())) {
      setRecipients((p) => [...p, { name: v, email: v }]);
    }
    setExtra("");
  };

  const send = async () => {
    if (recipients.length === 0) return toast.error("Add at least one recipient");
    if (!subject.trim()) return toast.error("Subject is required");
    setSending(true);
    try {
      await emailInvoice(unitId, invoiceId, {
        to: recipients.map((r) => r.email),
        subject: subject.trim(),
        message,
      });
      toast.success("Invoice emailed");
      onSent?.();
      onClose();
    } catch (e) {
      toast.error(e.response?.data?.message || e.response?.data?.error || "Could not send the email");
    } finally {
      setSending(false);
    }
  };

  return ReactDOM.createPortal(
    <>
      <div className="fixed inset-0 z-9999 bg-black/40" />
      <div className="fixed inset-0 z-10000 flex items-center justify-center px-4">
        <div className="bg-white rounded-xl shadow-2xl w-full max-w-2xl flex flex-col" style={{ maxHeight: "90vh" }}>
          <div className="flex items-center justify-between px-6 py-4 border-b border-gray-200">
            <h3 className="text-lg font-semibold text-gray-900">Create Email</h3>
            <button onClick={onClose} className="text-gray-400 hover:text-gray-600"><X size={20} /></button>
          </div>

          <div className="flex-1 overflow-y-auto px-6 py-5 space-y-5">
            <div>
              <label className="block mb-2 text-sm font-medium text-gray-700">To <span style={{ color: "red" }}>*</span></label>
              {recipients.length > 0 && (
                <div className="flex flex-wrap gap-2 mb-2">
                  {recipients.map((r) => (
                    <span key={r.email} className="inline-flex items-center gap-1 bg-gray-100 text-gray-700 text-xs px-2 py-1 rounded">
                      {r.name}
                      <button type="button" onClick={() => setRecipients((p) => p.filter((x) => x.email !== r.email))} className="text-gray-400 hover:text-gray-600"><X size={12} /></button>
                    </span>
                  ))}
                </div>
              )}
              {recipients.length === 0 && <p className="text-xs text-amber-700 mb-2">No owner of this unit has an email address. Add one below.</p>}
              <div className="flex gap-2">
                <div className="flex-1">
                  <Input value={extra} onChange={(e) => setExtra(e.target.value)} placeholder="Add another email address"
                    onKeyDown={(e) => { if (e.key === "Enter") { e.preventDefault(); addExtra(); } }} />
                </div>
                <Button variant="outline" size="sm" onClick={addExtra}>Add</Button>
              </div>
            </div>

            <Input label="Subject" required value={subject} onChange={(e) => setSubject(e.target.value)} />

            <div>
              <label className="block mb-2 text-sm font-medium text-gray-700">Message</label>
              <textarea value={message} onChange={(e) => setMessage(e.target.value)} rows={6} className={textareaCls} />
            </div>

            {attachment && (
              <div>
                <label className="block mb-2 text-sm font-medium text-gray-700">Attachment</label>
                <span className="inline-flex items-center gap-2 bg-gray-100 text-gray-700 text-sm px-3 py-1.5 rounded">
                  <Paperclip size={14} /> {attachment.name} ({(attachment.bytes / 1024).toFixed(2)} KB)
                </span>
              </div>
            )}
          </div>

          <div className="flex justify-end gap-3 px-6 py-4 border-t border-gray-200">
            <Button variant="outline" size="sm" onClick={onClose}>Cancel</Button>
            <Button variant="primary" size="sm" onClick={send} disabled={sending || !attachment}>
              {sending ? "Sending..." : "Send Email"}
            </Button>
          </div>
        </div>
      </div>
    </>,
    document.body
  );
}
