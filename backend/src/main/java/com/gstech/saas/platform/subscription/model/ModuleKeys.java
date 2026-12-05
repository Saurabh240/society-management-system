package com.gstech.saas.platform.subscription.model;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Modules (and sub-modules) the platform admin can switch off for a tenant.
 * The same keys are used by the frontend (sidebar / tabs).
 */
public final class ModuleKeys {

    private ModuleKeys() {}

    public static final List<String> ALL = List.of(
            "associations",            // associations, units, owners / ownership accounts
            "accounting",
            "communication.email",
            "communication.sms",       // text messages
            "communication.mailing",
            "communication.templates",
            "maintenance",             // vendors
            "reports",
            "tasks"                    // task management (Premium)
    );

    /**
     * Modules switched off when a plan is (re)activated. The platform admin can change this
     * per tenant afterwards. FREE: no communication; BASIC: e-mail; STANDARD: + messaging;
     * PREMIUM: everything.
     */
    public static String defaultsFor(SubscriptionPlan plan) {
        return switch (plan) {
            case FREE -> "communication.email,communication.templates,communication.sms,communication.mailing,tasks";
            case BASIC -> "communication.sms,communication.mailing,tasks";
            case STANDARD -> "tasks";
            case PREMIUM -> "";
        };
    }

    /** Module key that guards an API path, or null when the path is not module-specific. */
    public static String forPath(String path) {
        if (path == null) return null;
        if (path.startsWith("/api/v1/accounting"))                   return "accounting";
        if (path.startsWith("/api/v1/communications/emails"))        return "communication.email";
        if (path.startsWith("/api/v1/communications/sms"))           return "communication.sms";
        if (path.startsWith("/api/v1/communications/mailings"))      return "communication.mailing";
        if (path.startsWith("/api/v1/communications/templates")
                || path.startsWith("/api/v1/communications/template-categories")) return "communication.templates";
        if (path.startsWith("/api/v1/associations")
                || path.startsWith("/api/v1/units")
                || path.startsWith("/api/v1/owners"))                return "associations";
        if (path.startsWith("/api/v1/vendors"))                      return "maintenance";
        if (path.startsWith("/api/v1/reports"))                      return "reports";
        if (path.startsWith("/api/v1/tasks"))                        return "tasks";
        return null;
    }

    public static Set<String> parse(String csv) {
        if (csv == null || csv.isBlank()) return Set.of();
        return Arrays.stream(csv.split(","))
                .map(String::trim)
                .filter(ALL::contains)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    /** Keeps only known keys, so the column can never hold junk. */
    public static String sanitize(String csv) {
        return String.join(",", parse(csv));
    }
}
