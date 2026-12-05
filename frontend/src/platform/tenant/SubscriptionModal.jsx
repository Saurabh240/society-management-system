import { useState } from "react";
import { toast } from "react-toastify";
import { updateSubscription } from "./tenantApi";
import { Field, PButton, PModal, inputCls } from "../admin/ui";
import { MODULES, PLAN_DEFAULT_DISABLED } from "../subscription/useModules";

export default function SubscriptionModal({ row, onClose, onSaved }) {
  const [unitLimit, setUnitLimit] = useState(row.unitLimit);
  const [plan, setPlan] = useState(row.plan);
  const [status, setStatus] = useState(row.status || "ACTIVE");
  const [disabled, setDisabled] = useState(row.disabledModules || []);
  const [showModules, setShowModules] = useState(false);
  const [modulesTouched, setModulesTouched] = useState(false);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");

  const changePlan = (value) => {
    setPlan(value);
    setDisabled(PLAN_DEFAULT_DISABLED[value] ?? []);
  };
  const toggle = (key) => {
    setModulesTouched(true);
    setDisabled((d) => (d.includes(key) ? d.filter((k) => k !== key) : [...d, key]));
  };

  const save = async () => {
    setError("");
    const limit = Number(unitLimit);
    if (!limit || limit < 1) return setError("Unit limit must be at least 1");
    const planChanged = plan !== row.plan;
    setSaving(true);
    try {
      await updateSubscription(
        row.tenantId,
        limit,
        status,
        planChanged ? plan : undefined,                       // plan only when it was changed
        planChanged || modulesTouched ? disabled.join(",") : undefined
      );
      toast.success("Subscription updated");
      onSaved();
    } catch (e) {
      setError(e.message || "Could not update the subscription");
    } finally {
      setSaving(false);
    }
  };

  return (
    <PModal
      title="Edit Subscription"
      onClose={onClose}
      width="max-w-md"
      footer={
        <>
          <PButton variant="outline" onClick={onClose} disabled={saving}>Cancel</PButton>
          <PButton onClick={save} disabled={saving}>{saving ? "Saving..." : "Save Changes"}</PButton>
        </>
      }
    >
      <p className="text-xs text-neutral-500 -mt-1">{row.tenantName}</p>

      <Field label="Unit Limit" required>
        <input className={inputCls} type="number" min={1} value={unitLimit}
               onChange={(e) => setUnitLimit(e.target.value)} />
      </Field>

      <Field label="Plan Type" required
             hint="Changing the plan here does not charge the customer; use it for manual or comped accounts.">
        <select className={inputCls} value={plan} onChange={(e) => changePlan(e.target.value)}>
          <option value="FREE">Free (15 units)</option>
          <option value="BASIC">Basic</option>
          <option value="STANDARD">Standard</option>
          <option value="PREMIUM">Premium</option>
        </select>
      </Field>

      <Field label="Status" required>
        <select className={inputCls} value={status} onChange={(e) => setStatus(e.target.value)}>
          <option value="ACTIVE">Active</option>
          <option value="INACTIVE">Inactive</option>
          <option value="SUSPENDED">Suspended</option>
        </select>
      </Field>

      <div>
        <button type="button" className="text-xs text-neutral-700 underline" onClick={() => setShowModules((s) => !s)}>
          {showModules ? "Hide module access" : "Module access"}
        </button>
        {showModules && (
          <div className="mt-3 space-y-2">
            <p className="text-xs text-neutral-500">Untick a module to hide it from this tenant's menu and block its API.</p>
            {MODULES.map((m) => (
              <label key={m.key} className="flex items-center gap-2 text-sm text-neutral-800 cursor-pointer">
                <input type="checkbox" className="h-4 w-4" checked={!disabled.includes(m.key)}
                       onChange={() => toggle(m.key)} />
                {m.label}
              </label>
            ))}
          </div>
        )}
      </div>

      {error && <p className="text-sm text-red-600">{error}</p>}
    </PModal>
  );
}
