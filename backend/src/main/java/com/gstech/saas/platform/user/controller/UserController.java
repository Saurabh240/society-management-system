package com.gstech.saas.platform.user.controller;

import com.gstech.saas.platform.user.dto.*;
import com.gstech.saas.platform.common.ApiResponse;
import com.gstech.saas.platform.tenant.service.TenantService;
import com.gstech.saas.platform.user.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/users")
public class UserController {

    private final UserService service;

    private final TenantService tenantService;

    private final com.gstech.saas.platform.user.service.MyProfileService myProfile;

    public UserController(UserService service, TenantService tenantService,
                          com.gstech.saas.platform.user.service.MyProfileService myProfile) {
        this.service = service;
        this.tenantService = tenantService;
        this.myProfile = myProfile;
    }

    /** The logged-in user's own profile (Settings > Account). */
    @GetMapping("/me")
    public MyProfile me() {
        return myProfile.me();
    }

    @PutMapping("/me")
    public MyProfile updateMe(@Valid @RequestBody UpdateMyProfileRequest req) {
        return myProfile.update(req);
    }

    @PostMapping("/me/password")
    public ResponseEntity<Void> changeMyPassword(@Valid @RequestBody ChangeMyPasswordRequest req) {
        myProfile.changePassword(req);
        return ResponseEntity.noContent().build();
    }

    /**
     * Public endpoint — checks if a company name is available during signup.
     * Used by the frontend with debounce on the Company Name field.
     * GET /users/check-company?name=MyCompany
     */
    @GetMapping("/check-company")
    public ResponseEntity<ApiResponse<java.util.Map<String, Boolean>>> checkCompany(
            @RequestParam String name) {
        boolean available = tenantService.isCompanyNameAvailable(name);
        return ResponseEntity.ok(ApiResponse.success(java.util.Map.of("available", available)));
    }

    @PostMapping("/register")
    public UserResponse register(@Valid @RequestBody RegisterRequest req) {
        return service.register(req);
    }


    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(
            @RequestBody LoginRequest req,
            HttpServletResponse response) {        // ← added HttpServletResponse
        return ResponseEntity.ok(service.login(req, response));
    }

    @GetMapping
    public ResponseEntity<List<UserResponse>> list() {
        return ResponseEntity.ok(service.listUsers());
    }

    @PostMapping("/invite")
    public ResponseEntity<UserResponse> invite(
            @Valid @RequestBody InviteUserRequest req) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.invite(req));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<Void> resetPassword(
            @RequestBody ResetPasswordRequest request) {

        service.resetPassword(request);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/status")
    public ResponseEntity<UserResponse> updateStatus(
            @PathVariable Long id,
            @RequestBody UpdateStatusRequest req) {

        return ResponseEntity.ok(service.updateStatus(id, req));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.deleteUser(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/refresh")
    public ResponseEntity<RefreshResponse> refresh(
            @CookieValue(value = "refresh_token", required = false) String refreshToken,
            HttpServletResponse response) {

        if (refreshToken == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(service.refresh(refreshToken, response));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(Authentication authentication,
                                       HttpServletRequest httpRequest) {
        service.logout(authentication);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/roles")
    public ResponseEntity<List<RoleResponse>> getRoles() {
        return ResponseEntity.ok(service.getRoles());
    }

}