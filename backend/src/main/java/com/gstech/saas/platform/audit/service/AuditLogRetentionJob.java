package com.gstech.saas.platform.audit.service;

import com.gstech.saas.platform.audit.repository.AuditRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;

/**
 * Keeps the activity (audit) log from growing forever: once a day, entries older than
 * app.audit.retention-days (default 90 = about 3 months) are deleted. 0 or less keeps everything.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AuditLogRetentionJob {

    private final AuditRepository auditRepository;

    @Value("${app.audit.retention-days:90}")
    private int retentionDays;

    @Scheduled(cron = "${app.audit.cleanup-cron:0 30 2 * * *}")
    public void purge() {
        if (retentionDays <= 0) return;
        try {
            int removed = auditRepository.deleteOlderThan(Instant.now().minus(Duration.ofDays(retentionDays)));
            if (removed > 0) log.info("Activity log: removed {} entries older than {} days", removed, retentionDays);
        } catch (Exception e) {
            log.warn("Activity log cleanup failed: {}", e.getMessage());
        }
    }
}
