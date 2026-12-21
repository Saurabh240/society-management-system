import { Link } from "react-router-dom";
import { ChevronRight } from "lucide-react";

const ITEMS = [
  { title: "Accounting Settings", sub: "Manage the default accounting basis, financial year end date, and association overrides.", to: "accounting" },
  { title: "Resident Settings", sub: "Manage resident payment allocation behavior and association-specific overrides.", to: "resident" },
  { title: "Notification Settings", sub: "Choose how task, payment, invoice, communication, maintenance, and system alerts are delivered.", to: "notifications" },
];

export default function ApplicationSettingsPage() {
  return (
    <div className="max-w-4xl">
      <h1 className="text-2xl font-semibold text-gray-900 mb-4">Application Settings</h1>
      <div className="bg-white border border-gray-300 rounded divide-y divide-gray-200">
        <div className="px-6 py-4">
          <div className="text-sm font-medium text-gray-900">Settings Categories</div>
          <div className="text-xs text-gray-500 mt-1">Select a category to view and update its application defaults and association overrides.</div>
        </div>
        {ITEMS.map((i) => (
          <Link key={i.to} to={i.to} className="flex items-center justify-between px-6 py-4 hover:bg-gray-50">
            <div>
              <div className="text-sm font-medium text-gray-900">{i.title}</div>
              <div className="text-xs text-gray-500 mt-1">{i.sub}</div>
            </div>
            <ChevronRight size={16} className="text-gray-400" />
          </Link>
        ))}
      </div>
    </div>
  );
}
