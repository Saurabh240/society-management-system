import { useEffect } from "react";
import { useNavigate, useLocation, Outlet } from "react-router-dom";
import useModules from "@/platform/subscription/useModules";

const TABS = [
  { id: "emails",        label: "Emails",        module: "communication.email"     },
  { id: "mailings",      label: "Mailings",      module: "communication.mailing"   },
  { id: "templates",     label: "Templates",     module: "communication.templates" },
  { id: "text-messages", label: "Text Messages", module: "communication.sms"       },
];

export default function CommunicationPage() {
  const navigate = useNavigate();
  const { pathname } = useLocation();

  const { isOn } = useModules();
  const tabs = TABS.filter((t) => isOn(t.module));

  // Determine active tab from URL
  const activeTab = TABS.find((t) => pathname.includes(t.id))?.id || "emails";

  // Sent to a tab the plan does not include (old link, bookmark) -> first allowed tab
  useEffect(() => {
    if (tabs.length && !tabs.some((t) => t.id === activeTab)) {
      navigate(`/dashboard/communication/${tabs[0].id}`, { replace: true });
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [activeTab, tabs.length]);

  if (tabs.length === 0) {
    return (
      <div>
        <h2 className="text-2xl font-semibold text-gray-900 mb-6">Communication</h2>
        <p className="text-gray-500">Communication is not included in your current plan.</p>
      </div>
    );
  }

  return (
    <div>
      <h2 className="text-2xl font-semibold text-gray-900 mb-6">Communication</h2>

      {/* Tab bar — URL driven, scrollable on mobile */}
      <div className="overflow-x-auto border-b border-gray-200 mb-6">
        <div className="flex min-w-max">
          {tabs.map((tab) => (
            <button
              key={tab.id}
              onClick={() => navigate(tab.id)}
              className="px-4 sm:px-1 sm:mr-8 pb-3 text-sm font-medium border-b-2 transition-colors whitespace-nowrap"
              style={
                activeTab === tab.id
                  ? { borderColor: "var(--color-primary)", color: "var(--color-primary)" }
                  : { borderColor: "transparent", color: "#6b7280" }
              }
            >
              {tab.label}
            </button>
          ))}
        </div>
      </div>

      {/* Active tab content rendered via nested routes */}
      <div>
        <Outlet />
      </div>
    </div>
  );
}