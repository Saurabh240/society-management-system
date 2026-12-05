package com.gstech.saas.platform.admin;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Menu permissions of a platform role: {"tenants":{"view":true,"edit":true,"delete":false}, ...}.
 * Stored as JSON text in platform_roles.permissions.
 */
public final class PlatformPermissions {

    private PlatformPermissions() {}

    public static final List<String> MENUS = List.of("dashboard", "tenants", "subscriptions", "help", "settings");
    public static final List<String> ACTIONS = List.of("view", "edit", "delete");

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final TypeReference<Map<String, Map<String, Boolean>>> TYPE = new TypeReference<>() {};

    public static Map<String, Map<String, Boolean>> full() {
        Map<String, Map<String, Boolean>> m = new LinkedHashMap<>();
        for (String menu : MENUS) {
            Map<String, Boolean> a = new LinkedHashMap<>();
            for (String action : ACTIONS) a.put(action, true);
            m.put(menu, a);
        }
        return m;
    }

    public static Map<String, Map<String, Boolean>> none() {
        Map<String, Map<String, Boolean>> m = new LinkedHashMap<>();
        for (String menu : MENUS) {
            Map<String, Boolean> a = new LinkedHashMap<>();
            for (String action : ACTIONS) a.put(action, false);
            m.put(menu, a);
        }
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

    /** Keeps only known menus/actions; edit and delete always imply view. */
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
}
