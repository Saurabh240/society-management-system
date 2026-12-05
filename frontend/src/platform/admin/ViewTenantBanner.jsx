import { useNavigate } from "react-router-dom";
import { ArrowLeft, ChevronLeft, ChevronRight } from "lucide-react";
import { clearViewTenant, setViewTenant, useViewTenant } from "./viewTenant";

/** "Viewing <tenant> - Read-Only Access for Support" bar with Previous / Next / Back to Tenants. */
export default function ViewTenantBanner() {
  const navigate = useNavigate();
  const view = useViewTenant();
  if (!view) return null;

  const list = view.list?.length ? view.list : [{ id: view.id, name: view.name }];
  const index = Math.max(0, list.findIndex((t) => t.id === view.id));

  const go = (target) => {
    if (!target) return;
    setViewTenant({ ...view, id: target.id, name: target.name });
    navigate("/dashboard");
  };

  const back = () => {
    clearViewTenant();
    navigate("/dashboard/tenants");
  };

  const btn =
    "inline-flex items-center gap-1.5 px-4 py-2 text-xs border border-neutral-300 rounded-sm bg-white text-neutral-900 " +
    "hover:bg-neutral-100 disabled:text-neutral-400 disabled:hover:bg-white disabled:cursor-not-allowed";

  return (
    <div className="bg-blue-50 border-b border-blue-200 px-4 py-3 flex items-center justify-between gap-3 flex-wrap">
      <p className="text-xs text-blue-700">Viewing {view.name} - Read-Only Access for Support</p>
      <div className="flex items-center gap-3">
        <button type="button" className={btn} disabled={index <= 0} onClick={() => go(list[index - 1])}>
          <ChevronLeft size={13} /> Previous
        </button>
        <span className="text-[11px] text-blue-700">{index + 1} of {list.length}</span>
        <button type="button" className={btn} disabled={index >= list.length - 1} onClick={() => go(list[index + 1])}>
          Next <ChevronRight size={13} />
        </button>
        <button type="button" className={btn} onClick={back}>
          <ArrowLeft size={13} /> Back to Tenants
        </button>
      </div>
    </div>
  );
}
