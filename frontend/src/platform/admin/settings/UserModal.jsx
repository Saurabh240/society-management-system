import { useState } from "react";
import { toast } from "react-toastify";
import { createPlatformUser, updatePlatformUser } from "../platformApi";
import { Field, PButton, PModal, inputCls } from "../ui";

export default function UserModal({ user, roles, onClose, onSaved }) {
  const editing = !!user;
  const [f, setF] = useState({
    firstName: user?.firstName || "",
    lastName: user?.lastName === "-" ? "" : user?.lastName || "",
    email: user?.email || "",
    phone: user?.phone || "",
    roleId: user?.roleId || roles.find((r) => !r.defaultRole)?.id || roles[0]?.id || "",
    streetName: user?.streetName || "",
    aptSuite: user?.aptSuite || "",
    city: user?.city || "",
    state: user?.state || "",
    zipCode: user?.zipCode || "",
    status: user?.status || "ACTIVE",
  });
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  const set = (patch) => setF((p) => ({ ...p, ...patch }));

  const save = async () => {
    setError("");
    if (!f.firstName.trim() || !f.lastName.trim()) return setError("First and last name are required");
    if (!/^\S+@\S+\.\S+$/.test(f.email.trim())) return setError("Enter a valid email address");
    if (!f.roleId) return setError("Choose a role");
    setSaving(true);
    try {
      const body = { ...f, roleId: Number(f.roleId), email: f.email.trim() };
      if (editing) await updatePlatformUser(user.id, body);
      else await createPlatformUser(body);
      toast.success(editing ? "User updated" : "Invitation sent");
      onSaved();
    } catch (e) {
      setError(e.message);
    } finally {
      setSaving(false);
    }
  };

  return (
    <PModal
      title={editing ? "Edit platform user" : "Add platform user"}
      onClose={onClose}
      width="max-w-2xl"
      footer={
        <>
          <PButton variant="outline" onClick={onClose} disabled={saving}>Cancel</PButton>
          <PButton onClick={save} disabled={saving}>
            {saving ? "Saving..." : editing ? "Save changes" : "Add user & send invitation"}
          </PButton>
        </>
      }
    >
      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        <Field label="First Name" required>
          <input className={inputCls} value={f.firstName} onChange={(e) => set({ firstName: e.target.value })} />
        </Field>
        <Field label="Last Name" required>
          <input className={inputCls} value={f.lastName} onChange={(e) => set({ lastName: e.target.value })} />
        </Field>
      </div>
      <Field label="Email Address" required>
        <input className={inputCls} type="email" value={f.email} disabled={editing}
               onChange={(e) => set({ email: e.target.value })} />
      </Field>
      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        <Field label="Phone Number">
          <input className={inputCls} placeholder="Optional" value={f.phone} onChange={(e) => set({ phone: e.target.value })} />
        </Field>
        <Field label="Role" required>
          <select className={inputCls} value={f.roleId} onChange={(e) => set({ roleId: e.target.value })}>
            {roles.map((r) => <option key={r.id} value={r.id}>{r.name}</option>)}
          </select>
        </Field>
        <Field label="Street Name">
          <input className={inputCls} placeholder="Optional" value={f.streetName} onChange={(e) => set({ streetName: e.target.value })} />
        </Field>
        <Field label="Apt / Suite Number">
          <input className={inputCls} placeholder="Optional" value={f.aptSuite} onChange={(e) => set({ aptSuite: e.target.value })} />
        </Field>
      </div>
      <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
        <Field label="City">
          <input className={inputCls} placeholder="Optional" value={f.city} onChange={(e) => set({ city: e.target.value })} />
        </Field>
        <Field label="State">
          <input className={inputCls} placeholder="Optional" value={f.state} onChange={(e) => set({ state: e.target.value })} />
        </Field>
        <Field label="ZIP Code">
          <input className={inputCls} placeholder="Optional" value={f.zipCode} onChange={(e) => set({ zipCode: e.target.value })} />
        </Field>
      </div>
      <Field label="Status">
        <select className={inputCls} value={f.status} onChange={(e) => set({ status: e.target.value })}>
          <option value="ACTIVE">Active</option>
          <option value="INACTIVE">Inactive</option>
        </select>
      </Field>
      {error && <p className="text-sm text-red-600">{error}</p>}
    </PModal>
  );
}
