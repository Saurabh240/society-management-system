package com.gstech.saas.platform.subscription.dto;

/** url != null: send the browser to Stripe. updated = true: the existing subscription was changed in place. */
public record CheckoutResponse(String url, boolean updated) {}
