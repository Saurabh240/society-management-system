import { useCallback, useEffect, useState } from "react";
import { UserPlus } from "lucide-react";
import { toast } from "react-toastify";
import { deletePlatformUser, listPlatformRoles, listPlatformUsers } from "../platformApi";
import { usePlatformMe } from "../PlatformContext";
import { PButton, Pill, td, th } from "../ui";
import UserModal from "./UserModal";

export default function UsersTab() {
  const { can, me } = usePlatformMe();
  const canEdit = can("settings", "edit");
  const canDelete = can("settings", "delete");

  const [users, setUsers] = useState([]);
  const [roles, setRoles] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [modal, setModal] = useState(null); // {} | { user }

  const load = useCallback(async () => {
    setLoading(true);
    setError("");
    try {
      const [u, r] = await Promise.all([listPlatformUsers(), listPlatformRoles()]);
      setUsers(u);
      setRoles(r);
    } catch (e) {
      setError(e.message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => { load(); }, [load]);

  const remove = async (u) => {
    if (!window.confirm(`Delete ${u.firstName} ${u.lastName}? They will no longer be able to sign in.`)) return;
    try {
      await deletePlatformUser(u.id);
      toast.success("User deleted");
      load();
    } catch (e) {
      toast.error(e.message);
    }
  };

  return (
    <div>
      <div className="flex items-start justify-between gap-4 mb-4 flex-wrap">
        <div>
          <h2 className="text-base text-neutral-900">Platform users</h2>
          <p className="text-[11px] text-neutral-500 mt-1">Add platform administrators and assign their access role.</p>
        </div>
        {canEdit && (
          <PButton onClick={() => setModal({})} disabled={roles.length === 0}>
            <UserPlus size={14} /> Add User
          </PButton>
        )}
      </div>

      {error && <p className="text-sm text-red-600 mb-3">{error}</p>}

      {!loading && users.length === 0 ? (
        <div className="border border-dashed border-neutral-300 rounded-sm py-12 text-center">
          <p className="text-sm text-neutral-900">No platform users yet</p>
          <p className="text-[11px] text-neutral-500 mt-1">Add the first user to send an invitation.</p>
        </div>
      ) : (
        <div className="bg-white border border-neutral-200 rounded-sm overflow-x-auto">
          <table className="w-full min-w-[640px]">
            <thead className="bg-neutral-100 border-b border-neutral-200">
              <tr>
                <th className={th}>Name</th>
                <th className={th}>Email</th>
                <th className={th}>Role</th>
                <th className={th}>Status</th>
                <th className={th}>Actions</th>
              </tr>
            </thead>
            <tbody>
              {loading && <tr><td colSpan={5} className="px-4 py-8 text-center text-sm text-neutral-500">Loading users...</td></tr>}
              {users.map((u) => (
                <tr key={u.id} className="border-b border-neutral-200 last:border-0">
                  <td className={td}>{u.firstName} {u.lastName === "-" ? "" : u.lastName}</td>
                  <td className={td}>{u.email}</td>
                  <td className={td}>{u.roleName}</td>
                  <td className={td}><Pill tone={u.status === "ACTIVE" ? "neutral" : "red"}>{u.status === "ACTIVE" ? "Active" : "Inactive"}</Pill></td>
                  <td className={td}>
                    <div className="flex items-center gap-4 text-xs">
                      {canEdit && <button type="button" className="hover:underline" onClick={() => setModal({ user: u })}>Edit</button>}
                      {canDelete && u.id !== me?.id && (
                        <button type="button" className="text-red-600 hover:underline" onClick={() => remove(u)}>Delete</button>
                      )}
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {modal && (
        <UserModal user={modal.user} roles={roles} onClose={() => setModal(null)}
                   onSaved={() => { setModal(null); load(); }} />
      )}
    </div>
  );
}
