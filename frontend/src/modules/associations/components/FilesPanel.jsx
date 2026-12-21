import { useCallback, useEffect, useRef, useState } from "react";
import { Trash2, FileText } from "lucide-react";
import { toast } from "react-toastify";
import AttachmentViewer from "@/shared/components/AttachmentViewer";
import { getFiles, uploadFile, deleteFile, fetchFileBlob } from "../notesFilesApi";

const size = (b) => (b >= 1048576 ? `${(b / 1048576).toFixed(1)} MB` : `${Math.max(1, Math.round(b / 1024))} KB`);

/** Files for an association or a unit. type: "association" | "unit"; label is shown in the empty state. */
export default function FilesPanel({ type, id, label }) {
  const [files, setFiles] = useState([]);
  const [uploading, setUploading] = useState(false);
  const [viewing, setViewing] = useState(null);
  const input = useRef(null);

  const load = useCallback(() => {
    getFiles(type, id).then(setFiles).catch(() => toast.error("Could not load files"));
  }, [type, id]);

  useEffect(() => { load(); }, [load]);

  const onPick = async (e) => {
    const list = Array.from(e.target.files || []);
    e.target.value = "";
    if (!list.length) return;
    setUploading(true);
    try {
      for (const f of list) {
        if (f.size > 10 * 1024 * 1024) { toast.error(`${f.name} is larger than 10 MB`); continue; }
        await uploadFile(type, id, f);
      }
      load();
    } catch (err) {
      toast.error(err?.response?.data?.message || "Upload failed");
    } finally {
      setUploading(false);
    }
  };

  const open = async (f) => {
    try {
      const res = await fetchFileBlob(f.id);
      const ct = f.contentType || res.headers["content-type"] || "application/octet-stream";
      setViewing({ name: f.fileName, type: ct, url: URL.createObjectURL(new Blob([res.data], { type: ct })) });
    } catch {
      toast.error("Could not open the file");
    }
  };

  const close = () => { if (viewing?.url) URL.revokeObjectURL(viewing.url); setViewing(null); };

  const remove = async (f) => {
    try { await deleteFile(f.id); load(); }
    catch { toast.error("Could not delete the file"); }
  };

  return (
    <div className="bg-white border border-gray-200 rounded p-6">
      <div className="flex items-start justify-between">
        <div>
          <h3 className="text-lg font-semibold text-gray-900">Files</h3>
          <p className="text-sm text-gray-600">Store documents and images associated with this {type}.</p>
        </div>
        <button onClick={() => input.current?.click()} disabled={uploading}
          className="px-4 py-2 text-sm bg-[var(--color-primary)] text-white rounded hover:bg-[var(--color-primary-hover)] disabled:opacity-60">
          {uploading ? "Uploading..." : "+ Add File"}
        </button>
        <input ref={input} type="file" multiple className="hidden" onChange={onPick} />
      </div>

      <div className="mt-4">
        {files.length === 0 ? (
          <div className="border border-dashed border-gray-300 rounded py-8 text-center">
            <div className="text-sm font-semibold text-gray-900">No files added</div>
            <div className="text-sm text-gray-500">Add the first file for {label}.</div>
          </div>
        ) : (
          <ul className="divide-y divide-gray-200 border border-gray-200 rounded">
            {files.map((f) => (
              <li key={f.id} className="flex items-center justify-between gap-3 px-4 py-3">
                <button onClick={() => open(f)} className="flex items-center gap-2 text-left text-sm text-blue-700 hover:underline">
                  <FileText size={16} /> {f.fileName}
                </button>
                <div className="flex items-center gap-4 text-xs text-gray-500">
                  <span>{size(f.size)}</span>
                  <span>{f.uploadedBy}</span>
                  <span>{f.uploadedAt ? new Date(f.uploadedAt).toLocaleDateString("en-US") : ""}</span>
                  <button onClick={() => remove(f)} className="text-gray-400 hover:text-red-600" aria-label="Delete file"><Trash2 size={16} /></button>
                </div>
              </li>
            ))}
          </ul>
        )}
      </div>
      {viewing && <AttachmentViewer viewing={viewing} onClose={close} />}
    </div>
  );
}
