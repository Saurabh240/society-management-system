package com.gstech.saas.accounting.recurring.dto;

import com.gstech.saas.accounting.recurring.model.RecurringEndType;
import com.gstech.saas.accounting.recurring.model.RecurringFrequency;
import com.gstech.saas.accounting.recurring.model.RecurringType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record RecurringTransactionRequest(
        @NotNull(message = "Type is required") RecurringType type,
        /** Required for CHARGE and CREDIT. */
        Long incomeAccountId,
        /** Required for PAYMENT. */
        Long bankAccountId,
        @Size(max = 255) String memo,
        @NotNull(message = "Amount is required") @Positive(message = "Amount must be greater than zero") BigDecimal amount,
        @NotNull(message = "Frequency is required") RecurringFrequency frequency,
        @NotNull(message = "First transaction date is required") LocalDate startDate,
        @NotNull(message = "Duration is required") RecurringEndType endType,
        Integer occurrences,
        LocalDate endDate,
        /** Days before the transaction date that it is created (0-90, default 15). */
        Integer postDaysInAdvance,
        /** CHARGE: invoice due date = transaction date + this many days (default 0). */
        Integer paymentDueDays
) {}
