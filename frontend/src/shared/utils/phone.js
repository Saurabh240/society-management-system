// Phone helpers: numbers are stored as 10 digits and shown as (586) 843-7617.
export const phoneDigits = (value) => String(value ?? "").replace(/\D/g, "").slice(0, 10);

export function formatPhone(value) {
  if (value === null || value === undefined || value === "") return "";
  let d = String(value).replace(/\D/g, "");
  if (d.length === 11 && d.startsWith("1")) d = d.slice(1);
  if (d.length !== 10) return String(value);
  return `(${d.slice(0, 3)}) ${d.slice(3, 6)}-${d.slice(6)}`;
}

// Live-typing format: (586) 843-7617 as the user types.
export function formatPhoneInput(value) {
  const d = phoneDigits(value);
  if (d.length === 0) return "";
  if (d.length <= 3) return `(${d}`;
  if (d.length <= 6) return `(${d.slice(0, 3)}) ${d.slice(3)}`;
  return `(${d.slice(0, 3)}) ${d.slice(3, 6)}-${d.slice(6)}`;
}

export const PHONE_ERROR = "Phone number must be 10 digits";
// Empty is allowed here; required-ness is the caller's job.
export const isValidPhone = (value) => {
  const d = String(value ?? "").replace(/\D/g, "");
  return d.length === 0 || d.length === 10;
};
