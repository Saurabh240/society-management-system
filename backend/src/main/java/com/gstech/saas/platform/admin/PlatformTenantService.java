package com.gstech.saas.platform.admin;

import com.gstech.saas.associations.unit.repository.UnitRepository;
import com.gstech.saas.bootstrap.DataSeeder;
import com.gstech.saas.platform.admin.PlatformDtos.*;
import com.gstech.saas.platform.audit.service.AuditService;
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
import com.gstech.saas.platform.user.model.User;
import com.gstech.saas.platform.user.model.UserStatus;
import com.gstech.saas.platform.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Tenant list, stats, create / edit and subscription list for the platform admin console.
 * NOT @Transactional as a whole: like signup, each step commits on its own so the
 * seeder (REQUIRES_NEW) can see the committed tenant row.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PlatformTenantService {

    public static final int DEFAULT_TRIAL_DAYS = 14;

    private final TenantRepository tenants;
    private final TenantPersistenceService tenantPersistence;
    private final SubscriptionRepository subscriptions;
    private final UserRepository users;
    private final UnitRepository units;
    private final DataSeeder dataSeeder;
    private final PasswordEncoder encoder;
    private final PlatformInviteService invites;
    private final AuditService audit;

    private record Trial(String status, Integer days) {}

    // ── Reads ──────────────────────────────────────────────────────────────────

    /** Tenants of customers: the tenant(s) that only hold platform staff are left out. */
    private List<Tenant> customerTenants() {
        Set<Long> platformIds = new HashSet<>(users.findPlatformTenantIds());
        List<Tenant> out = new ArrayList<>();
        for (Tenant t : tenants.findAll(Sort.by("id"))) {
            if (!platformIds.contains(t.getId())) out.add(t);
        }
        return out;
    }

    public List<TenantRow> list() {
        return customerTenants().stream().map(this::row).toList();
    }

    public Stats stats() {
        List<TenantRow> rows = list();
        long active = rows.stream().filter(r -> r.status() == TenantStatus.ACTIVE).count();
        long trial = rows.stream().filter(r -> "TRIAL".equals(r.trialStatus())).count();
        long expired = rows.stream().filter(r -> "EXPIRED".equals(r.trialStatus())).count();
        return new Stats(rows.size(), active, trial, expired);
    }

    public List<SubscriptionRow> subscriptionRows() {
        List<SubscriptionRow> out = new ArrayList<>();
        for (Tenant t : customerTenants()) {
            Subscription s = subscriptions.findByTenantId(t.getId());
            SubscriptionPlan plan = planOf(s);
            int limit = s != null && s.getUnitLimit() > 0 ? s.getUnitLimit() : PlanLimits.FREE_UNIT_LIMIT;
            List<String> disabled = s == null
                    ? new ArrayList<>(ModuleKeys.parse(ModuleKeys.defaultsFor(SubscriptionPlan.FREE)))
                    : new ArrayList<>(ModuleKeys.parse(s.getDisabledModules()));
            out.add(new SubscriptionRow(
                    t.getId(), t.getName(), t.getSubdomain(), plan.name(),
                    "TRIAL".equals(trial(t, s).status()),
                    limit, units.countByTenantId(t.getId()),
                    s != null && s.getStatus() != null ? s.getStatus() : SubscriptionStatus.ACTIVE,
                    disabled));
        }
        return out;
    }

    private TenantRow row(Tenant t) {
        Subscription s = subscriptions.findByTenantId(t.getId());
        Trial tr = trial(t, s);
        String adminEmail = users.findFirstByTenantIdAndRoleOrderByIdAsc(t.getId(), Role.TENANT_ADMIN)
                .map(User::getEmail).orElse(t.getEmail());
        boolean trialEnabled = t.isDemo() || (s != null && s.getTrialEndsAt() != null);
        return new TenantRow(t.getId(), t.getName(), t.getSubdomain(), t.getStatus(),
                tr.status(), tr.days(), planOf(s).name(), adminEmail, t.isDemo(), trialEnabled);
    }

    private static SubscriptionPlan planOf(Subscription s) {
        return s != null && s.getPlan() != null ? s.getPlan() : SubscriptionPlan.FREE;
    }

    /** TRIAL while the trial / demo end date is today or later; then PAID, EXPIRED or NONE. */
    private Trial trial(Tenant t, Subscription s) {
        LocalDate today = LocalDate.now();
        LocalDate end = null;
        if (t.isDemo() && t.getDemoExpiresAt() != null) {
            end = t.getDemoExpiresAt().atZone(ZoneId.systemDefault()).toLocalDate();
        } else if (s != null) {
            end = s.getTrialEndsAt();
        }
        boolean paid = planOf(s).isPaid();
        if (end != null) {
            if (!end.isBefore(today)) return new Trial("TRIAL", (int) ChronoUnit.DAYS.between(today, end));
            return new Trial(paid ? "PAID" : "EXPIRED", null);
        }
        return new Trial(paid ? "PAID" : "NONE", null);
    }

    // ── Create ─────────────────────────────────────────────────────────────────

    public CreatedTenant create(TenantRequest req) {
        String name = req.name().trim();
        String subdomain = normalizeSubdomain(req.subdomain());
        if (name.isEmpty()) throw bad("Tenant name is required");
        if (tenants.existsByNameIgnoreCase(name)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A tenant with this name already exists.");
        }
        if (tenants.existsBySubdomain(subdomain)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Tenant subdomain already exists");
        }
        String email = blankToNull(req.adminEmail());
        if (email != null) email = email.trim().toLowerCase();
        if (email != null && users.findFirstByEmailIgnoreCase(email).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A user with the email " + email + " already exists.");
        }
        boolean trial = Boolean.TRUE.equals(req.enableTrial());
        int days = clampDays(req.trialDays());

        // 1. tenant (committed on its own)
        Tenant tenant = new Tenant();
        tenant.setName(name);
        tenant.setSubdomain(subdomain);
        tenant.setStatus(req.status() != null ? req.status() : TenantStatus.ACTIVE);
        tenant.setEmail(email);
        Long tenantId = tenantPersistence.saveTenant(tenant);

        // 2. subscription: with a trial every module is on and no plan screen is shown;
        //    without one the owner picks a plan on first login.
        Subscription sub = new Subscription();
        sub.setTenantId(tenantId);
        sub.setUnitLimit(PlanLimits.FREE_UNIT_LIMIT);
        sub.setStatus(SubscriptionStatus.ACTIVE);
        sub.setPlan(SubscriptionPlan.FREE);
        if (trial) {
            sub.setPlanName("Free Trial");
            sub.setPlanSelected(true);
            sub.setDisabledModules("");
            sub.setTrialEndsAt(LocalDate.now().plusDays(days));
        } else {
            sub.setPlanSelected(false);
            sub.setDisabledModules(ModuleKeys.defaultsFor(SubscriptionPlan.FREE));
        }
        subscriptions.save(sub);

        // 3. default chart of accounts etc.
        try {
            dataSeeder.seedTenant(tenantId);
        } catch (Exception e) {
            log.warn("Default seed failed for tenant {}: {}", tenantId, e.getMessage());
        }

        // 4. the tenant's admin user + invitation
        boolean emailSent = true;
        String tempPassword = null;
        String link = null;
        if (email != null) {
            String pw = invites.newTempPassword();
            User user = new User();
            user.setFirstName("Tenant");
            user.setLastName("Admin");
            user.setEmail(email);
            user.setPassword(encoder.encode(pw));
            user.setRole(Role.TENANT_ADMIN);
            user.setTenantId(tenantId);
            user.setStatus(UserStatus.ACTIVE);
            user.setTemporaryPassword(true);
            user.setTempPasswordExpiry(Instant.now().plus(72, ChronoUnit.HOURS));
            User saved = users.save(user);
            PlatformInviteService.Invite inv = invites.sendInvite(saved, tenantId, name + " administrator", pw,
                    Duration.ofHours(72));
            emailSent = inv.emailSent();
            if (!emailSent) {
                tempPassword = pw;
                link = inv.link();
            }
        }

        audit.log("TENANT_CREATED", "Tenant", tenantId, null);
        Tenant fresh = tenants.findById(tenantId).orElse(tenant);
        return new CreatedTenant(row(fresh), emailSent, tempPassword, link);
    }

    // ── Edit ───────────────────────────────────────────────────────────────────

    public TenantRow update(Long id, TenantRequest req) {
        Tenant tenant = tenants.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tenant not found"));

        String name = req.name().trim();
        String subdomain = normalizeSubdomain(req.subdomain());
        if (name.isEmpty()) throw bad("Tenant name is required");
        if (!name.equalsIgnoreCase(tenant.getName()) && tenants.existsByNameIgnoreCase(name)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A tenant with this name already exists.");
        }
        if (!subdomain.equals(tenant.getSubdomain()) && tenants.existsBySubdomain(subdomain)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Tenant subdomain already exists");
        }
        tenant.setName(name);
        tenant.setSubdomain(subdomain);
        if (req.status() != null) tenant.setStatus(req.status());
        tenants.save(tenant);

        if (!tenant.isDemo() && req.enableTrial() != null) {
            Subscription sub = subscriptions.findByTenantId(id);
            if (sub == null) {
                sub = new Subscription();
                sub.setTenantId(id);
                sub.setUnitLimit(PlanLimits.FREE_UNIT_LIMIT);
                sub.setStatus(SubscriptionStatus.ACTIVE);
                sub.setPlan(SubscriptionPlan.FREE);
                sub.setPlanSelected(false);
                sub.setDisabledModules(ModuleKeys.defaultsFor(SubscriptionPlan.FREE));
            }
            if (Boolean.TRUE.equals(req.enableTrial())) {
                sub.setTrialEndsAt(LocalDate.now().plusDays(clampDays(req.trialDays())));
                if (!sub.isPlanSelected()) {
                    sub.setPlanName("Free Trial");
                    sub.setPlanSelected(true);
                    sub.setDisabledModules("");
                }
            } else {
                sub.setTrialEndsAt(null);
            }
            subscriptions.save(sub);
        }

        audit.log("TENANT_UPDATED", "Tenant", id, null);
        return row(tenants.findById(id).orElse(tenant));
    }

    // ── Helpers ────────────────────────────────────────────────────────────────

    private static int clampDays(Integer d) {
        if (d == null || d < 1) return DEFAULT_TRIAL_DAYS;
        return Math.min(d, 365);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static String normalizeSubdomain(String raw) {
        String s = raw == null ? "" : raw.trim().toLowerCase();
        if (!s.matches("[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?")) {
            throw bad("Subdomain may only contain lowercase letters, numbers and hyphens.");
        }
        return s;
    }

    private static ResponseStatusException bad(String msg) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, msg);
    }
}
