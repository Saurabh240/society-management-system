import axios from "axios";
import httpClient, { API_BASE_URL } from "../../api/httpClient";

// Public: no auth header, so a stale token on the browser can never break the form.
export const submitDemoRequest = (payload) =>
  axios.post(`${API_BASE_URL}/public/demo-requests`, payload);

export const listDemoRequests = () =>
  httpClient.get("/platform/demo-requests").then((r) => r.data);

export const updateDemoRequest = (id, body) =>
  httpClient.put(`/platform/demo-requests/${id}/status`, body).then((r) => r.data);

export const createDemoAccount = (id, days) =>
  httpClient.post(`/platform/demo-requests/${id}/create-account`, { days }).then((r) => r.data);
