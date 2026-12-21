import httpClient from "../../api/httpClient";

// Every call rejects with { message, status } so pages can toast err.message.
const call = async (request) => {
  try {
    const res = await request;
    return res.data;
  } catch (e) {
    const d = e.response?.data;
    throw {
      message: d?.message || d?.error || e.message || "Something went wrong. Please try again.",
      status: e.response?.status,
    };
  }
};

const base = "/platform/admin";

// my account
export const getMe = () => call(httpClient.get(`${base}/me`));
export const updateMe = (body) => call(httpClient.put(`${base}/me`, body));
export const changeMyPassword = (body) => call(httpClient.post(`${base}/me/password`, body));

// dashboard / tenants / subscriptions
export const getPlatformStats = () => call(httpClient.get(`${base}/dashboard`));
export const listTenants = () => call(httpClient.get(`${base}/tenants`));
export const createTenant = (body) => call(httpClient.post(`${base}/tenants`, body));
export const updateTenant = (id, body) => call(httpClient.put(`${base}/tenants/${id}`, body));
export const listSubscriptions = () => call(httpClient.get(`${base}/subscriptions`));

// maintenance notices (banner + e-mail to tenant admins)
export const listMaintenance = () => call(httpClient.get(`${base}/maintenance`));
export const createMaintenance = (body) => call(httpClient.post(`${base}/maintenance`, body));
export const updateMaintenance = (id, body) => call(httpClient.put(`${base}/maintenance/${id}`, body));
export const setMaintenanceBanner = (id, enabled) => call(httpClient.put(`${base}/maintenance/${id}/banner`, null, { params: { enabled } }));
export const sendMaintenanceEmail = (id) => call(httpClient.post(`${base}/maintenance/${id}/send-email`));
export const deleteMaintenance = (id) => call(httpClient.delete(`${base}/maintenance/${id}`));

// platform users and roles
export const listPlatformUsers = () => call(httpClient.get(`${base}/users`));
export const createPlatformUser = (body) => call(httpClient.post(`${base}/users`, body));
export const updatePlatformUser = (id, body) => call(httpClient.put(`${base}/users/${id}`, body));
export const deletePlatformUser = (id) => call(httpClient.delete(`${base}/users/${id}`));
export const listPlatformRoles = () => call(httpClient.get(`${base}/roles`));
export const createPlatformRole = (body) => call(httpClient.post(`${base}/roles`, body));
export const updatePlatformRole = (id, body) => call(httpClient.put(`${base}/roles/${id}`, body));
export const deletePlatformRole = (id) => call(httpClient.delete(`${base}/roles/${id}`));

// tenant dashboard numbers (also used by the read-only tenant view)
export const getTenantSummary = () => call(httpClient.get("/api/v1/dashboard/summary"));
