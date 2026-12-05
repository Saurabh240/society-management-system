import { useEffect, useState } from "react";
import { toast } from "react-toastify";
import { updateMe } from "../platformApi";
import { usePlatformMe } from "../PlatformContext";
import { Field, PButton, inputCls } from "../ui";

export default function ProfileTab() {
  const { me, reload } = usePlatformMe();
  const [fullName, setFullName] = useState("");
  const [phone, setPhone] = useState("");
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");

  useEffect(() => {
    if (me) {
      setFullName(me.fullName || "");
      setPhone(me.phone || "");
    }
  }, [me]);

  const save = async () => {
    setError("");
    if (!fullName.trim()) return setError("Full name is required");
    setSaving(true);
    try {
      await updateMe({ fullName: fullName.trim(), phone: phone.trim() });
      await reload();
      toast.success("Profile updated");
    } catch (e) {
      setError(e.message);
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="bg-white border border-neutral-200 rounded-sm p-6 space-y-5">
      <Field label="Full Name" required>
        <input className={inputCls} value={fullName} onChange={(e) => setFullName(e.target.value)} />
      </Field>
      <Field label="Email Address" required hint="Your email is your sign-in name and cannot be changed here.">
        <input className={inputCls} value={me?.email || ""} disabled readOnly />
      </Field>
      <Field label="Phone Number">
        <input className={inputCls} placeholder="+1 (555) 000-0000" value={phone}
               onChange={(e) => setPhone(e.target.value)} />
      </Field>
      {error && <p className="text-sm text-red-600">{error}</p>}
      <div className="flex justify-end">
        <PButton onClick={save} disabled={saving}>{saving ? "Saving..." : "Save Changes"}</PButton>
      </div>
    </div>
  );
}
