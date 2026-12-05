import { useState } from "react";
import { toast } from "react-toastify";
import { changeMyPassword } from "../platformApi";
import { Field, PButton, inputCls } from "../ui";

export default function PasswordTab() {
  const [f, setF] = useState({ current: "", next: "", confirm: "" });
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  const set = (patch) => setF((p) => ({ ...p, ...patch }));

  const save = async () => {
    setError("");
    if (!f.current) return setError("Enter your current password");
    if (f.next.length < 8) return setError("The new password must be at least 8 characters");
    if (f.next !== f.confirm) return setError("The new passwords do not match");
    setSaving(true);
    try {
      await changeMyPassword({ currentPassword: f.current, newPassword: f.next });
      toast.success("Password updated");
      setF({ current: "", next: "", confirm: "" });
    } catch (e) {
      setError(e.message);
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="bg-white border border-neutral-200 rounded-sm p-6 space-y-5">
      <Field label="Current Password" required>
        <input className={inputCls} type="password" autoComplete="current-password" value={f.current}
               onChange={(e) => set({ current: e.target.value })} />
      </Field>
      <Field label="New Password" required>
        <input className={inputCls} type="password" autoComplete="new-password" value={f.next}
               onChange={(e) => set({ next: e.target.value })} />
      </Field>
      <Field label="Confirm New Password" required>
        <input className={inputCls} type="password" autoComplete="new-password" value={f.confirm}
               onChange={(e) => set({ confirm: e.target.value })} />
      </Field>
      {error && <p className="text-sm text-red-600">{error}</p>}
      <div className="flex justify-end">
        <PButton onClick={save} disabled={saving}>{saving ? "Updating..." : "Update Password"}</PButton>
      </div>
    </div>
  );
}
