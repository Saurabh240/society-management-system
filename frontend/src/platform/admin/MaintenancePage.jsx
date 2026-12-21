import { useCallback, useEffect, useState } from "react";
import { toast } from "react-toastify";
import { Gate, usePlatformMe } from "./PlatformContext";
import { Field, PButton, PModal, PageTitle, Pill, inputCls, td, th } from "./ui";
import {
  listMaintenance, createMaintenance, updateMaintenance, setMaintenanceBanner,
  sendMaintenanceEmail, deleteMaintenance,
} from "./platformApi";

const pad = (n) => String(n).padStart(2, "0");
const toLocalInput = (iso) => {
  if (!iso) return "";
  const d = new Date(iso);
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
};
const fmt = (iso) => (iso ? new Date(iso).toLocaleString([], { dateStyle: "medium", timeStyle: "short" }) : "—");

const emptyForm = () => ({ title: "Scheduled maintenance", message: "", windowStart: "", windowEnd: "", sendEmail: true });

function Content() {
  const { can } = usePlatformMe();
  const canEdit = can("tenants", "edit");
  const canDelete = can("tenants", "delete");

  const [rows, setRows] = useState([]);
  const [loading, setLoading] = useState(true);
  const [form, setForm] = useState(emptyForm());
  const [editing, setEditing] = useState(null);     // notice being edited
  const [saving, setSaving] = useState(false);
  const [confirm, setConfirm] = useState(null);     // { kind, notice }
  const [busy, setBusy] = useState(false);
  const set = (k) => (e) => setForm((f) => ({ ...f, [k]: e.target.value }));

  const load = useCallback(async () => {
    setLoading(true);
    try { setRows(await listMaintenance()); } catch (e) { toast.error(e.message); } finally { setLoading(false); }
  }, []);
  useEffect(() => { load(); }, [load]);

  const startEdit = (n) => {
    setEditing(n);
    setForm({ title: n.title, message: n.message, windowStart: toLocalInput(n.windowStart), windowEnd: toLocalInput(n.windowEnd), sendEmail: false });
    window.scrollTo({ top: 0, behavior: "smooth" });
  };
  const reset = () => { setEditing(null); setForm(emptyForm()); };

  const emailResult = (r) => {
    if (r.failed > 0) toast.warn(`E-mailed ${r.sent} of ${r.total} tenants; ${r.failed} failed.`);
    else toast.success(`E-mailed ${r.sent} tenant${r.sent === 1 ? "" : "s"}.`);
  };

  const publish = async () => {
    if (!form.message.trim()) return toast.error("Write the maintenance message");
    if (!form.windowStart || !form.windowEnd) return toast.error("Choose when the maintenance starts and ends");
    const body = {
      title: form.title.trim() || "Scheduled maintenance",
      message: form.message.trim(),
      windowStart: new Date(form.windowStart).toISOString(),
      windowEnd: new Date(form.windowEnd).toISOString(),
      bannerEnabled: true,
    };
    setSaving(true);
    try {
      const saved = editing ? await updateMaintenance(editing.id, body) : await createMaintenance(body);
      toast.success(editing ? "Notice updated" : "Notice published - the banner is now showing to all tenants");
      if (form.sendEmail) emailResult(await sendMaintenanceEmail(saved.id));
      reset();
      load();
    } catch (e) {
      toast.error(e.message);
    } finally {
      setSaving(false);
    }
  };

  const toggleBanner = async (n) => {
    try { await setMaintenanceBanner(n.id, !n.bannerEnabled); load(); } catch (e) { toast.error(e.message); }
  };

  const runConfirm = async () => {
    setBusy(true);
    try {
      if (confirm.kind === "email") emailResult(await sendMaintenanceEmail(confirm.notice.id));
      else { await deleteMaintenance(confirm.notice.id); toast.success("Notice deleted"); }
      setConfirm(null);
      load();
    } catch (e) {
      toast.error(e.message);
    } finally {
      setBusy(false);
    }
  };

  return (
    <div>
      <PageTitle title="Maintenance Notices" />

      {canEdit && (
        <div className="bg-white border border-neutral-200 rounded-sm p-5 mb-6 space-y-4">
          <div>
            <h2 className="text-base text-neutral-900">{editing ? "Edit notice" : "Post a scheduled maintenance notice"}</h2>
            <p className="text-xs text-neutral-500 mt-0.5">
              The notice is shown as a banner to every tenant until the window ends, and can be e-mailed to all tenants.
            </p>
          </div>
          <Field label="Title">
            <input className={inputCls} value={form.title} onChange={set("title")} />
          </Field>
          <Field label="Message" required>
            <textarea className={inputCls} rows={3} value={form.message} onChange={set("message")}
                      placeholder="We will be upgrading the software. The application may be unavailable during this time." />
          </Field>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <Field label="Maintenance starts" required>
              <input type="datetime-local" className={inputCls} value={form.windowStart} onChange={set("windowStart")} />
            </Field>
            <Field label="Maintenance ends" required>
              <input type="datetime-local" className={inputCls} value={form.windowEnd} onChange={set("windowEnd")} />
            </Field>
          </div>
          <label className="flex items-center gap-2 text-sm text-neutral-800">
            <input type="checkbox" checked={form.sendEmail} className="accent-[var(--color-primary)]"
                   onChange={(e) => setForm((f) => ({ ...f, sendEmail: e.target.checked }))} />
            Also send an e-mail to all tenants
          </label>
          <div className="flex gap-3">
            <PButton onClick={publish} disabled={saving}>{saving ? "Publishing..." : editing ? "Save notice" : "Publish notice"}</PButton>
            {editing && <PButton variant="outline" onClick={reset}>Cancel</PButton>}
          </div>
        </div>
      )}

      <h2 className="text-base text-neutral-900 mb-3">Notices</h2>
      <div className="bg-white border border-neutral-200 rounded-sm overflow-x-auto">
        <table className="w-full">
          <thead className="bg-neutral-50 border-b border-neutral-200">
            <tr><th className={th}>Notice</th><th className={th}>Window</th><th className={th}>Banner</th><th className={th}>E-mail</th><th className={th} /></tr>
          </thead>
          <tbody className="divide-y divide-neutral-200">
            {loading ? (
              <tr><td colSpan={5} className="p-8 text-center text-sm text-neutral-500">Loading…</td></tr>
            ) : rows.length === 0 ? (
              <tr><td colSpan={5} className="p-8 text-center text-sm text-neutral-500">No maintenance notices yet.</td></tr>
            ) : rows.map((n) => (
              <tr key={n.id}>
                <td className={td}><div className="font-medium">{n.title}</div><div className="text-xs text-neutral-500 max-w-md truncate">{n.message}</div></td>
                <td className={td}>{fmt(n.windowStart)}<br /><span className="text-xs text-neutral-500">to {fmt(n.windowEnd)}</span></td>
                <td className={td}>{n.bannerShowing ? <Pill tone="green">Showing</Pill> : n.bannerEnabled ? <Pill>Ended</Pill> : <Pill>Hidden</Pill>}</td>
                <td className={td}>{n.emailSentAt ? <span className="text-xs">Sent {fmt(n.emailSentAt)}<br />to {n.emailRecipientCount}</span> : <span className="text-xs text-neutral-500">Not sent</span>}</td>
                <td className={`${td} text-right`}>
                  {canEdit && (
                    <div className="flex justify-end gap-2 flex-wrap">
                      <PButton variant="outline" onClick={() => toggleBanner(n)}>{n.bannerEnabled ? "Hide banner" : "Show banner"}</PButton>
                      <PButton variant="outline" onClick={() => setConfirm({ kind: "email", notice: n })}>{n.emailSentAt ? "Resend email" : "Send email"}</PButton>
                      <PButton variant="outline" onClick={() => startEdit(n)}>Edit</PButton>
                      {canDelete && <PButton variant="danger" onClick={() => setConfirm({ kind: "delete", notice: n })}>Delete</PButton>}
                    </div>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {confirm && (
        <PModal title={confirm.kind === "email" ? "Send maintenance email" : "Delete notice"} onClose={() => setConfirm(null)}
                footer={<>
                  <PButton variant="outline" onClick={() => setConfirm(null)} disabled={busy}>Cancel</PButton>
                  <PButton variant={confirm.kind === "delete" ? "danger" : "dark"} onClick={runConfirm} disabled={busy}>
                    {busy ? "Working..." : confirm.kind === "email" ? "Send to all tenants" : "Delete"}
                  </PButton>
                </>}>
          <p className="text-sm text-neutral-700">
            {confirm.kind === "email"
              ? `E-mail “${confirm.notice.title}” to every active tenant?`
              : `Delete “${confirm.notice.title}”? Its banner disappears for everyone.`}
          </p>
        </PModal>
      )}
    </div>
  );
}

export default function MaintenancePage() {
  return <Gate menu="tenants"><Content /></Gate>;
}
