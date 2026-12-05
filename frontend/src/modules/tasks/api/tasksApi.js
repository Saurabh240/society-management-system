import httpClient from "@/api/httpClient";

const BASE = "/api/v1/tasks";
const unwrap = (res) => res.data?.data ?? res.data;

export const getTasks = (status) =>
  httpClient.get(BASE, { params: status ? { status } : {} }).then(unwrap);
export const getTask = (id) => httpClient.get(`${BASE}/${id}`).then(unwrap);
export const createTask = (data) => httpClient.post(BASE, data).then(unwrap);
export const updateTask = (id, data) => httpClient.put(`${BASE}/${id}`, data).then(unwrap);
export const setTaskStatus = (id, status) =>
  httpClient.put(`${BASE}/${id}/status`, { status }).then(unwrap);
export const deleteTask = (id) => httpClient.delete(`${BASE}/${id}`);

export const getAssignees = () => httpClient.get(`${BASE}/assignees`).then(unwrap);

export const getCategories = () => httpClient.get(`${BASE}/categories`).then(unwrap);
export const createCategory = (name) => httpClient.post(`${BASE}/categories`, { name }).then(unwrap);
export const renameCategory = (id, name) => httpClient.put(`${BASE}/categories/${id}`, { name }).then(unwrap);
export const deleteCategory = (id) => httpClient.delete(`${BASE}/categories/${id}`);

export const getRecurringTasks = () => httpClient.get(`${BASE}/recurring`).then(unwrap);
export const createRecurringTask = (data) => httpClient.post(`${BASE}/recurring`, data).then(unwrap);
export const stopRecurringTask = (id) => httpClient.delete(`${BASE}/recurring/${id}`);

export const getNotificationSettings = () => httpClient.get(`${BASE}/notification-settings`).then(unwrap);
export const saveNotificationSettings = (settings) =>
  httpClient.put(`${BASE}/notification-settings`, { settings }).then(unwrap);

export const errorMessage = (err, fallback = "Something went wrong. Please try again.") =>
  err?.response?.data?.error || err?.response?.data?.message || err?.message || fallback;

export const todayISO = () => {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
};

export const fmtDate = (iso) => {
  if (!iso) return "-";
  const [y, m, d] = iso.split("-");
  return `${m}/${d}/${y}`;
};
