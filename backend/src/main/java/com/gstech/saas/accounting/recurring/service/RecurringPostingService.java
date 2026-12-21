package com.gstech.saas.accounting.recurring.service;

import com.gstech.saas.accounting.coa.model.Coa;
import com.gstech.saas.accounting.coa.repository.CoaRepository;
import com.gstech.saas.accounting.invoice.dto.CreateInvoiceRequest;
import com.gstech.saas.accounting.invoice.dto.InvoiceLineItemRequest;
import com.gstech.saas.accounting.invoice.dto.RecordUnitPaymentRequest;
import com.gstech.saas.accounting.invoice.model.Invoice;
import com.gstech.saas.accounting.invoice.model.InvoiceStatus;
import com.gstech.saas.accounting.invoice.repository.InvoiceRepository;
import com.gstech.saas.accounting.invoice.service.UnitInvoiceService;
import com.gstech.saas.accounting.journal.dto.CreateJournalRequest;
import com.gstech.saas.accounting.journal.dto.JournalLineRequest;
import com.gstech.saas.accounting.journal.service.JournalService;
import com.gstech.saas.accounting.ledger.dto.LedgerSourceType;
import com.gstech.saas.accounting.ledger.dto.LineBasis;
import com.gstech.saas.accounting.recurring.model.RecurringEndType;
import com.gstech.saas.accounting.recurring.model.RecurringStatus;
import com.gstech.saas.accounting.recurring.model.RecurringTransaction;
import com.gstech.saas.accounting.recurring.repository.RecurringTransactionRepository;
import com.gstech.saas.associations.unit.model.Unit;
import com.gstech.saas.associations.unit.repository.UnitRepository;
import com.gstech.saas.platform.tenant.multitenancy.TenantContext;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Creates the real charge / payment / credit for a due recurring transaction.
 * Callers must have set TenantContext to the owning tenant.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RecurringPostingService {

    private static final String AR_ACCOUNT_CODE = "1100";
    /** Safety net: never catch up more than this many missed runs in one go. */
    private static final int MAX_CATCH_UP = 12;

    private final RecurringTransactionRepository repository;
    private final UnitInvoiceService invoiceService;
    private final InvoiceRepository invoiceRepository;
    private final UnitRepository unitRepository;
    private final CoaRepository coaRepository;
    private final JournalService journalService;

    /** Posts every occurrence of this recurring transaction whose posting date has arrived. */
    @Transactional
    public int postDue(Long id, LocalDate today) {
        Long tenantId = TenantContext.get();
        RecurringTransaction rt = repository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new EntityNotFoundException("Recurring transaction not found: " + id));

        int posted = 0;
        while (rt.getStatus() == RecurringStatus.ACTIVE
                && !rt.getPostOnDate().isAfter(today)
                && posted < MAX_CATCH_UP) {

            String result = postOccurrence(rt, rt.getNextDate());
            rt.setLastRunDate(today);
            rt.setLastRunMessage(result);
            advance(rt);
            posted++;
        }
        repository.save(rt);
        return posted;
    }

    /** Posts exactly the next occurrence now, whatever its scheduled posting date. */
    @Transactional
    public void postNext(Long id) {
        Long tenantId = TenantContext.get();
        RecurringTransaction rt = repository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new EntityNotFoundException("Recurring transaction not found: " + id));
        if (rt.getStatus() != RecurringStatus.ACTIVE) {
            throw new IllegalStateException("Only an active recurring transaction can create its next transaction");
        }
        String result = postOccurrence(rt, rt.getNextDate());
        rt.setLastRunDate(LocalDate.now());
        rt.setLastRunMessage(result);
        advance(rt);
        repository.save(rt);
    }

    /** Marks a failed run (own transaction so it survives the rollback of the failed one). */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordFailure(Long id, LocalDate today, String message) {
        repository.findByIdAndTenantId(id, TenantContext.get()).ifPresent(rt -> {
            rt.setLastRunDate(today);
            String text = "FAILED: " + (message == null ? "unknown error" : message);
            rt.setLastRunMessage(text.length() > 500 ? text.substring(0, 500) : text);
            repository.save(rt);
        });
    }

    // ── one occurrence ─────────────────────────────────────────────────────────

    private String postOccurrence(RecurringTransaction rt, LocalDate date) {
        Unit unit = unitRepository.findByIdAndTenantId(rt.getUnitId(), rt.getTenantId())
                .orElseThrow(() -> new EntityNotFoundException("Unit not found: " + rt.getUnitId()));
        String label = rt.getMemo() != null ? rt.getMemo() : "Recurring " + rt.getType().name().toLowerCase();

        switch (rt.getType()) {
            case CHARGE -> {
                invoiceService.create(unit.getId(), new CreateInvoiceRequest(
                        date, date.plusDays(rt.getPaymentDueDays()),
                        List.of(new InvoiceLineItemRequest(label, rt.getIncomeAccountId(), rt.getAmount())),
                        "Recurring charge #" + rt.getId()));
                return "POSTED: charge of " + rt.getAmount() + " dated " + date;
            }
            case PAYMENT -> {
                BigDecimal due = outstanding(unit.getId(), rt.getTenantId());
                BigDecimal apply = rt.getAmount().min(due);
                if (apply.signum() <= 0) {
                    return "SKIPPED: nothing was owed on " + date;
                }
                invoiceService.recordUnitPayment(unit.getId(), new RecordUnitPaymentRequest(
                        apply, date, rt.getBankAccountId(), null, label, null));
                return apply.compareTo(rt.getAmount()) < 0
                        ? "POSTED: paid " + apply + " of " + rt.getAmount() + " (only that much was owed)"
                        : "POSTED: payment of " + apply + " dated " + date;
            }
            case CREDIT -> {
                BigDecimal applied = applyCredit(rt, unit, date, label);
                if (applied.signum() <= 0) {
                    return "SKIPPED: nothing was owed on " + date;
                }
                return applied.compareTo(rt.getAmount()) < 0
                        ? "POSTED: credited " + applied + " of " + rt.getAmount() + " (only that much was owed)"
                        : "POSTED: credit of " + applied + " dated " + date;
            }
            default -> throw new IllegalStateException("Unknown type " + rt.getType());
        }
    }

    private BigDecimal outstanding(Long unitId, Long tenantId) {
        BigDecimal total = BigDecimal.ZERO;
        for (Invoice inv : openInvoices(unitId, tenantId)) {
            BigDecimal due = inv.getTotalAmount().subtract(inv.getAmountPaid());
            if (due.signum() > 0) total = total.add(due);
        }
        return total;
    }

    private List<Invoice> openInvoices(Long unitId, Long tenantId) {
        return invoiceRepository.findByUnitIdAndTenantIdAndStatusNotOrderByInvoiceDateAsc(
                unitId, tenantId, InvoiceStatus.PAID);
    }

    /**
     * A credit lowers what the owner owes without any money moving:
     * Dr income account / Cr Accounts Receivable, applied to the oldest open invoices first.
     * Cash-basis books are untouched because the credited part was never received.
     */
    private BigDecimal applyCredit(RecurringTransaction rt, Unit unit, LocalDate date, String label) {
        Long tenantId = rt.getTenantId();
        BigDecimal remaining = rt.getAmount();
        BigDecimal applied = BigDecimal.ZERO;

        for (Invoice inv : openInvoices(unit.getId(), tenantId)) {
            if (remaining.signum() <= 0) break;
            BigDecimal due = inv.getTotalAmount().subtract(inv.getAmountPaid());
            if (due.signum() <= 0) continue;
            BigDecimal part = remaining.min(due);
            inv.setAmountPaid(inv.getAmountPaid().add(part));
            inv.setStatus(inv.getAmountPaid().compareTo(inv.getTotalAmount()) >= 0
                    ? InvoiceStatus.PAID : InvoiceStatus.PARTIALLY_PAID);
            invoiceRepository.save(inv);
            applied = applied.add(part);
            remaining = remaining.subtract(part);
        }
        if (applied.signum() <= 0) return BigDecimal.ZERO;

        Coa ar = coaRepository.findByTenantIdAndAccountCodeAndIsDeletedFalse(tenantId, AR_ACCOUNT_CODE)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Accounts Receivable account (code " + AR_ACCOUNT_CODE + ") not found. Check Chart of Accounts setup."));

        List<JournalLineRequest> lines = new ArrayList<>();
        lines.add(new JournalLineRequest(rt.getIncomeAccountId(), "Credit - " + label,
                applied, BigDecimal.ZERO, LedgerSourceType.CREDIT, LineBasis.ACCRUAL, unit.getId()));
        lines.add(new JournalLineRequest(ar.getId(), "Credit - " + label,
                BigDecimal.ZERO, applied, LedgerSourceType.CREDIT, LineBasis.ACCRUAL, unit.getId()));
        journalService.create(new CreateJournalRequest(
                date, rt.getAssociationId(), "Recurring credit - Unit " + unit.getUnitNumber(), null, lines));

        unit.setBalance(unit.getBalance().subtract(applied));
        unitRepository.save(unit);
        return applied;
    }

    // ── schedule ───────────────────────────────────────────────────────────────

    private void advance(RecurringTransaction rt) {
        rt.setOccurrencesPosted(rt.getOccurrencesPosted() + 1);
        LocalDate next = rt.getFrequency().dateOf(rt.getStartDate(), rt.getOccurrencesPosted());

        boolean finished =
                (rt.getEndType() == RecurringEndType.AFTER_OCCURRENCES
                        && rt.getOccurrencesPosted() >= rt.getOccurrences())
                || (rt.getEndType() == RecurringEndType.ON_DATE && next.isAfter(rt.getEndDate()));

        rt.setNextDate(next);
        rt.setPostOnDate(next.minusDays(rt.getPostDaysInAdvance()));
        if (finished) {
            rt.setStatus(RecurringStatus.ENDED);
        }
    }
}
