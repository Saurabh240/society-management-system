package com.gstech.saas.accounting.invoice.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Used for both "Issue Credit" and "Issue Refund" on a unit ledger. */
public record UnitAdjustmentRequest(
        LocalDate date,
        BigDecimal amount,
        String reason,
        String refundMethod,
        Long bankAccountId,
        String referenceNumber,
        String notes) {}
