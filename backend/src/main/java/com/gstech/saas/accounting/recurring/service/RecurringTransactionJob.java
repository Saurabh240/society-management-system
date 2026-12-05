package com.gstech.saas.accounting.recurring.service;

import com.gstech.saas.accounting.recurring.model.RecurringStatus;
import com.gstech.saas.accounting.recurring.model.RecurringTransaction;
import com.gstech.saas.accounting.recurring.repository.RecurringTransactionRepository;
import com.gstech.saas.platform.tenant.multitenancy.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/** Once a day: creates every recurring charge / payment / credit whose posting date has arrived. */
@Component
@RequiredArgsConstructor
@Slf4j
public class RecurringTransactionJob {

    private final RecurringTransactionRepository repository;
    private final RecurringPostingService postingService;

    @Scheduled(cron = "0 30 3 * * *")
    public void run() {
        LocalDate today = LocalDate.now();
        for (RecurringTransaction rt : repository.findByStatusAndPostOnDateLessThanEqual(RecurringStatus.ACTIVE, today)) {
            try {
                TenantContext.set(rt.getTenantId());
                int n = postingService.postDue(rt.getId(), today);
                log.info("Recurring transaction {} (tenant {}): {} posted", rt.getId(), rt.getTenantId(), n);
            } catch (Exception e) {
                log.error("Recurring transaction {} (tenant {}) failed: {}", rt.getId(), rt.getTenantId(), e.getMessage(), e);
                try {
                    postingService.recordFailure(rt.getId(), today, e.getMessage());
                } catch (Exception ignored) {
                    // nothing more we can do
                }
            } finally {
                TenantContext.clear();
            }
        }
    }
}
