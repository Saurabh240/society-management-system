package com.gstech.saas.accounting.recurringentry.service;

import com.gstech.saas.accounting.bills.dto.BillLineItemRequest;
import com.gstech.saas.accounting.bills.dto.CreateBillRequest;
import com.gstech.saas.accounting.bills.service.BillService;
import com.gstech.saas.accounting.journal.dto.CreateJournalRequest;
import com.gstech.saas.accounting.journal.dto.JournalLineRequest;
import com.gstech.saas.accounting.journal.service.JournalService;
import com.gstech.saas.accounting.recurring.model.RecurringEndType;
import com.gstech.saas.accounting.recurring.model.RecurringFrequency;
import com.gstech.saas.accounting.recurring.model.RecurringStatus;
import com.gstech.saas.accounting.recurringentry.model.RecurringEntry;
import com.gstech.saas.accounting.recurringentry.repository.RecurringEntryRepository;
import com.gstech.saas.platform.tenant.multitenancy.TenantContext;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class RecurringEntryService {

    public record Request(
            RecurringEntry.Kind kind, Long associationId, Long vendorId, Long expenseAccountId,
            Long debitAccountId, Long creditAccountId, BigDecimal amount, String memo, Integer dueDays,
            RecurringFrequency frequency, LocalDate startDate, RecurringEndType endType,
            Integer occurrences, LocalDate endDate) {}

    private final RecurringEntryRepository repository;
    private final BillService billService;
    private final JournalService journalService;

    @Transactional(readOnly = true)
    public List<RecurringEntry> list(RecurringEntry.Kind kind) {
        Long t = TenantContext.get();
        return kind == null ? repository.findByTenantIdOrderByNextDateAsc(t)
                : repository.findByTenantIdAndKindOrderByNextDateAsc(t, kind);
    }

    @Transactional
    public RecurringEntry create(Request r) {
        validate(r);
        RecurringEntry e = RecurringEntry.builder()
                .tenantId(TenantContext.get()).kind(r.kind()).associationId(r.associationId())
                .vendorId(r.vendorId()).expenseAccountId(r.expenseAccountId())
                .debitAccountId(r.debitAccountId()).creditAccountId(r.creditAccountId())
                .amount(r.amount()).memo(blank(r.memo()))
                .dueDays(r.dueDays() == null ? 30 : r.dueDays())
                .frequency(r.frequency()).startDate(r.startDate())
                .endType(r.endType() == null ? RecurringEndType.NEVER : r.endType())
                .occurrences(r.occurrences()).endDate(r.endDate())
                .status(RecurringStatus.ACTIVE).nextDate(r.startDate()).build();
        RecurringEntry saved = repository.save(e);
        // A first occurrence that is already due (start date today or earlier) is booked straight away
        postDue(saved.getId(), LocalDate.now());
        return repository.findById(saved.getId()).orElse(saved);
    }

    @Transactional
    public RecurringEntry setStatus(Long id, RecurringStatus status) {
        RecurringEntry e = get(id);
        if (e.getStatus() == RecurringStatus.ENDED || e.getStatus() == RecurringStatus.CANCELLED) {
            throw new IllegalStateException("This recurring entry has ended");
        }
        if (status == RecurringStatus.ACTIVE && e.getStatus() == RecurringStatus.PAUSED) {
            // skip occurrences that were missed while paused
            LocalDate today = LocalDate.now();
            while (e.getNextDate().isBefore(today)) {
                e.setOccurrencesPosted(e.getOccurrencesPosted() + 1);
                e.setNextDate(e.getFrequency().dateOf(e.getStartDate(), e.getOccurrencesPosted()));
            }
        }
        e.setStatus(status);
        return repository.save(e);
    }

    @Transactional
    public void delete(Long id) {
        repository.delete(get(id)); // bills / journals already created stay
    }

    /** Books every occurrence that has come due (normally one). */
    @Transactional
    public int postDue(Long id, LocalDate today) {
        RecurringEntry e = repository.findById(id).orElse(null);
        if (e == null || e.getStatus() != RecurringStatus.ACTIVE) return 0;
        int posted = 0;
        while (e.getStatus() == RecurringStatus.ACTIVE && !e.getNextDate().isAfter(today) && posted < 24) {
            book(e, e.getNextDate());
            posted++;
            e.setOccurrencesPosted(e.getOccurrencesPosted() + 1);
            LocalDate next = e.getFrequency().dateOf(e.getStartDate(), e.getOccurrencesPosted());
            e.setNextDate(next);
            boolean done = (e.getEndType() == RecurringEndType.AFTER_OCCURRENCES
                    && e.getOccurrences() != null && e.getOccurrencesPosted() >= e.getOccurrences())
                    || (e.getEndType() == RecurringEndType.ON_DATE && e.getEndDate() != null && next.isAfter(e.getEndDate()));
            if (done) e.setStatus(RecurringStatus.ENDED);
        }
        e.setLastError(null);
        repository.save(e);
        return posted;
    }

    @Transactional
    public void recordFailure(Long id, String message) {
        repository.findById(id).ifPresent(e -> {
            e.setLastError(message == null ? "Failed" : message.substring(0, Math.min(480, message.length())));
            repository.save(e);
        });
    }

    private void book(RecurringEntry e, LocalDate date) {
        String memo = (e.getMemo() == null ? "Recurring" : e.getMemo());
        if (e.getKind() == RecurringEntry.Kind.BILL) {
            billService.create(new CreateBillRequest(null, e.getVendorId(), e.getAssociationId(), date,
                    date.plusDays(e.getDueDays()), memo,
                    List.of(new BillLineItemRequest(memo, e.getExpenseAccountId(), e.getAmount()))));
        } else {
            journalService.create(new CreateJournalRequest(date, e.getAssociationId(), memo, null, List.of(
                    new JournalLineRequest(e.getDebitAccountId(), memo, e.getAmount(), BigDecimal.ZERO),
                    new JournalLineRequest(e.getCreditAccountId(), memo, BigDecimal.ZERO, e.getAmount()))));
        }
    }

    private RecurringEntry get(Long id) {
        return repository.findByIdAndTenantId(id, TenantContext.get())
                .orElseThrow(() -> new EntityNotFoundException("Recurring entry not found: " + id));
    }

    private static String blank(String s) { return s == null || s.isBlank() ? null : s.trim(); }

    private void validate(Request r) {
        if (r.kind() == null) throw new IllegalArgumentException("Choose Bill or Journal Entry");
        if (r.associationId() == null) throw new IllegalArgumentException("Association is required");
        if (r.amount() == null || r.amount().compareTo(BigDecimal.ZERO) <= 0) throw new IllegalArgumentException("Amount must be greater than zero");
        if (r.frequency() == null) throw new IllegalArgumentException("Frequency is required");
        if (r.startDate() == null) throw new IllegalArgumentException("Start date is required");
        if (r.kind() == RecurringEntry.Kind.BILL) {
            if (r.vendorId() == null) throw new IllegalArgumentException("Vendor is required");
            if (r.expenseAccountId() == null) throw new IllegalArgumentException("Expense account is required");
        } else {
            if (r.debitAccountId() == null || r.creditAccountId() == null) throw new IllegalArgumentException("Debit and credit accounts are required");
            if (r.debitAccountId().equals(r.creditAccountId())) throw new IllegalArgumentException("Debit and credit accounts must be different");
        }
        if (r.endType() == RecurringEndType.AFTER_OCCURRENCES && (r.occurrences() == null || r.occurrences() < 1))
            throw new IllegalArgumentException("Enter the number of occurrences");
        if (r.endType() == RecurringEndType.ON_DATE && (r.endDate() == null || r.endDate().isBefore(r.startDate())))
            throw new IllegalArgumentException("End date must be on or after the start date");
    }
}
