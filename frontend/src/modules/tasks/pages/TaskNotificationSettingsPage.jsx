import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import { ChevronLeft } from "lucide-react";
import { toast } from "react-toastify";
import { getNotificationSettings, saveNotificationSettings, errorMessage } from "../api/tasksApi";
import { inputCls } from "./TaskFormPage";

export default function TaskNotificationSettingsPage({ onBack }) {
  const navigate = useNavigate();
  const [groups, setGroups] = useState([]);
  const [values, setValues] = useState({});
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    getNotificationSettings()
      .then((res) => {
        setGroups(res.groups);
        const v = {};
        res.groups.forEach((g) => g.items.forEach((i) => { v[i.key] = i.channel; }));
        setValues(v);
      })
      .catch((e) => toast.error(errorMessage(e, "Could not load notification settings")))
      .finally(() => setLoading(false));
  }, []);

  const save = async () => {
    setSaving(true);
    try {
      await saveNotificationSettings(values);
      toast.success("Notification settings saved");
    } catch (e) {
      toast.error(errorMessage(e));
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="max-w-3xl">
      <button onClick={() => (onBack ? onBack() : navigate("/dashboard/tasks"))} className="flex items-center gap-1 text-sm text-gray-600 hover:text-gray-900 mb-3">
        <ChevronLeft size={14} /> {onBack ? "Back" : "Back to Tasks"}
      </button>
      <h1 className="text-2xl font-semibold text-gray-900 mb-4">Notification Settings</h1>

      <div className="bg-white border border-gray-300 rounded">
        <div className="px-6 py-4 border-b border-gray-300 bg-gray-50">
          <div className="text-sm text-gray-900">Delivery preferences</div>
          <div className="text-xs text-gray-500 mt-1">
            Choose Email, Mobile number (SMS), or None for each notification. Mobile notifications use the phone number saved on your profile.
          </div>
        </div>

        {loading && <div className="px-6 py-10 text-center text-gray-400 text-sm">Loading...</div>}

        {groups.map((g) => (
          <div key={g.name} className="px-6 py-5 border-b border-gray-200 last:border-b-0">
            <div className="text-sm text-gray-900 mb-3">{g.name}</div>
            <div className="border border-gray-200 rounded divide-y divide-gray-200">
              {g.items.map((i) => (
                <div key={i.key} className="flex items-center justify-between gap-4 px-4 py-3">
                  <div>
                    <div className="text-sm text-gray-900">{i.label}</div>
                    <div className="text-xs text-gray-500">{i.description}</div>
                  </div>
                  <div className="w-52 shrink-0">
                    <div className="text-xs text-gray-500 mb-0.5">Send to</div>
                    <select
                      className={inputCls}
                      value={values[i.key] || "NONE"}
                      onChange={(e) => setValues((v) => ({ ...v, [i.key]: e.target.value }))}
                    >
                      <option value="EMAIL">Email</option>
                      <option value="SMS">Mobile number (SMS)</option>
                      <option value="NONE">None</option>
                    </select>
                  </div>
                </div>
              ))}
            </div>
          </div>
        ))}

        {!loading && (
          <div className="px-6 py-4 border-t border-gray-300 flex justify-end bg-gray-50">
            <button onClick={save} disabled={saving} className="px-5 py-2 text-sm bg-[var(--color-primary)] text-white rounded hover:bg-[var(--color-primary-hover)] disabled:opacity-60">
              {saving ? "Saving..." : "Save Settings"}
            </button>
          </div>
        )}
      </div>
    </div>
  );
}
