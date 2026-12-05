package com.gstech.saas.platform.subscription.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.gstech.saas.platform.subscription.dto.CheckoutRequest;
import com.gstech.saas.platform.subscription.dto.CheckoutResponse;
import com.gstech.saas.platform.subscription.model.PlanPricing;
import com.gstech.saas.platform.subscription.model.Subscription;
import com.gstech.saas.platform.subscription.model.SubscriptionPlan;
import com.gstech.saas.platform.tenant.multitenancy.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** Orchestrates paid plans: checkout (with 30 day trial), unit changes and Stripe webhook events. */
@Service
@RequiredArgsConstructor
@Slf4j
public class BillingService {

    private static final int MAX_UNITS = 100_000;

    private final StripeService stripe;
    private final SubscriptionService subscriptions;

    /** Start a paid plan, or change the number of units of the current one. */
    public CheckoutResponse startCheckout(CheckoutRequest req) {
        Long tenantId = TenantContext.get();
        if (tenantId == null || tenantId == 0L) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tenant not resolved");
        }
        SubscriptionPlan plan = req.plan();
        if (!plan.isPaid()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose Basic, Standard or Premium.");
        }
        int units = req.units() == null ? 0 : req.units();
        if (units < 1 || units > MAX_UNITS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Enter how many units you need (1 - " + MAX_UNITS + ").");
        }
        int used = subscriptions.countUnits(tenantId);
        if (units < used) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "You already have " + used + " units. Choose at least " + used + ".");
        }

        Subscription current = subscriptions.findByTenant(tenantId);
        boolean hasStripeSub = current != null && current.getStripeSubscriptionId() != null
                && !current.getStripeSubscriptionId().isBlank();

        // Same plan, new quantity: change the running subscription.
        if (hasStripeSub && current.getPlan() == plan) {
            stripe.updateSubscriptionQuantity(current.getStripeSubscriptionId(), units);
            subscriptions.setUnits(tenantId, units);
            return new CheckoutResponse(null, true);
        }

        // The 30 day trial is offered once per account.
        boolean trialUsed = current != null && current.getStripeCustomerId() != null;
        int trialDays = trialUsed ? 0 : PlanPricing.TRIAL_DAYS;
        return new CheckoutResponse(stripe.createCheckoutUrl(tenantId, plan, units, trialDays), false);
    }

    /**
     * Called by the browser after Stripe redirects back. Also covers setups where the
     * webhook cannot reach the server (local development). Idempotent.
     */
    public void confirmCheckout(String sessionId) {
        Long tenantId = TenantContext.get();
        JsonNode session = stripe.retrieveCheckoutSession(sessionId);
        String metaTenant = session.path("metadata").path("tenantId").asText("");
        if (tenantId == null || !String.valueOf(tenantId).equals(metaTenant)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This checkout does not belong to your account.");
        }
        applyCompletedSession(session);
    }

    public void handleWebhook(String payload, String signature) {
        JsonNode event = stripe.verifyWebhook(payload, signature);
        String type = event.path("type").asText("");
        JsonNode object = event.path("data").path("object");
        switch (type) {
            case "checkout.session.completed" -> applyCompletedSession(object);
            case "customer.subscription.deleted" -> {
                String subId = object.path("id").asText(null);
                if (subId != null) subscriptions.revertToFree(subId);
            }
            case "invoice.payment_failed" ->
                    log.warn("Stripe payment failed for customer {}", object.path("customer").asText());
            default -> { /* not interested */ }
        }
    }

    private void applyCompletedSession(JsonNode session) {
        String payStatus = session.path("payment_status").asText("");
        if (!payStatus.equals("paid") && !payStatus.equals("no_payment_required")) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Payment is not completed yet.");
        }
        long tenantId;
        try {
            tenantId = Long.parseLong(session.path("metadata").path("tenantId").asText(""));
        } catch (NumberFormatException e) {
            log.warn("Checkout session without tenantId metadata ignored");
            return;
        }
        SubscriptionPlan plan;
        try {
            plan = SubscriptionPlan.valueOf(session.path("metadata").path("plan").asText(""));
        } catch (IllegalArgumentException e) {
            log.warn("Checkout session with unknown plan ignored");
            return;
        }
        int units = session.path("metadata").path("units").asInt(0);
        int trialDays = session.path("metadata").path("trialDays").asInt(0);
        if (!plan.isPaid() || units < 1) {
            log.warn("Checkout session with invalid plan/units ignored");
            return;
        }
        String subId = session.path("subscription").asText(null);
        String customer = session.path("customer").asText(null);

        String replaced = subscriptions.activatePaidPlan(tenantId, plan, units, trialDays, subId, customer);
        log.info("Plan {} activated for tenant {} ({} units, trial {} days)", plan, tenantId, units, trialDays);

        if (replaced != null) {
            try {
                stripe.cancelSubscription(replaced);
            } catch (Exception e) {
                log.error("Could not cancel replaced Stripe subscription {}: {}", replaced, e.getMessage());
            }
        }
    }
}
