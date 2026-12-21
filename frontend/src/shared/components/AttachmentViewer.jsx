import { X, Download } from "lucide-react";

/**
 * Popup that shows an attachment's content (Issue 28).
 * `viewing` = { name, type, url } where url is a blob/object URL; null/undefined when closed.
 * The caller owns (and revokes) the URL.
 */
export default function AttachmentViewer({ viewing, onClose }) {
  if (!viewing) return null;
  const { name, type = "", url } = viewing;
  const lower = (name || "").toLowerCase();
  const isImage = type.startsWith("image/") || /\.(png|jpe?g|gif|webp|bmp|svg)$/.test(lower);
  const isPdf = type === "application/pdf" || lower.endsWith(".pdf");
  const isText = type.startsWith("text/") || /\.(txt|csv|log)$/.test(lower);

  return (
    <div className="fixed inset-0 z-[10000] bg-black/60 flex items-center justify-center p-4" onClick={onClose}>
      <div className="bg-white rounded-xl shadow-2xl w-full max-w-4xl h-[85vh] flex flex-col" onClick={(e) => e.stopPropagation()}>
        <div className="flex items-center justify-between gap-3 px-5 py-3 border-b border-gray-200">
          <h3 className="font-semibold text-gray-900 truncate">{name}</h3>
          <div className="flex items-center gap-2 shrink-0">
            <a
              href={url}
              download={name}
              className="inline-flex items-center gap-1 text-sm font-medium text-blue-800 border border-gray-300 rounded-md px-3 py-1.5 hover:bg-gray-50"
            >
              <Download size={14} /> Download
            </a>
            <button type="button" onClick={onClose} className="p-1.5 text-gray-500 hover:text-gray-900" aria-label="Close">
              <X size={20} />
            </button>
          </div>
        </div>
        <div className="flex-1 overflow-auto bg-gray-100 flex items-center justify-center">
          {isImage ? (
            <img src={url} alt={name} className="max-w-full max-h-full object-contain" />
          ) : isPdf || isText ? (
            <iframe title={name} src={url} className="w-full h-full bg-white" />
          ) : (
            <div className="text-center text-gray-600 p-8">
              <p className="font-medium mb-1">Preview isn't available for this file type.</p>
              <p className="text-sm">Use Download to open it.</p>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
