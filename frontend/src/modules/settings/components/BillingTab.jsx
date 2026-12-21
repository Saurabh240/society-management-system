import { useCallback, useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import { Check, CreditCard, Download, FileText } from "lucide-react";
import { toast } from "react-toastify";
import { getBillingInfo, getBillingHistory, cancelSubscription } from "@/modules/settings/api/settingsApi";
import { getPlanStatus, getPricing } from "@/platform/subscription/planApi";
import { PLAN_FEATURES, PLAN_LABEL, DEFAULT_PRICES, money } from "@/platform/subscription/plans";
import Button from "@/components/ui/Button";
import ConfirmDialog from "@/modules/associations/components/ConfirmDialog";
import { fmtDate } from "@/shared/utils/dates";

const TAGLINE = {
  FREE: ["GET STARTED", "Core management tools for smaller communities."],
  BASIC: ["CORE OPERATIONS", "Essential accounting and association management."],
  STANDARD: ["CONNECTED COMMUNITIES", "Expanded communication and reporting tools."],
  PREMIUM: ["COMPLETE WORKFLOW", "Complete workflows and advanced platform features."],
};

const STATUS_LABEL = { paid: "Paid", open: "Open", draft: "Draft", void: "Void", uncollectible: "Uncollectible" };
const cap = (s) => (s ? s.charAt(0).toUpperCase() + s.slice(1) : "");

const BillingTab = () => {
  const navigate = useNavigate();
  const [billing, setBilling] = useState(null);
  const [status, setStatus] = useState(null);
  const [prices, setPrices] = useState(DEFAULT_PRICES);
  const [history, setHistory] = useState(null);
  const [loading, setLoading] = useState(true);
  const [selected, setSelected] = useState(null);
  const [confirmCancel, setConfirmCancel] = useState(false);
  const [busy, setBusy] = useState(false);

  const load = useCallback(async () => {
    const [b, s, p, h] = await Promise.all([
      getBillingInfo().catch(() => null),
      getPlanStatus().then((r) => r.data?.data ?? r.data).catch(() => null),
      getPricing().then((r) => r.data?.data ?? r.data).catch(() => null),
      getBillingHistory().catch(() => null),
    ]);
    setBilling(b); setStatus(s); setHistory(h);
    if (p) setPrices({ BASIC: p.basicUnitCents, STANDARD: p.standardUnitCents, PREMIUM: p.premiumUnitCents });
    setLoading(false);
  }, []);
  useEffect(() => { load(); }, [load]);

  const plan = billing?.plan ?? "FREE";
  const isPaid = plan !== "FREE";
  const priceLabel = (k) => (k === "FREE" ? "15 units included" : `${money(prices[k] ?? DEFAULT_PRICES[k])} per unit / month + taxes`);
  const planName = billing?.planName === "Demo" ? "Demo" : `${PLAN_LABEL[plan] ?? plan} Plan`;
  const card = history?.card;
  const cardText = card ? `${cap(card.brand)} ending in ${card.last4}` : "No card on file";

  const doCancel = async () => {
    setBusy(true);
    try {
      await cancelSubscription();
      toast.success("Subscription cancelled. Your account is now on the Free plan.");
      setConfirmCancel(false);
      await load();
    } catch (e) {
      toast.error(e.response?.data?.message || "Could not cancel the subscription");
    } finally {
      setBusy(false);
    }
  };

  if (loading) return <div className="text-gray-400 text-sm py-4">Loading...</div>;
  if (!billing) return <p className="text-gray-500 text-sm py-4">No subscription data found.</p>;

  const invoices = history?.invoices ?? [];
  const paidInvoices = invoices.filter((i) => i.status === "paid");

  return (
    <div className="space-y-6">
      {/* Current subscription */}
      <div className="rounded-xl text-white p-6" style={{ backgroundColor: "var(--color-primary)" }}>
        <div className="flex justify-between gap-4 flex-wrap">
          <div>
            <div className="text-[10px] tracking-widest opacity-70">CURRENT SUBSCRIPTION</div>
            <div className="flex items-center gap-3 mt-1">
              <h2 className="text-2xl font-semibold">{planName}</h2>
              <span className="text-[10px] tracking-wider border border-white/50 rounded px-2 py-0.5">ACTIVE</span>
            </div>
            <div className="text-sm opacity-80 mt-1">{isPaid ? priceLabel(plan) : "Free for up to 15 units"}</div>
          </div>
          <div className="text-right">
            <div className="text-[10px] tracking-widest opacity-70">BILLING MODEL</div>
            <div className="text-sm mt-1">{isPaid ? "Monthly usage billing" : "No billing"}</div>
          </div>
        </div>
        <div className="grid grid-cols-1 sm:grid-cols-3 border border-white/30 rounded-lg mt-5 divide-y sm:divide-y-0 sm:divide-x divide-white/30">
          <div className="p-3"><div className="text-[10px] tracking-widest opacity-70">PLAN</div><div className="text-sm mt-1">{planName}</div></div>
          <div className="p-3"><div className="text-[10px] tracking-widest opacity-70">PAYMENT</div><div className="text-sm mt-1">{isPaid ? cardText : "—"}</div></div>
          <div className="p-3">
            <div className="text-[10px] tracking-widest opacity-70">{status?.onTrial ? "FIRST CHARGE" : "RENEWAL"}</div>
            <div className="text-sm mt-1">{isPaid ? (billing.nextBillingDate ? fmtDate(billing.nextBillingDate) : "Billed monthly") : "—"}</div>
          </div>
        </div>
        <div className="text-xs opacity-80 mt-3">{billing.unitsUsed ?? 0} of {billing.unitLimit} units used</div>
      </div>

      {/* Choose your plan */}
      <div className="bg-white border border-gray-200 rounded-xl shadow-sm">
        <div className="flex justify-between items-start px-6 py-5 border-b border-gray-200">
          <div>
            <h3 className="text-base font-semibold text-gray-900">Choose your plan</h3>
            <p className="text-xs text-gray-500 mt-0.5">Compare plans and update your subscription. Changes apply immediately.</p>
          </div>
          <span className="text-xs text-gray-500">No setup fees. Cancel anytime.</span>
        </div>
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4 p-6">
          {["FREE", "BASIC", "STANDARD", "PREMIUM"].map((k) => {
            const current = k === plan;
            const sel = selected === k;
            return (
              <button type="button" key={k} onClick={() => setSelected(current ? null : k)}
                className={`text-left rounded-lg border p-5 relative transition ${
                  current ? "border-[var(--color-primary)] border-2" : sel ? "border-[var(--color-primary)]" : "border-gray-200 hover:border-gray-400"}`}>
                {current && (
                  <span className="absolute top-3 right-3 text-[10px] tracking-wider text-white rounded px-2 py-0.5"
                        style={{ backgroundColor: "var(--color-primary)" }}>CURRENT</span>
                )}
                {!current && (
                  <span className={`absolute top-4 right-4 w-4 h-4 rounded-full border ${sel ? "border-[var(--color-primary)] border-4" : "border-gray-400"}`} />
                )}
                <div className="text-[10px] tracking-widest text-gray-500">{TAGLINE[k][0]}</div>
                <div className="text-lg font-semibold text-gray-900 mt-1">{PLAN_LABEL[k]} Plan</div>
                <div className="text-sm text-gray-900 mt-3">{priceLabel(k)}</div>
                <div className="text-xs text-gray-500 mt-1">{TAGLINE[k][1]}</div>
                <ul className="mt-3 space-y-1.5">
                  {PLAN_FEATURES[k].map((f) => (
                    <li key={f} className="flex items-start gap-2 text-xs text-gray-700"><Check size={13} className="mt-0.5 shrink-0" />{f}</li>
                  ))}
                </ul>
              </button>
            );
          })}
        </div>
        <div className="flex items-center justify-between gap-4 px-6 py-4 border-t border-gray-200 bg-gray-50 rounded-b-xl">
          <div>
            <div className="text-sm font-medium text-gray-900">{PLAN_LABEL[selected || plan]} Plan</div>
            <div className="text-xs text-gray-500">{priceLabel(selected || plan)}</div>
          </div>
          {selected && selected !== plan ? (
            <Button variant="primary" onClick={() => navigate("/plan-selection")}>Change plan</Button>
          ) : (
            <Button variant="outline" disabled>Current plan</Button>
          )}
        </div>
      </div>

      {/* Payment method + controls */}
      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        <div className="bg-white border border-gray-200 rounded-xl p-5">
          <h3 className="flex items-center gap-2 text-sm font-semibold text-gray-900"><CreditCard size={16} />Payment method</h3>
          <div className="text-sm text-gray-900 mt-3">{cardText}</div>
          <div className="text-xs text-gray-500 mt-1">Used for monthly subscription charges.</div>
        </div>
        <div className="bg-white border border-gray-200 rounded-xl p-5">
          <h3 className="text-sm font-semibold text-gray-900">Subscription controls</h3>
          <p className="text-xs text-gray-500 mt-2">You can switch plans at any time. Upgrades are available immediately and your selected plan is saved to this tenant account.</p>
          {history?.cancellable && (
            <button type="button" onClick={() => setConfirmCancel(true)} className="text-xs text-red-600 underline mt-3">Cancel subscription</button>
          )}
        </div>
      </div>

      {/* Invoice history */}
      <div className="bg-white border border-gray-200 rounded-xl shadow-sm overflow-hidden">
        <div className="flex justify-between items-start px-6 py-5 border-b border-gray-200">
          <div>
            <h3 className="flex items-center gap-2 text-base font-semibold text-gray-900"><FileText size={16} />Billing &amp; invoice history</h3>
            <p className="text-xs text-gray-500 mt-0.5">Review monthly subscription charges and download invoice copies.</p>
          </div>
          <span className="text-xs text-gray-500">{invoices.length} invoice{invoices.length === 1 ? "" : "s"}</span>
        </div>
        <div className="overflow-x-auto">
          <table className="w-full text-sm">
            <thead className="bg-gray-50 text-xs text-gray-600">
              <tr>{["Invoice", "Billing period", "Issued", "Units", "Amount", "Status", ""].map((h) => <th key={h} className="text-left px-4 py-3 font-medium">{h}</th>)}</tr>
            </thead>
            <tbody className="divide-y divide-gray-100">
              {invoices.length === 0 ? (
                <tr><td colSpan={7} className="px-4 py-8 text-center text-gray-500">No invoices yet.</td></tr>
              ) : invoices.map((i) => (
                <tr key={i.number}>
                  <td className="px-4 py-3">{i.number}</td>
                  <td className="px-4 py-3">{i.periodStart ? `${fmtDate(i.periodStart)} – ${fmtDate(i.periodEnd)}` : "—"}</td>
                  <td className="px-4 py-3">{fmtDate(i.issued)}</td>
                  <td className="px-4 py-3">{i.units ?? "—"}</td>
                  <td className="px-4 py-3">${Number(i.amount).toFixed(2)}</td>
                  <td className="px-4 py-3"><span className="text-xs border border-gray-300 rounded px-2 py-0.5">{STATUS_LABEL[i.status] || cap(i.status)}</span></td>
                  <td className="px-4 py-3 text-right">
                    {i.pdfUrl && <a href={i.pdfUrl} target="_blank" rel="noreferrer" className="inline-flex items-center gap-1 text-xs text-gray-700 hover:underline"><Download size={13} />PDF</a>}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      {/* Payment history */}
      <div className="bg-white border border-gray-200 rounded-xl shadow-sm overflow-hidden">
        <div className="flex justify-between items-start px-6 py-5 border-b border-gray-200">
          <div>
            <h3 className="flex items-center gap-2 text-base font-semibold text-gray-900"><FileText size={16} />Payment history</h3>
            <p className="text-xs text-gray-500 mt-0.5">Track completed subscription payments and their invoice references.</p>
          </div>
          <span className="text-sm font-medium text-gray-900">${Number(history?.totalPaid ?? 0).toFixed(2)} paid</span>
        </div>
        <div className="overflow-x-auto">
          <table className="w-full text-sm">
            <thead className="bg-gray-50 text-xs text-gray-600">
              <tr>{["Payment", "Date", "Invoice", "Method", "Amount", "Status"].map((h) => <th key={h} className="text-left px-4 py-3 font-medium">{h}</th>)}</tr>
            </thead>
            <tbody className="divide-y divide-gray-100">
              {paidInvoices.length === 0 ? (
                <tr><td colSpan={6} className="px-4 py-8 text-center text-gray-500">No payments yet.</td></tr>
              ) : paidInvoices.map((i) => (
                <tr key={i.number}>
                  <td className="px-4 py-3">{String(i.paymentRef || "").slice(-10)}</td>
                  <td className="px-4 py-3">{fmtDate(i.paidAt || i.issued)}</td>
                  <td className="px-4 py-3">{i.number}</td>
                  <td className="px-4 py-3">{cardText}</td>
                  <td className="px-4 py-3">${Number(i.amount).toFixed(2)}</td>
                  <td className="px-4 py-3"><span className="text-xs border border-gray-300 rounded px-2 py-0.5">Succeeded</span></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      {confirmCancel && (
        <ConfirmDialog title="Cancel subscription"
          message="Cancel your paid subscription? Your account returns to the Free plan (15 units, no communication or task modules)."
          confirmLabel="Cancel subscription" danger busy={busy}
          onCancel={() => setConfirmCancel(false)} onConfirm={doCancel} />
      )}
    </div>
  );
};

export default BillingTab;
