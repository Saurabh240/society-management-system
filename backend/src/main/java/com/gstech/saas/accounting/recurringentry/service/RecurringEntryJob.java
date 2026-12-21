package com.gstech.saas.accounting.recurringentry.service;

import com.gstech.saas.accounting.recurring.model.RecurringStatus;
import com.gstech.saas.accounting.recurringentry.model.RecurringEntry;
import com.gstech.saas.accounting.recurringentry.repository.RecurringEntryRepository;
import com.gstech.saas.platform.tenant.multitenancy.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/** Once a day: books every recurring bill / journal entry that is due, so it shows under Bills / Journal Entries. */
@Component
@RequiredArgsConstructor
@Slf4j
public class RecurringEntryJob {

    private final RecurringEntryRepository repository;
    private final RecurringEntryService service;

    @Scheduled(cron = "0 45 3 * * *")
    public void run() {
        LocalDate today = LocalDate.now();
        for (RecurringEntry e : repository.findByStatusAndNextDateLessThanEqual(RecurringStatus.ACTIVE, today)) {
            try {
                TenantContext.set(e.getTenantId());
                service.postDue(e.getId(), today);
            } catch (Exception ex) {
                log.error("Recurring entry {} (tenant {}) failed: {}", e.getId(), e.getTenantId(), ex.getMessage(), ex);
                try { service.recordFailure(e.getId(), ex.getMessage()); } catch (Exception ignored) { /* nothing more to do */ }
            } finally {
                TenantContext.clear();
            }
        }
    }
}
