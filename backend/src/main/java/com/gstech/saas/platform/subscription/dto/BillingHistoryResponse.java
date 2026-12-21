package com.gstech.saas.platform.subscription.dto;

import java.util.List;

/** Billing tab: card on file, subscription invoices and the payments made for them. */
public record BillingHistoryResponse(
        boolean providerConfigured,
        Card card,
        boolean cancellable,
        List<InvoiceRow> invoices,
        double totalPaid
) {
    public record Card(String brand, String last4) {}

    public record InvoiceRow(
            String number, String periodStart, String periodEnd, String issued, Integer units,
            double amount, String status, String pdfUrl, String paymentRef, String paidAt
    ) {}
}
