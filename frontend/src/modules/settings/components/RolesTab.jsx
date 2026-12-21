import { useCallback, useEffect, useState } from "react";
import ReactDOM from "react-dom";
import { ChevronDown, ChevronRight, Lock, Plus, Shield, X } from "lucide-react";
import { toast } from "react-toastify";
import Button from "@/components/ui/Button";
import ConfirmDialog from "@/modules/associations/components/ConfirmDialog";
import { createTenantRole, deleteTenantRole, listTenantRoles, updateTenantRole } from "@/modules/settings/api/settingsApi";

const MENUS = [
  ["dashboard", "Dashboard", false],
  ["associations", "Associations", false],
  ["units", "Association Units", true],
  ["owners", "Ownership Accounts", true],
  ["accounting", "Accounting", false],
  ["coa", "Chart of Accounts", true],
  ["ledger", "General Ledger", true],
  ["banking", "Banking", true],
  ["bills", "Bills", true],
  ["budgets", "Budgets", true],
  ["communication", "Communication", false],
  ["maintenance", "Maintenance", false],
  ["reports", "Reports", false],
  ["financialReports", "Financial Reports", true],
  ["settings", "Settings", false],
];
const ACTIONS = ["view", "edit", "delete"];

const emptyPerms = () => Object.fromEntries(MENUS.map(([k]) => [k, { view: false, edit: false, delete: false }]));

function Matrix({ perms, onToggle }) {
  return (
    <table className="w-full text-sm">
      <thead>
        <tr className="text-xs text-gray-500 border-b border-gray-200">
          <th className="text-left py-2 font-medium">Menu</th>
          {ACTIONS.map((a) => <th key={a} className="w-20 py-2 font-medium capitalize">{a}</th>)}
        </tr>
      </thead>
      <tbody>
        {MENUS.map(([key, label, sub]) => (
          <tr key={key} className="border-b border-gray-100 last:border-0">
            <td className={`py-2 text-gray-900 ${sub ? "pl-6 text-gray-700" : ""}`}>{label}</td>
            {ACTIONS.map((a) => (
              <td key={a} className="text-center py-2">
                <input type="checkbox" className="accent-[var(--color-primary)] w-4 h-4"
                       checked={!!perms[key]?.[a]} disabled={!onToggle}
                       onChange={() => onToggle?.(key, a)} />
              </td>
            ))}
          </tr>
        ))}
      </tbody>
    </table>
  );
}

/** Add / edit a role. `role` null = new role. */
function RoleModal({ role, onClose, onSaved }) {
  const [name, setName] = useState(role?.name ?? "");
  const [description, setDescription] = useState(role?.description ?? "");
  const [perms, setPerms] = useState(role ? structuredClone(role.permissions) : emptyPerms());
  const [saving, setSaving] = useState(false);
  const fixedName = !!role?.system;

  // edit / delete imply view; removing view removes edit and delete
  const toggle = (menu, action) =>
    setPerms((p) => {
      const cur = { ...p[menu] };
      cur[action] = !cur[action];
      if (action === "view" && !cur.view) { cur.edit = false; cur.delete = false; }
      if (action !== "view" && cur[action]) cur.view = true;
      return { ...p, [menu]: cur };
    });

  const save = async () => {
    if (!name.trim()) return toast.error("Role name is required");
    setSaving(true);
    try {
      const body = { name: name.trim(), description: description.trim(), permissions: perms };
      if (role) await updateTenantRole(role.id, body); else await createTenantRole(body);
      toast.success(role ? "Permissions updated" : "Role created");
      onSaved();
    } catch (e) {
      toast.error(e.response?.data?.message || "Could not save the role");
    } finally {
      setSaving(false);
    }
  };

  return ReactDOM.createPortal(
    <>
      <div className="fixed inset-0 z-9999 bg-black/40" />
      <div className="fixed inset-0 z-10000 flex items-center justify-center px-4">
        <div className="bg-white rounded-xl shadow-2xl w-full max-w-2xl max-h-[90vh] flex flex-col">
          <div className="flex items-center justify-between px-6 py-4 border-b border-gray-200">
            <h3 className="text-lg font-semibold text-gray-900">{role ? `Edit permissions — ${role.name}` : "Add role"}</h3>
            <button onClick={onClose} className="text-gray-400 hover:text-gray-600"><X size={20} /></button>
          </div>
          <div className="px-6 py-5 overflow-y-auto space-y-4">
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
              <div>
                <label className="text-sm font-medium text-gray-700">Role name</label>
                <input value={name} onChange={(e) => setName(e.target.value)} disabled={fixedName}
                       className="mt-1 w-full border border-gray-300 rounded-lg px-3 py-2 text-sm disabled:bg-gray-100" />
              </div>
              <div>
                <label className="text-sm font-medium text-gray-700">Description</label>
                <input value={description} onChange={(e) => setDescription(e.target.value)} disabled={fixedName}
                       className="mt-1 w-full border border-gray-300 rounded-lg px-3 py-2 text-sm disabled:bg-gray-100" />
              </div>
            </div>
            <Matrix perms={perms} onToggle={toggle} />
          </div>
          <div className="flex justify-end gap-3 px-6 py-4 border-t border-gray-200">
            <Button variant="outline" size="sm" onClick={onClose} disabled={saving}>Cancel</Button>
            <Button variant="primary" size="sm" onClick={save} disabled={saving}>{saving ? "Saving..." : role ? "Save permissions" : "Create role"}</Button>
          </div>
        </div>
      </div>
    </>,
    document.body
  );
}

