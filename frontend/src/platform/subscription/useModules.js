import { useEffect, useState } from "react";
import { getBillingInfo } from "@/modules/settings/api/settingsApi";
import { getViewTenant } from "../admin/viewTenant";

// Module keys (same as the backend ModuleKeys):
//  associations, accounting, communication.email, communication.sms, communication.mailing,
//  communication.templates, maintenance, reports, tasks
export const MODULES = [
  { key: "associations",            label: "Associations (units & ownership)" },
  { key: "accounting",              label: "Accounting" },
  { key: "communication.email",     label: "Communication - Emails" },
  { key: "communication.templates", label: "Communication - Templates" },
  { key: "communication.sms",       label: "Communication - Text messages" },
  { key: "communication.mailing",   label: "Communication - Mailings" },
  { key: "maintenance",             label: "Maintenance (vendors)" },
  { key: "reports",                 label: "Reports" },
  { key: "tasks",                   label: "Task management" },
];

// What each plan switches off by default (mirrors backend ModuleKeys.defaultsFor)
export const PLAN_DEFAULT_DISABLED = {
  FREE:     ["communication.email", "communication.templates", "communication.sms", "communication.mailing", "tasks"],
  BASIC:    ["communication.sms", "communication.mailing", "tasks"],
  STANDARD: ["tasks"],
  PREMIUM:  [],
};

const KEY = "disabledModules";

const readCache = () => {
  try { return JSON.parse(localStorage.getItem(KEY) || "[]"); } catch { return []; }
};

/** Modules the platform admin switched off for this tenant (kept in sync from GET /subscription). */
export default function useModules() {
  const [disabled, setDisabled] = useState(readCache);

  useEffect(() => {
    const role = localStorage.getItem("role");
    if (!role || (role === "PLATFORM_ADMIN" && !getViewTenant())) return;
    getBillingInfo()
      .then((b) => {
        const list = Array.isArray(b?.disabledModules) ? b.disabledModules : [];
        try { localStorage.setItem(KEY, JSON.stringify(list)); } catch { /* ignore */ }
        setDisabled(list);
      })
      .catch(() => {});
  }, []);

  const isOn = (key) => !disabled.includes(key);
  const communicationOn = ["communication.email", "communication.sms", "communication.mailing", "communication.templates"]
    .some((k) => !disabled.includes(k));

  return { disabled, isOn, communicationOn };
}
