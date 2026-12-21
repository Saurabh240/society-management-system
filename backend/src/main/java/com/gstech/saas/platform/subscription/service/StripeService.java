package com.gstech.saas.platform.subscription.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gstech.saas.platform.subscription.model.PlanPricing;
import com.gstech.saas.platform.subscription.model.SubscriptionPlan;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Minimal Stripe client over the REST API (no SDK dependency).
 * Needs STRIPE_SECRET_KEY; the webhook additionally needs STRIPE_WEBHOOK_SECRET.
 */
@Service
@Slf4j
public class StripeService {

    private static final String API = "https://api.stripe.com/v1";
    private static final long WEBHOOK_TOLERANCE_SECONDS = 300;

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final ObjectMapper mapper = new ObjectMapper();
    private final PlanPricing pricing;

    @Value("${stripe.secret-key:}")
    private String secretKey;

    @Value("${stripe.webhook-secret:}")
    private String webhookSecret;

    @Value("${app.frontend.base-url}")
    private String frontendBaseUrl;

    public StripeService(PlanPricing pricing) {
        this.pricing = pricing;
    }

    public boolean isConfigured() {
        return secretKey != null && !secretKey.isBlank();
    }

    // ── Checkout ───────────────────────────────────────────────────────────────

    /**
     * Creates a Stripe Checkout session (monthly, per-unit subscription) and returns its URL.
     * trialDays > 0 adds a free trial; the card is collected now and charged when it ends.
     */
    public String createCheckoutUrl(Long tenantId, SubscriptionPlan plan, int units, int trialDays) {
        requireConfigured();
        String base = frontendBaseUrl.endsWith("/")
                ? frontendBaseUrl.substring(0, frontendBaseUrl.length() - 1) : frontendBaseUrl;

        Map<String, String> f = new LinkedHashMap<>();
        f.put("mode", "subscription");
        f.put("success_url", base + "/plan-selection?checkout=success&session_id={CHECKOUT_SESSION_ID}");
        f.put("cancel_url", base + "/plan-selection?checkout=cancelled");
        f.put("client_reference_id", String.valueOf(tenantId));
        f.put("metadata[tenantId]", String.valueOf(tenantId));
        f.put("metadata[plan]", plan.name());
        f.put("metadata[units]", String.valueOf(units));
        f.put("metadata[trialDays]", String.valueOf(trialDays));
        f.put("subscription_data[metadata][tenantId]", String.valueOf(tenantId));
        f.put("subscription_data[metadata][plan]", plan.name());
        if (trialDays > 0) {
            f.put("subscription_data[trial_period_days]", String.valueOf(trialDays));
        }
        f.put("line_items[0][quantity]", String.valueOf(units));
        f.put("line_items[0][price_data][currency]", "usd");
        f.put("line_items[0][price_data][recurring][interval]", "month");
        f.put("line_items[0][price_data][unit_amount]", String.valueOf(pricing.unitCents(plan)));
        f.put("line_items[0][price_data][product_data][name]", "HOA Management - " + plan.name() + " plan (per unit)");

        JsonNode session = call("POST", "/checkout/sessions", f);
        String url = session.path("url").asText(null);
        if (url == null) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Payment provider returned no checkout URL.");
        }
        return url;
    }

    public JsonNode retrieveCheckoutSession(String sessionId) {
        requireConfigured();
        return call("GET", "/checkout/sessions/" + URLEncoder.encode(sessionId, StandardCharsets.UTF_8), null);
    }

    // ── Existing subscription ──────────────────────────────────────────────────

    /** Changes the quantity (= purchased units) of the first item of a subscription. */
    public void updateSubscriptionQuantity(String subscriptionId, int quantity) {
        requireConfigured();
        JsonNode sub = call("GET", "/subscriptions/" + subscriptionId, null);
        String itemId = sub.path("items").path("data").path(0).path("id").asText(null);
        if (itemId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Subscription item not found at the payment provider.");
        }
        Map<String, String> f = new LinkedHashMap<>();
        f.put("items[0][id]", itemId);
        f.put("items[0][quantity]", String.valueOf(quantity));
        f.put("proration_behavior", "create_prorations");
        call("POST", "/subscriptions/" + subscriptionId, f);
    }

    /** Latest invoices of a Stripe customer. */
    public JsonNode listInvoices(String customerId) {
        requireConfigured();
        return call("GET", "/invoices?limit=24&customer=" + URLEncoder.encode(customerId, StandardCharsets.UTF_8), null);
    }

    /** First card saved for a Stripe customer (brand, last4), or an empty node. */
    public JsonNode firstCard(String customerId) {
        requireConfigured();
        JsonNode list = call("GET", "/customers/" + URLEncoder.encode(customerId, StandardCharsets.UTF_8)
                + "/payment_methods?type=card&limit=1", null);
        return list.path("data").path(0).path("card");
    }

    public void cancelSubscription(String subscriptionId) {
        requireConfigured();
        call("DELETE", "/subscriptions/" + subscriptionId, null);
    }

    // ── Webhook ────────────────────────────────────────────────────────────────

    /** Verifies the Stripe-Signature header and returns the parsed event. */
    public JsonNode verifyWebhook(String payload, String signatureHeader) {
        if (webhookSecret == null || webhookSecret.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Webhook secret not configured.");
        }
        if (signatureHeader == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Missing signature.");
        }
        String timestamp = null;
        java.util.List<String> signatures = new java.util.ArrayList<>();
        for (String part : signatureHeader.split(",")) {
            String[] kv = part.trim().split("=", 2);
            if (kv.length != 2) continue;
            if (kv[0].equals("t")) timestamp = kv[1];
            if (kv[0].equals("v1")) signatures.add(kv[1]);
        }
        if (timestamp == null || signatures.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid signature header.");
        }
        long ts;
        try {
            ts = Long.parseLong(timestamp);
        } catch (NumberFormatException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid signature timestamp.");
        }
        if (Math.abs(System.currentTimeMillis() / 1000 - ts) > WEBHOOK_TOLERANCE_SECONDS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Signature timestamp outside tolerance.");
        }

        String expected = hmacSha256Hex(webhookSecret, timestamp + "." + payload);
        boolean ok = false;
        for (String sig : signatures) {
            if (MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), sig.getBytes(StandardCharsets.UTF_8))) {
                ok = true;
            }
        }
        if (!ok) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid signature.");
        }
        try {
            return mapper.readTree(payload);
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid payload.");
        }
    }

    // ── Helpers ────────────────────────────────────────────────────────────────

    private void requireConfigured() {
        if (!isConfigured()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Online payment is not set up yet. Please contact the platform administrator.");
        }
    }

    private JsonNode call(String method, String path, Map<String, String> form) {
        try {
            HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(API + path))
                    .timeout(Duration.ofSeconds(20))
                    .header("Authorization", "Bearer " + secretKey);
            switch (method) {
                case "POST" -> b.header("Content-Type", "application/x-www-form-urlencoded")
                        .POST(HttpRequest.BodyPublishers.ofString(encode(form)));
                case "DELETE" -> b.DELETE();
                default -> b.GET();
            }
            HttpResponse<String> r = http.send(b.build(), HttpResponse.BodyHandlers.ofString());
            JsonNode body = mapper.readTree(r.body());
            if (r.statusCode() / 100 != 2) {
                String msg = body.path("error").path("message").asText("unknown error");
                log.error("Stripe {} {} failed: HTTP {} {}", method, path, r.statusCode(), msg);
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Payment provider error: " + msg);
            }
            return body;
        } catch (IOException e) {
            log.error("Stripe {} {} failed: {}", method, path, e.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Could not reach the payment provider.");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Payment request interrupted.");
        }
    }

    private static String encode(Map<String, String> form) {
        if (form == null) return "";
        return form.entrySet().stream()
                .map(e -> URLEncoder.encode(e.getKey(), StandardCharsets.UTF_8) + "="
                        + URLEncoder.encode(e.getValue(), StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));
    }

    private static String hmacSha256Hex(String secret, String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] out = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte x : out) sb.append(String.format("%02x", x));
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException("HMAC failed", e);
        }
    }
}
