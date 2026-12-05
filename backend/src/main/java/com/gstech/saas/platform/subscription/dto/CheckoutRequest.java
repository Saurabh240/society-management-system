package com.gstech.saas.platform.subscription.dto;

import com.gstech.saas.platform.subscription.model.SubscriptionPlan;
import jakarta.validation.constraints.NotNull;

/** plan = BASIC / STANDARD / PREMIUM; units = how many units the account will manage (billed per unit). */
public record CheckoutRequest(
        @NotNull SubscriptionPlan plan,
        @NotNull Integer units
) {}
