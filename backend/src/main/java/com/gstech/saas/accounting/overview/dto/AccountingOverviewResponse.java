package com.gstech.saas.accounting.overview.dto;

import java.math.BigDecimal;

public record AccountingOverviewResponse(
    BigDecimal totalRevenue,
    BigDecimal totalExpenses,
    BigDecimal netIncome,
    /** Total still to be paid (receivables are not included): bills owed to vendors. */
    BigDecimal outstanding,
    /** Owners still owe the association this much (unpaid invoice balances). */
    BigDecimal receivables,
    /** The association still owes vendors this much (open bill balances). */
    BigDecimal payables,
    String basis
) {}
