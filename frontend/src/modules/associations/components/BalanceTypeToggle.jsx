// Opening balance type for a new unit (Issue 25): Debit = owner owes, Credit = owner has a credit.
export default function BalanceTypeToggle({ value, onChange }) {
  const btn = (v, label) => (
    <button
      type="button"
      onClick={() => onChange(v)}
      className={`flex-1 py-2.5 text-sm font-semibold transition-colors ${
        value === v ? "bg-[var(--color-primary)] text-white" : "bg-white text-gray-700 hover:bg-gray-50"
      }`}
    >
      {label}
    </button>
  );
  return (
    <div>
      <label className="block mb-2 text-sm text-(--color-primary)">Balance Type</label>
      <div className="flex border border-gray-300 rounded-lg overflow-hidden">
        {btn("DEBIT", "Debit")}
        {btn("CREDIT", "Credit")}
      </div>
      <p className="mt-2 text-xs text-gray-500">
        Debit creates an opening invoice on the unit ledger. Credit creates an opening credit. Enter 0 for no opening transaction.
      </p>
    </div>
  );
}
