import { useState } from "react";

// Dynamic variables offered in the template editor. Values are filled per recipient when the
// message is sent / the mailing is generated (owner, their unit, the association, vendor, billing).
const GROUPS = [
  { title: "Owner", items: [
    ["First name", "OWNER_FIRST_NAME"], ["Last name", "OWNER_LAST_NAME"], ["Full name", "OWNER_FULL_NAME"],
    ["Email", "OWNER_EMAIL"], ["Phone", "OWNER_PHONE"], ["Mailing address", "OWNER_MAILING_ADDRESS"],
  ]},
  { title: "Unit", items: [
    ["Unit number", "UNIT_NUMBER"], ["Unit address", "UNIT_ADDRESS"], ["Unit city", "UNIT_CITY"],
    ["Unit state", "UNIT_STATE"], ["Unit ZIP code", "UNIT_ZIP_CODE"], ["Statement balance", "STATEMENT_BALANCE"],
  ]},
  { title: "Association", items: [
    ["Association name", "ASSOCIATION_NAME"], ["Association address", "ASSOCIATION_ADDRESS"],
  ]},
  { title: "Vendor", items: [
    ["First name", "VENDOR_FIRST_NAME"], ["Last name", "VENDOR_LAST_NAME"], ["Contact name", "VENDOR_CONTACT_NAME"],
    ["Company name", "VENDOR_COMPANY_NAME"], ["Email", "VENDOR_EMAIL"], ["Phone", "VENDOR_PHONE"], ["Address", "VENDOR_ADDRESS"],
  ]},
  { title: "Billing and payments", items: [
    ["Invoice number", "INVOICE_NUMBER"], ["Invoice date", "INVOICE_DATE"], ["Due date", "DUE_DATE"],
    ["Amount due", "AMOUNT_DUE"], ["Invoice line items", "LINE_ITEMS"], ["Invoice notes", "NOTES"],
    ["Payment amount", "PAYMENT_AMOUNT"], ["Payment date", "PAYMENT_DATE"],
    ["Payment method", "PAYMENT_METHOD"], ["Payment reference", "PAYMENT_REFERENCE"],
  ]},
  { title: "General", items: [
    ["Current date", "CURRENT_DATE"], ["Current month", "CURRENT_MONTH"], ["Current month name", "CURRENT_MONTH_NAME"],
    ["Current year", "CURRENT_YEAR"], ["Management company", "COMPANY_NAME"], ["Company address", "COMPANY_ADDRESS"],
  ]},
];

/** onInsert(token, target) where target is "subject" or "content". */
export default function VariablePalette({ onInsert, target, onTargetChange }) {
  const [open, setOpen] = useState(true);
  return (
    <div className="border border-gray-200 rounded-lg bg-white mt-2">
      <button type="button" onClick={() => setOpen((o) => !o)} className="w-full text-left px-4 py-3 flex items-center justify-between">
        <span>
          <span className="block text-sm font-semibold text-gray-900">Dynamic variables</span>
          <span className="block text-xs text-gray-500">
            Place your cursor in the subject or content, then select a variable. Values are filled with the homeowner, unit, vendor, billing, or current date information when the message is generated.
          </span>
        </span>
        <span className="text-xs text-gray-500">{open ? "Hide" : "Show"}</span>
      </button>
      {open && (
        <div className="px-4 pb-4">
          <div className="inline-flex border border-gray-300 rounded overflow-hidden mb-4 text-sm">
            {[["subject", "Insert Into Subject"], ["content", "Insert Into Content"]].map(([k, l]) => (
              <button type="button" key={k} onClick={() => onTargetChange(k)}
                className={`px-3 py-1.5 ${target === k ? "bg-white font-medium text-gray-900" : "bg-gray-100 text-gray-500"}`}>{l}</button>
            ))}
          </div>
          <div className="grid grid-cols-1 md:grid-cols-2 gap-x-8 gap-y-5">
            {GROUPS.map((g) => (
              <div key={g.title}>
                <div className="text-xs font-semibold tracking-wide text-gray-600 uppercase mb-2">{g.title}</div>
                <div className="flex flex-wrap gap-2">
                  {g.items.map(([label, key]) => (
                    <button type="button" key={key}
                      onMouseDown={(e) => e.preventDefault()}
                      onClick={() => onInsert(`{{${key}}}`, target)}
                      className="text-left border border-gray-300 rounded px-3 py-1.5 hover:bg-gray-50">
                      <span className="block text-sm text-gray-900">{label}</span>
                      <span className="block text-[11px] text-gray-500 font-mono">{`{{${key}}}`}</span>
                    </button>
                  ))}
                </div>
              </div>
            ))}
          </div>
        </div>
      )}
    </div>
  );
}
