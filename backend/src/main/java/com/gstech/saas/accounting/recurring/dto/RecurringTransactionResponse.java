package com.gstech.saas.accounting.recurring.dto;

import com.gstech.saas.accounting.recurring.model.*;

import java.math.BigDecimal;
import java.time.LocalDate;

public record RecurringTransactionResponse(
        Long id,
        Long unitId,
        RecurringType type,
        Long accountId,
        String accountName,
        String memo,
        BigDecimal amount,
        RecurringFrequency frequency,
        LocalDate startDate,
        RecurringEndType endType,
        Integer occurrences,
        LocalDate endDate,
        int postDaysInAdvance,
        LocalDate nextDate,
        int occurrencesPosted,
        RecurringStatus status,
        LocalDate lastRunDate,
        String lastRunMessage,
        int paymentDueDays
) {}
