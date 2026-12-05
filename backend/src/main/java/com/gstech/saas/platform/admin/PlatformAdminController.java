package com.gstech.saas.platform.admin;

import com.gstech.saas.platform.admin.PlatformDtos.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Everything the platform admin console needs. Secured as /platform/** (PLATFORM_ADMIN) by SecurityConfig. */
@RestController
@RequestMapping("/platform/admin")
@RequiredArgsConstructor
public class PlatformAdminController {

    private final PlatformTenantService tenantService;
    private final PlatformUserService userService;
    private final PlatformAccountService accountService;

    // ── Dashboard ──────────────────────────────────────────────────────────────
    @GetMapping("/dashboard")
    public Stats dashboard() {
        return tenantService.stats();
    }

    // ── Tenants ────────────────────────────────────────────────────────────────
    @GetMapping("/tenants")
    public List<TenantRow> tenants() {
        return tenantService.list();
    }

    @PostMapping("/tenants")
    public ResponseEntity<CreatedTenant> createTenant(@Valid @RequestBody TenantRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(tenantService.create(req));
    }

    @PutMapping("/tenants/{id}")
    public TenantRow updateTenant(@PathVariable Long id, @Valid @RequestBody TenantRequest req) {
        return tenantService.update(id, req);
    }

    // ── Subscriptions ──────────────────────────────────────────────────────────
    @GetMapping("/subscriptions")
    public List<SubscriptionRow> subscriptions() {
        return tenantService.subscriptionRows();
    }

    // ── Platform users ─────────────────────────────────────────────────────────
    @GetMapping("/users")
    public List<UserDto> users() {
        return userService.listUsers();
    }

    @PostMapping("/users")
    public ResponseEntity<UserDto> createUser(@Valid @RequestBody UserRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(userService.createUser(req));
    }

    @PutMapping("/users/{id}")
    public UserDto updateUser(@PathVariable Long id, @Valid @RequestBody UserRequest req) {
        return userService.updateUser(id, req);
    }

    @DeleteMapping("/users/{id}")
    public ResponseEntity<Void> deleteUser(@PathVariable Long id) {
        userService.deleteUser(id);
        return ResponseEntity.noContent().build();
    }

    // ── Roles ──────────────────────────────────────────────────────────────────
    @GetMapping("/roles")
    public List<RoleDto> roles() {
        return userService.listRoles();
    }

    @PostMapping("/roles")
    public ResponseEntity<RoleDto> createRole(@Valid @RequestBody RoleRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(userService.createRole(req));
    }

    @PutMapping("/roles/{id}")
    public RoleDto updateRole(@PathVariable Long id, @Valid @RequestBody RoleRequest req) {
        return userService.updateRole(id, req);
    }

    @DeleteMapping("/roles/{id}")
    public ResponseEntity<Void> deleteRole(@PathVariable Long id) {
        userService.deleteRole(id);
        return ResponseEntity.noContent().build();
    }

    // ── My account ─────────────────────────────────────────────────────────────
    @GetMapping("/me")
    public Me me() {
        return accountService.me();
    }

    @PutMapping("/me")
    public Me updateMe(@Valid @RequestBody ProfileRequest req) {
        return accountService.updateProfile(req);
    }

    @PostMapping("/me/password")
    public ResponseEntity<Void> changePassword(@Valid @RequestBody PasswordRequest req) {
        accountService.changePassword(req);
        return ResponseEntity.noContent().build();
    }
}
