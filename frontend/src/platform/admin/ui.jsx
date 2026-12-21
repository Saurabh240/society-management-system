/* eslint-disable react-refresh/only-export-components */
import { useEffect } from "react";
import { X } from "lucide-react";

export const inputCls =
  "w-full border border-neutral-300 rounded-md px-3 py-2 text-sm bg-white text-neutral-900 placeholder:text-neutral-400 " +
  "focus:outline-none focus:ring-2 focus:ring-[var(--color-primary)] disabled:bg-neutral-100 disabled:text-neutral-500";

export function Field({ label, required, hint, children }) {
  return (
    <div>
      {label && (
        <label className="block text-xs font-medium text-neutral-700 mb-1.5">
          {label}
          {required && <span className="text-red-600 ml-0.5">*</span>}
        </label>
      )}
      {children}
      {hint && <p className="text-xs text-neutral-500 mt-1">{hint}</p>}
    </div>
  );
}

export function PButton({ variant = "dark", className = "", children, ...props }) {
  const styles = {
    dark: "bg-[var(--color-primary)] text-white hover:bg-[var(--color-primary-hover)]",
    outline: "bg-white text-neutral-900 border border-neutral-300 hover:bg-neutral-100",
    danger: "bg-red-600 text-white hover:bg-red-700",
  };
  return (
    <button
      type="button"
      className={`inline-flex items-center justify-center gap-2 px-4 py-2 rounded-md text-sm font-medium transition disabled:opacity-60 disabled:cursor-not-allowed ${styles[variant]} ${className}`}
      {...props}
    >
      {children}
    </button>
  );
}

export function PModal({ title, onClose, children, footer, width = "max-w-lg" }) {
  useEffect(() => {
    const onKey = (e) => e.key === "Escape" && onClose();
    document.addEventListener("keydown", onKey);
    return () => document.removeEventListener("keydown", onKey);
  }, [onClose]);

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4">
      <div className="absolute inset-0 bg-black/50" onClick={onClose} />
      <div className={`relative bg-white rounded-md shadow-xl w-full ${width} max-h-[92vh] flex flex-col`}>
        <div className="flex items-center justify-between px-6 py-4 border-b border-neutral-200">
          <h2 className="text-base font-medium text-neutral-900">{title}</h2>
          <button type="button" onClick={onClose} className="text-neutral-500 hover:text-neutral-900" aria-label="Close">
            <X size={18} />
          </button>
        </div>
        <div className="px-6 py-5 overflow-y-auto space-y-4">{children}</div>
        {footer && (
          <div className="px-6 py-4 border-t border-neutral-200 flex justify-end gap-3">{footer}</div>
        )}
      </div>
    </div>
  );
}

export function Toggle({ checked, onChange, label, disabled }) {
  return (
    <label className={`inline-flex items-center gap-3 ${disabled ? "opacity-60" : "cursor-pointer"}`}>
      <button
        type="button"
        role="switch"
        aria-checked={checked}
        disabled={disabled}
        onClick={() => onChange(!checked)}
        className={`relative w-11 h-6 rounded-sm transition ${checked ? "bg-[var(--color-primary)]" : "bg-neutral-300"}`}
      >
        <span
          className={`absolute top-1 h-4 w-4 bg-white rounded-sm transition-all ${checked ? "left-6" : "left-1"}`}
        />
      </button>
      <span className="text-xs text-neutral-800">{label}</span>
    </label>
  );
}

export function Pill({ children, tone = "neutral" }) {
  const tones = {
    neutral: "bg-neutral-100 text-neutral-700 border-neutral-300",
    gray: "bg-neutral-200 text-neutral-800 border-neutral-400",
    red: "bg-red-50 text-red-700 border-red-200",
    green: "bg-green-50 text-green-700 border-green-200",
  };
  return (
    <span className={`inline-block px-2 py-0.5 text-[11px] border rounded-sm ${tones[tone]}`}>{children}</span>
  );
}

export function PageTitle({ title, children }) {
  return (
    <div className="flex items-center justify-between gap-4 mb-6 flex-wrap">
      <h1 className="text-2xl text-neutral-900">{title}</h1>
      <div className="flex items-center gap-3">{children}</div>
    </div>
  );
}

export const th = "text-left text-xs font-medium text-neutral-700 px-4 py-3 whitespace-nowrap";
export const td = "px-4 py-3.5 text-sm text-neutral-800 align-middle";

export const PLAN_LABEL = { FREE: "Free", BASIC: "Basic", STANDARD: "Standard", PREMIUM: "Premium" };
