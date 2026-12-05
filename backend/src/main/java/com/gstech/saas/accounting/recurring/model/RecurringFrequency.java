package com.gstech.saas.accounting.recurring.model;

import java.time.LocalDate;

public enum RecurringFrequency {
    WEEKLY, MONTHLY, QUARTERLY, SEMI_ANNUALLY, ANNUALLY;

    /** Date of the n-th occurrence (0 = first), always counted from the start date so month ends never drift. */
    public LocalDate dateOf(LocalDate start, int n) {
        return switch (this) {
            case WEEKLY        -> start.plusWeeks(n);
            case MONTHLY       -> start.plusMonths(n);
            case QUARTERLY     -> start.plusMonths(3L * n);
            case SEMI_ANNUALLY -> start.plusMonths(6L * n);
            case ANNUALLY      -> start.plusYears(n);
        };
    }
}
