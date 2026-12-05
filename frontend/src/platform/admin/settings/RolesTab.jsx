import { useCallback, useEffect, useRef, useState } from "react";
import { ChevronDown, ChevronUp, MoreVertical, ShieldCheck } from "lucide-react";
import { toast } from "react-toastify";
import { deletePlatformRole, listPlatformRoles, updatePlatformRole } from "../platformApi";
import { MENUS, usePlatformMe } from "../PlatformContext";
import { PButton, Pill } from "../ui";
import RoleModal from "./RoleModal";

const ACTIONS = [
  { key: "view", label: "View" },
  { key: "edit", label: "Edit" },
  { key: "delete", label: "Delete" },
];

function RoleMenu({ onEdit, onDelete }) {
  const [open, setOpen] = useState(false);
  const ref = useRef(null);
  useEffect(() => {
    const h = (e) => ref.current && !ref.current.contains(e.target) && setOpen(false);
    document.addEventListener("mousedown", h);
    return () => document.removeEventListener("mousedown", h);
  }, []);
  return (
    <div className="relative" ref={ref}>
      <button type="button" className="p-1 text-neutral-600 hover:text-neutral-900" onClick={() => setOpen((o) => !o)}
              aria-label="Role actions">
        <MoreVertical size={16} />
      </button>
      {open && (
        <div className="absolute right-0 mt-1 w-32 bg-white border border-neutral-200 rounded-md shadow-md py-1 z-10">
          <button className="w-full text-left px-3 py-2 text-sm hover:bg-neutral-100" onClick={() => { setOpen(false); onEdit(); }}>Edit</button>
          <button className="w-full text-left px-3 py-2 text-sm text-red-600 hover:bg-neutral-100" onClick={() => { setOpen(false); onDelete(); }}>Delete</button>
        </div>
      )}
    </div>
  );
}

export default function RolesTab() {
  const { can } = usePlatformMe();
  const canEdit = can("settings", "edit");
  const canDelete = can("settings", "delete");

  const [roles, setRoles] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [collapsed, setCollapsed] = useState({});
  const [modal, setModal] = useState(null); // {} | { role }

  const load = useCallback(async () => {
    setError("");
    try {
      setRoles(await listPlatformRoles());
    } catch (e) {
      setError(e.message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => { load(); }, [load]);

  // Saves straight away; view is implied by edit/delete and removed together with them.
  const toggle = async (role, menu, action, checked) => {
    const current = role.permissions[menu] || { view: false, edit: false, delete: false };
    const next = { ...current, [action]: checked };
    if (checked && action !== "view") next.view = true;
    if (!checked && action === "view") { next.edit = false; next.delete = false; }
    const permissions = { ...role.permissions, [menu]: next };

    const before = roles;
    setRoles((rs) => rs.map((r) => (r.id === role.id ? { ...r, permissions } : r)));
    try {
      await updatePlatformRole(role.id, { name: role.name, description: role.description, permissions });
    } catch (e) {
      setRoles(before);
      toast.error(e.message);
    }
  };

  const remove = async (role) => {
    if (!window.confirm(`Delete the role "${role.name}"?`)) return;
    try {
      await deletePlatformRole(role.id);
      toast.success("Role deleted");
      load();
    } catch (e) {
      toast.error(e.message);
    }
  };

  return (
    <div>
      <div className="flex items-start justify-between gap-4 mb-4 flex-wrap">
        <div>
          <h2 className="text-base text-neutral-900">Platform roles</h2>
          <p className="text-[11px] text-neutral-500 mt-1">Configure view, edit, and delete access for platform menus.</p>
        </div>
        {canEdit && (
          <PButton onClick={() => setModal({})}>
            <ShieldCheck size={14} /> Add Role
          </PButton>
        )}
      </div>

      {error && <p className="text-sm text-red-600 mb-3">{error}</p>}
      {loading && <p className="text-sm text-neutral-500">Loading roles...</p>}

      <div className="space-y-5">
        {roles.map((role) => {
          const isCollapsed = !!collapsed[role.id];
          const locked = role.defaultRole || !canEdit;
          return (
            <div key={role.id} className="bg-white border border-neutral-200 rounded-sm">
              <div className="flex items-center justify-between gap-3 px-4 py-3 bg-neutral-50 border-b border-neutral-200">
                <button type="button" className="flex items-start gap-3 text-left flex-1 min-w-0"
                        onClick={() => setCollapsed((c) => ({ ...c, [role.id]: !c[role.id] }))}>
                  {isCollapsed ? <ChevronDown size={14} className="mt-1 shrink-0" /> : <ChevronUp size={14} className="mt-1 shrink-0" />}
                  <span className="min-w-0">
                    <span className="flex items-center gap-2 text-[13px] text-neutral-900">
                      {role.name} {role.defaultRole && <Pill>Default</Pill>}
                    </span>
                    {role.description && <span className="block text-[11px] text-neutral-500 mt-0.5">{role.description}</span>}
                  </span>
                </button>
                <div className="flex items-center gap-3 shrink-0">
                  <span className="text-[11px] text-neutral-600">{role.userCount} user{role.userCount === 1 ? "" : "s"}</span>
                  {!role.defaultRole && (canEdit || canDelete) && (
                    <RoleMenu onEdit={() => canEdit && setModal({ role })}
                              onDelete={() => (canDelete ? remove(role) : toast.error("You cannot delete roles"))} />
                  )}
                </div>
              </div>

              {!isCollapsed && (
                <div className="px-4 py-2 overflow-x-auto">
                  <table className="w-full min-w-[420px]">
                    <thead>
                      <tr className="text-[11px] text-neutral-700">
                        <th className="text-left font-normal py-3">Menu</th>
                        {ACTIONS.map((a) => <th key={a.key} className="text-center font-normal py-3 w-24">{a.label}</th>)}
                      </tr>
                    </thead>
                    <tbody>
                      {MENUS.map((m) => (
                        <tr key={m.key} className="border-t border-neutral-200">
                          <td className="py-3 text-xs text-neutral-900">{m.label}</td>
                          {ACTIONS.map((a) => (
                            <td key={a.key} className="text-center py-3">
                              <input
                                type="checkbox"
                                className="h-4 w-4 accent-blue-600"
                                checked={!!role.permissions?.[m.key]?.[a.key]}
                                disabled={locked}
                                onChange={(e) => toggle(role, m.key, a.key, e.target.checked)}
                              />
                            </td>
                          ))}
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>
          );
        })}
      </div>

      {modal && <RoleModal role={modal.role} onClose={() => setModal(null)} onSaved={() => { setModal(null); load(); }} />}
    </div>
  );
}
