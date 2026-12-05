package com.gstech.saas.accounting.ledger.dto;

public enum LedgerSourceType {
    INVOICE_CHARGE,
    PAYMENT_RECEIVED,
    /** Non-cash reduction of what a unit owes (recurring credit). */
    CREDIT,
    OTHER
}
