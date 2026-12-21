import { useEffect, useRef, useState } from "react";
import { useNavigate } from "react-router-dom";
import { Search, X, Building2, Home, User, Truck, Receipt, CheckSquare } from "lucide-react";
import httpClient from "@/api/httpClient";

const ICONS = {
  association: Building2, unit: Home, owner: User, vendor: Truck, bill: Receipt, task: CheckSquare,
};
const TAGS = {
  association: "Association", unit: "Unit", owner: "Owner", vendor: "Vendor", bill: "Bill", task: "Task",
};

const pathFor = (h) => {
  switch (h.type) {
    case "association": return `/dashboard/associations/${h.id}`;
    case "unit": return `/dashboard/associations/${h.associationId}/units/${h.id}`;
    case "owner": return `/dashboard/associations/accounts/${h.id}`;
    case "vendor": return `/dashboard/maintenance/view/${h.id}`;
    case "bill": return `/dashboard/accounting/bills/view/${h.id}`;
    case "task": return `/dashboard/tasks/edit/${h.id}`;
    default: return null;
  }
};

/** Header search across associations, units, owners, vendors, bills and tasks. */
export default function GlobalSearch() {
  const navigate = useNavigate();
  const boxRef = useRef(null);
  const [q, setQ] = useState("");
  const [open, setOpen] = useState(false);
  const [loading, setLoading] = useState(false);
  const [result, setResult] = useState(null);

  useEffect(() => {
    const term = q.trim();
    if (term.length < 2) return undefined;
    let off = false;
    const t = setTimeout(() => {
      setLoading(true);
      httpClient.get("/api/v1/search", { params: { q: term } })
        .then((res) => { if (!off) setResult(res.data?.data ?? res.data); })
        .catch(() => { if (!off) setResult({ total: 0, groups: [] }); })
        .finally(() => { if (!off) setLoading(false); });
    }, 300);
    return () => { off = true; clearTimeout(t); };
  }, [q]);

  useEffect(() => {
    const onDown = (e) => boxRef.current && !boxRef.current.contains(e.target) && setOpen(false);
    document.addEventListener("mousedown", onDown);
    return () => document.removeEventListener("mousedown", onDown);
  }, []);

  const go = (h) => {
    const p = pathFor(h);
    if (!p) return;
    setOpen(false);
    setQ("");
    setResult(null);
    navigate(p);
  };

  const onKeyDown = (e) => {
    if (e.key === "Escape") setOpen(false);
    if (e.key === "Enter") {
      const first = result?.groups?.[0]?.hits?.[0];
      if (first) go(first);
    }
  };

  const showPanel = open && q.trim().length >= 2;

  return (
    <div ref={boxRef} className="relative w-full max-w-xl">
      <div className="flex items-center gap-2 border border-gray-300 rounded-md bg-white px-3 py-2 focus-within:ring-2 focus-within:ring-[var(--color-primary)]">
        <Search size={16} className="text-gray-400 shrink-0" />
        <input
          value={q}
          onChange={(e) => { setQ(e.target.value); setOpen(true); }}
          onFocus={() => setOpen(true)}
          onKeyDown={onKeyDown}
          placeholder="Search units, owners, bills, or vendors..."
          className="flex-1 min-w-0 text-sm outline-none bg-transparent placeholder:text-gray-400"
        />
        {q && (
          <button type="button" aria-label="Clear search" onClick={() => { setQ(""); setResult(null); }}
                  className="text-gray-400 hover:text-gray-600"><X size={16} /></button>
        )}
      </div>

      {showPanel && (
        <div className="absolute left-0 right-0 top-full mt-1 bg-white border border-gray-200 rounded-md shadow-lg z-50 max-h-[70vh] overflow-y-auto">
          <div className="flex items-center justify-between px-4 py-2 text-xs tracking-wider text-gray-500 border-b border-gray-200">
            <span>GLOBAL SEARCH</span>
            <span>{loading ? "Searching…" : `${result?.total ?? 0} result${result?.total === 1 ? "" : "s"}`}</span>
          </div>

          {!loading && result && result.total === 0 && (
            <div className="px-4 py-6 text-sm text-gray-500 text-center">No results for “{q.trim()}”.</div>
          )}

          {result?.groups?.map((g) => (
            <div key={g.key}>
              <div className="px-4 py-2 text-xs tracking-wider text-gray-500 bg-gray-50 uppercase">{g.label}</div>
              {g.hits.map((h) => {
                const Icon = ICONS[h.type] || Search;
                return (
                  <button key={`${h.type}-${h.id}`} type="button" onClick={() => go(h)}
                          className="w-full flex items-start gap-3 px-4 py-3 text-left hover:bg-gray-50 border-b border-gray-100 last:border-b-0">
                    <span className="mt-0.5 w-9 h-9 shrink-0 rounded-md border border-gray-200 flex items-center justify-center text-gray-600">
                      <Icon size={16} />
                    </span>
                    <span className="flex-1 min-w-0">
                      <span className="block text-sm font-medium text-gray-900 truncate">{h.title}</span>
                      {h.subtitle && <span className="block text-xs text-gray-600 truncate">{h.subtitle}</span>}
                      {h.detail && <span className="block text-xs text-gray-500 truncate">{h.detail}</span>}
                    </span>
                    <span className="text-xs text-gray-500 shrink-0">{TAGS[h.type]}</span>
                  </button>
                );
              })}
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
