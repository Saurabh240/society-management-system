import { useSearchParams } from "react-router-dom";
import { Gate, usePlatformMe } from "./PlatformContext";
import { PageTitle } from "./ui";
import ProfileTab from "./settings/ProfileTab";
import PasswordTab from "./settings/PasswordTab";
import UsersTab from "./settings/UsersTab";
import RolesTab from "./settings/RolesTab";

const TABS = [
  { id: "profile", label: "My Profile" },
  { id: "password", label: "Change Password" },
  { id: "users", label: "Users", needsView: true },
  { id: "roles", label: "Roles", needsView: true },
];

function Content() {
  const [params, setParams] = useSearchParams();
  const { can } = usePlatformMe();
  const tabs = TABS.filter((t) => !t.needsView || can("settings", "view"));
  const tab = tabs.some((t) => t.id === params.get("tab")) ? params.get("tab") : "profile";

  return (
    <div>
      <PageTitle title="Settings" />

      <div className="border-b border-neutral-200 mb-6 overflow-x-auto max-w-4xl">
        <div className="flex min-w-max">
          {tabs.map((t) => (
            <button
              key={t.id}
              type="button"
              onClick={() => setParams({ tab: t.id }, { replace: true })}
              className={`px-4 py-3 text-xs border-b-2 -mb-px transition ${
                tab === t.id ? "border-[var(--color-primary)] text-[var(--color-primary)]" : "border-transparent text-neutral-600 hover:text-neutral-900"
              }`}
            >
              {t.label}
            </button>
          ))}
        </div>
      </div>

      <div className="max-w-4xl">
        {tab === "profile" && <ProfileTab />}
        {tab === "password" && <PasswordTab />}
        {tab === "users" && <UsersTab />}
        {tab === "roles" && <RolesTab />}
      </div>
    </div>
  );
}

/** Settings of the platform admin account (tenant accounts keep their own Settings pages). */
export default function PlatformSettings() {
  return (
    <Gate menu="settings">
      <Content />
    </Gate>
  );
}
