package com.gstech.saas.platform.subscription.model;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Per-unit monthly prices (US cents) shown to users and charged through Stripe. Override with PLAN_*_UNIT_CENTS. */
@Component
public class PlanPricing {

    public static final int TRIAL_DAYS = 30;

    @Value("${plan.basic-unit-cents:100}")
    private int basicUnitCents;

    @Value("${plan.standard-unit-cents:120}")
    private int standardUnitCents;

    @Value("${plan.premium-unit-cents:140}")
    private int premiumUnitCents;

    public int unitCents(SubscriptionPlan plan) {
        return switch (plan) {
            case BASIC -> basicUnitCents;
            case STANDARD -> standardUnitCents;
            case PREMIUM -> premiumUnitCents;
            case FREE -> 0;
        };
    }
}
