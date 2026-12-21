import { useState } from "react";
import { useNavigate } from "react-router-dom";
import { CheckCircle } from "lucide-react";
import { submitDemoRequest } from "./demoApi";

const EMPTY = { name: "", email: "", phone: "", companyName: "", unitCount: "", message: "", website: "" };

export default function BookDemoPage() {
  const navigate = useNavigate();
  const [form, setForm] = useState(EMPTY);
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const [done, setDone] = useState(false);

  const set = (k) => (e) => setForm((f) => ({ ...f, [k]: e.target.value }));

  const submit = async (e) => {
    e.preventDefault();
    setError("");
    if (!form.name.trim() || !form.companyName.trim() || !form.email.trim()) {
      setError("Please fill in your name, company and email.");
      return;
    }
    setBusy(true);
    try {
      await submitDemoRequest({
        ...form,
        unitCount: form.unitCount ? parseInt(form.unitCount, 10) : null,
      });
      setDone(true);
    } catch (err) {
      const d = err.response?.data;
      setError(d?.message || d?.error || "We could not send your request. Please try again.");
    } finally {
      setBusy(false);
    }
  };

  const input = "w-full border border-gray-300 rounded-md px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-[var(--color-primary)]";

  if (done) {
    return (
      <div className="min-h-screen bg-gray-50 flex items-center justify-center p-6">
        <div className="bg-white rounded-2xl shadow-sm border border-gray-200 p-10 max-w-md text-center">
          <CheckCircle size={48} className="text-green-500 mx-auto mb-4" />
          <h1 className="text-2xl font-bold text-gray-900 mb-2">Request received</h1>
          <p className="text-gray-600 mb-6">
            Thank you! Someone from our team will contact you to agree on a demo date. Once approved you get
            a demo account with sample data to try for 15 days.
          </p>
          <button onClick={() => navigate("/")} className="px-6 py-2.5 rounded-xl text-white text-sm font-semibold" style={{ backgroundColor: "var(--color-primary)" }}>
            Back to home
          </button>
        </div>
      </div>
    );
  }

  return (
    <div className="min-h-screen bg-gray-50 flex items-center justify-center p-6">
      <form onSubmit={submit} className="bg-white rounded-2xl shadow-sm border border-gray-200 p-8 w-full max-w-lg space-y-4">
        <div>
          <h1 className="text-2xl font-bold text-gray-900">Book a Demo</h1>
          <p className="text-sm text-gray-500 mt-1">
            Tell us about yourself. We will reach out to set a date, then set up a demo account with test data for you to try for 15 days.
          </p>
        </div>

        {error && <div className="text-sm text-red-700 bg-red-50 border border-red-200 rounded-md px-3 py-2">{error}</div>}

        <div>
          <label className="block text-sm font-medium text-gray-700 mb-1">Your name *</label>
          <input className={input} value={form.name} onChange={set("name")} maxLength={150} />
        </div>
        <div>
          <label className="block text-sm font-medium text-gray-700 mb-1">Company / community name *</label>
          <input className={input} value={form.companyName} onChange={set("companyName")} maxLength={255} />
        </div>
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">Email *</label>
            <input type="email" className={input} value={form.email} onChange={set("email")} maxLength={255} />
          </div>
          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">Phone</label>
            <input className={input} value={form.phone} onChange={set("phone")} maxLength={50} />
          </div>
        </div>
        <div>
          <label className="block text-sm font-medium text-gray-700 mb-1">Approximate number of units</label>
          <input type="number" min={1} className={input} value={form.unitCount} onChange={set("unitCount")} />
        </div>
        <div>
          <label className="block text-sm font-medium text-gray-700 mb-1">Anything we should know?</label>
          <textarea rows={3} className={input} value={form.message} onChange={set("message")} maxLength={2000} />
        </div>

        {/* Honeypot: hidden from people, bots fill it in */}
        <input
          type="text" tabIndex={-1} autoComplete="off" aria-hidden="true"
          value={form.website} onChange={set("website")}
          style={{ position: "absolute", left: "-9999px", height: 0, width: 0, opacity: 0 }}
        />

        <button type="submit" disabled={busy}
          className="w-full py-2.5 rounded-xl text-white text-sm font-semibold disabled:opacity-60"
          style={{ backgroundColor: "var(--color-primary)" }}>
          {busy ? "Sending..." : "Request a demo"}
        </button>
        <button type="button" onClick={() => navigate("/")} className="w-full text-sm text-gray-500 hover:text-gray-700 underline">
          Back to home
        </button>
      </form>
    </div>
  );
}
