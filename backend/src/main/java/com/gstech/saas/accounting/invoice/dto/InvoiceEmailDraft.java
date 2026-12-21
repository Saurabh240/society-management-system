package com.gstech.saas.accounting.invoice.dto;

import java.util.List;

public record InvoiceEmailDraft(
        List<Recipient> recipients,
        String subject,
        String message,
        String attachmentName,
        long attachmentBytes
) {
    public record Recipient(String name, String email) {}
}
