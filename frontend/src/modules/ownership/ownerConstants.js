// Board member positions (Issue 7)
export const BOARD_DESIGNATIONS = [
  { label: "Board Member", value: "BOARD_MEMBER" },
  { label: "President", value: "PRESIDENT" },
  { label: "Vice President", value: "VICE_PRESIDENT" },
  { label: "Secretary", value: "SECRETARY" },
  { label: "Treasurer", value: "TREASURER" },
];
export const designationLabel = (v) =>
  BOARD_DESIGNATIONS.find((d) => d.value === v)?.label || (v ? v.charAt(0) + v.slice(1).toLowerCase() : "");

export const todayISO = () => {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
};
