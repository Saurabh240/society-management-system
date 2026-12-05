import { useCallback, useEffect, useRef, useState } from "react";
import { useNavigate } from "react-router-dom";
import { Circle, CheckCircle2, Clock, MoreVertical, Plus } from "lucide-react";
import { toast } from "react-toastify";
import { getTasks, setTaskStatus, deleteTask, errorMessage, fmtDate } from "../api/tasksApi";

const STATUS_LABEL = { PENDING: "Pending", IN_PROGRESS: "In Progress", COMPLETED: "Completed" };
const PRIORITY_STYLE = {
  HIGH: "bg-red-50 text-red-700 border-red-200",
  MEDIUM: "bg-yellow-50 text-yellow-700 border-yellow-300",
  LOW: "bg-green-50 text-green-700 border-green-200",
};
const PRIORITY_LABEL = { HIGH: "High", MEDIUM: "Medium", LOW: "Low" };

const StatusIcon = ({ status }) => {
  if (status === "COMPLETED") return <CheckCircle2 size={20} className="text-green-500" />;
  if (status === "IN_PROGRESS") return <Clock size={20} className="text-blue-500" />;
  return <Circle size={20} className="text-gray-400" />;
};

const SHORTCUTS = [
  { title: "Add Recurring Task", sub: "Create tasks that repeat automatically", to: "/dashboard/tasks/recurring/add" },
  { title: "Manage Categories", sub: "Organize tasks by category", to: "/dashboard/tasks/categories" },
  { title: "Notification Settings", sub: "Configure task and activity alerts", to: "/dashboard/tasks/notifications" },
];

