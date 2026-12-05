import httpClient from "../../api/httpClient";

export const selectPlan = (plan) =>
  httpClient.post("/api/v1/plan/select", { plan });

export const getPlanStatus = () =>
  httpClient.get("/api/v1/plan/status");

export const getSubscription = () =>
  httpClient.get("/api/v1/plan");

export const getPricing = () =>
  httpClient.get("/api/v1/plan/pricing");

// plan: BASIC | STANDARD | PREMIUM, units: how many units the account manages
export const startCheckout = (plan, units) =>
  httpClient.post("/api/v1/plan/checkout", { plan, units });

export const confirmCheckout = (sessionId) =>
  httpClient.post("/api/v1/plan/checkout/confirm", null, { params: { sessionId } });
