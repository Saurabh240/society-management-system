package com.gstech.saas.platform.admin;

import com.gstech.saas.platform.admin.PlatformDtos.Activity;
import com.gstech.saas.platform.admin.PlatformDtos.TenantSummary;
import com.gstech.saas.platform.tenant.multitenancy.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.List;

/**
 * Numbers for the tenant dashboard. Works for the tenant's own users and, through the
 * read-only support view, for a platform admin looking at one tenant.
 */
@RestController
@RequestMapping("/api/v1/dashboard")
@RequiredArgsConstructor
@Slf4j
public class TenantSummaryController {

    private final JdbcTemplate jdbc;

    @GetMapping("/summary")
    public TenantSummary summary() {
        Long tenantId = TenantContext.get();

        long associations = count("SELECT COUNT(*) FROM associations WHERE tenant_id = ?", tenantId);
        long units = count("SELECT COUNT(*) FROM units WHERE tenant_id = ?", tenantId);

        BigDecimal outstanding = BigDecimal.ZERO;
        try {
            BigDecimal v = jdbc.queryForObject(
                    "SELECT COALESCE(SUM(balance), 0) FROM units WHERE tenant_id = ? AND balance > 0",
                    BigDecimal.class, tenantId);
            if (v != null) outstanding = v;
        } catch (Exception e) {
            log.warn("Dashboard: outstanding balance failed: {}", e.getMessage());
        }

        // Maintenance has no module of its own yet: open tasks in a "Maintenance" category.
        long maintenance = count("""
                SELECT COUNT(*) FROM tasks t JOIN task_categories c ON c.id = t.category_id
                WHERE t.tenant_id = ? AND t.status <> 'COMPLETED' AND LOWER(c.name) LIKE 'maintenance%'
                """, tenantId);

        List<Activity> recent = List.of();
        try {
            recent = jdbc.query("""
                    SELECT a.timestamp, a.action, a.entity, a.entity_id,
                           COALESCE(NULLIF(TRIM(CONCAT(u.first_name, ' ', u.last_name)), ''), 'System') AS who
                    FROM audit_logs a LEFT JOIN users u ON u.id = a.user_id
                    WHERE a.tenant_id = ? AND a.action NOT IN ('TENANT_RESOLVED')
                    ORDER BY a.timestamp DESC LIMIT 8
                    """, (rs, i) -> {
                Timestamp ts = rs.getTimestamp("timestamp");
                return new Activity(
                        ts == null ? null : ts.toInstant(),
                        describe(rs.getString("action"), rs.getString("entity"), rs.getObject("entity_id")),
                        rs.getString("who"));
            }, tenantId);
        } catch (Exception e) {
            log.warn("Dashboard: recent activity failed: {}", e.getMessage());
        }

        return new TenantSummary(associations, units, outstanding, maintenance, recent);
    }

    private long count(String sql, Long tenantId) {
        try {
            Long v = jdbc.queryForObject(sql, Long.class, tenantId);
            return v == null ? 0 : v;
        } catch (Exception e) {
            log.warn("Dashboard count failed: {}", e.getMessage());
            return 0;
        }
    }

    private static String describe(String action, String entity, Object entityId) {
        String a = action == null ? "" : action.toLowerCase().replace('_', ' ');
        if (!a.isEmpty()) a = Character.toUpperCase(a.charAt(0)) + a.substring(1);
        String target = entity == null || entity.isBlank() ? ""
                : " (" + entity + (entityId != null ? " #" + entityId : "") + ")";
        return a + target;
    }
}
