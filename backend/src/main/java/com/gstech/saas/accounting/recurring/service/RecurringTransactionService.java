package com.gstech.saas.accounting.recurring.service;

import com.gstech.saas.accounting.banking.model.Banking;
import com.gstech.saas.accounting.banking.repository.BankingRepository;
import com.gstech.saas.accounting.coa.dto.AccountType;
import com.gstech.saas.accounting.coa.model.Coa;
import com.gstech.saas.accounting.coa.repository.CoaRepository;
import com.gstech.saas.accounting.recurring.dto.RecurringTransactionRequest;
import com.gstech.saas.accounting.recurring.dto.RecurringTransactionResponse;
import com.gstech.saas.accounting.recurring.model.*;
import com.gstech.saas.accounting.recurring.repository.RecurringTransactionRepository;
import com.gstech.saas.associations.unit.model.Unit;
import com.gstech.saas.associations.unit.repository.UnitRepository;
import com.gstech.saas.platform.tenant.multitenancy.TenantContext;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class RecurringTransactionService {

    private static final int DEFAULT_ADVANCE_DAYS = 15;
    private static final int MAX_ADVANCE_DAYS = 90;

    private final RecurringTransactionRepository repository;
    private final UnitRepository unitRepository;
    private final CoaRepository coaRepository;
    private final BankingRepository bankingRepository;

    @Transactional
    public RecurringTransactionResponse create(Long unitId, RecurringTransactionRequest req) {
        Long tenantId = TenantContext.get();
        Unit unit = unitRepository.findByIdAndTenantId(unitId, tenantId)
                .orElseThrow(() -> new EntityNotFoundException("Unit not found: " + unitId));

        // ── account for this type of transaction ──
        Long incomeAccountId = null;
        Long bankAccountId = null;
        if (req.type() == RecurringType.PAYMENT) {
            if (req.bankAccountId() == null) {
                throw new IllegalArgumentException("Select the bank account the payment goes into");
            }
            bankingRepository.findByIdAndTenantId(req.bankAccountId(), tenantId)
                    .orElseThrow(() -> new EntityNotFoundException("Bank account not found: " + req.bankAccountId()));
            bankAccountId = req.bankAccountId();
        } else {
            if (req.incomeAccountId() == null) {
                throw new IllegalArgumentException("Select an income account");
            }
            Coa account = coaRepository.findByIdAndTenantId(req.incomeAccountId(), tenantId)
                    .orElseThrow(() -> new EntityNotFoundException("Account not found: " + req.incomeAccountId()));
            if (account.getAccountType() != AccountType.INCOME) {
                throw new IllegalArgumentException("Account '" + account.getAccountName() + "' must be an income account");
            }
            incomeAccountId = account.getId();
        }

        // ── schedule ──
        if (req.startDate().isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("The first transaction date cannot be in the past");
        }
        if (req.endType() == RecurringEndType.AFTER_OCCURRENCES
                && (req.occurrences() == null || req.occurrences() < 1)) {
            throw new IllegalArgumentException("Enter how many occurrences (at least 1)");
        }
        if (req.endType() == RecurringEndType.ON_DATE
                && (req.endDate() == null || req.endDate().isBefore(req.startDate()))) {
            throw new IllegalArgumentException("The end date must be on or after the first transaction date");
        }
        int advance = req.postDaysInAdvance() == null ? DEFAULT_ADVANCE_DAYS : req.postDaysInAdvance();
        if (advance < 0 || advance > MAX_ADVANCE_DAYS) {
            throw new IllegalArgumentException("Days in advance must be between 0 and " + MAX_ADVANCE_DAYS);
        }

        RecurringTransaction rt = RecurringTransaction.builder()
                .unitId(unit.getId())
                .associationId(unit.getAssociation().getId())
                .type(req.type())
                .incomeAccountId(incomeAccountId)
                .bankAccountId(bankAccountId)
                .memo(req.memo() == null || req.memo().isBlank() ? null : req.memo().trim())
                .amount(req.amount())
                .frequency(req.frequency())
                .startDate(req.startDate())
                .endType(req.endType())
                .occurrences(req.endType() == RecurringEndType.AFTER_OCCURRENCES ? req.occurrences() : null)
                .endDate(req.endType() == RecurringEndType.ON_DATE ? req.endDate() : null)
                .postDaysInAdvance(advance)
                .nextDate(req.startDate())
                .postOnDate(req.startDate().minusDays(advance))
                .occurrencesPosted(0)
                .status(RecurringStatus.ACTIVE)
                .build();

        return toResponse(repository.save(rt));
    }

    @Transactional(readOnly = true)
    public List<RecurringTransactionResponse> list(Long unitId) {
        Long tenantId = TenantContext.get();
        unitRepository.findByIdAndTenantId(unitId, tenantId)
                .orElseThrow(() -> new EntityNotFoundException("Unit not found: " + unitId));
        return repository
                .findByUnitIdAndTenantIdAndStatusNotOrderByNextDateAsc(unitId, tenantId, RecurringStatus.CANCELLED)
                .stream().map(this::toResponse).toList();
    }

    /** Stops future postings. What was already posted stays on the ledger. */
    @Transactional
    public void cancel(Long unitId, Long id) {
        RecurringTransaction rt = repository.findByIdAndUnitIdAndTenantId(id, unitId, TenantContext.get())
                .orElseThrow(() -> new EntityNotFoundException("Recurring transaction not found: " + id));
        rt.setStatus(RecurringStatus.CANCELLED);
        repository.save(rt);
    }

    private RecurringTransactionResponse toResponse(RecurringTransaction r) {
        Long tenantId = TenantContext.get();
        Long accountId = r.getType() == RecurringType.PAYMENT ? r.getBankAccountId() : r.getIncomeAccountId();
        String accountName = null;
        if (accountId != null) {
            if (r.getType() == RecurringType.PAYMENT) {
                accountName = bankingRepository.findByIdAndTenantId(accountId, tenantId)
                        .map(Banking::getBankAccountName).orElse(null);
            } else {
                accountName = coaRepository.findByIdAndTenantId(accountId, tenantId)
                        .map(Coa::getAccountName).orElse(null);
            }
        }
        return new RecurringTransactionResponse(
                r.getId(), r.getUnitId(), r.getType(), accountId, accountName, r.getMemo(), r.getAmount(),
                r.getFrequency(), r.getStartDate(), r.getEndType(), r.getOccurrences(), r.getEndDate(),
                r.getPostDaysInAdvance(), r.getNextDate(), r.getOccurrencesPosted(), r.getStatus(),
                r.getLastRunDate(), r.getLastRunMessage());
    }
}
