import { useCallback, useEffect, useState } from "react";
import { Trash2 } from "lucide-react";
import { toast } from "react-toastify";
import { getNotes, addNote, deleteNote } from "../notesFilesApi";

/** Notes for an association or a unit. type: "association" | "unit"; label is shown in the empty state. */
export default function NotesPanel({ type, id, label }) {
  const [notes, setNotes] = useState([]);
  const [text, setText] = useState("");
  const [saving, setSaving] = useState(false);

  const load = useCallback(() => {
    getNotes(type, id).then(setNotes).catch(() => toast.error("Could not load notes"));
  }, [type, id]);

  useEffect(() => { load(); }, [load]);

  const add = async () => {
    if (!text.trim()) return;
    setSaving(true);
    try {
      await addNote(type, id, text);
      setText("");
      load();
    } catch (e) {
      toast.error(e?.response?.data?.message || "Could not add the note");
    } finally {
      setSaving(false);
    }
  };

  const remove = async (n) => {
    try { await deleteNote(n.id); load(); }
    catch { toast.error("Could not delete the note"); }
  };

  return (
    <div className="bg-white border border-gray-200 rounded p-6">
      <h3 className="text-lg font-semibold text-gray-900">Notes</h3>
      <p className="text-sm text-gray-600 mb-3">Record {type}-specific details for tenant administrators.</p>
      <textarea
        className="w-full border border-gray-300 rounded p-3 text-sm focus:outline-none focus:ring-1 focus:ring-gray-500"
        rows={4}
        maxLength={5000}
        placeholder={`Add a note about this ${type}...`}
        value={text}
        onChange={(e) => setText(e.target.value)}
      />
      <div className="flex justify-end mt-3">
        <button onClick={add} disabled={saving || !text.trim()}
          className="px-5 py-2 text-sm bg-[var(--color-primary)] text-white rounded hover:bg-[var(--color-primary-hover)] disabled:opacity-50">
          {saving ? "Adding..." : "Add Note"}
        </button>
      </div>

      <div className="mt-4">
        {notes.length === 0 ? (
          <div className="border border-dashed border-gray-300 rounded py-8 text-center">
            <div className="text-sm font-semibold text-gray-900">No notes added</div>
            <div className="text-sm text-gray-500">Add the first note for {label}.</div>
          </div>
        ) : (
          <ul className="space-y-3">
            {notes.map((n) => (
              <li key={n.id} className="border border-gray-200 rounded p-3 flex justify-between gap-3">
                <div>
                  <div className="text-sm text-gray-900 whitespace-pre-wrap">{n.text}</div>
                  <div className="text-xs text-gray-500 mt-1">
                    {n.createdBy ? `${n.createdBy} · ` : ""}{n.createdAt ? new Date(n.createdAt).toLocaleString("en-US") : ""}
                  </div>
                </div>
                <button onClick={() => remove(n)} className="text-gray-400 hover:text-red-600" aria-label="Delete note"><Trash2 size={16} /></button>
              </li>
            ))}
          </ul>
        )}
      </div>
    </div>
  );
}
