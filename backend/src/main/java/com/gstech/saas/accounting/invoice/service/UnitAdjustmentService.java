package com.gstech.saas.accounting.invoice.service;

import com.gstech.saas.accounting.banking.model.Banking;
import com.gstech.saas.accounting.banking.repository.BankingRepository;
import com.gstech.saas.accounting.coa.dto.AccountType;
import com.gstech.saas.accounting.coa.model.Coa;
import com.gstech.saas.accounting.coa.repository.CoaRepository;
import com.gstech.saas.accounting.invoice.dto.UnitAdjustmentRequest;
import com.gstech.saas.accounting.journal.dto.CreateJournalRequest;
import com.gstech.saas.accounting.journal.dto.JournalLineRequest;
import com.gstech.saas.accounting.journal.service.JournalService;
import com.gstech.saas.accounting.ledger.dto.LedgerSourceType;
import com.gstech.saas.accounting.ledger.dto.LineBasis;
import com.gstech.saas.associations.unit.model.Unit;
import com.gstech.saas.associations.unit.repository.UnitRepository;
import com.gstech.saas.platform.tenant.multitenancy.TenantContext;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Credit: reduces what the unit owes  (Dr income / Cr Accounts Receivable).
 * Refund: money returned to the owner (Dr Accounts Receivable / Cr bank), which raises the ledger balance.
 */
@Service
@RequiredArgsConstructor
public class UnitAdjustmentService {

    private static final String AR_CODE = "1100";

    private final UnitRepository unitRepository;
    private final CoaRepository coaRepository;
    private final BankingRepository bankingRepository;
    private final JournalService journalService;

    @Transactional
    public BigDecimal issueCredit(Long unitId, UnitAdjustmentRequest r) {
        Unit unit = load(unitId);
        BigDecimal amount = validate(r, "Credit");
        Long tenantId = TenantContext.get();
        Coa income = coaRepository.findFirstByTenantIdAndAccountTypeAndIsDeletedFalse(tenantId, AccountType.INCOME)
                .orElseThrow(() -> new IllegalArgumentException("Add an income account in the Chart of Accounts before issuing credits"));
        Coa ar = ar(tenantId);
        String memo = memo("Credit", r, unit);
        journalService.create(new CreateJournalRequest(r.date(), unit.getAssociation().getId(), memo, null, List.of(
                new JournalLineRequest(income.getId(), memo, amount, BigDecimal.ZERO, LedgerSourceType.CREDIT, LineBasis.ACCRUAL, unit.getId()),
                new JournalLineRequest(ar.getId(), memo, BigDecimal.ZERO, amount, LedgerSourceType.CREDIT, LineBasis.ACCRUAL, unit.getId()))));
        unit.setBalance(unit.getBalance().subtract(amount));
        unitRepository.save(unit);
        return unit.getBalance();
    }

    @Transactional
    public BigDecimal issueRefund(Long unitId, UnitAdjustmentRequest r) {
        Unit unit = load(unitId);
        BigDecimal amount = validate(r, "Refund");
        if (r.bankAccountId() == null) throw new IllegalArgumentException("Choose the bank account the refund is paid from");
        Long tenantId = TenantContext.get();
        Banking bank = bankingRepository.findByIdAndTenantId(r.bankAccountId(), tenantId)
                .orElseThrow(() -> new EntityNotFoundException("Bank account not found"));
        if (Boolean.FALSE.equals(bank.getActive())) {
            throw new IllegalStateException("Bank account '" + bank.getBankAccountName() + "' is inactive");
        }
        if (bank.getCoaAccountId() == null) throw new IllegalStateException("Bank account has no linked chart-of-accounts entry");
        Coa ar = ar(tenantId);
        String memo = memo("Refund", r, unit);
        journalService.create(new CreateJournalRequest(r.date(), unit.getAssociation().getId(), memo, null, List.of(
                new JournalLineRequest(ar.getId(), memo, amount, BigDecimal.ZERO, LedgerSourceType.OTHER, LineBasis.ACCRUAL, unit.getId()),
                new JournalLineRequest(bank.getCoaAccountId(), memo, BigDecimal.ZERO, amount, LedgerSourceType.OTHER, LineBasis.ACCRUAL, unit.getId()))));
        unit.setBalance(unit.getBalance().add(amount));
        unitRepository.save(unit);
        return unit.getBalance();
    }

    private Unit load(Long unitId) {
        return unitRepository.findByIdAndTenantId(unitId, TenantContext.get())
                .orElseThrow(() -> new EntityNotFoundException("Unit not found: " + unitId));
    }

    private Coa ar(Long tenantId) {
        return coaRepository.findByTenantIdAndAccountCodeAndIsDeletedFalse(tenantId, AR_CODE)
                .orElseThrow(() -> new EntityNotFoundException("Accounts Receivable account (code " + AR_CODE + ") not found"));
    }

    private BigDecimal validate(UnitAdjustmentRequest r, String what) {
        if (r.date() == null) throw new IllegalArgumentException(what + " date is required");
        if (r.amount() == null || r.amount().compareTo(BigDecimal.ZERO) <= 0)
            throw new IllegalArgumentException(what + " amount must be greater than zero");
        if (r.reason() == null || r.reason().isBlank()) throw new IllegalArgumentException("Reason is required");
        return r.amount();
    }

    private String memo(String what, UnitAdjustmentRequest r, Unit unit) {
        return Stream.of(what + " - " + r.reason(),
                        r.refundMethod() != null && !r.refundMethod().isBlank() ? "(" + r.refundMethod() + ")" : null,
                        r.referenceNumber() != null && !r.referenceNumber().isBlank() ? "Ref " + r.referenceNumber() : null,
                        r.notes() != null && !r.notes().isBlank() ? r.notes().trim() : null)
                .filter(s -> s != null)
                .collect(Collectors.joining(" · "));
    }
}
