import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import { getBillingInfo } from "@/modules/settings/api/settingsApi";
import { getPlanStatus } from "@/platform/subscription/planApi";
import { PLAN_LABEL, money } from "@/platform/subscription/plans";
import Button from "@/components/ui/Button";

const BillingTab = () => {
  const navigate = useNavigate();
  const [billing, setBilling] = useState(null);
  const [status, setStatus]   = useState(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    Promise.all([
      getBillingInfo().catch(() => null),
      getPlanStatus().then((r) => r.data?.data ?? r.data).catch(() => null),
    ])
      .then(([b, s]) => { setBilling(b); setStatus(s); })
      .finally(() => setLoading(false));
  }, []);

  const plan = billing?.plan ?? "FREE";
  const isPaid = plan !== "FREE";

  const rows = billing ? [
    { label: "Current Plan",   value: billing.planName === "Demo" ? "Demo" : (PLAN_LABEL[plan] ?? plan) },
    { label: "Unit Limit",     value: billing.unitLimit },
    { label: "Units Used",     value: billing.unitsUsed ?? 0 },
    ...(isPaid && status ? [{ label: "Monthly Charge", value: money(Math.round(status.monthlyChargeDollars * 100)) }] : []),
    ...(isPaid ? [{ label: status?.onTrial ? "Free Trial Ends / First Charge" : "Next Billing Date", value: billing.nextBillingDate ?? "-" }] : []),
  ] : [];

  return (
    <div>
      <div className="w-full border border-gray-300 rounded-xl bg-white shadow-sm overflow-x-auto mb-4">
        <table className="w-full table-auto border-collapse">
          <thead style={{ backgroundColor: "#a9c3f7" }}>
            <tr>
              <th className="border-r border-gray-300 p-4 text-xs font-bold uppercase text-gray-800 text-left">
                Subscription Details
              </th>
              <th className="p-4 text-xs font-bold uppercase text-gray-800 text-right" />
            </tr>
          </thead>
          <tbody className="divide-y divide-gray-200">
            {loading ? (
              <tr><td colSpan={2} className="p-10 text-center text-gray-400">Loading...</td></tr>
            ) : billing === null ? (
              <tr><td colSpan={2} className="p-10 text-center text-gray-500">No subscription data found.</td></tr>
            ) : (
              rows.map((row) => (
                <tr key={row.label} className="hover:bg-gray-50 transition-colors">
                  <td className="border-r border-gray-300 p-4 text-sm text-gray-600">{row.label}</td>
                  <td className="p-4 text-sm font-medium text-gray-900 text-right">{row.value}</td>
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>

      {!loading && billing && (
        <div className="flex justify-end gap-3">
          <Button variant="outline" onClick={() => navigate("/book-demo")}>
            Book a Demo
          </Button>
          <Button variant="primary" onClick={() => navigate("/plan-selection")}>
            {isPaid ? "Change plan / units" : "Upgrade or add units"}
          </Button>
        </div>
      )}
    </div>
  );
};

export default BillingTab;
