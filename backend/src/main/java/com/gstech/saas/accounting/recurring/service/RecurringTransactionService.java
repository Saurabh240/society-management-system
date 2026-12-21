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
                .paymentDueDays(req.paymentDueDays() == null ? 0 : Math.max(0, req.paymentDueDays()))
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

    @Transactional
    public RecurringTransactionResponse pause(Long unitId, Long id) {
        RecurringTransaction rt = find(unitId, id);
        if (rt.getStatus() != RecurringStatus.ACTIVE) {
            throw new IllegalStateException("Only an active recurring transaction can be paused");
        }
        rt.setStatus(RecurringStatus.PAUSED);
        return toResponse(repository.save(rt));
    }

    /** Resuming skips anything that fell during the pause, so no back-dated catch-up is posted. */
    @Transactional
    public RecurringTransactionResponse resume(Long unitId, Long id) {
        RecurringTransaction rt = find(unitId, id);
        if (rt.getStatus() != RecurringStatus.PAUSED) {
            throw new IllegalStateException("Only a paused recurring transaction can be resumed");
        }
        LocalDate today = LocalDate.now();
        int guard = 0;
        while (!rt.getNextDate().minusDays(rt.getPostDaysInAdvance()).isAfter(today) && guard++ < 520) {
            rt.setOccurrencesPosted(rt.getOccurrencesPosted() + 1);
            rt.setNextDate(rt.getFrequency().dateOf(rt.getStartDate(), rt.getOccurrencesPosted()));
        }
        rt.setPostOnDate(rt.getNextDate().minusDays(rt.getPostDaysInAdvance()));
        boolean finished = (rt.getEndType() == RecurringEndType.AFTER_OCCURRENCES && rt.getOccurrencesPosted() >= rt.getOccurrences())
                || (rt.getEndType() == RecurringEndType.ON_DATE && rt.getNextDate().isAfter(rt.getEndDate()));
        rt.setStatus(finished ? RecurringStatus.ENDED : RecurringStatus.ACTIVE);
        return toResponse(repository.save(rt));
    }

    /** Edit the schedule. Type and account kind cannot change; what was posted stays as it is. */
    @Transactional
    public RecurringTransactionResponse update(Long unitId, Long id, RecurringTransactionRequest req) {
        Long tenantId = TenantContext.get();
        RecurringTransaction rt = find(unitId, id);
        if (rt.getStatus() == RecurringStatus.ENDED) {
            throw new IllegalStateException("This recurring transaction has finished and cannot be edited");
        }
        if (rt.getType() == RecurringType.PAYMENT) {
            if (req.bankAccountId() != null) {
                bankingRepository.findByIdAndTenantId(req.bankAccountId(), tenantId)
                        .orElseThrow(() -> new EntityNotFoundException("Bank account not found: " + req.bankAccountId()));
                rt.setBankAccountId(req.bankAccountId());
            }
        } else if (req.incomeAccountId() != null) {
            Coa account = coaRepository.findByIdAndTenantId(req.incomeAccountId(), tenantId)
                    .orElseThrow(() -> new EntityNotFoundException("Account not found: " + req.incomeAccountId()));
            if (account.getAccountType() != AccountType.INCOME) {
                throw new IllegalArgumentException("Account '" + account.getAccountName() + "' must be an income account");
            }
            rt.setIncomeAccountId(account.getId());
        }
        if (req.endType() == RecurringEndType.AFTER_OCCURRENCES
                && (req.occurrences() == null || req.occurrences() < rt.getOccurrencesPosted() || req.occurrences() < 1)) {
            throw new IllegalArgumentException("Occurrences cannot be less than what has already been posted ("
                    + rt.getOccurrencesPosted() + ")");
        }
        if (req.endType() == RecurringEndType.ON_DATE && req.endDate() == null) {
            throw new IllegalArgumentException("Pick an end date");
        }
        int advance = req.postDaysInAdvance() == null ? rt.getPostDaysInAdvance() : req.postDaysInAdvance();
        if (advance < 0 || advance > MAX_ADVANCE_DAYS) {
            throw new IllegalArgumentException("Days in advance must be between 0 and " + MAX_ADVANCE_DAYS);
        }

        // Start date can only move while nothing has posted yet.
        if (rt.getOccurrencesPosted() == 0 && req.startDate() != null && !req.startDate().equals(rt.getStartDate())) {
            if (req.startDate().isBefore(LocalDate.now())) {
                throw new IllegalArgumentException("The first transaction date cannot be in the past");
            }
            rt.setStartDate(req.startDate());
            rt.setNextDate(req.startDate());
        }
        rt.setMemo(req.memo() == null || req.memo().isBlank() ? null : req.memo().trim());
        rt.setAmount(req.amount());
        rt.setFrequency(req.frequency());
        rt.setEndType(req.endType());
        rt.setOccurrences(req.endType() == RecurringEndType.AFTER_OCCURRENCES ? req.occurrences() : null);
        rt.setEndDate(req.endType() == RecurringEndType.ON_DATE ? req.endDate() : null);
        rt.setPostDaysInAdvance(advance);
        if (req.paymentDueDays() != null) rt.setPaymentDueDays(Math.max(0, req.paymentDueDays()));
        // next occurrence follows the (possibly new) frequency
        rt.setNextDate(rt.getFrequency().dateOf(rt.getStartDate(), rt.getOccurrencesPosted()));
        rt.setPostOnDate(rt.getNextDate().minusDays(advance));
        return toResponse(repository.save(rt));
    }

    private RecurringTransaction find(Long unitId, Long id) {
        return repository.findByIdAndUnitIdAndTenantId(id, unitId, TenantContext.get())
                .orElseThrow(() -> new EntityNotFoundException("Recurring transaction not found: " + id));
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
                r.getLastRunDate(), r.getLastRunMessage(), r.getPaymentDueDays());
    }
}
