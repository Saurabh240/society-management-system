import { useState } from "react";
import { Info } from "lucide-react";
import { toast } from "react-toastify";
import { createTenant, updateTenant } from "./platformApi";
import { Field, PButton, PModal, Toggle, inputCls } from "./ui";

/** Add tenant (no `tenant` prop) or edit tenant. onSaved(result) gets the API response. */
export default function TenantModal({ tenant, onClose, onSaved }) {
  const editing = !!tenant;
  const [f, setF] = useState({
    name: tenant?.name || "",
    subdomain: tenant?.subdomain || "",
    adminEmail: tenant?.adminEmail || "",
    enableTrial: editing ? !!tenant.trialEnabled : true,
    trialDays: editing ? Math.max(1, tenant.daysRemaining ?? 14) : 14,
    status: tenant?.status || "ACTIVE",
  });
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");

  const set = (patch) => setF((p) => ({ ...p, ...patch }));
  const demo = editing && tenant.demo;

  const submit = async () => {
    setError("");
    if (!f.name.trim()) return setError("Tenant name is required");
    if (!f.subdomain.trim()) return setError("Subdomain is required");
    if (!editing && !/^\S+@\S+\.\S+$/.test(f.adminEmail.trim())) return setError("Enter a valid admin email");
    if (f.enableTrial && (!f.trialDays || Number(f.trialDays) < 1)) return setError("Trial duration must be at least 1 day");

    const body = {
      name: f.name.trim(),
      subdomain: f.subdomain.trim(),
      adminEmail: f.adminEmail.trim() || null,
      enableTrial: f.enableTrial,
      trialDays: Number(f.trialDays) || 14,
      status: f.status,
    };
    setSaving(true);
    try {
      const result = editing ? await updateTenant(tenant.id, body) : await createTenant(body);
      toast.success(editing ? "Tenant updated" : "Tenant created");
      onSaved(result, editing);
    } catch (e) {
      setError(e.message);
    } finally {
      setSaving(false);
    }
  };

  const notice = editing
    ? null
    : f.enableTrial
      ? `This tenant will start with a ${f.trialDays || 14}-day free trial.`
      : "This tenant will choose a plan when they first sign in.";

  return (
    <PModal
      title={editing ? "Edit Tenant" : "Add Tenant"}
      onClose={onClose}
      width="max-w-xl"
      footer={
        <>
          <PButton variant="outline" onClick={onClose} disabled={saving}>Cancel</PButton>
          <PButton onClick={submit} disabled={saving}>{saving ? "Saving..." : "Save Tenant"}</PButton>
        </>
      }
    >
      {notice && (
        <div className="flex items-center gap-3 bg-neutral-100 border border-neutral-200 rounded-sm px-4 py-3 text-xs text-neutral-800">
          <Info size={15} className="shrink-0" /> {notice}
        </div>
      )}

      <Field label="Tenant Name" required>
        <input className={inputCls} placeholder="Enter tenant name" value={f.name}
               onChange={(e) => set({ name: e.target.value })} />
      </Field>

      <Field label="Subdomain" required hint={editing ? "Changing the subdomain changes the tenant's web address." : undefined}>
        <input className={inputCls} placeholder="subdomain" value={f.subdomain}
               onChange={(e) => set({ subdomain: e.target.value.toLowerCase().replace(/[^a-z0-9-]/g, "") })} />
      </Field>

      <Field label="Admin Email" required={!editing}
             hint={editing ? "The tenant admin's login. Change it from the tenant's own Settings > Users." : undefined}>
        <input className={inputCls} type="email" placeholder="admin@example.com" value={f.adminEmail}
               disabled={editing} onChange={(e) => set({ adminEmail: e.target.value })} />
      </Field>

      <Toggle checked={f.enableTrial} disabled={demo} label="Enable FREE Trial"
              onChange={(v) => set({ enableTrial: v })} />

      {f.enableTrial && (
        <Field label="Trial Duration (days)" required
               hint={editing ? "Counted from today." : undefined}>
          <input className={inputCls} type="number" min={1} max={365} value={f.trialDays} disabled={demo}
                 onChange={(e) => set({ trialDays: e.target.value })} />
        </Field>
      )}
      {demo && <p className="text-xs text-neutral-500">This is a demo account: its end date comes from the demo request.</p>}

      <Field label="Status" required>
        <select className={inputCls} value={f.status} onChange={(e) => set({ status: e.target.value })}>
          <option value="ACTIVE">Active</option>
          <option value="INACTIVE">Inactive</option>
          <option value="SUSPENDED">Suspended</option>
        </select>
      </Field>

      {error && <p className="text-sm text-red-600">{error}</p>}
    </PModal>
  );
}
