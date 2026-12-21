import ReactDOM from "react-dom";
import { X } from "lucide-react";
import Button from "@/components/ui/Button";

/** Small confirm dialog in the app's modal style. */
export default function ConfirmDialog({ title, message, confirmLabel = "Confirm", danger = false, busy = false, onCancel, onConfirm }) {
  return ReactDOM.createPortal(
    <>
      <div className="fixed inset-0 z-9999 bg-black/40" />
      <div className="fixed inset-0 z-10000 flex items-center justify-center px-4">
        <div className="bg-white rounded-xl shadow-2xl w-full max-w-md">
          <div className="flex items-center justify-between px-6 py-4 border-b border-gray-200">
            <h3 className="text-lg font-semibold text-gray-900">{title}</h3>
            <button onClick={onCancel} className="text-gray-400 hover:text-gray-600"><X size={20} /></button>
          </div>
          <div className="px-6 py-5 text-sm text-gray-700">{message}</div>
          <div className="flex justify-end gap-3 px-6 py-4 border-t border-gray-200">
            <Button variant="outline" size="sm" onClick={onCancel} disabled={busy}>Cancel</Button>
            <Button variant={danger ? "danger" : "primary"} size="sm" onClick={onConfirm} disabled={busy}>
              {busy ? "Working..." : confirmLabel}
            </Button>
          </div>
        </div>
      </div>
    </>,
    document.body
  );
}
