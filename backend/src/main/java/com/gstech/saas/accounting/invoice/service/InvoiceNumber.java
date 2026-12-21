package com.gstech.saas.accounting.invoice.service;

import com.gstech.saas.accounting.invoice.model.Invoice;

import java.time.ZoneOffset;

/** INV-{year}-{id, at least 3 digits}, e.g. INV-2026-001. Stable: uses the creation year. */
public final class InvoiceNumber {
    private InvoiceNumber() {}

    public static String of(Invoice i) {
        int year = i.getCreatedAt() != null
                ? i.getCreatedAt().atZone(ZoneOffset.UTC).getYear()
                : (i.getInvoiceDate() != null ? i.getInvoiceDate().getYear() : java.time.Year.now().getValue());
        return String.format("INV-%d-%03d", year, i.getId());
    }
}
