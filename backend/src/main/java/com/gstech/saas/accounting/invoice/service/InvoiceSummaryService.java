package com.gstech.saas.accounting.invoice.service;

import com.gstech.saas.accounting.coa.model.Coa;
import com.gstech.saas.accounting.coa.repository.CoaRepository;
import com.gstech.saas.accounting.invoice.model.Invoice;
import com.gstech.saas.accounting.ledger.dto.AccountingBasis;
import com.gstech.saas.accounting.ledger.model.Ledger;
import com.gstech.saas.accounting.ledger.repository.LedgerRepository;
import com.gstech.saas.platform.tenant.multitenancy.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

/** Account position of the unit at the moment an invoice was created. */
@Service
@RequiredArgsConstructor
public class InvoiceSummaryService {

    public record Summary(BigDecimal earlierCharges, BigDecimal paymentsReceived,
                          BigDecimal creditBefore, BigDecimal balanceDue) {}

    private final LedgerRepository ledgerRepository;
    private final CoaRepository coaRepository;

    public Summary compute(Invoice inv) {
        Long tenantId = TenantContext.get();
        BigDecimal charges = BigDecimal.ZERO;
        BigDecimal payments = BigDecimal.ZERO;

        Coa ar = coaRepository.findByTenantIdAndAccountCodeAndIsDeletedFalse(tenantId, "1100").orElse(null);
        if (ar != null) {
            for (Ledger l : ledgerRepository.findUnitAccountRows(
                    tenantId, inv.getUnitId(), ar.getId(), AccountingBasis.ACCRUAL)) {
                boolean earlier = inv.getJournalId() != null
                        ? (l.getJournalId() != null && l.getJournalId() < inv.getJournalId())
                        : (l.getDate() != null && l.getDate().isBefore(inv.getInvoiceDate()));
                if (earlier) {
                    charges = charges.add(l.getDebit());
                    payments = payments.add(l.getCredit());
                }
            }
        }
        BigDecimal credit = payments.subtract(charges).max(BigDecimal.ZERO);
        BigDecimal paid = inv.getAmountPaid() == null ? BigDecimal.ZERO : inv.getAmountPaid();
        BigDecimal due = inv.getTotalAmount().subtract(credit.min(inv.getTotalAmount())).subtract(paid).max(BigDecimal.ZERO);
        return new Summary(charges, payments, credit, due);
    }
}
