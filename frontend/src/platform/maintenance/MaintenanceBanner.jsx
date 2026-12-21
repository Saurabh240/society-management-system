import { useEffect, useState } from "react";
import { Wrench, X } from "lucide-react";
import httpClient from "@/api/httpClient";

const when = (iso) =>
  new Date(iso).toLocaleString([], { weekday: "short", month: "short", day: "numeric", hour: "numeric", minute: "2-digit" });

const dismissedIds = () => {
  try { return JSON.parse(sessionStorage.getItem("dismissedMaintenance") || "[]"); } catch { return []; }
};

/** Scheduled-maintenance notices posted by the platform admin. */
export default function MaintenanceBanner() {
  const [notices, setNotices] = useState([]);
  const [dismissed, setDismissed] = useState(dismissedIds);

  useEffect(() => {
    let off = false;
    const load = () =>
      httpClient.get("/api/v1/maintenance/active")
        .then((res) => { if (!off) setNotices(res.data?.data ?? res.data ?? []); })
        .catch(() => {});
    load();
    const t = setInterval(load, 5 * 60 * 1000);
    return () => { off = true; clearInterval(t); };
  }, []);

  const dismiss = (id) => {
    const next = [...dismissed, id];
    setDismissed(next);
    try { sessionStorage.setItem("dismissedMaintenance", JSON.stringify(next)); } catch { /* ignore */ }
  };

  const visible = (Array.isArray(notices) ? notices : []).filter((n) => !dismissed.includes(n.id));
  if (visible.length === 0) return null;

  return (
    <div>
      {visible.map((n) => (
        <div key={n.id} className="flex items-start gap-3 bg-amber-50 border-b border-amber-200 text-amber-900 px-4 md:px-6 py-3 text-sm">
          <Wrench size={16} className="mt-0.5 shrink-0" />
          <div className="flex-1 min-w-0">
            <span className="font-semibold">{n.title}</span>
            <span className="ml-2">{n.message}</span>
            <div className="text-xs mt-0.5">{when(n.windowStart)} – {when(n.windowEnd)}</div>
          </div>
          <button type="button" aria-label="Dismiss" onClick={() => dismiss(n.id)} className="text-amber-700 hover:text-amber-900">
            <X size={16} />
          </button>
        </div>
      ))}
    </div>
  );
}