export default function TasksPage() {
  const navigate = useNavigate();
  const [tasks, setTasks] = useState([]);
  const [loading, setLoading] = useState(true);
  const [menuId, setMenuId] = useState(null);
  const [toDelete, setToDelete] = useState(null);
  const [busy, setBusy] = useState(false);
  const menuRef = useRef(null);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      setTasks(await getTasks());
    } catch (e) {
      toast.error(errorMessage(e, "Could not load tasks"));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => { load(); }, [load]);

  useEffect(() => {
    const onDoc = (e) => { if (menuRef.current && !menuRef.current.contains(e.target)) setMenuId(null); };
    document.addEventListener("mousedown", onDoc);
    return () => document.removeEventListener("mousedown", onDoc);
  }, []);

  const changeStatus = async (task, status) => {
    setMenuId(null);
    try {
      const updated = await setTaskStatus(task.id, status);
      setTasks((list) => list.map((t) => (t.id === task.id ? updated : t)));
    } catch (e) {
      toast.error(errorMessage(e));
    }
  };

  const confirmDelete = async () => {
    setBusy(true);
    try {
      await deleteTask(toDelete.id);
      setTasks((list) => list.filter((t) => t.id !== toDelete.id));
      toast.success("Task deleted");
      setToDelete(null);
    } catch (e) {
      toast.error(errorMessage(e));
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="max-w-5xl">
      <div className="flex items-center justify-between mb-5">
        <h1 className="text-2xl font-semibold text-gray-900">Tasks</h1>
        <button
          onClick={() => navigate("/dashboard/tasks/add")}
          className="flex items-center gap-1 bg-gray-900 text-white text-sm px-4 py-2 rounded hover:bg-gray-700"
        >
          <Plus size={14} /> Add Task
        </button>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-3 gap-4 mb-6">
        {SHORTCUTS.map((s) => (
          <button
            key={s.title}
            onClick={() => navigate(s.to)}
            className="text-left bg-white border border-gray-300 rounded px-4 py-4 hover:bg-gray-50"
          >
            <div className="text-sm font-medium text-gray-900">{s.title}</div>
            <div className="text-xs text-gray-500 mt-1">{s.sub}</div>
          </button>
        ))}
      </div>

      <div className="bg-white border border-gray-300 rounded overflow-x-auto">
        <table className="w-full text-sm">
          <thead className="bg-gray-100 border-b border-gray-300">
            <tr className="text-left text-xs font-medium text-gray-600">
              <th className="px-4 py-3 w-16">Status</th>
              <th className="px-4 py-3">Task</th>
              <th className="px-4 py-3">Category</th>
              <th className="px-4 py-3">Assigned To</th>
              <th className="px-4 py-3 whitespace-nowrap">Due Date</th>
              <th className="px-4 py-3">Priority</th>
              <th className="px-4 py-3 text-center">Actions</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-gray-200">
            {loading && (
              <tr><td colSpan={7} className="px-4 py-10 text-center text-gray-400">Loading...</td></tr>
            )}
            {!loading && tasks.length === 0 && (
              <tr><td colSpan={7} className="px-4 py-10 text-center text-gray-500">
                No tasks yet. Use "Add Task" to create the first one.
              </td></tr>
            )}
            {tasks.map((t) => (
              <tr key={t.id} className="hover:bg-gray-50">
                <td className="px-4 py-4"><StatusIcon status={t.status} /></td>
                <td className="px-4 py-4">
                  <div className={`text-gray-900 ${t.status === "COMPLETED" ? "line-through text-gray-400" : ""}`}>
                    {t.title}
                    {t.recurring && <span className="ml-2 text-[10px] uppercase text-gray-400 border border-gray-300 rounded px-1">recurring</span>}
                  </div>
                  <div className="text-xs text-gray-500">{STATUS_LABEL[t.status]}</div>
                </td>
                <td className="px-4 py-4 text-gray-700">{t.categoryName}</td>
                <td className="px-4 py-4 text-gray-700">{t.assignedToName}</td>
                <td className={`px-4 py-4 whitespace-nowrap ${t.overdue ? "text-red-600 font-medium" : "text-gray-700"}`}>
                  {fmtDate(t.dueDate)}
                </td>
                <td className="px-4 py-4">
                  <span className={`inline-block text-xs px-2 py-0.5 border rounded ${PRIORITY_STYLE[t.priority]}`}>
                    {PRIORITY_LABEL[t.priority]}
                  </span>
                </td>
                <td className="px-4 py-4 text-center relative">
                  <div ref={menuId === t.id ? menuRef : null} className="inline-block">
                    <button
                      onClick={() => setMenuId(menuId === t.id ? null : t.id)}
                      className="p-1 rounded hover:bg-gray-100 text-gray-500"
                      aria-label="Actions"
                    >
                      <MoreVertical size={16} />
                    </button>
                    {menuId === t.id && (
                      <div className="absolute right-6 top-10 z-20 w-48 bg-white border border-gray-200 rounded shadow-lg py-1 text-left">
                        {t.status !== "IN_PROGRESS" && (
                          <button onClick={() => changeStatus(t, "IN_PROGRESS")} className="w-full text-left px-4 py-2 text-sm hover:bg-gray-50">Mark as in progress</button>
                        )}
                        {t.status !== "COMPLETED" && (
                          <button onClick={() => changeStatus(t, "COMPLETED")} className="w-full text-left px-4 py-2 text-sm hover:bg-gray-50">Mark as completed</button>
                        )}
                        {t.status !== "PENDING" && (
                          <button onClick={() => changeStatus(t, "PENDING")} className="w-full text-left px-4 py-2 text-sm hover:bg-gray-50">Reopen (pending)</button>
                        )}
                        <button onClick={() => { setMenuId(null); navigate(`/dashboard/tasks/edit/${t.id}`); }} className="w-full text-left px-4 py-2 text-sm hover:bg-gray-50">Edit</button>
                        <button onClick={() => { setMenuId(null); setToDelete(t); }} className="w-full text-left px-4 py-2 text-sm text-red-600 hover:bg-gray-50">Delete</button>
                      </div>
                    )}
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {toDelete && (
        <div className="fixed inset-0 z-50 bg-black/40 flex items-center justify-center p-4" onClick={() => !busy && setToDelete(null)}>
          <div className="bg-white rounded-lg shadow-xl w-full max-w-sm p-6" onClick={(e) => e.stopPropagation()}>
            <h2 className="text-lg font-semibold mb-2">Delete this task?</h2>
            <p className="text-sm text-gray-600 mb-5">"{toDelete.title}" will be removed permanently.</p>
            <div className="flex justify-end gap-3">
              <button onClick={() => setToDelete(null)} disabled={busy} className="px-4 py-2 text-sm border border-gray-300 rounded hover:bg-gray-50">Cancel</button>
              <button onClick={confirmDelete} disabled={busy} className="px-4 py-2 text-sm bg-red-600 text-white rounded hover:bg-red-700 disabled:opacity-60">
                {busy ? "Deleting..." : "Delete"}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
