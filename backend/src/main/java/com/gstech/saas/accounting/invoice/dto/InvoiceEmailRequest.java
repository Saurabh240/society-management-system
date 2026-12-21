package com.gstech.saas.accounting.invoice.dto;

import java.util.List;

/** Optional body of POST .../invoices/{id}/email. Empty "to" = all current owners with an e-mail. */
public record InvoiceEmailRequest(List<String> to, String subject, String message) {}
