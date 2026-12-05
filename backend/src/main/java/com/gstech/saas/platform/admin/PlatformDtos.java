package com.gstech.saas.platform.admin;

import com.gstech.saas.platform.subscription.model.SubscriptionStatus;
import com.gstech.saas.platform.tenant.model.TenantStatus;
import com.gstech.saas.platform.user.model.UserStatus;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/** Request / response shapes of the platform admin console. */
public final class PlatformDtos {

    private PlatformDtos() {}

    // ── Dashboard ─────────────────────────────────────────────────────────────
    public record Stats(long totalTenants, long activeTenants, long trialTenants, long expiredTrials) {}

    // ── Tenants ───────────────────────────────────────────────────────────────
    /** trialStatus: TRIAL (daysRemaining set), PAID, EXPIRED or NONE. */
    public record TenantRow(
            Long id,
            String name,
            String subdomain,
            TenantStatus status,
            String trialStatus,
            Integer daysRemaining,
            String plan,
            String adminEmail,
            boolean demo,
            boolean trialEnabled
    ) {}

    public record TenantRequest(
            @NotBlank(message = "Tenant name is required") String name,
            @NotBlank(message = "Subdomain is required") String subdomain,
            @Email(message = "Admin email is not valid") String adminEmail,
            Boolean enableTrial,
            Integer trialDays,
            TenantStatus status
    ) {}

    /** tempPassword / inviteLink are only filled when the invitation e-mail could not be sent. */
    public record CreatedTenant(TenantRow tenant, boolean emailSent, String tempPassword, String inviteLink) {}

    // ── Subscriptions ─────────────────────────────────────────────────────────
    public record SubscriptionRow(
            Long tenantId,
            String tenantName,
            String subdomain,
            String plan,
            boolean onTrial,
            int unitLimit,
            int unitsUsed,
            SubscriptionStatus status,
            List<String> disabledModules
    ) {}

    // ── Roles ─────────────────────────────────────────────────────────────────
    public record RoleDto(
            Long id,
            String name,
            String description,
            boolean defaultRole,
            long userCount,
            Map<String, Map<String, Boolean>> permissions
    ) {}

    public record RoleRequest(
            @NotBlank(message = "Role name is required") @Size(max = 100) String name,
            @Size(max = 500) String description,
            Map<String, Map<String, Boolean>> permissions
    ) {}

    // ── Platform users ────────────────────────────────────────────────────────
    public record UserDto(
            Long id,
            String firstName,
            String lastName,
            String email,
            String phone,
            Long roleId,
            String roleName,
            UserStatus status,
            String streetName,
            String aptSuite,
            String city,
            String state,
            String zipCode
    ) {}

    public record UserRequest(
            @NotBlank(message = "First name is required") String firstName,
            @NotBlank(message = "Last name is required") String lastName,
            @NotBlank(message = "Email is required") @Email(message = "Email is not valid") String email,
            String phone,
            @NotNull(message = "Role is required") Long roleId,
            String streetName,
            String aptSuite,
            String city,
            String state,
            String zipCode,
            UserStatus status
    ) {}

    // ── My account ────────────────────────────────────────────────────────────
    public record Me(
            Long id,
            String firstName,
            String lastName,
            String fullName,
            String email,
            String phone,
            String roleName,
            Map<String, Map<String, Boolean>> permissions
    ) {}

    public record ProfileRequest(
            @NotBlank(message = "Full name is required") String fullName,
            String phone
    ) {}

    public record PasswordRequest(
            @NotBlank(message = "Current password is required") String currentPassword,
            @NotBlank(message = "New password is required")
            @Size(min = 8, message = "New password must be at least 8 characters") String newPassword
    ) {}

    // ── Tenant dashboard (also used by the read-only support view) ────────────
    public record Activity(Instant date, String activity, String user) {}

    public record TenantSummary(
            long associations,
            long units,
            BigDecimal outstandingBalances,
            long activeMaintenance,
            List<Activity> recentActivity
    ) {}
}
