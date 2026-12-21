import { useCallback, useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import { ArrowLeft, Pencil, Plus, Trash2 } from "lucide-react";
import { toast } from "react-toastify";
import { getCategories, createCategory, renameCategory, deleteCategory, errorMessage } from "../api/tasksApi";
import { inputCls } from "./TaskFormPage";

export default function TaskCategoriesPage() {
  const navigate = useNavigate();
  const [rows, setRows] = useState([]);
  const [loading, setLoading] = useState(true);
  const [dialog, setDialog] = useState(null); // { mode: "add" | "edit", id?, name }
  const [toDelete, setToDelete] = useState(null);
  const [busy, setBusy] = useState(false);

  const load = useCallback(async () => {
    setLoading(true);
    try { setRows(await getCategories()); }
    catch (e) { toast.error(errorMessage(e, "Could not load categories")); }
    finally { setLoading(false); }
  }, []);

  useEffect(() => { load(); }, [load]);

  const save = async () => {
    const name = dialog.name.trim();
    if (!name) return toast.error("Category name is required");
    setBusy(true);
    try {
      if (dialog.mode === "add") await createCategory(name); else await renameCategory(dialog.id, name);
      toast.success(dialog.mode === "add" ? "Category added" : "Category renamed");
      setDialog(null);
      load();
    } catch (e) {
      toast.error(errorMessage(e));
    } finally {
      setBusy(false);
    }
  };

  const remove = async () => {
    setBusy(true);
    try {
      await deleteCategory(toDelete.id);
      toast.success("Category deleted");
      setToDelete(null);
      load();
    } catch (e) {
      toast.error(errorMessage(e));
      setToDelete(null);
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="max-w-3xl">
      <button onClick={() => navigate("/dashboard/tasks")} className="flex items-center gap-1 text-sm text-gray-600 hover:text-gray-900 mb-3">
        <ArrowLeft size={14} /> Back
      </button>
      <div className="flex items-center justify-between mb-4">
        <h1 className="text-2xl font-semibold text-gray-900">Task Categories</h1>
        <button onClick={() => setDialog({ mode: "add", name: "" })} className="flex items-center gap-1 bg-[var(--color-primary)] text-white text-sm px-4 py-2 rounded hover:bg-[var(--color-primary-hover)]">
          <Plus size={14} /> Add Category
        </button>
      </div>

      <div className="bg-white border border-gray-300 rounded overflow-hidden">
        <table className="w-full text-sm">
          <thead className="bg-gray-100 border-b border-gray-300">
            <tr className="text-left text-xs font-medium text-gray-600">
              <th className="px-4 py-3">Category Name</th>
              <th className="px-4 py-3">Active Tasks</th>
              <th className="px-4 py-3 text-right">Actions</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-gray-200">
            {loading && <tr><td colSpan={3} className="px-4 py-8 text-center text-gray-400">Loading...</td></tr>}
            {rows.map((c) => (
              <tr key={c.id}>
                <td className="px-4 py-3 text-gray-900">{c.name}</td>
                <td className="px-4 py-3 text-gray-700">{c.activeTasks}</td>
                <td className="px-4 py-3 text-right whitespace-nowrap">
                  <button onClick={() => setDialog({ mode: "edit", id: c.id, name: c.name })} className="inline-flex items-center gap-1 text-gray-700 hover:text-gray-900 mr-4">
                    <Pencil size={13} /> Edit
                  </button>
                  <button onClick={() => setToDelete(c)} className="inline-flex items-center gap-1 text-red-600 hover:text-red-800">
                    <Trash2 size={13} /> Delete
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {dialog && (
        <div className="fixed inset-0 z-50 bg-black/40 flex items-center justify-center p-4" onClick={() => !busy && setDialog(null)}>
          <div className="bg-white rounded-lg shadow-xl w-full max-w-sm p-6" onClick={(e) => e.stopPropagation()}>
            <h2 className="text-lg font-semibold mb-3">{dialog.mode === "add" ? "Add Category" : "Rename Category"}</h2>
            <input
              autoFocus className={inputCls} maxLength={100} placeholder="Category name"
              value={dialog.name}
              onChange={(e) => setDialog((d) => ({ ...d, name: e.target.value }))}
              onKeyDown={(e) => e.key === "Enter" && save()}
            />
            <div className="flex justify-end gap-3 mt-5">
              <button onClick={() => setDialog(null)} disabled={busy} className="px-4 py-2 text-sm border border-gray-300 rounded hover:bg-gray-50">Cancel</button>
              <button onClick={save} disabled={busy} className="px-4 py-2 text-sm bg-[var(--color-primary)] text-white rounded hover:bg-[var(--color-primary-hover)] disabled:opacity-60">{busy ? "Saving..." : "Save"}</button>
            </div>
          </div>
        </div>
      )}

      {toDelete && (
        <div className="fixed inset-0 z-50 bg-black/40 flex items-center justify-center p-4" onClick={() => !busy && setToDelete(null)}>
          <div className="bg-white rounded-lg shadow-xl w-full max-w-sm p-6" onClick={(e) => e.stopPropagation()}>
            <h2 className="text-lg font-semibold mb-2">Delete "{toDelete.name}"?</h2>
            <p className="text-sm text-gray-600 mb-5">A category that still has tasks cannot be deleted.</p>
            <div className="flex justify-end gap-3">
              <button onClick={() => setToDelete(null)} disabled={busy} className="px-4 py-2 text-sm border border-gray-300 rounded hover:bg-gray-50">Cancel</button>
              <button onClick={remove} disabled={busy} className="px-4 py-2 text-sm bg-red-600 text-white rounded hover:bg-red-700 disabled:opacity-60">Delete</button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
