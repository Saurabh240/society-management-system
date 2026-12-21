package com.gstech.saas.platform.demo.service;

import com.gstech.saas.bootstrap.DataSeeder;
import com.gstech.saas.platform.demo.dto.DemoAccountResult;
import com.gstech.saas.platform.demo.model.DemoRequest;
import com.gstech.saas.platform.demo.model.DemoRequestStatus;
import com.gstech.saas.platform.demo.repository.DemoRequestRepository;
import com.gstech.saas.platform.security.Role;
import com.gstech.saas.platform.subscription.model.ModuleKeys;
import com.gstech.saas.platform.subscription.model.PlanLimits;
import com.gstech.saas.platform.subscription.model.Subscription;
import com.gstech.saas.platform.subscription.model.SubscriptionPlan;
import com.gstech.saas.platform.subscription.model.SubscriptionStatus;
import com.gstech.saas.platform.subscription.repository.SubscriptionRepository;
import com.gstech.saas.platform.tenant.model.Tenant;
import com.gstech.saas.platform.tenant.model.TenantStatus;
import com.gstech.saas.platform.tenant.repository.TenantRepository;
import com.gstech.saas.platform.tenant.service.TenantPersistenceService;
import com.gstech.saas.platform.user.model.PasswordResetToken;
import com.gstech.saas.platform.user.model.User;
import com.gstech.saas.platform.user.model.UserStatus;
import com.gstech.saas.platform.user.repository.PasswordResetTokenRepository;
import com.gstech.saas.platform.user.repository.UserRepository;
import com.gstech.saas.platform.user.service.MailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Creates (on the platform admin's approval) and later removes demo accounts.
 * NOT @Transactional as a whole: like signup, each step commits on its own so the
 * seeders (REQUIRES_NEW) can see the committed tenant row.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class DemoAccountService {

    public static final int DEFAULT_DEMO_DAYS = 15;

    private final DemoRequestRepository demoRequests;
    private final TenantRepository tenantRepository;
    private final TenantPersistenceService tenantPersistenceService;
    private final SubscriptionRepository subscriptionRepository;
    private final DataSeeder dataSeeder;
    private final DemoDataSeeder demoDataSeeder;
    private final UserRepository userRepository;
    private final PasswordEncoder encoder;
    private final PasswordResetTokenRepository resetTokens;
    private final MailService mailService;
    private final JdbcTemplate jdbc;

    @Value("${app.frontend.base-url}")
    private String frontendBaseUrl;

    // ── Create ─────────────────────────────────────────────────────────────────

    public DemoAccountResult create(Long requestId, Integer days) {
        DemoRequest req = demoRequests.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Demo request not found"));
        if (req.getTenantId() != null && req.getStatus() == DemoRequestStatus.DEMO_CREATED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A demo account was already created for this request.");
        }
        String email = req.getEmail().trim().toLowerCase();
        if (userRepository.findFirstByEmailIgnoreCase(email).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A user with the email " + email + " already exists. Use a different email for the demo.");
        }

        int demoDays = (days == null || days < 1 || days > 90) ? DEFAULT_DEMO_DAYS : days;
        Instant expires = Instant.now().plus(demoDays, ChronoUnit.DAYS);

        // 1. tenant
        String baseName = req.getCompanyName().trim() + " (Demo)";
        String name = baseName;
        for (int i = 2; tenantRepository.existsByNameIgnoreCase(name); i++) name = baseName + " " + i;
        String slug = req.getCompanyName().toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");

        Tenant tenant = new Tenant();
        tenant.setName(name);
        tenant.setSubdomain("demo-" + (slug.isEmpty() ? "account" : slug) + "-" + System.currentTimeMillis());
        tenant.setStatus(TenantStatus.ACTIVE);
        tenant.setAccountOwner(req.getName());
        tenant.setEmail(email);
        tenant.setPhone(req.getPhone());
        tenant.setDemo(true);
        tenant.setDemoExpiresAt(expires);
        Long tenantId = tenantPersistenceService.saveTenant(tenant);

        // 2. subscription: demo = every module on, plan already "selected" (no plan screen)
        Subscription sub = new Subscription();
        sub.setTenantId(tenantId);
        sub.setUnitLimit(PlanLimits.FREE_UNIT_LIMIT);
        sub.setStatus(SubscriptionStatus.ACTIVE);
        sub.setPlan(SubscriptionPlan.FREE);
        sub.setPlanName("Demo");
        sub.setPlanSelected(true);
        sub.setDisabledModules("");
        subscriptionRepository.save(sub);

        // 3. default chart of accounts etc. + sample data
        try {
            dataSeeder.seedTenant(tenantId);
        } catch (Exception e) {
            log.warn("Default seed failed for demo tenant {}: {}", tenantId, e.getMessage());
        }
        try {
            demoDataSeeder.seed(tenantId);
        } catch (Exception e) {
            log.error("Sample data failed for demo tenant {}: {}", tenantId, e.getMessage(), e);
        }

        // 4. admin user for the prospect
        String[] parts = req.getName().trim().split("\\s+", 2);
        String tempPassword = generateTempPassword();
        User user = new User();
        user.setFirstName(parts[0]);
        user.setLastName(parts.length > 1 ? parts[1] : "-");
        user.setEmail(email);
        user.setPassword(encoder.encode(tempPassword));
        user.setRole(Role.TENANT_ADMIN);
        user.setTenantId(tenantId);
        user.setStatus(UserStatus.ACTIVE);
        user.setTemporaryPassword(true);
        user.setTempPasswordExpiry(expires);
        User saved = userRepository.save(user);

        String rawToken = UUID.randomUUID().toString();
        PasswordResetToken token = new PasswordResetToken();
        token.setUserId(saved.getId());
        token.setTenantId(tenantId);
        token.setTokenHash(sha256Hex(rawToken));
        token.setExpiresAt(expires);
        token.setUsed(false);
        resetTokens.save(token);

        String base = frontendBaseUrl.endsWith("/")
                ? frontendBaseUrl.substring(0, frontendBaseUrl.length() - 1) : frontendBaseUrl;
        String link = base + "/reset-password?token=" + rawToken;

        boolean emailSent = true;
        try {
            mailService.sendInviteEmail(email, req.getName(), tempPassword, link);
        } catch (Exception e) {
            emailSent = false;
            log.error("Demo invitation e-mail to {} failed: {}", email, e.getMessage());
        }

        // 5. bookkeeping
        req.setTenantId(tenantId);
        req.setStatus(DemoRequestStatus.DEMO_CREATED);
        demoRequests.save(req);

        log.info("Demo account created: tenant={} request={} expires={}", tenantId, requestId, expires);
        return new DemoAccountResult(tenantId, name, email, tempPassword, link, expires, emailSent);
    }

    // ── End of demo ────────────────────────────────────────────────────────────

    /**
     * Deletes the demo's test data and disables the account. The prospect's details stay in
     * demo_requests (marketing). Users and subscription rows are kept but deactivated.
     */
    public void endDemo(Tenant tenant) {
        Long tenantId = tenant.getId();
        wipeTenantData(tenantId);

        jdbc.update("UPDATE users SET status = 'INACTIVE' WHERE tenant_id = ?", tenantId);
        jdbc.update("UPDATE subscriptions SET status = 'INACTIVE' WHERE tenant_id = ?", tenantId);
        tenant.setStatus(TenantStatus.INACTIVE);
        tenantRepository.save(tenant);

        demoRequests.findAll().stream()
                .filter(r -> tenantId.equals(r.getTenantId()))
                .forEach(r -> {
                    r.setStatus(DemoRequestStatus.EXPIRED);
                    demoRequests.save(r);
                });
        log.info("Demo ended: tenant {} data deleted and account disabled", tenantId);
    }

    /**
     * Deletes every row that belongs to the tenant, in any table with a tenant_id column,
     * except the rows needed to keep the account disabled. Foreign keys decide the order, so
     * each statement runs on its own (no surrounding transaction) and failed ones are retried
     * until nothing more can be deleted.
     */
    private void wipeTenantData(Long tenantId) {
        List<String> tables = jdbc.queryForList("""
                SELECT c.table_name FROM information_schema.columns c
                JOIN information_schema.tables t
                  ON t.table_schema = c.table_schema AND t.table_name = c.table_name AND t.table_type = 'BASE TABLE'
                WHERE c.table_schema = current_schema() AND c.column_name = 'tenant_id'
                """, String.class);
        List<String> pending = new ArrayList<>();
        for (String t : tables) {
            if (t.matches("[a-z0-9_]+")
                    && !List.of("users", "subscriptions", "demo_requests", "flyway_schema_history").contains(t)) {
                pending.add(t);
            }
        }
        for (int round = 0; round < 12 && !pending.isEmpty(); round++) {
            List<String> failed = new ArrayList<>();
            for (String t : pending) {
                try {
                    jdbc.update("DELETE FROM " + t + " WHERE tenant_id = ?", tenantId);
                } catch (Exception e) {
                    failed.add(t);
                }
            }
            if (failed.size() == pending.size() && round > 0) {
                log.warn("Demo cleanup for tenant {} could not clear: {}", tenantId, failed);
                break;
            }
            pending = failed;
        }
    }

    // ── Helpers ────────────────────────────────────────────────────────────────

    private static String generateTempPassword() {
        String upper = "ABCDEFGHJKLMNPQRSTUVWXYZ";
        String lower = "abcdefghijkmnopqrstuvwxyz";
        String digits = "23456789";
        String all = upper + lower + digits;
        SecureRandom r = new SecureRandom();
        List<Character> chars = new ArrayList<>();
        chars.add(upper.charAt(r.nextInt(upper.length())));
        chars.add(lower.charAt(r.nextInt(lower.length())));
        chars.add(digits.charAt(r.nextInt(digits.length())));
        for (int i = 0; i < 7; i++) chars.add(all.charAt(r.nextInt(all.length())));
        Collections.shuffle(chars, r);
        StringBuilder sb = new StringBuilder();
        for (char c : chars) sb.append(c);
        return sb.toString();
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            StringBuilder sb = new StringBuilder();
            for (byte b : md.digest(input.getBytes(StandardCharsets.UTF_8))) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
