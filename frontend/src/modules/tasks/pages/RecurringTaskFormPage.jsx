import { useCallback, useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import { ArrowLeft } from "lucide-react";
import { toast } from "react-toastify";
import {
  createRecurringTask, getRecurringTasks, stopRecurringTask, getCategories, getAssignees,
  errorMessage, todayISO, fmtDate,
} from "../api/tasksApi";
import { inputCls, labelCls } from "./TaskFormPage";

const DAYS = ["MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY"];
const cap = (s) => s.charAt(0) + s.slice(1).toLowerCase();

const scheduleText = (r) =>
  r.frequency === "DAILY" ? "Daily"
    : r.frequency === "WEEKLY" ? `Weekly on ${cap(r.dayOfWeek)}`
    : r.frequency === "QUARTERLY" ? "Quarterly"
    : r.frequency === "ANNUALLY" ? "Annually"
    : `Monthly on day ${r.dayOfMonth}`;

export default function RecurringTaskFormPage() {
  const navigate = useNavigate();
  const [categories, setCategories] = useState([]);
  const [assignees, setAssignees] = useState([]);
  const [existing, setExisting] = useState([]);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [form, setForm] = useState({
    title: "", description: "", categoryId: "", priority: "MEDIUM", assignedToUserId: "",
    startDate: "", frequency: "WEEKLY", dayOfWeek: "MONDAY", dayOfMonth: "1",
  });
  const set = (k) => (e) => setForm((f) => ({ ...f, [k]: e.target.value }));

  const loadExisting = useCallback(async () => {
    try { setExisting(await getRecurringTasks()); } catch { /* list is optional */ }
  }, []);

  useEffect(() => {
    (async () => {
      try {
        const [cats, users] = await Promise.all([getCategories(), getAssignees()]);
        setCategories(cats);
        setAssignees(users);
        if (cats.length) setForm((f) => ({ ...f, categoryId: String(cats[0].id) }));
      } catch (e) {
        toast.error(errorMessage(e, "Could not load the form"));
      } finally {
        setLoading(false);
      }
      loadExisting();
    })();
  }, [loadExisting]);

  const submit = async (e) => {
    e.preventDefault();
    if (!form.title.trim()) return toast.error("Task title is required");
    if (!form.assignedToUserId) return toast.error("Choose who the task is assigned to");
    if (!form.startDate) return toast.error("Start date is required");
    if (form.startDate < todayISO()) return toast.error("The start date cannot be in the past");
    const dom = parseInt(form.dayOfMonth, 10);
    if (form.frequency === "MONTHLY" && !(dom >= 1 && dom <= 31)) return toast.error("Day of month must be 1-31");

    setSaving(true);
    try {
      await createRecurringTask({
        title: form.title.trim(),
        description: form.description.trim() || null,
        categoryId: Number(form.categoryId),
        priority: form.priority,
        assignedToUserId: Number(form.assignedToUserId),
        startDate: form.startDate,
        frequency: form.frequency,
        dayOfWeek: form.frequency === "WEEKLY" ? form.dayOfWeek : null,
        dayOfMonth: form.frequency === "MONTHLY" ? dom : null,
      });
      toast.success("Recurring task created");
      navigate("/dashboard/tasks");
    } catch (err) {
      toast.error(errorMessage(err));
    } finally {
      setSaving(false);
    }
  };

  const stop = async (r) => {
    try {
      await stopRecurringTask(r.id);
      toast.success("Recurring task stopped");
      loadExisting();
    } catch (e) {
      toast.error(errorMessage(e));
    }
  };

  return (
    <div className="max-w-3xl">
      <button onClick={() => navigate("/dashboard/tasks")} className="flex items-center gap-1 text-sm text-gray-600 hover:text-gray-900 mb-3">
        <ArrowLeft size={14} /> Back
      </button>
      <h1 className="text-2xl font-semibold text-gray-900 mb-4">Add Recurring Task</h1>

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
            <label className={labelCls}>Start Date *</label>
            <input type="date" min={todayISO()} className={inputCls} value={form.startDate} onChange={set("startDate")} disabled={loading} />
          </div>
        </div>

        <div className="border-t border-gray-200 pt-5">
          <div className="text-sm text-gray-800 mb-3">Recurrence Settings</div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-5">
            <div>
              <label className={labelCls}>Frequency *</label>
              <select className={inputCls} value={form.frequency} onChange={set("frequency")}>
                <option value="DAILY">Daily</option>
                <option value="WEEKLY">Weekly</option>
                <option value="MONTHLY">Monthly</option>
                <option value="QUARTERLY">Quarterly</option>
                <option value="ANNUALLY">Annually</option>
              </select>
            </div>
            {form.frequency === "WEEKLY" && (
              <div>
                <label className={labelCls}>Day of Week *</label>
                <select className={inputCls} value={form.dayOfWeek} onChange={set("dayOfWeek")}>
                  {DAYS.map((d) => <option key={d} value={d}>{cap(d)}</option>)}
                </select>
              </div>
            )}
            {form.frequency === "MONTHLY" && (
              <div>
                <label className={labelCls}>Day of Month *</label>
                <input type="number" min={1} max={31} className={inputCls} value={form.dayOfMonth} onChange={set("dayOfMonth")} />
                <p className="text-xs text-gray-500 mt-1">Shorter months use their last day.</p>
              </div>
            )}
          </div>
          <p className="text-xs text-gray-500 mt-3">A task is created automatically on each date, with that date as its due date.</p>
        </div>

        <div className="flex justify-end gap-3 pt-3">
          <button type="button" onClick={() => navigate("/dashboard/tasks")} className="px-5 py-2 text-sm border border-gray-300 rounded hover:bg-gray-50">Cancel</button>
          <button type="submit" disabled={saving || loading} className="px-5 py-2 text-sm bg-[var(--color-primary)] text-white rounded hover:bg-[var(--color-primary-hover)] disabled:opacity-60">
            {saving ? "Saving..." : "Create Recurring Task"}
          </button>
        </div>
      </form>

      {existing.length > 0 && (
        <div className="mt-8">
          <h2 className="text-base font-semibold text-gray-900 mb-2">Active recurring tasks</h2>
          <div className="bg-white border border-gray-300 rounded divide-y divide-gray-200">
            {existing.map((r) => (
              <div key={r.id} className="flex items-center justify-between gap-3 px-4 py-3">
                <div>
                  <div className="text-sm text-gray-900">{r.title}</div>
                  <div className="text-xs text-gray-500">
                    {scheduleText(r)} · {r.categoryName} · {r.assignedToName} · next {fmtDate(r.nextRunDate)}
                  </div>
                </div>
                <button onClick={() => stop(r)} className="text-sm text-red-600 hover:underline whitespace-nowrap">Stop</button>
              </div>
            ))}
          </div>
        </div>
      )}
    </div>
  );
}
