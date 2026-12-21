package com.gstech.saas.platform.subscription.controller;

import com.gstech.saas.platform.common.ApiResponse;
import com.gstech.saas.platform.subscription.dto.CheckoutRequest;
import com.gstech.saas.platform.subscription.dto.CheckoutResponse;
import com.gstech.saas.platform.subscription.dto.PlanPricingResponse;
import com.gstech.saas.platform.subscription.dto.PlanSelectionRequest;
import com.gstech.saas.platform.subscription.model.PlanLimits;
import com.gstech.saas.platform.subscription.model.PlanPricing;
import com.gstech.saas.platform.subscription.model.SubscriptionPlan;
import com.gstech.saas.platform.subscription.service.BillingService;
import com.gstech.saas.platform.subscription.service.StripeService;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import com.gstech.saas.platform.subscription.dto.PlanStatusResponse;
import com.gstech.saas.platform.subscription.dto.SubscriptionResponse;
import com.gstech.saas.platform.subscription.service.SubscriptionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/plan")
@RequiredArgsConstructor
@Tag(name = "Plan", description = "Subscription plan selection and status")
public class PlanController {

    private final SubscriptionService subscriptionService;
    private final BillingService billingService;
    private final StripeService stripeService;
    private final PlanPricing pricing;

    @Operation(summary = "Plan prices and whether online payment is available")
    @GetMapping("/pricing")
    public ResponseEntity<ApiResponse<PlanPricingResponse>> getPricing() {
        return ResponseEntity.ok(ApiResponse.success(new PlanPricingResponse(
                PlanLimits.FREE_UNIT_LIMIT, PlanPricing.TRIAL_DAYS,
                pricing.unitCents(SubscriptionPlan.BASIC),
                pricing.unitCents(SubscriptionPlan.STANDARD),
                pricing.unitCents(SubscriptionPlan.PREMIUM),
                stripeService.isConfigured())));
    }

    @Operation(summary = "Start a paid plan (30 day trial) or change the number of units",
            description = "Returns a Stripe Checkout URL, or updated=true when an existing paid subscription was changed in place.")
    @PostMapping("/checkout")
    public ResponseEntity<ApiResponse<CheckoutResponse>> checkout(@Valid @RequestBody CheckoutRequest request) {
        requireTenantAdmin();
        return ResponseEntity.ok(ApiResponse.success(billingService.startCheckout(request)));
    }

    @Operation(summary = "Confirm a finished Stripe checkout (used when the browser returns from Stripe)")
    @PostMapping("/checkout/confirm")
    public ResponseEntity<ApiResponse<PlanStatusResponse>> confirm(@RequestParam String sessionId) {
        requireTenantAdmin();
        billingService.confirmCheckout(sessionId);
        return ResponseEntity.ok(ApiResponse.success(subscriptionService.getPlanStatus()));
    }

    private void requireTenantAdmin() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        boolean ok = auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_TENANT_ADMIN".equals(a.getAuthority()));
        if (!ok) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only an account admin can change the plan.");
    }

    @Operation(summary = "Card on file, invoices and payments of this account's subscription")
    @GetMapping("/billing-history")
    public ResponseEntity<ApiResponse<com.gstech.saas.platform.subscription.dto.BillingHistoryResponse>> billingHistory() {
        requireTenantAdmin();
        return ResponseEntity.ok(ApiResponse.success(billingService.history()));
    }

    @Operation(summary = "Cancel the paid subscription (returns the account to the Free plan)")
    @PostMapping("/cancel")
    public ResponseEntity<ApiResponse<PlanStatusResponse>> cancel() {
        requireTenantAdmin();
        billingService.cancelSubscription();
        return ResponseEntity.ok(ApiResponse.success(subscriptionService.getPlanStatus()));
    }

    @Operation(summary = "Select a subscription plan",
            description = "Called once after first login. Sets plan to FREE or STANDARD.")
    @PostMapping("/select")
    public ResponseEntity<ApiResponse<SubscriptionResponse>> selectPlan(
            @Valid @RequestBody PlanSelectionRequest request) {
        SubscriptionResponse response = subscriptionService.selectPlan(request.plan());
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @Operation(summary = "Get plan status",
            description = "Returns current plan, units used/remaining, monthly charge, and whether plan has been selected.")
    @GetMapping("/status")
    public ResponseEntity<ApiResponse<PlanStatusResponse>> getPlanStatus() {
        return ResponseEntity.ok(ApiResponse.success(subscriptionService.getPlanStatus()));
    }

    @Operation(summary = "Get current subscription")
    @GetMapping
    public ResponseEntity<ApiResponse<SubscriptionResponse>> getSubscription() {
        return ResponseEntity.ok(ApiResponse.success(subscriptionService.getSubscription()));
    }
}