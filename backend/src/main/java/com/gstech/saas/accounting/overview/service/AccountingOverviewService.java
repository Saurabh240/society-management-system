package com.gstech.saas.accounting.overview.service;

import com.gstech.saas.accounting.bills.repository.BillRepository;
import com.gstech.saas.accounting.coa.dto.AccountType;
import com.gstech.saas.accounting.invoice.repository.InvoiceRepository;
import com.gstech.saas.accounting.ledger.dto.AccountingBasis;
import com.gstech.saas.accounting.ledger.repository.LedgerRepository;
import com.gstech.saas.accounting.overview.dto.AccountingOverviewResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;

@Service
@RequiredArgsConstructor
public class AccountingOverviewService {

    private final LedgerRepository ledgerRepository;
    private final BillRepository billRepository;
    private final InvoiceRepository invoiceRepository;

    /**
     * Revenue / expenses come from the ledger lines of ONE accounting basis (every
     * journal is stored once per basis, so summing all lines double counts), net of
     * reversals. Receivables and payables are the unpaid balances of invoices and bills.
     */
    public AccountingOverviewResponse getOverview(
            Long tenantId,
            Long associationId,
            LocalDate from,
            LocalDate to,
            AccountingBasis basis) {

        AccountingBasis b = basis != null ? basis : AccountingBasis.ACCRUAL;

        BigDecimal totalRevenue = ledgerRepository.sumNetCreditByAccountTypeAndBasis(
                tenantId, AccountType.INCOME, associationId, from, to, b);

        BigDecimal totalExpenses = ledgerRepository.sumNetDebitByAccountTypeAndBasis(
                tenantId, AccountType.EXPENSES, associationId, from, to, b);

        BigDecimal receivables = invoiceRepository.sumOutstandingByTenant(tenantId, associationId);
        BigDecimal payables = billRepository.sumOutstandingPayables(tenantId, associationId);

        return new AccountingOverviewResponse(
                totalRevenue,
                totalExpenses,
                totalRevenue.subtract(totalExpenses),
                payables,
                receivables,
                payables,
                b.name()
        );
    }
}
