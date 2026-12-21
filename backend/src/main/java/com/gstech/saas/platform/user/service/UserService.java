package com.gstech.saas.platform.user.service;

import static com.gstech.saas.platform.audit.model.AuditEvent.LOGIN;

import com.gstech.saas.platform.tenant.model.Tenant;
import com.gstech.saas.platform.tenant.model.TenantStatus;
import com.gstech.saas.platform.tenant.repository.TenantRepository;
import com.gstech.saas.platform.tenant.service.TenantPersistenceService;
import com.gstech.saas.platform.tenant.service.TenantService;
import com.gstech.saas.platform.subscription.model.Subscription;
import com.gstech.saas.platform.subscription.model.SubscriptionPlan;
import com.gstech.saas.platform.subscription.model.SubscriptionStatus;
import com.gstech.saas.platform.subscription.repository.SubscriptionRepository;
import com.gstech.saas.platform.user.dto.*;
import com.gstech.saas.platform.user.model.*;
import com.gstech.saas.platform.user.repository.PasswordResetTokenRepository;
import com.gstech.saas.platform.user.repository.RefreshTokenRepository;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseCookie;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.gstech.saas.platform.audit.service.AuditService;
import com.gstech.saas.platform.security.JwtTokenProvider;
import com.gstech.saas.platform.security.Role;
import com.gstech.saas.platform.tenant.multitenancy.TenantContext;
import com.gstech.saas.platform.user.repository.UserRepository;
import com.gstech.saas.bootstrap.DataSeeder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserService {

    @Value("${app.frontend.base-url}")
    private String frontendBaseUrl;

    private final UserRepository              repo;
    private final JwtTokenProvider            jwtTokenProvider;
    private final PasswordEncoder             encoder;
    private final AuditService                auditService;
    private final RefreshTokenRepository      refreshTokenRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final MailService                 mailService;
    private final TenantService               tenantService;
    private final TenantRepository            tenantRepository;
    private final TenantPersistenceService    tenantPersistenceService; // commits tenant in own tx
    private final SubscriptionRepository      subscriptionRepository;
    private final DataSeeder                  dataSeeder;
    private final com.gstech.saas.platform.tenantrole.TenantRoleService tenantRoleService;

    // ═══════════════════════════════════════════════════════════════════════
    // REGISTER
    // NOT @Transactional — each step (tenant, subscription, user) commits
    // independently so that DataSeeder.seedTenant() (REQUIRES_NEW) can see
    // the committed Tenant row via READ COMMITTED on its new connection.
    // ═══════════════════════════════════════════════════════════════════════
    public UserResponse register(RegisterRequest req) {

        Long tenantId = TenantContext.get();

        if (tenantId == null) {
            throw new RuntimeException("Tenant not resolved");
        }

        // One email = one account = one tenant (case-insensitive).
        String normalizedEmail = req.email() == null ? "" : req.email().trim().toLowerCase();
        if (normalizedEmail.isEmpty()) {
            throw new ResponseStatusException(HttpStatusCode.valueOf(400), "Email is required.");
        }
        if (repo.findFirstByEmailIgnoreCase(normalizedEmail).isPresent()) {
            throw new ResponseStatusException(HttpStatusCode.valueOf(409),
                    "An account with this email already exists. Use a different email or sign in.");
        }

        // Self-signup: TenantContext=0 means localhost or no subdomain
        if (tenantId == 0L) {
            tenantId = createTenantForSignup(req);
        } else {
            // /users/register is public. Letting an anonymous caller create a user
            // inside an EXISTING tenant would be an unauthenticated way to join it
            // as an admin; existing tenants add users through POST /users/invite.
            throw new ResponseStatusException(HttpStatusCode.valueOf(403),
                    "Registration for an existing company is by invitation only.");
        }

        User user = new User();
        user.setEmail(normalizedEmail);
        user.setFirstName(req.firstName());
        user.setLastName(req.lastName());
        user.setPassword(encoder.encode(req.password()));
        // Never trust a client-supplied role on the public signup endpoint
        // (it used to allow "role":"PLATFORM_ADMIN"). Self-signup always
        // creates the owner of a brand-new tenant.
        user.setRole(Role.TENANT_ADMIN);
        user.setStatus(UserStatus.ACTIVE);
        user.setTenantId(tenantId);

        User saved = repo.save(user);

        return new UserResponse(
                saved.getId(),
                saved.getFirstName(),
                saved.getLastName(),
                saved.getEmail(),
                saved.getRole(),
                saved.getStatus(),
                null,
                "Admin"
        );
    }

    /**
     * Creates Tenant + Subscription, then seeds default data.
     *
     * Commit order:
     *  1. TenantPersistenceService.saveTenant()  — REQUIRES_NEW → committed immediately
     *  2. subscriptionRepository.save()           — auto-commits (no outer @Transactional)
     *  3. DataSeeder.seedTenant()                 — REQUIRES_NEW → sees committed Tenant row
     *
     * Returns the new tenant's id.
     */
    private Long createTenantForSignup(RegisterRequest req) {

        // Guard: company name must be unique
        if (tenantRepository.existsByNameIgnoreCase(req.companyName())) {
            throw new ResponseStatusException(
                    HttpStatusCode.valueOf(409),
                    "A company with this name already exists. Please use a different company name.");
        }

        String base      = req.companyName()
                .toLowerCase()
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-|-$", "");
        String subdomain = base + "-" + System.currentTimeMillis();

        Tenant tenant = new Tenant();
        tenant.setName(req.companyName());
        tenant.setSubdomain(subdomain);
        tenant.setStatus(TenantStatus.ACTIVE);
        tenant.setAccountOwner(req.firstName() + " " + req.lastName());
        if (req.streetAddress() != null) tenant.setStreetAddress(req.streetAddress());
        if (req.city()          != null) tenant.setCity(req.city());
        if (req.state()         != null) tenant.setState(req.state());
        if (req.zipCode()       != null) tenant.setZipCode(req.zipCode());
        if (req.phone()         != null) tenant.setPhone(req.phone());
        // company email defaults to the registering user's email
        tenant.setEmail(req.companyEmail() != null && !req.companyEmail().isBlank()
                ? req.companyEmail() : req.email());
        if (req.accountUrl()    != null) tenant.setAccountUrl(req.accountUrl());

        // STEP 1 — commit tenant in its own transaction so seeder can see it
        Long newTenantId = tenantPersistenceService.saveTenant(tenant);
        log.info("New tenant created: id={}, name={}, subdomain={}", newTenantId, tenant.getName(), subdomain);

        // STEP 2 — save subscription (auto-commits, no outer tx)
        Subscription subscription = new Subscription();
        subscription.setTenantId(newTenantId);
        subscription.setUnitLimit(15);
        subscription.setStatus(SubscriptionStatus.ACTIVE);
        subscription.setPlanName("Free Trial");
        subscription.setPlan(SubscriptionPlan.FREE);
        subscription.setPlanSelected(false);
        subscription.setDisabledModules(com.gstech.saas.platform.subscription.model.ModuleKeys
                .defaultsFor(SubscriptionPlan.FREE));
        subscriptionRepository.save(subscription);

        // STEP 3 — seed default data in its own transaction (REQUIRES_NEW)
        // Tenant row is already committed above, so FK check passes.
        try {
            tenantService.seedNewTenant(newTenantId);
        } catch (Exception e) {
            log.warn("Seed failed for tenantId={}: {} — registration will still succeed",
                    newTenantId, e.getMessage());
        }

        return newTenantId;
    }

    // ═══════════════════════════════════════════════════════════════════════
    // LOGIN
    // ═══════════════════════════════════════════════════════════════════════
    @Transactional
    public LoginResponse login(LoginRequest req, HttpServletResponse response) {

        Long tenantId = TenantContext.get();
        if (tenantId == null) throw new RuntimeException("Tenant not resolved");

        // On localhost TenantResolver returns 0L (no subdomain).
        // Real users have their actual tenantId — look up by email alone,
        // then read tenantId from the user row for correct JWT generation.
        User user;
        if (tenantId == 0L) {
            user = repo.findFirstByEmailIgnoreCase(req.email())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatusCode.valueOf(404), "User not found"));
            tenantId = user.getTenantId();
        } else {
            user = repo.findByEmailIgnoreCaseAndTenantId(req.email(), tenantId)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatusCode.valueOf(404), "User not found"));
        }

        if (user.getStatus() == UserStatus.INACTIVE) {
            throw new ResponseStatusException(HttpStatusCode.valueOf(403), "User is inactive");
        }

        if (user.getRole() != Role.PLATFORM_ADMIN) {
            Tenant loginTenant = tenantRepository.findById(tenantId).orElse(null);
            if (loginTenant != null) {
                if (loginTenant.isDemo() && loginTenant.getDemoExpiresAt() != null
                        && loginTenant.getDemoExpiresAt().isBefore(Instant.now())) {
                    throw new ResponseStatusException(HttpStatusCode.valueOf(403),
                            "This demo account has ended. Please contact us to continue.");
                }
                if (loginTenant.getStatus() != TenantStatus.ACTIVE) {
                    throw new ResponseStatusException(HttpStatusCode.valueOf(403),
                            "This account is disabled. Please contact support.");
                }
            }
        }

        if (Boolean.TRUE.equals(user.getTemporaryPassword())) {
            if (user.getTempPasswordExpiry() != null &&
                    user.getTempPasswordExpiry().isBefore(Instant.now())) {
                throw new ResponseStatusException(HttpStatusCode.valueOf(403),
                        "Temporary password expired. Please reset your password.");
            }
        }

        if (!encoder.matches(req.password(), user.getPassword())) {
            throw new BadCredentialsException("Invalid credentials");
        }

        String accessToken = jwtTokenProvider.generateToken(
                tenantId, user.getEmail(), user.getRole().name(), user.getId());

        auditService.log(LOGIN.name(), "User", user.getId(), user.getId());
        refreshTokenRepository.revokeAllByUserId(user.getId());
        issueRefreshTokenCookie(user.getId(), tenantId, response);

        Subscription sub = subscriptionRepository.findByTenantId(tenantId);
        boolean planSelected = sub != null && sub.isPlanSelected();

        return new LoginResponse(accessToken, user.getRole().name(), planSelected);
    }

    @Transactional
    public RefreshResponse refresh(String refreshToken, HttpServletResponse response) {

        Claims claims;
        try {
            claims = jwtTokenProvider.parseRefreshToken(refreshToken);
        } catch (Exception e) {
            throw new BadCredentialsException("Invalid or expired refresh token");
        }

        Long userId = Long.valueOf(claims.getSubject());
        String hash = sha256Hex(refreshToken);

        RefreshToken stored = refreshTokenRepository
                .findByTokenHashAndRevokedFalse(hash)
                .orElseThrow(() -> new BadCredentialsException("Refresh token revoked or not found"));

        stored.setRevoked(true);
        refreshTokenRepository.save(stored);

        User user = repo.findById(userId)
                .orElseThrow(() -> new BadCredentialsException("User not found"));

        String newAccessToken = jwtTokenProvider.generateToken(
                stored.getTenantId(), user.getEmail(), user.getRole().name(), user.getId());

        // issue exactly one rotated refresh token (it used to issue two)
        issueRefreshTokenCookie(userId, stored.getTenantId(), response);

        return new RefreshResponse(newAccessToken);
    }

    @Transactional
    public void logout(Authentication authentication) {
        // JwtFilter sets the principal to the token subject (the user's email),
        // not an AuthUser, so the old cast threw ClassCastException on every logout.
        String email = authentication.getName();
        Long tenantId = TenantContext.get();
        User user = (tenantId != null && tenantId != 0L)
                ? repo.findByEmailIgnoreCaseAndTenantId(email, tenantId).orElse(null)
                : repo.findFirstByEmailIgnoreCase(email).orElse(null);
        if (user != null) {
            refreshTokenRepository.revokeAllByUserId(user.getId());
        }
    }

    public List<UserResponse> listUsers() {
        Long tenantId = TenantContext.get();
        if (tenantId == null) throw new RuntimeException("Tenant not resolved");
        return repo.findAllByTenantId(tenantId).stream().map(this::toResponse).toList();
    }

    public UserResponse updateStatus(Long id, UpdateStatusRequest req) {
        Long tenantId = TenantContext.get();
        User user = repo.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new RuntimeException("User not found"));
        user.setStatus(req.status());
        repo.save(user);
        return toResponse(user);
    }

    public void deleteUser(Long id) {
        Long tenantId = TenantContext.get();
        User user = repo.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new RuntimeException("User not found"));
        repo.delete(user);
    }

    @Transactional
    public UserResponse invite(InviteUserRequest req) {
        Long tenantId = TenantContext.get();
        if (tenantId == null) throw new RuntimeException("Tenant not resolved");
        String inviteEmail = req.email() == null ? "" : req.email().trim().toLowerCase();
        if (repo.findFirstByEmailIgnoreCase(inviteEmail).isPresent())
            throw new ResponseStatusException(HttpStatusCode.valueOf(409),
                    "A user with this email already exists. An email can belong to only one account.");
        Role inviteRole = req.role();
        Long inviteRoleId = null;
        if (req.roleId() != null) {
            com.gstech.saas.platform.tenantrole.TenantRole tr = tenantRoleService.resolveForInvite(tenantId, req.roleId());
            inviteRole = com.gstech.saas.platform.tenantrole.TenantRoleService.baseRole(tr);
            inviteRoleId = tr.getId();
        }
        if (inviteRole == null || inviteRole == Role.PLATFORM_ADMIN)
            throw new ResponseStatusException(HttpStatusCode.valueOf(400),
                    "Role must be TENANT_ADMIN, MANAGER or VIEWER");

        String tempPassword = generateTempPassword();
        User user = new User();
        user.setFirstName(req.firstName());
        user.setLastName(req.lastName());
        user.setEmail(inviteEmail);
        user.setPassword(encoder.encode(tempPassword));
        user.setRole(inviteRole);
        user.setTenantRoleId(inviteRoleId);
        user.setTenantId(tenantId);
        user.setStatus(UserStatus.ACTIVE);
        user.setTemporaryPassword(true);
        user.setTempPasswordExpiry(Instant.now().plus(24, ChronoUnit.HOURS));

        User saved = repo.save(user);
        passwordResetTokenRepository.markAllUsedByUserId(saved.getId());

        String rawToken   = UUID.randomUUID().toString();
        String tokenHash  = sha256Hex(rawToken);
        PasswordResetToken resetToken = new PasswordResetToken();
        resetToken.setUserId(saved.getId());
        resetToken.setTenantId(tenantId);
        resetToken.setTokenHash(tokenHash);
        resetToken.setExpiresAt(Instant.now().plus(24, ChronoUnit.HOURS));
        resetToken.setUsed(false);
        passwordResetTokenRepository.save(resetToken);

        String base = frontendBaseUrl.endsWith("/")
                ? frontendBaseUrl.substring(0, frontendBaseUrl.length() - 1) : frontendBaseUrl;
        String resetLink = base + "/reset-password?token=" + rawToken;
        try {
            mailService.sendInviteEmail(saved.getEmail(),
                    saved.getFirstName() + " " + saved.getLastName(),
                    tempPassword, resetLink);
        } catch (Exception e) {
            log.error("Invite email failed for {}: {}", saved.getEmail(), e.getMessage());
            // roll back so the user can simply be invited again once email works
            throw new ResponseStatusException(HttpStatusCode.valueOf(502),
                    "The invitation email could not be sent. Please check the email settings and try again.");
        }

        return toResponse(saved);
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        String hash = sha256Hex(request.token());
        PasswordResetToken token = passwordResetTokenRepository
                .findByTokenHashAndUsedFalse(hash)
                .orElseThrow(() -> new ResponseStatusException(HttpStatusCode.valueOf(400),
                        "This link is invalid or has already been used."));
        if (token.getExpiresAt().isBefore(Instant.now()))
            throw new ResponseStatusException(HttpStatusCode.valueOf(400),
                    "This link has expired. Ask your administrator to invite you again.");

        User user = repo.findById(token.getUserId())
                .orElseThrow(() -> new RuntimeException("User not found"));
        user.setPassword(encoder.encode(request.newPassword()));
        user.setStatus(UserStatus.ACTIVE);
        user.setTemporaryPassword(false);
        user.setTempPasswordExpiry(null);
        repo.save(user);
        token.setUsed(true);
        passwordResetTokenRepository.save(token);
    }

    public List<RoleResponse> getRoles() {
        Long tenantId = TenantContext.get();
        if (tenantId == null) throw new RuntimeException("Tenant not resolved");
        return List.of(
                buildRoleResponse(Role.TENANT_ADMIN, "Full Access", tenantId),
                buildRoleResponse(Role.MANAGER,      "Read/Write",  tenantId),
                buildRoleResponse(Role.VIEWER,        "Read Only",   tenantId)
        );
    }

    // ─── Helpers ──────────────────────────────────────────────────────────

    private String issueRefreshTokenCookie(Long userId, Long tenantId,
                                           HttpServletResponse response) {
        UUID tokenId = UUID.randomUUID();
        String refreshJwt = jwtTokenProvider.generateRefreshToken(userId, tokenId);
        RefreshToken rt = new RefreshToken();
        rt.setUserId(userId);
        rt.setTenantId(tenantId);
        rt.setTokenHash(sha256Hex(refreshJwt));
        rt.setExpiresAt(Instant.now().plus(7, ChronoUnit.DAYS));
        refreshTokenRepository.save(rt);

        ResponseCookie cookie = ResponseCookie.from("refresh_token", refreshJwt)
                .httpOnly(true).secure(false).sameSite("Strict")
                .path("/users/refresh").maxAge(Duration.ofDays(7)).build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
        return refreshJwt;
    }

    private String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 not available", e);
        }
    }

    private UserResponse toResponse(User user) {
        return new UserResponse(user.getId(), user.getFirstName(), user.getLastName(),
                user.getEmail(), user.getRole(), user.getStatus(),
                user.getTenantRoleId(), tenantRoleService.roleNameOf(user));
    }

    private RoleResponse buildRoleResponse(Role role, String label, Long tenantId) {
        long count = repo.countByRoleAndTenantId(role, tenantId);
        return new RoleResponse(role.name(), label, count);
    }

    private String generateTempPassword() {
        // The login form requires an upper case letter, a lower case letter and a digit,
        // so a temporary password has to contain all three.
        String upper = "ABCDEFGHJKLMNPQRSTUVWXYZ";
        String lower = "abcdefghijkmnopqrstuvwxyz";
        String digits = "23456789";
        String all = upper + lower + digits;
        SecureRandom random = new SecureRandom();
        List<Character> chars = new java.util.ArrayList<>();
        chars.add(upper.charAt(random.nextInt(upper.length())));
        chars.add(lower.charAt(random.nextInt(lower.length())));
        chars.add(digits.charAt(random.nextInt(digits.length())));
        for (int i = 0; i < 7; i++) chars.add(all.charAt(random.nextInt(all.length())));
        java.util.Collections.shuffle(chars, random);
        StringBuilder password = new StringBuilder();
        for (char c : chars) password.append(c);
        return password.toString();
    }
}