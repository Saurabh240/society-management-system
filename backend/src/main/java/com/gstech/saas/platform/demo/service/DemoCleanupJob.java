package com.gstech.saas.platform.demo.service;

import com.gstech.saas.platform.tenant.model.Tenant;
import com.gstech.saas.platform.tenant.model.TenantStatus;
import com.gstech.saas.platform.tenant.repository.TenantRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

import java.time.Instant;

/** Once a day: demos past their end date lose their test data and are disabled. */
@Configuration
@EnableScheduling
@RequiredArgsConstructor
@Slf4j
public class DemoCleanupJob {

    private final TenantRepository tenantRepository;
    private final DemoAccountService demoAccountService;

    @Scheduled(cron = "0 15 2 * * *")
    public void endExpiredDemos() {
        Instant now = Instant.now();
        for (Tenant t : tenantRepository.findAll()) {
            if (t.isDemo() && t.getStatus() == TenantStatus.ACTIVE
                    && t.getDemoExpiresAt() != null && t.getDemoExpiresAt().isBefore(now)) {
                try {
                    demoAccountService.endDemo(t);
                } catch (Exception e) {
                    log.error("Ending demo tenant {} failed: {}", t.getId(), e.getMessage(), e);
                }
            }
        }
    }
}
