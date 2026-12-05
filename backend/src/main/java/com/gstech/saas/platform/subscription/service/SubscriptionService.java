package com.gstech.saas.platform.subscription.service;

import com.gstech.saas.associations.unit.repository.UnitRepository;
import com.gstech.saas.platform.audit.service.AuditService;
import com.gstech.saas.platform.subscription.dto.PlanStatusResponse;
import com.gstech.saas.platform.subscription.dto.SubscriptionResponse;
import com.gstech.saas.platform.subscription.model.ModuleKeys;
import com.gstech.saas.platform.subscription.model.PlanLimits;
import com.gstech.saas.platform.subscription.model.PlanPricing;
import com.gstech.saas.platform.subscription.model.Subscription;
import com.gstech.saas.platform.subscription.model.SubscriptionPlan;
import com.gstech.saas.platform.subscription.model.SubscriptionStatus;
import com.gstech.saas.platform.subscription.repository.SubscriptionRepository;
import com.gstech.saas.platform.tenant.multitenancy.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import static com.gstech.saas.platform.audit.model.AuditEvent.SUBSCRIPTION_UPDATED;

@Service
@RequiredArgsConstructor
public class SubscriptionService {

    private final SubscriptionRepository repo;
    private final AuditService audit;
    private final UnitRepository unitRepository;
    private final PlanPricing pricing;

    // Disabled-module lookups happen on every API call: keep them for a few seconds.
    private record CachedModules(Set<String> modules, long loadedAt) {}
    private final ConcurrentHashMap<Long, CachedModules> moduleCache = new ConcurrentHashMap<>();
    private static final long MODULE_CACHE_MS = 15_000;

    // ── Platform admin: create / change a tenant's subscription ────────────────

    public SubscriptionResponse createOrUpdate(
            Long tenantId,
            int unitLimit,
            SubscriptionStatus status,
            String planName,
            LocalDate nextBillingDate,
            SubscriptionPlan plan,
            String disabledModules) {

        Subscription sub = repo.findByTenantId(tenantId);
        boolean isNew = sub == null;
        if (isNew) {
            sub = new Subscription();
            sub.setPlan(SubscriptionPlan.FREE);
            sub.setPlanSelected(false);   // triggers the plan selection screen
            sub.setDisabledModules(ModuleKeys.defaultsFor(SubscriptionPlan.FREE));
        }

        SubscriptionPlan before = sub.getPlan();
        sub.setTenantId(tenantId);
        sub.setStatus(status);
        if (planName != null) sub.setPlanName(planName);
        if (nextBillingDate != null) sub.setNextBillingDate(nextBillingDate);

        if (plan != null) {
            sub.setPlan(plan);
            sub.setPlanSelected(true);
            if (sub.getPlanSelectedAt() == null) sub.setPlanSelectedAt(LocalDateTime.now());
        }

        sub.setUnitLimit(unitLimit > 0 ? unitLimit
                : (sub.getUnitLimit() > 0 ? sub.getUnitLimit() : PlanLimits.FREE_UNIT_LIMIT));

        if (disabledModules != null) {
            sub.setDisabledModules(ModuleKeys.sanitize(disabledModules));
        } else if (plan != null && plan != before) {
            sub.setDisabledModules(ModuleKeys.defaultsFor(plan));
        }

        Subscription saved = repo.save(sub);
        moduleCache.remove(tenantId);
        audit.log(SUBSCRIPTION_UPDATED.name(), "Subscription", saved.getId(), null);

        return toResponse(saved, unitRepository.countByTenantId(saved.getTenantId()));
    }

    // ── Free plan selection (paid plans go through BillingService / Stripe) ───

    @Transactional
    public SubscriptionResponse selectPlan(SubscriptionPlan plan) {
        if (plan != SubscriptionPlan.FREE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Paid plans are activated through checkout.");
        }
        Long tenantId = TenantContext.get();
        Subscription sub = repo.findByTenantId(tenantId);
        if (sub == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Subscription not found");
        }
        if (sub.isPlanSelected() && sub.getPlan() != SubscriptionPlan.FREE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "You are on a paid plan. Cancel it before switching to the free plan.");
        }

