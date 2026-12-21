import { useEffect, useState } from "react";
import { useParams, useNavigate } from "react-router-dom";
import { ChevronLeft } from "lucide-react";
import { getUnitById } from "../unitApi";
import RecurringSection from "../components/RecurringSection";

export default function UnitRecurringTransactionsPage() {
  const { associationId, unitId } = useParams();
  const navigate = useNavigate();
  const [unit, setUnit] = useState(null);

  useEffect(() => {
    getUnitById(unitId).then((r) => setUnit(r.data?.data || r.data)).catch(() => {});
  }, [unitId]);

  const base = `/dashboard/associations/${associationId}/units/${unitId}`;
  const btn = "px-4 py-2 rounded-md text-sm font-semibold border border-gray-300 bg-white hover:bg-gray-50";

  return (
    <div className="p-6 max-w-7xl mx-auto text-gray-800">
      <button onClick={() => navigate(base)} className="flex items-center gap-1 text-sm text-gray-500 hover:text-gray-800 mb-3">
        <ChevronLeft size={16} /> Back to unit{unit ? ` ${unit.unitNumber}` : ""}
      </button>

      <div className="flex flex-wrap items-end justify-between gap-4 mb-5">
        <div>
          <h1 className="text-2xl font-bold">Recurring transactions</h1>
          <p className="text-sm text-gray-500 mt-1">
            {unit ? `Unit ${unit.unitNumber} · ` : ""}Charges, payments and credits that post automatically on a schedule.
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          <button onClick={() => navigate(`${base}/recurring/new?type=CHARGE`)} className="px-4 py-2 rounded-md text-sm font-semibold text-white hover:opacity-90" style={{ backgroundColor: "var(--color-primary)" }}>
            Add recurring charge
          </button>
          <button onClick={() => navigate(`${base}/recurring/new?type=PAYMENT`)} className={btn}>Add recurring payment</button>
          <button onClick={() => navigate(`${base}/recurring/new?type=CREDIT`)} className={btn}>Add recurring credit</button>
        </div>
      </div>

      <RecurringSection associationId={associationId} unitId={unitId} title="Scheduled transactions" subtitle="Everything set to post automatically for this unit." />
    </div>
  );
}
