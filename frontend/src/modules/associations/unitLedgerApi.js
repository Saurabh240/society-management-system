import httpClient from "../../api/httpClient";

export const getUnitLedgerSummary = (unitId) =>
    httpClient.get(`/api/v1/units/${unitId}/ledger/summary`);

export const getUnitLedgerTransactions = (unitId, params = {}) => {
  const clean = Object.fromEntries(
      Object.entries(params).filter(([, v]) => v !== "" && v !== null && v !== undefined)
  );
  return httpClient.get(`/api/v1/units/${unitId}/ledger`, { params: clean });
};

/** Fetches the invoice PDF and saves it in the browser. */
export const downloadInvoicePdf = async (unitId, invoiceId, filename) => {
    const res = await httpClient.get(`/api/v1/units/${unitId}/invoices/${invoiceId}/pdf`, { responseType: "blob" });
    const url = URL.createObjectURL(new Blob([res.data], { type: "application/pdf" }));
    const a = document.createElement("a");
    a.href = url;
    a.download = filename || `INV-${invoiceId}.pdf`;
    document.body.appendChild(a);
    a.click();
    a.remove();
    URL.revokeObjectURL(url);
};

/** E-mails the invoice PDF to the unit's current owners; resolves to the list of addresses. */
export const emailInvoice = (unitId, invoiceId, payload) =>
    httpClient.post(`/api/v1/units/${unitId}/invoices/${invoiceId}/email`, payload ?? null).then((r) => r.data?.data ?? []);

export const getInvoiceEmailDraft = (unitId, invoiceId) =>
    httpClient.get(`/api/v1/units/${unitId}/invoices/${invoiceId}/email-draft`).then((r) => r.data?.data ?? r.data);

export const getInvoiceDetail = (unitId, invoiceId) =>
    httpClient.get(`/api/v1/units/${unitId}/invoices/${invoiceId}`).then((r) => r.data?.data ?? r.data);

export const updateInvoice = (unitId, invoiceId, data) =>
    httpClient.put(`/api/v1/units/${unitId}/invoices/${invoiceId}`, data);

export const deleteInvoice = (unitId, invoiceId) =>
    httpClient.delete(`/api/v1/units/${unitId}/invoices/${invoiceId}`);

export const updateInvoicePayment = (unitId, paymentId, data) =>
    httpClient.put(`/api/v1/units/${unitId}/invoices/payments/${paymentId}`, data);

export const issueUnitCredit = (unitId, data) =>
    httpClient.post(`/api/v1/units/${unitId}/credits`, data);

export const issueUnitRefund = (unitId, data) =>
    httpClient.post(`/api/v1/units/${unitId}/refunds`, data);

export const createUnitInvoice = (unitId, data) =>
    httpClient.post(`/api/v1/units/${unitId}/invoices`, data);

export const getUnitInvoices = (unitId) =>
    httpClient.get(`/api/v1/units/${unitId}/invoices`);

// Record payment against an invoice: POST /api/v1/units/{unitId}/invoices/{invoiceId}/payments
export const recordInvoicePayment = (unitId, invoiceId, data) =>
    httpClient.post(`/api/v1/units/${unitId}/invoices/${invoiceId}/payments`, data);

// Get payment history for an invoice: GET /api/v1/units/{unitId}/invoices/{invoiceId}/payments
export const getInvoicePayments = (unitId, invoiceId) =>
    httpClient.get(`/api/v1/units/${unitId}/invoices/${invoiceId}/payments`);

// Record a payment. Two call shapes:
//   recordUnitPayment(unitId, invoiceId, data)       -> pays that one invoice
//   recordUnitPayment(unitId, { invoiceId?, ...data }) -> with invoiceId pays that invoice;
//     without it, POSTs to /api/v1/units/{unitId}/payments, where the backend applies
//     the amount FIFO across the unit's unpaid invoices (oldest first).
// (This used to guess an invoice client-side, comparing status to "PARTIAL" — the
// backend value is PARTIALLY_PAID — and could pick an already-PAID invoice.)
export const recordUnitPayment = async (unitId, invoiceIdOrData, maybeData) => {
  if (maybeData !== undefined) {
    return recordInvoicePayment(unitId, invoiceIdOrData, maybeData);
  }
  const { invoiceId, ...payload } = invoiceIdOrData || {};
  if (invoiceId) {
    return recordInvoicePayment(unitId, invoiceId, payload);
  }
  return httpClient.post(`/api/v1/units/${unitId}/payments`, payload);
};

export const getCoaAccounts = () =>
    httpClient.get("/api/v1/accounting/coa");

// ── Recurring transactions (charge / payment / credit) ───────────────────────
export const getRecurringTransactions = (unitId) =>
    httpClient.get(`/api/v1/units/${unitId}/recurring-transactions`);

export const createRecurringTransaction = (unitId, data) =>
    httpClient.post(`/api/v1/units/${unitId}/recurring-transactions`, data);

export const updateRecurringTransaction = (unitId, id, data) =>
    httpClient.put(`/api/v1/units/${unitId}/recurring-transactions/${id}`, data);

export const pauseRecurringTransaction = (unitId, id) =>
    httpClient.post(`/api/v1/units/${unitId}/recurring-transactions/${id}/pause`);

export const resumeRecurringTransaction = (unitId, id) =>
    httpClient.post(`/api/v1/units/${unitId}/recurring-transactions/${id}/resume`);

export const postNextRecurringTransaction = (unitId, id) =>
    httpClient.post(`/api/v1/units/${unitId}/recurring-transactions/${id}/post-next`);

export const endRecurringTransaction = (unitId, id) =>
    httpClient.delete(`/api/v1/units/${unitId}/recurring-transactions/${id}`);
