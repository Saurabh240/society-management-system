import axios from "axios";
import { toast } from "react-toastify";
import { getAccessToken, setToken, clearStorage } from "../shared/utils/storage";
import { getViewTenant } from "../platform/admin/viewTenant";

// Empty string = same origin (production behind nginx, which proxies the API).
export const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? "";

const httpClient = axios.create({
  baseURL: API_BASE_URL,
  headers: { "Content-Type": "application/json" },
  withCredentials: true,
});

// Request Interceptor
httpClient.interceptors.request.use((config) => {
  const token = getAccessToken();
  if (token && !config.url.includes("/login") && !config.url.includes("/register") && !config.url.includes("/reset-password")) {
    config.headers.Authorization = `Bearer ${token}`;
  }

  // Platform admin looking at one tenant (read-only support view)
  const view = localStorage.getItem("role") === "PLATFORM_ADMIN" ? getViewTenant() : null;
  if (view && token) {
    const method = (config.method || "get").toLowerCase();
    if (!["get", "head", "options"].includes(method)) {
      const message = "Read-only access: changes are not allowed while viewing a tenant.";
      return Promise.reject(Object.assign(new Error(message), { response: { status: 403, data: { message } } }));
    }
    config.headers["X-View-Tenant-Id"] = String(view.id);
  }
  return config;
});

// Response Interceptor
httpClient.interceptors.response.use(
    (response) => response,
    async (error) => {
      const originalRequest = error.config;

      // A 401 from login/register/refresh is a real answer ("wrong password", "refresh
      // expired"), not an expired access token — don't try to refresh or hard-redirect,
      // otherwise the login page reloads before it can show the error.
      const url = originalRequest?.url || "";
      const isAuthCall = ["/users/login", "/users/register", "/users/refresh"].some((p) => url.includes(p));

      if (error.response?.status === 401 && !originalRequest._retry && !isAuthCall) {
        originalRequest._retry = true;

        try {

          const res = await axios.post(
              `${import.meta.env.VITE_API_BASE_URL ?? ""}/users/refresh`,
              {},
              { withCredentials: true }
          );

          const { accessToken } = res.data;
          setToken(accessToken);

          originalRequest.headers.Authorization = `Bearer ${accessToken}`;
          return httpClient(originalRequest);
        } catch (refreshError) {
          console.log("REFRESH FAILED:", refreshError.response);
          clearStorage();
          window.location.href = "/login";
          return Promise.reject(refreshError);
        }
      }

      // Issue 10: a failed save must always say so on screen, not only turn a field red.
      // Page-level toasts with the same text are de-duplicated (see main.jsx).
      const method = (originalRequest?.method || "get").toLowerCase();
      const status = error.response?.status;
      if (method !== "get" && status && status !== 401 && !isAuthCall && !originalRequest?.silent) {
        const d = error.response?.data;
        const fieldErrors = d?.errors && typeof d.errors === "object" ? Object.values(d.errors).join(", ") : null;
        const msg = d?.message || d?.error || fieldErrors;
        if (typeof msg === "string" && msg) toast.error(msg, { toastId: msg });
      }
      return Promise.reject(error);
    }
);

export default httpClient;