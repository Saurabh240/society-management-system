import httpClient from "@/api/httpClient";

const unwrap = (r) => r.data?.data ?? r.data;
const base = "/api/v1/accounting/recurring-entries";

export const getRecurringEntries = (kind) =>
  httpClient.get(base, { params: kind ? { kind } : {} }).then(unwrap);
export const createRecurringEntry = (data) => httpClient.post(base, data).then(unwrap);
export const pauseRecurringEntry = (id) => httpClient.post(`${base}/${id}/pause`).then(unwrap);
export const resumeRecurringEntry = (id) => httpClient.post(`${base}/${id}/resume`).then(unwrap);
export const deleteRecurringEntry = (id) => httpClient.delete(`${base}/${id}`);
