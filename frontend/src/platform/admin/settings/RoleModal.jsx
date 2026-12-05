import { useState } from "react";
import { toast } from "react-toastify";
import { createPlatformRole, updatePlatformRole } from "../platformApi";
import { Field, PButton, PModal, inputCls } from "../ui";

export default function RoleModal({ role, onClose, onSaved }) {
  const editing = !!role;
  const [name, setName] = useState(role?.name || "");
  const [description, setDescription] = useState(role?.description || "");
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");

  const save = async () => {
    setError("");
    if (!name.trim()) return setError("Role name is required");
    setSaving(true);
    try {
      if (editing) {
        await updatePlatformRole(role.id, { name: name.trim(), description, permissions: role.permissions });
      } else {
        await createPlatformRole({ name: name.trim(), description, permissions: {} });
      }
      toast.success(editing ? "Role updated" : "Role added");
      onSaved();
    } catch (e) {
      setError(e.message);
    } finally {
      setSaving(false);
    }
  };

  return (
    <PModal
      title={editing ? "Edit role" : "Add role"}
      onClose={onClose}
      width="max-w-md"
      footer={
        <>
          <PButton variant="outline" onClick={onClose} disabled={saving}>Cancel</PButton>
          <PButton onClick={save} disabled={saving}>{saving ? "Saving..." : editing ? "Save changes" : "Add role"}</PButton>
        </>
      }
    >
      <Field label="Role name" required>
        <input className={inputCls} value={name} onChange={(e) => setName(e.target.value)} />
      </Field>
      <Field label="Description" hint={editing ? undefined : "Choose what the role can see and do after you add it."}>
        <textarea className={inputCls} rows={3} value={description} onChange={(e) => setDescription(e.target.value)} />
      </Field>
      {error && <p className="text-sm text-red-600">{error}</p>}
    </PModal>
  );
}