/** Shown read-only if the server cannot be reached, so the three standard roles are never missing. */
const FALLBACK = (() => {
  const all = (v, e, d) => Object.fromEntries(MENUS.map(([k]) => [k, { view: v, edit: e, delete: d }]));
  const manager = all(true, true, false);
  manager.dashboard.edit = false;
  manager.settings.edit = false;
  return [
    { id: "d-admin", name: "Admin", description: "Full access to all features and settings", defaultRole: true, system: true, userCount: 0, permissions: all(true, true, true), offline: true },
    { id: "d-manager", name: "Manager", description: "Can view and edit most features, limited delete access", defaultRole: false, system: true, userCount: 0, permissions: manager, offline: true },
    { id: "d-viewer", name: "Viewer", description: "Read-only access to all features", defaultRole: false, system: true, userCount: 0, permissions: all(true, false, false), offline: true },
  ];
})();

const RolesTab = () => {
  const [roles, setRoles] = useState([]);
  const [loading, setLoading] = useState(true);
  const [openId, setOpenId] = useState(null);
  const [modal, setModal] = useState(undefined);   // undefined = closed, null = new, object = edit
  const [toDelete, setToDelete] = useState(null);
  const [busy, setBusy] = useState(false);

  const load = useCallback(async () => {
    try {
      const rows = await listTenantRoles();
      setRoles(Array.isArray(rows) && rows.length ? rows : FALLBACK);
    } catch {
      setRoles(FALLBACK);
    } finally {
      setLoading(false);
    }
  }, []);
  useEffect(() => { load(); }, [load]);

  const remove = async () => {
    setBusy(true);
    try {
      await deleteTenantRole(toDelete.id);
      toast.success("Role deleted");
      setToDelete(null);
      load();
    } catch (e) {
      toast.error(e.response?.data?.message || "Could not delete the role");
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="space-y-4">
      <div className="flex items-start justify-between gap-4 flex-wrap">
        <div>
          <h2 className="text-lg font-semibold text-gray-900">Roles</h2>
          <p className="text-sm text-gray-500">Configure role-based access to menus with view, edit, and delete permissions</p>
        </div>
        <Button variant="primary" onClick={() => setModal(null)}><Plus size={16} className="mr-1 inline" />Add Role</Button>
      </div>

      {roles.some((r) => r.offline) && (
        <div className="text-xs text-amber-800 bg-amber-50 border border-amber-200 rounded-lg px-4 py-2">
          Could not load your roles from the server, so the standard roles are shown. Make sure the backend is running the latest build (it creates the roles on first load), then refresh. Changes cannot be saved until then.
        </div>
      )}

      {loading ? (
        <div className="text-gray-400 text-sm py-4">Loading...</div>
      ) : roles.map((r) => {
        const open = openId === r.id;
        return (
          <div key={r.id} className="bg-white border border-gray-200 rounded-xl shadow-sm">
            <div className="flex items-center gap-3 px-5 py-4 cursor-pointer" onClick={() => setOpenId(open ? null : r.id)}>
              {open ? <ChevronDown size={18} className="text-gray-500" /> : <ChevronRight size={18} className="text-gray-500" />}
              <Shield size={18} className="text-gray-700" />
              <div className="flex-1 min-w-0">
                <div className="flex items-center gap-2">
                  <span className="font-medium text-gray-900">{r.name}</span>
                  {r.defaultRole && <span className="text-[10px] tracking-wider border border-gray-300 rounded px-1.5 py-0.5 text-gray-600">Default</span>}
                  <span className="text-xs text-gray-400">{r.userCount} user{r.userCount === 1 ? "" : "s"}</span>
                </div>
                <div className="text-xs text-gray-500">{r.description}</div>
              </div>
              {!r.defaultRole && (
                <div className="flex gap-2" onClick={(e) => e.stopPropagation()}>
                  <Button variant="outline" size="sm" onClick={() => setModal(r)}>Edit Permissions</Button>
                  <Button variant="danger" size="sm" onClick={() => setToDelete(r)}>Delete</Button>
                </div>
              )}
            </div>
            {open && (
              <div className="px-5 pb-5 pt-1 border-t border-gray-100">
                {r.defaultRole && (
                  <p className="flex items-center gap-1.5 text-xs text-gray-500 mb-3 mt-3"><Lock size={13} />Default role cannot be edited or deleted</p>
                )}
                <Matrix perms={r.permissions} />
              </div>
            )}
          </div>
        );
      })}

      {modal !== undefined && (
        <RoleModal role={modal} onClose={() => setModal(undefined)} onSaved={() => { setModal(undefined); load(); }} />
      )}
      {toDelete && (
        <ConfirmDialog title="Delete role" message={`Delete the role “${toDelete.name}”? This cannot be undone.`}
          confirmLabel="Delete" danger busy={busy} onCancel={() => setToDelete(null)} onConfirm={remove} />
      )}
    </div>
  );
};

export default RolesTab;
