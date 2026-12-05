import { useState, useEffect } from "react";
import { getOverview } from "../api/accountingApi";
import { toast } from "react-toastify";
import StatCard from "@/components/ui/StatCard";

const formatCurrency = (amount) => {
  const v = Number(amount || 0);
  return `${v < 0 ? "-" : ""}${new Intl.NumberFormat("en-US", {
    style: "currency",
    currency: "USD",
    minimumFractionDigits: 2,
  }).format(Math.abs(v))}`;
};

export default function OverviewTab() {
  const [stats, setStats] = useState(null);
  const [loading, setLoading] = useState(true);
  const [basis, setBasis] = useState("ACCRUAL");

  useEffect(() => {
    const fetchOverviewData = async () => {
      try {
        setLoading(true);
        const res = await getOverview({ basis });
        setStats(res.data.data);
      } catch (err) {
        console.error("Failed to fetch accounting overview:", err);
        toast.error("Could not load financial overview");
      } finally {
        setLoading(false);
      }
    };

    fetchOverviewData();
  }, [basis]);

  return (
    <div className="space-y-6 animate-fadeIn">
      <div className="flex items-center justify-between">
        <p className="text-sm text-gray-500">
          Revenue and expenses are totals of posted entries
          {basis === "CASH" ? " when cash actually moved (cash basis)." : " when earned or incurred (accrual basis)."}
        </p>
        <div className="inline-flex rounded-lg border border-gray-300 overflow-hidden text-sm">
          {[["ACCRUAL", "Accrual"], ["CASH", "Cash"]].map(([v, l]) => (
            <button
              key={v}
              type="button"
              onClick={() => setBasis(v)}
              className={`px-4 py-1.5 font-medium transition ${
                basis === v ? "bg-blue-900 text-white" : "bg-white text-gray-600 hover:bg-gray-50"
              }`}
            >
              {l}
            </button>
          ))}
        </div>
      </div>

      {loading ? (
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6 animate-pulse">
          {[1, 2, 3, 4, 5].map((i) => (
            <div key={i} className="h-32 bg-gray-100 rounded-xl border border-gray-200" />
          ))}
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
          <StatCard label="Total Revenue" value={formatCurrency(stats?.totalRevenue)} />
          <StatCard label="Total Expenses" value={formatCurrency(stats?.totalExpenses)} />
          <StatCard
            label="Net Income"
            value={formatCurrency(stats?.netIncome)}
            isAlert={Number(stats?.netIncome || 0) < 0}
          />
          <StatCard label="Owed by Owners (Receivables)" value={formatCurrency(stats?.receivables)} />
          <StatCard
            label="Bills to Pay (Payables)"
            value={formatCurrency(stats?.payables)}
            isAlert={Number(stats?.payables || 0) > 0}
          />
        </div>
      )}
    </div>
  );
}
