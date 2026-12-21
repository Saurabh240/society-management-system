package com.gstech.saas.platform.tenantrole;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Menu permissions of a tenant role: {"bills":{"view":true,"edit":true,"delete":false}, ...}. */
public final class TenantPermissions {

    private TenantPermissions() {}

    public static final List<String> MENUS = List.of(
            "dashboard", "associations", "units", "owners", "accounting", "coa", "ledger", "banking",
            "bills", "budgets", "communication", "maintenance", "reports", "financialReports", "settings");
    public static final List<String> ACTIONS = List.of("view", "edit", "delete");

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final TypeReference<Map<String, Map<String, Boolean>>> TYPE = new TypeReference<>() {};

    private static Map<String, Map<String, Boolean>> filled(boolean view, boolean edit, boolean delete) {
        Map<String, Map<String, Boolean>> m = new LinkedHashMap<>();
        for (String menu : MENUS) {
            Map<String, Boolean> a = new LinkedHashMap<>();
            a.put("view", view);
            a.put("edit", edit);
            a.put("delete", delete);
            m.put(menu, a);
        }
        return m;
    }

    public static Map<String, Map<String, Boolean>> full() { return filled(true, true, true); }
    public static Map<String, Map<String, Boolean>> none() { return filled(false, false, false); }
    public static Map<String, Map<String, Boolean>> viewOnly() { return filled(true, false, false); }

    /** View everything, edit everything except the dashboard and settings, no delete. */
    public static Map<String, Map<String, Boolean>> manager() {
        Map<String, Map<String, Boolean>> m = filled(true, true, false);
        m.get("dashboard").put("edit", false);
        m.get("settings").put("edit", false);
        return m;
    }

    public static Map<String, Map<String, Boolean>> parse(String json) {
        try {
            if (json == null || json.isBlank()) return none();
            return normalize(MAPPER.readValue(json, TYPE));
        } catch (Exception e) {
            return none();
        }
    }

    public static String toJson(Map<String, Map<String, Boolean>> perms) {
        try {
            return MAPPER.writeValueAsString(normalize(perms));
        } catch (Exception e) {
            throw new IllegalStateException("Could not serialise permissions", e);
        }
    }

    /** Keeps only known menus / actions; edit and delete always imply view. */
    public static Map<String, Map<String, Boolean>> normalize(Map<String, Map<String, Boolean>> in) {
        Map<String, Map<String, Boolean>> out = none();
        if (in == null) return out;
        for (String menu : MENUS) {
            Map<String, Boolean> src = in.get(menu);
            if (src == null) continue;
            boolean edit = Boolean.TRUE.equals(src.get("edit"));
            boolean delete = Boolean.TRUE.equals(src.get("delete"));
            boolean view = Boolean.TRUE.equals(src.get("view")) || edit || delete;
            Map<String, Boolean> dst = out.get(menu);
            dst.put("view", view);
            dst.put("edit", edit);
            dst.put("delete", delete);
        }
        return out;
    }

    public static boolean allows(Map<String, Map<String, Boolean>> perms, String menu, String action) {
        Map<String, Boolean> m = perms.get(menu);
        return m != null && Boolean.TRUE.equals(m.get(action));
    }

    public static boolean canWrite(Map<String, Map<String, Boolean>> perms) {
        return perms.values().stream().anyMatch(a -> Boolean.TRUE.equals(a.get("edit")) || Boolean.TRUE.equals(a.get("delete")));
    }

    /** Which permission menu an /api/v1 request path belongs to, or null when it is not governed by roles. */
    public static String menuFor(String uri) {
        String p = uri.startsWith("/api/v1/") ? uri.substring("/api/v1/".length()) : uri;
        if (p.startsWith("dashboard")) return "dashboard";
        if (p.startsWith("associations")) return "associations";
        if (p.startsWith("units")) return "units";
        if (p.startsWith("owners")) return "owners";
        if (p.startsWith("accounting/coa")) return "coa";
        if (p.startsWith("accounting/ledger") || p.startsWith("accounting/journal-entries")
                || p.startsWith("accounting/recurring-entries")) return "ledger";
        if (p.startsWith("accounting/banking")) return "banking";
        if (p.startsWith("accounting/bills")) return "bills";
        if (p.startsWith("accounting/budgets")) return "budgets";
        if (p.startsWith("accounting")) return "accounting";
        if (p.startsWith("communications")) return "communication";
        if (p.startsWith("vendors")) return "maintenance";
        if (p.startsWith("reports/financial")) return "financialReports";
        if (p.startsWith("reports")) return "reports";
        if (p.startsWith("application-settings")) return "settings";
        return null;
    }
}
