import { useEffect, useState } from "react";
import { useNavigate, useSearchParams } from "react-router-dom";
import { CheckCircle } from "lucide-react";
import { toast } from "react-toastify";
import { selectPlan, getPricing, getPlanStatus, startCheckout, confirmCheckout } from "./planApi";
import { PLAN_FEATURES, PLAN_LABEL, DEFAULT_PRICES, TRIAL_DAYS, money } from "./plans";

const PAID = ["BASIC", "STANDARD", "PREMIUM"];

export default function PlanSelectionPage() {
  const navigate = useNavigate();
  const [params] = useSearchParams();

  const [pricing, setPricing] = useState(null);
  const [status, setStatus]   = useState(null);
  const [units, setUnits]     = useState({ BASIC: 20, STANDARD: 20, PREMIUM: 20 });
  const [busy, setBusy]       = useState(null);

  const prices = {
    BASIC:    pricing?.basicUnitCents    ?? DEFAULT_PRICES.BASIC,
    STANDARD: pricing?.standardUnitCents ?? DEFAULT_PRICES.STANDARD,
    PREMIUM:  pricing?.premiumUnitCents  ?? DEFAULT_PRICES.PREMIUM,
  };
  const trialDays   = pricing?.trialDays ?? TRIAL_DAYS;
  const paymentsOn  = pricing?.paymentsEnabled !== false;

  useEffect(() => {
    getPricing().then((r) => setPricing(r.data?.data ?? r.data)).catch(() => {});
    getPlanStatus().then((r) => {
      const s = r.data?.data ?? r.data;
      setStatus(s);
      if (s?.plan && s.plan !== "FREE" && s.unitLimit) {
        setUnits((u) => ({ ...u, [s.plan]: s.unitLimit }));
      }
    }).catch(() => {});
  }, []);

  // Back from Stripe
  useEffect(() => {
    const result = params.get("checkout");
    if (result === "cancelled") {
      toast.info("Checkout cancelled. No charge was made.");
    } else if (result === "success" && params.get("session_id")) {
      setBusy("confirm");
      confirmCheckout(params.get("session_id"))
        .then(() => {
          localStorage.setItem("planSelected", "true");
          toast.success("Your plan is active. Welcome aboard!");
          navigate("/dashboard", { replace: true });
        })
        .catch((e) => toast.error(e.response?.data?.message || e.response?.data?.error || "We could not confirm the payment yet. Please refresh in a moment."))
        .finally(() => setBusy(null));
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const chooseFree = async () => {
    try {
      setBusy("FREE");
      await selectPlan("FREE");
      localStorage.setItem("planSelected", "true");
      toast.success("Free plan activated - 15 units included.");
      navigate("/dashboard", { replace: true });
    } catch (e) {
      toast.error(e.response?.data?.message || e.response?.data?.error || "Failed to select plan. Please try again.");
    } finally {
      setBusy(null);
    }
  };

  const choosePaid = async (plan) => {
    const n = parseInt(units[plan], 10);
    if (!n || n < 1) { toast.error("Enter how many units you need."); return; }
    try {
      setBusy(plan);
      const res = await startCheckout(plan, n);
      const out = res.data?.data ?? res.data;
      if (out?.url) {
        window.location.href = out.url;
        return;
      }
      toast.success("Units updated.");
      navigate("/dashboard/settings", { replace: true });
    } catch (e) {
      toast.error(e.response?.data?.message || e.response?.data?.error || "Could not start checkout.");
    } finally {
      setBusy(null);
    }
  };

  const currentPlan = status?.planSelected ? status.plan : null;

  return (
    <div className="min-h-screen bg-gray-50 flex flex-col items-center p-6 py-12">
      <div className="text-center mb-10 max-w-2xl">
        <h1 className="text-3xl font-bold text-gray-900 mb-2">Choose Your Plan</h1>
        <p className="text-gray-500">
          Start free for {trialDays} days on any paid plan, then pay per unit. Cancel anytime during your trial with zero obligation.
        </p>
        {!paymentsOn && (
          <p className="mt-3 text-sm text-amber-700 bg-amber-50 border border-amber-200 rounded-lg px-3 py-2">
            Online payment is not set up yet - paid plans are temporarily unavailable.
          </p>
        )}
      </div>

      <div className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-4 gap-5 w-full max-w-7xl">

        {/* FREE */}
        <div className="bg-white rounded-2xl border-2 border-gray-200 p-6 flex flex-col shadow-sm">
          <h2 className="text-xl font-bold text-gray-900">{PLAN_LABEL.FREE}</h2>
          <p className="text-sm text-gray-500 mb-4">Everything to run a small community</p>
          <div className="mb-5">
            <span className="text-3xl font-extrabold text-gray-900">$0</span>
            <span className="text-sm text-gray-500 ml-2">15 units included</span>
          </div>
          <ul className="space-y-2 flex-1 mb-6">
            {PLAN_FEATURES.FREE.map((f) => (
              <li key={f} className="flex items-start gap-2 text-sm text-gray-700">
                <CheckCircle size={16} className="text-green-500 mt-0.5 flex-shrink-0" />{f}
              </li>
            ))}
          </ul>
          <button
            onClick={chooseFree}
            disabled={busy !== null || (currentPlan && currentPlan !== "FREE")}
            className="w-full py-2.5 rounded-xl font-semibold text-sm bg-[var(--color-primary)] hover:bg-[var(--color-primary-hover)] text-white disabled:opacity-50">
            {busy === "FREE" ? "Setting up..." : currentPlan === "FREE" ? "Current plan" : "Select Free"}
          </button>
        </div>

        {/* PAID */}
        {PAID.map((plan) => {
          const n = parseInt(units[plan], 10) || 0;
          const popular = plan === "STANDARD";
          const isCurrent = currentPlan === plan;
          return (
            <div key={plan}
              className={`bg-white rounded-2xl border-2 p-6 flex flex-col shadow-sm ${popular ? "border-[var(--color-primary)] ring-2 ring-[var(--color-primary)]" : "border-gray-200"}`}>
              <div className="flex items-center justify-between">
                <h2 className="text-xl font-bold text-gray-900">{PLAN_LABEL[plan]}</h2>
                {popular && <span className="text-[10px] font-bold uppercase px-2 py-1 rounded-full bg-blue-50 text-blue-700">Most popular</span>}
              </div>
              <p className="text-sm text-gray-500 mb-4">{trialDays}-day free trial, then per unit</p>
              <div className="mb-4">
                <span className="text-3xl font-extrabold text-gray-900">{money(prices[plan])}</span>
                <span className="text-sm text-gray-500 ml-2">/ unit / month</span>
              </div>
              <ul className="space-y-2 flex-1 mb-5">
                {PLAN_FEATURES[plan].map((f) => (
                  <li key={f} className="flex items-start gap-2 text-sm text-gray-700">
                    <CheckCircle size={16} className="text-green-500 mt-0.5 flex-shrink-0" />{f}
                  </li>
                ))}
              </ul>

              <label className="block text-sm font-medium text-gray-700 mb-1">How many units?</label>
              <input
                type="number" min={1}
                value={units[plan]}
                onChange={(e) => setUnits((u) => ({ ...u, [plan]: e.target.value }))}
                className="w-full border border-gray-300 rounded-md px-3 py-2 text-sm mb-2 focus:outline-none focus:ring-2 focus:ring-[var(--color-primary)]"
              />
              <p className="text-xs text-gray-500 mb-4">
                {n > 0 ? <>After the trial: <strong>{money(n * prices[plan])}</strong> / month for {n} unit{n === 1 ? "" : "s"}</> : "Enter your number of units"}
              </p>

              <button
                onClick={() => choosePaid(plan)}
                disabled={busy !== null || !paymentsOn}
                className="w-full py-2.5 rounded-xl font-semibold text-sm text-white bg-[var(--color-primary)] hover:opacity-90 disabled:opacity-50">
                {busy === plan ? "Redirecting..." : isCurrent ? "Update units" : `Start ${trialDays}-day free trial`}
              </button>
            </div>
          );
        })}
      </div>

      {/* Book a demo */}
      <div className="mt-10 w-full max-w-3xl bg-white border-2 border-dashed border-gray-300 rounded-2xl p-6 flex flex-col sm:flex-row items-center justify-between gap-4">
        <div>
          <h3 className="text-lg font-bold text-gray-900">Want to see it in action first?</h3>
          <p className="text-sm text-gray-500 mt-1">
            Book a demo: tell us about your community, our team will contact you to set a date, then you get a demo account
            with sample data to try for 15 days.
          </p>
        </div>
        <button
          onClick={() => navigate("/book-demo")}
          className="px-6 py-2.5 rounded-xl font-semibold text-sm text-white whitespace-nowrap hover:opacity-90"
          style={{ backgroundColor: "var(--color-primary)" }}>
          Book a Demo
        </button>
      </div>

      <p className="mt-8 text-xs text-gray-400 max-w-xl text-center">
        You pick the plan and the number of units; billing is monthly per unit once the trial ends.
        You can change the number of units later from Settings &gt; Billing.
      </p>
      <button onClick={() => navigate(-1)} className="mt-4 text-sm text-gray-500 hover:text-gray-700 underline">Back</button>
    </div>
  );
}
