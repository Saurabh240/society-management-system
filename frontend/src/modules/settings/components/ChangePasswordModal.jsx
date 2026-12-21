import { useState } from "react";
import ReactDOM from "react-dom";
import { X } from "lucide-react";
import { toast } from "react-toastify";
import Button from "@/components/ui/Button";
import Input from "@/components/ui/Input";
import { changeMyPassword } from "@/modules/settings/api/settingsApi";

export default function ChangePasswordModal({ onClose }) {
  const [form, setForm] = useState({ currentPassword: "", newPassword: "", confirm: "" });
  const [saving, setSaving] = useState(false);
  const set = (k) => (e) => setForm((f) => ({ ...f, [k]: e.target.value }));

  const submit = async (e) => {
    e.preventDefault();
    if (form.newPassword.length < 8) return toast.error("New password must be at least 8 characters");
    if (form.newPassword !== form.confirm) return toast.error("The new passwords do not match");
    setSaving(true);
    try {
      await changeMyPassword({ currentPassword: form.currentPassword, newPassword: form.newPassword });
      toast.success("Password changed");
      onClose();
    } catch (err) {
      toast.error(err.response?.data?.message || err.response?.data?.error || "Could not change the password");
    } finally {
      setSaving(false);
    }
  };

  return ReactDOM.createPortal(
    <>
      <div className="fixed inset-0 z-9999 bg-black/40" />
      <div className="fixed inset-0 z-10000 flex items-center justify-center px-4">
        <form onSubmit={submit} className="bg-white rounded-xl shadow-2xl w-full max-w-md">
          <div className="flex items-center justify-between px-6 py-4 border-b border-gray-200">
            <h3 className="text-lg font-semibold text-gray-900">Change password</h3>
            <button type="button" onClick={onClose} className="text-gray-400 hover:text-gray-600"><X size={20} /></button>
          </div>
          <div className="px-6 py-5 space-y-4">
            <Input label="Current password" type="password" required value={form.currentPassword} onChange={set("currentPassword")} />
            <Input label="New password" type="password" required value={form.newPassword} onChange={set("newPassword")} />
            <Input label="Confirm new password" type="password" required value={form.confirm} onChange={set("confirm")} />
          </div>
          <div className="flex justify-end gap-3 px-6 py-4 border-t border-gray-200">
            <Button variant="outline" size="sm" type="button" onClick={onClose}>Cancel</Button>
            <Button variant="primary" size="sm" type="submit" disabled={saving}>{saving ? "Saving..." : "Change password"}</Button>
          </div>
        </form>
      </div>
    </>,
    document.body
  );
}
