package com.gstech.saas.accounting.ledger.service;

import com.gstech.saas.accounting.coa.model.Coa;
import com.gstech.saas.accounting.coa.repository.CoaRepository;
import com.gstech.saas.accounting.ledger.dto.AccountingBasis;
import com.gstech.saas.accounting.ledger.dto.LedgerSourceType;
import com.gstech.saas.accounting.ledger.dto.UnitLedgerEntryResponse;
import com.gstech.saas.accounting.ledger.dto.UnitLedgerSummaryResponse;
import com.gstech.saas.accounting.ledger.dto.UnitLedgerTransactionType;
import com.gstech.saas.accounting.ledger.model.Ledger;
import com.gstech.saas.accounting.ledger.repository.LedgerRepository;
import com.gstech.saas.accounting.ledger.specification.LedgerSpecification;
import com.gstech.saas.platform.tenant.multitenancy.TenantContext;
import com.gstech.saas.associations.unit.model.Unit;
import com.gstech.saas.associations.unit.repository.UnitRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UnitLedgerServiceImpl implements UnitLedgerService {

    private final UnitRepository unitRepository;
    private final LedgerRepository ledgerRepository;
    private final CoaRepository coaRepository;
    private final com.gstech.saas.accounting.invoice.repository.InvoiceRepository invoiceRepository;
    private final com.gstech.saas.accounting.invoice.repository.InvoicePaymentRepository invoicePaymentRepository;

    private static final String AR_ACCOUNT_CODE = "1100";

    // ===== SUMMARY =====
    @Override
    public UnitLedgerSummaryResponse getSummary(Long unitId) {

        Long tenantId = TenantContext.get();

        Unit unit = unitRepository.findByIdAndTenantId(unitId, tenantId)
                .orElseThrow(() -> new EntityNotFoundException("Unit not found"));

        // Scoped to this unit's own ACCRUAL-basis lines so it mirrors exactly how
        // Unit.balance is maintained (+ on invoice, - on payment):
        // totalCharges - totalPayments always reconciles with the current balance.
        BigDecimal totalCharges = ledgerRepository.sumDebitByUnitBasisAndSourceType(
                tenantId, unitId, AccountingBasis.ACCRUAL, LedgerSourceType.INVOICE_CHARGE);

        // Credits lower the balance just like payments, so they count with them.
        BigDecimal totalPayments = ledgerRepository.sumCreditByUnitBasisAndSourceType(
                tenantId, unitId, AccountingBasis.ACCRUAL, LedgerSourceType.PAYMENT_RECEIVED)
                .add(ledgerRepository.sumCreditByUnitBasisAndSourceType(
                        tenantId, unitId, AccountingBasis.ACCRUAL, LedgerSourceType.CREDIT));

        return new UnitLedgerSummaryResponse(
                unit.getBalance(),
                totalCharges,
                totalPayments
        );
    }

    // ===== TRANSACTIONS =====
    @Override
    public Page<UnitLedgerEntryResponse> getTransactions(
            Long unitId,
            LocalDate from,
            LocalDate to,
            UnitLedgerTransactionType type,
            Pageable pageable) {

        Long tenantId = TenantContext.get();

        Unit unit = unitRepository.findByIdAndTenantId(unitId, tenantId)
                .orElseThrow(() -> new EntityNotFoundException("Unit not found"));

        Long associationId = unit.getAssociation().getId();

        // A unit's ledger is its Accounts-Receivable account, nothing else. An
        // invoice is posted as: Dr A/R (the charge) + Cr Income (one line per
        // item), and a payment as Dr Cash + Cr A/R + Cr Income (cash basis).
        // Listing every line made one invoice appear as two rows (the A/R debit
        // AND the income credit, netting the running balance back to zero) and
        // each payment as three. Restricting to the A/R account on the ACCRUAL
        // basis yields exactly one row per charge and one per payment, and the
        // running balance then matches the unit's balance.
        List<Long> arAccountIds = coaRepository
                .findByTenantIdAndAccountCodeAndIsDeletedFalse(tenantId, AR_ACCOUNT_CODE)
                .map(c -> List.of(c.getId()))
                .orElse(null);

        Page<Ledger> ledgerPage = ledgerRepository.findAll(
                LedgerSpecification.withFilters(
                        tenantId,
                        associationId,
                        arAccountIds,
                        from,
                        to,
                        AccountingBasis.ACCRUAL,
                        unitId
                ),
                pageable
        );

        List<Ledger> filtered = ledgerPage.stream()
                .filter(l -> {
                    boolean isPayment = l.getSourceType() == LedgerSourceType.PAYMENT_RECEIVED
                            || l.getSourceType() == LedgerSourceType.CREDIT;
                    if (type == UnitLedgerTransactionType.CHARGE)
                        return !isPayment;
                    if (type == UnitLedgerTransactionType.PAYMENT)
                        return isPayment;
                    return true;
                })
                .sorted(Comparator.comparing(Ledger::getDate).thenComparing(Ledger::getId))
                .toList();

        Set<Long> accountIds = filtered.stream()
                .map(Ledger::getAccountId)
                .collect(Collectors.toSet());

        Map<Long, String> accountNameMap =
                coaRepository.findByTenantIdAndIdInAndIsDeletedFalse(tenantId, accountIds)
                        .stream()
                        .collect(Collectors.toMap(Coa::getId, Coa::getAccountName));

        // Map ledger rows back to the invoice / payment that produced them (via journal id)
        Set<Long> journalIds = filtered.stream().map(Ledger::getJournalId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, com.gstech.saas.accounting.invoice.model.Invoice> invoiceByJournal = new HashMap<>();
        Map<Long, com.gstech.saas.accounting.invoice.model.InvoicePayment> paymentByJournal = new HashMap<>();
        if (!journalIds.isEmpty()) {
            invoiceRepository.findByTenantIdAndJournalIdIn(tenantId, journalIds)
                    .forEach(i -> invoiceByJournal.put(i.getJournalId(), i));
            invoicePaymentRepository.findByTenantIdAndJournalIdIn(tenantId, journalIds)
                    .forEach(p -> paymentByJournal.put(p.getJournalId(), p));
        }

        BigDecimal runningBalance = BigDecimal.ZERO;
        List<UnitLedgerEntryResponse> responseList = new ArrayList<>();

        for (Ledger ledger : filtered) {

            BigDecimal amount;
            String transactionType;

            boolean isDebit = ledger.getDebit().compareTo(BigDecimal.ZERO) > 0;
            amount = isDebit ? ledger.getDebit() : ledger.getCredit();

            // "PAYMENT" only for entries actually tagged as money received.
            transactionType = switch (ledger.getSourceType() == null ? LedgerSourceType.OTHER : ledger.getSourceType()) {
                case PAYMENT_RECEIVED -> "PAYMENT";
                case CREDIT           -> "CREDIT";
                default               -> "CHARGE";
            };

            runningBalance = isDebit ? runningBalance.add(amount) : runningBalance.subtract(amount);

            responseList.add(new UnitLedgerEntryResponse(
                    ledger.getId(),
                    ledger.getDate(),
                    ledger.getDescription(),
                    accountNameMap.getOrDefault(ledger.getAccountId(), "Unknown Account"),
                    transactionType,
                    amount,
                    runningBalance,
                    ledger.getJournalId(),
                    invoiceByJournal.containsKey(ledger.getJournalId()) ? invoiceByJournal.get(ledger.getJournalId()).getId() : null,
                    invoiceByJournal.containsKey(ledger.getJournalId())
                            ? com.gstech.saas.accounting.invoice.service.InvoiceNumber.of(invoiceByJournal.get(ledger.getJournalId())) : null,
                    paymentByJournal.containsKey(ledger.getJournalId()) ? paymentByJournal.get(ledger.getJournalId()).getId() : null
            ));
        }

        return new PageImpl<>(responseList, pageable, ledgerPage.getTotalElements());
    }
}