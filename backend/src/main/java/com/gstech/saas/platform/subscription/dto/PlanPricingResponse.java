package com.gstech.saas.platform.subscription.dto;

public record PlanPricingResponse(
        int freeUnits,
        int trialDays,
        int basicUnitCents,
        int standardUnitCents,
        int premiumUnitCents,
        boolean paymentsEnabled
) {}
