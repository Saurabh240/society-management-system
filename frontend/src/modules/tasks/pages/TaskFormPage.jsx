import { useEffect, useState } from "react";
import { useNavigate, useParams } from "react-router-dom";
import { ArrowLeft } from "lucide-react";
import { toast } from "react-toastify";
import {
  getTask, createTask, updateTask, getCategories, getAssignees, errorMessage, todayISO,
} from "../api/tasksApi";

export const inputCls =
  "w-full border border-gray-300 rounded px-3 py-2 text-sm bg-white focus:outline-none focus:ring-1 focus:ring-[var(--color-primary)]";
export const labelCls = "block text-sm text-gray-800 mb-1";

/** Add Task / Edit Task (same form). */
export default function TaskFormPage() {
  const { id } = useParams();
  const editing = Boolean(id);
  const navigate = useNavigate();

  const [categories, setCategories] = useState([]);
  const [assignees, setAssignees] = useState([]);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [form, setForm] = useState({
    title: "", description: "", categoryId: "", priority: "MEDIUM", assignedToUserId: "", dueDate: new Date().toLocaleDateString("en-CA"),
  });
  const set = (k) => (e) => setForm((f) => ({ ...f, [k]: e.target.value }));

  useEffect(() => {
    (async () => {
      try {
        const [cats, users] = await Promise.all([getCategories(), getAssignees()]);
        setCategories(cats);
        setAssignees(users);
        if (editing) {
          const t = await getTask(id);
          setForm({
            title: t.title, description: t.description || "", categoryId: String(t.categoryId),
            priority: t.priority, assignedToUserId: String(t.assignedToUserId), dueDate: t.dueDate,
          });
        } else if (cats.length) {
          setForm((f) => ({ ...f, categoryId: String(cats[0].id) }));
        }
      } catch (e) {
        toast.error(errorMessage(e, "Could not load the form"));
      } finally {
        setLoading(false);
      }
    })();
  }, [id, editing]);

  const submit = async (e) => {
    e.preventDefault();
    if (!form.title.trim()) return toast.error("Task title is required");
    if (!form.categoryId) return toast.error("Choose a category");
    if (!form.assignedToUserId) return toast.error("Choose who the task is assigned to");
    if (!form.dueDate) return toast.error("Due date is required");
    if (!editing && form.dueDate < todayISO()) return toast.error("The due date cannot be in the past");

    setSaving(true);
    try {
      const payload = {
        title: form.title.trim(),
        description: form.description.trim() || null,
        categoryId: Number(form.categoryId),
        priority: form.priority,
        assignedToUserId: Number(form.assignedToUserId),
        dueDate: form.dueDate,
      };
      if (editing) await updateTask(id, payload); else await createTask(payload);
      toast.success(editing ? "Task updated" : "Task created");
      navigate("/dashboard/tasks");
    } catch (err) {
      toast.error(errorMessage(err));
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="max-w-3xl">
      <button onClick={() => navigate("/dashboard/tasks")} className="flex items-center gap-1 text-sm text-gray-600 hover:text-gray-900 mb-3">
        <ArrowLeft size={14} /> Back
      </button>
      <h1 className="text-2xl font-semibold text-gray-900 mb-4">{editing ? "Edit Task" : "Add Task"}</h1>

      <form onSubmit={submit} className="bg-white border border-gray-300 rounded p-6 space-y-5">
        <div>
          <label className={labelCls}>Task Title *</label>
          <input className={inputCls} value={form.title} onChange={set("title")} maxLength={255} placeholder="Enter task title" disabled={loading} />
        </div>
        <div>
          <label className={labelCls}>Description</label>
          <textarea className={inputCls} rows={4} value={form.description} onChange={set("description")} placeholder="Enter task description" disabled={loading} />
        </div>
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-5">
          <div>
            <label className={labelCls}>Category *</label>
            <select className={inputCls} value={form.categoryId} onChange={set("categoryId")} disabled={loading}>
              {categories.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
            </select>
          </div>
          <div>
            <label className={labelCls}>Priority *</label>
            <select className={inputCls} value={form.priority} onChange={set("priority")} disabled={loading}>
              <option value="LOW">Low</option>
              <option value="MEDIUM">Medium</option>
              <option value="HIGH">High</option>
            </select>
          </div>
          <div>
            <label className={labelCls}>Assign To *</label>
            <select className={inputCls} value={form.assignedToUserId} onChange={set("assignedToUserId")} disabled={loading}>
              <option value="">Select user</option>
              {assignees.map((u) => <option key={u.id} value={u.id}>{u.name || u.email}</option>)}
            </select>
          </div>
          <div>
            <label className={labelCls}>Due Date *</label>
            <input type="date" className={inputCls} value={form.dueDate} onChange={set("dueDate")} disabled={loading} />
          </div>
        </div>
        <div className="flex justify-end gap-3 pt-3">
          <button type="button" onClick={() => navigate("/dashboard/tasks")} className="px-5 py-2 text-sm border border-gray-300 rounded hover:bg-gray-50">Cancel</button>
          <button type="submit" disabled={saving || loading} className="px-5 py-2 text-sm bg-[var(--color-primary)] text-white rounded hover:bg-[var(--color-primary-hover)] disabled:opacity-60">
            {saving ? "Saving..." : editing ? "Save Task" : "Create Task"}
          </button>
        </div>
      </form>
    </div>
  );
}
