package com.gstech.saas.accounting.invoice.dto;

import com.gstech.saas.accounting.invoice.model.InvoiceStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Everything the View / Edit Invoice screens and the PDF need. */
public record InvoiceDetailResponse(
        Long id,
        String invoiceNumber,
        Long unitId,
        String unitNumber,
        Long associationId,
        String associationName,
        String address,
        LocalDate invoiceDate,
        LocalDate dueDate,
        BigDecimal totalAmount,
        BigDecimal amountPaid,
        InvoiceStatus status,
        String notes,
        List<InvoiceLineItemResponse> lineItems,
        BigDecimal earlierCharges,
        BigDecimal paymentsReceived,
        BigDecimal creditBefore,
        BigDecimal balanceDue,
        boolean editable
) {}
