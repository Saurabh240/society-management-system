package com.gstech.saas.platform.subscription.model;

public enum SubscriptionPlan {
    /** 15 units free, accounting / maintenance / reporting. No credit card. */
    FREE,
    /** 30 day trial, then per unit. Adds email communication. */
    BASIC,
    /** 30 day trial, then per unit. Adds messaging (text / mailings). */
    STANDARD,
    /** 30 day trial, then per unit. Adds task management. */
    PREMIUM;

    public boolean isPaid() { return this != FREE; }
}