        if (!sub.isPlanSelected()) {
            sub.setDisabledModules(ModuleKeys.defaultsFor(SubscriptionPlan.FREE));
            moduleCache.remove(tenantId);
        }
        sub.setPlan(SubscriptionPlan.FREE);
        if (sub.getUnitLimit() < PlanLimits.FREE_UNIT_LIMIT) {
            sub.setUnitLimit(PlanLimits.FREE_UNIT_LIMIT);
        }
        sub.setPlanSelected(true);
        sub.setPlanSelectedAt(LocalDateTime.now());

        Subscription saved = repo.save(sub);
        audit.log(SUBSCRIPTION_UPDATED.name(), "Subscription", saved.getId(), null);
        return toResponse(saved, unitRepository.countByTenantId(tenantId));
    }

    // ── Paid plan activation (Stripe) ──────────────────────────────────────────

    /**
     * Applies a paid plan to a tenant. Returns the Stripe subscription id that was
     * replaced (so the caller can cancel it), or null when nothing needs cancelling.
     * Safe to call twice for the same Stripe subscription.
     */
    @Transactional
    public String activatePaidPlan(Long tenantId, SubscriptionPlan plan, int units, int trialDays,
                                   String stripeSubscriptionId, String stripeCustomerId) {
        Subscription sub = repo.findByTenantId(tenantId);
        if (sub == null) {
            sub = new Subscription();
            sub.setTenantId(tenantId);
        }

        String previous = sub.getStripeSubscriptionId();
        boolean same = stripeSubscriptionId != null && stripeSubscriptionId.equals(previous);
        if (same && sub.getPlan() == plan && sub.isPlanSelected() && sub.getUnitLimit() == units) {
            return null; // already applied (webhook + confirm call)
        }

        boolean planChanged = sub.getPlan() != plan || !sub.isPlanSelected();
        sub.setPlan(plan);
        sub.setPlanSelected(true);
        sub.setPlanSelectedAt(LocalDateTime.now());
        sub.setStatus(SubscriptionStatus.ACTIVE);
        sub.setUnitLimit(units);
        if (planChanged) sub.setDisabledModules(ModuleKeys.defaultsFor(plan));
        if (trialDays > 0) sub.setNextBillingDate(LocalDate.now().plusDays(trialDays));
        if (stripeSubscriptionId != null) sub.setStripeSubscriptionId(stripeSubscriptionId);
        if (stripeCustomerId != null)     sub.setStripeCustomerId(stripeCustomerId);

        Subscription saved = repo.save(sub);
        moduleCache.remove(tenantId);
        audit.log(SUBSCRIPTION_UPDATED.name(), "Subscription", saved.getId(), null);

        return (previous != null && !previous.isBlank() && !previous.equals(stripeSubscriptionId)) ? previous : null;
    }

    /** Same paid plan, different number of units (after Stripe accepted the change). */
    @Transactional
    public void setUnits(Long tenantId, int units) {
        Subscription sub = repo.findByTenantId(tenantId);
        if (sub == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Subscription not found");
        sub.setUnitLimit(units);
        repo.save(sub);
        audit.log(SUBSCRIPTION_UPDATED.name(), "Subscription", sub.getId(), null);
    }

    /** The Stripe subscription ended: back to the free plan. */
    @Transactional
    public void revertToFree(String stripeSubscriptionId) {
        Subscription sub = repo.findByStripeSubscriptionId(stripeSubscriptionId);
        if (sub == null) return;
        sub.setPlan(SubscriptionPlan.FREE);
        sub.setUnitLimit(PlanLimits.FREE_UNIT_LIMIT);
        sub.setStripeSubscriptionId(null);
        sub.setNextBillingDate(null);
        sub.setDisabledModules(ModuleKeys.defaultsFor(SubscriptionPlan.FREE));
        repo.save(sub);
        moduleCache.remove(sub.getTenantId());
        audit.log(SUBSCRIPTION_UPDATED.name(), "Subscription", sub.getId(), null);
    }

    public Subscription findByTenant(Long tenantId) {
        return repo.findByTenantId(tenantId);
    }

    public int countUnits(Long tenantId) {
        return unitRepository.countByTenantId(tenantId);
    }

    // ── Unit limit check (called by UnitService.checkUnitLimit) ───────────────

    public int getUnitLimit(Long tenantId) {
        Subscription sub = repo.findByTenantId(tenantId);
        if (sub != null && sub.getUnitLimit() > 0) {
            return sub.getUnitLimit();
        }
        // Default: FREE plan = 15 units
        return PlanLimits.FREE_UNIT_LIMIT;
    }

    // ── Module switches ────────────────────────────────────────────────────────

    public Set<String> getDisabledModules(Long tenantId) {
        if (tenantId == null) return Set.of();
        CachedModules c = moduleCache.get(tenantId);
        long now = System.currentTimeMillis();
        if (c != null && now - c.loadedAt() < MODULE_CACHE_MS) return c.modules();
        Subscription sub = repo.findByTenantId(tenantId);
        Set<String> mods = sub == null ? Set.of() : ModuleKeys.parse(sub.getDisabledModules());
        moduleCache.put(tenantId, new CachedModules(mods, now));
        return mods;
    }

    // ── Plan status (for frontend banner + guard) ──────────────────────────────

    public PlanStatusResponse getPlanStatus() {
        Long tenantId = TenantContext.get();
        Subscription sub = repo.findByTenantId(tenantId);
        if (sub == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Subscription not found");
        }

        int unitsUsed = unitRepository.countByTenantId(tenantId);
        int limit = Math.max(sub.getUnitLimit(), 1);
        SubscriptionPlan plan = sub.getPlan() != null ? sub.getPlan() : SubscriptionPlan.FREE;
        boolean onTrial = plan.isPaid() && sub.getNextBillingDate() != null
                && sub.getNextBillingDate().isAfter(LocalDate.now());
        double charge = plan.isPaid() ? limit * pricing.unitCents(plan) / 100.0 : 0;

        return new PlanStatusResponse(
                sub.isPlanSelected(),
                plan,
                unitsUsed,
                PlanLimits.FREE_UNIT_LIMIT,
                Math.max(0, limit - unitsUsed),
                unitsUsed >= limit,
                charge,
                sub.getPlanName(),
                limit,
                sub.getNextBillingDate(),
                onTrial
        );
    }

    public SubscriptionResponse getSubscription() {
        Long tenantId = TenantContext.get();
        Subscription sub = repo.findByTenantId(tenantId);
        if (sub == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Subscription not found for tenant");
        }
        int unitsUsed = unitRepository.countByTenantId(tenantId);
        return toResponse(sub, unitsUsed);
    }

    /**
     * Platform-admin view of one specific tenant's subscription. A tenant that has no
     * subscription row yet (e.g. created by the admin, or the Platform tenant) is not an
     * error here: the defaults are returned and saving the form creates the row.
     */
    public SubscriptionResponse getSubscriptionForTenant(Long tenantId) {
        Subscription sub = repo.findByTenantId(tenantId);
        int unitsUsed = unitRepository.countByTenantId(tenantId);
        if (sub == null) {
            return new SubscriptionResponse(null, tenantId, PlanLimits.FREE_UNIT_LIMIT,
                    SubscriptionStatus.ACTIVE, null, null, unitsUsed,
                    SubscriptionPlan.FREE, false, null,
                    new ArrayList<>(ModuleKeys.parse(ModuleKeys.defaultsFor(SubscriptionPlan.FREE))));
        }
        return toResponse(sub, unitsUsed);
    }

    // ── Mapping ────────────────────────────────────────────────────────────────

    private SubscriptionResponse toResponse(Subscription sub, int unitsUsed) {
        return new SubscriptionResponse(
                sub.getId(),
                sub.getTenantId(),
                sub.getUnitLimit(),
                sub.getStatus(),
                sub.getPlanName(),
                sub.getNextBillingDate(),
                unitsUsed,
                sub.getPlan() != null ? sub.getPlan() : SubscriptionPlan.FREE,
                sub.isPlanSelected(),
                sub.getPlanSelectedAt(),
                new ArrayList<>(ModuleKeys.parse(sub.getDisabledModules()))
        );
    }
}
