import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import { User, Lock } from "lucide-react";
import { toast } from "react-toastify";
import {
  getAccountInfo, updateAccountInfo, getMyProfile, updateMyProfile, getBillingInfo,
} from "@/modules/settings/api/settingsApi";
import { PLAN_LABEL } from "@/platform/subscription/plans";
import Button from "@/components/ui/Button";
import Input from "@/components/ui/Input";
import PhoneInput from "@/components/ui/PhoneInput";
import StateSelect from "@/shared/components/StateSelect";
import ChangePasswordModal from "./ChangePasswordModal";

const Section = ({ title, icon, children }) => (
  <section className="px-6 py-5 border-b border-gray-200 last:border-b-0">
    <h3 className="flex items-center gap-2 text-sm font-semibold text-gray-900 mb-4">{icon}{title}</h3>
    {children}
  </section>
);

const Item = ({ label, value }) => (
  <div>
    <div className="text-xs font-semibold text-gray-500 uppercase tracking-wider mb-1">{label}</div>
    <div className="text-sm text-gray-900">{value || "—"}</div>
  </div>
);

const AccountTab = () => {
  const navigate = useNavigate();
  const [account, setAccount] = useState(null);
  const [profile, setProfile] = useState(null);
  const [billing, setBilling] = useState(null);
  const [form, setForm] = useState(null);
  const [loading, setLoading] = useState(true);
  const [isEditing, setIsEditing] = useState(false);
  const [saving, setSaving] = useState(false);
  const [pwOpen, setPwOpen] = useState(false);

  useEffect(() => {
    Promise.all([
      getAccountInfo().catch(() => null),
      getMyProfile().catch(() => null),
      getBillingInfo().catch(() => null),
    ]).then(([a, p, b]) => { setAccount(a); setProfile(p); setBilling(b); })
      .finally(() => setLoading(false));
  }, []);

  const startEdit = () => {
    setForm({
      name: account?.name ?? "", email: account?.email ?? "", streetAddress: account?.streetAddress ?? "",
      city: account?.city ?? "", state: account?.state ?? "", zipCode: account?.zipCode ?? "",
      phone: account?.phone ?? "", accountOwner: account?.accountOwner ?? "", accountUrl: account?.accountUrl ?? "",
      firstName: profile?.firstName ?? "", lastName: profile?.lastName ?? "", adminPhone: profile?.phone ?? "",
    });
    setIsEditing(true);
  };

  const change = (e) => setForm((p) => ({ ...p, [e.target.name]: e.target.value }));

  const save = async () => {
    setSaving(true);
    try {
      const updated = await updateAccountInfo({
        name: form.name, streetAddress: form.streetAddress, city: form.city, state: form.state,
        zipCode: form.zipCode, phone: form.phone, email: form.email, accountOwner: form.accountOwner,
        accountUrl: form.accountUrl, status: account?.status,
      });
      setAccount(updated ?? { ...account, ...form });
      if (profile) {
        const p = await updateMyProfile({ firstName: form.firstName, lastName: form.lastName, phone: form.adminPhone });
        setProfile(p ?? profile);
      }
      setIsEditing(false);
      toast.success("Account updated successfully");
    } catch (err) {
      toast.error(err.response?.data?.message || err.response?.data?.error || "Failed to update account");
    } finally {
      setSaving(false);
    }
  };

  if (loading) return <div className="text-gray-400 text-sm py-4">Loading...</div>;
  if (!account) return <p className="text-gray-500 text-sm py-4">No account information available.</p>;

  const planName = billing ? (billing.planName === "Demo" ? "Demo" : (PLAN_LABEL[billing.plan] ?? billing.plan)) : "—";

  return (
    <div className="bg-white border border-gray-200 rounded-xl shadow-sm">
      <div className="flex items-start justify-between px-6 py-5 border-b border-gray-200">
        <div>
          <h2 className="text-lg font-semibold text-gray-900">Account Information</h2>
          <p className="text-xs text-gray-500 mt-0.5">Registration, company, subscription, and billing details for this tenant.</p>
        </div>
        {!isEditing && <Button variant="outline" size="sm" onClick={startEdit}>Edit</Button>}
      </div>

      {!isEditing ? (
        <>
          <Section title="Administrator profile" icon={<User size={16} />}>
            <div className="grid grid-cols-1 md:grid-cols-2 gap-5">
              <Item label="First Name" value={profile?.firstName} />
              <Item label="Last Name" value={profile?.lastName} />
              <Item label="Email Address" value={profile?.email} />
              <Item label="Phone Number" value={profile?.phone} />
            </div>
          </Section>

          <Section title="Password" icon={<Lock size={16} />}>
            <div className="flex items-center justify-between gap-4 bg-gray-50 border border-gray-200 rounded-lg px-4 py-3">
              <div className="text-sm text-gray-600">Keep your account secure by using a strong password.</div>
              <Button variant="outline" size="sm" onClick={() => setPwOpen(true)}>Change password</Button>
            </div>
          </Section>

          <Section title="Company details">
            <div className="grid grid-cols-1 md:grid-cols-2 gap-5">
              <Item label="Company Name" value={account.name} />
              <Item label="Company Email" value={account.email} />
              <Item label="Company Phone Number" value={account.phone} />
              <Item label="Account Owner" value={account.accountOwner} />
              <Item label="Street Address" value={account.streetAddress} />
              <Item label="City" value={account.city} />
              <Item label="State" value={account.state} />
              <Item label="ZIP Code" value={account.zipCode} />
              <Item label="Account URL" value={account.accountUrl} />
              <Item label="Account Status" value={account.status} />
            </div>
          </Section>

          <Section title="Subscription & billing">
            <div className="flex items-center justify-between gap-4 border border-gray-200 rounded-lg px-4 py-4">
              <div>
                <div className="text-xs font-semibold text-gray-500 uppercase tracking-wider mb-1">Current plan</div>
                <div className="text-sm font-medium text-gray-900">
                  {planName}
                  {billing && <span className="ml-3 text-xs text-gray-500">{billing.unitsUsed ?? 0} of {billing.unitLimit} units used</span>}
                </div>
              </div>
              <Button variant="primary" size="sm" onClick={() => navigate("/plan-selection")}>Change plan</Button>
            </div>
          </Section>
        </>
      ) : (
        <>
          <Section title="Administrator profile" icon={<User size={16} />}>
            <div className="grid grid-cols-1 md:grid-cols-2 gap-5">
              <Input label="First Name" name="firstName" value={form.firstName} onChange={change} />
              <Input label="Last Name" name="lastName" value={form.lastName} onChange={change} />
              <Input label="Email Address" value={profile?.email ?? ""} disabled />
              <PhoneInput label="Phone Number" name="adminPhone" value={form.adminPhone} onChange={change} />
            </div>
          </Section>

          <Section title="Company details">
            <div className="space-y-5">
              <div className="grid grid-cols-1 md:grid-cols-2 gap-5">
                <Input label="Company Name" name="name" value={form.name} onChange={change} />
                <Input label="Company Email" name="email" value={form.email} onChange={change} />
              </div>
              <Input label="Company Street Address" name="streetAddress" value={form.streetAddress} onChange={change} />
              <div className="grid grid-cols-3 gap-5">
                <Input label="City" name="city" value={form.city} onChange={change} />
                <StateSelect label="State" name="state" value={form.state} onChange={change} />
                <Input label="ZIP Code" name="zipCode" value={form.zipCode} onChange={change} />
              </div>
              <div className="grid grid-cols-1 md:grid-cols-2 gap-5">
                <PhoneInput label="Company Phone Number" name="phone" value={form.phone} onChange={change} />
                <Input label="Account Owner" name="accountOwner" value={form.accountOwner} onChange={change} />
              </div>
              <Input label="Account URL" name="accountUrl" value={form.accountUrl} onChange={change} />
            </div>
          </Section>

          <div className="flex justify-end gap-3 px-6 py-4 border-t border-gray-200 bg-gray-50 rounded-b-xl">
            <Button variant="outline" onClick={() => setIsEditing(false)}>Cancel</Button>
            <Button variant="primary" loading={saving} onClick={save}>Save Changes</Button>
          </div>
        </>
      )}

      {pwOpen && <ChangePasswordModal onClose={() => setPwOpen(false)} />}
    </div>
  );
};

export default AccountTab;
