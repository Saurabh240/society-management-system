package com.gstech.saas.accounting.recurring.model;

public enum RecurringEndType {
    /** Runs until someone ends it. */
    NEVER,
    /** Stops after a fixed number of postings. */
    AFTER_OCCURRENCES,
    /** Stops once the next date would fall after the end date. */
    ON_DATE
}
