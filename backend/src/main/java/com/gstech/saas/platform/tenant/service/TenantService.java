package com.gstech.saas.platform.tenant.service;

import com.gstech.saas.bootstrap.DataSeeder;
import com.gstech.saas.platform.audit.service.AuditService;
import com.gstech.saas.platform.tenant.model.CreateTenantRequest;
import com.gstech.saas.platform.tenant.model.TenantResponse;
import com.gstech.saas.platform.tenant.model.Tenant;
import com.gstech.saas.platform.tenant.model.UpdateTenantRequest;
import com.gstech.saas.platform.tenant.repository.TenantRepository;
import com.gstech.saas.platform.security.Role;
import com.gstech.saas.platform.user.dto.RegisterRequest;
import com.gstech.saas.platform.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TenantService {

    private final TenantRepository tenantRepository;
    private final AuditService     auditService;
    private final DataSeeder       dataSeeder;
    private final UserRepository   userRepository;

    @Transactional
    public TenantResponse createTenant(CreateTenantRequest request) {

        if (tenantRepository.existsBySubdomain(request.subdomain())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Tenant subdomain already exists");
        }

        Tenant tenant = new Tenant();
        tenant.setName(request.name());
        tenant.setSubdomain(request.subdomain());
        tenant.setStatus(request.status());

        Tenant saved = tenantRepository.save(tenant);

        auditService.log(
                "TENANT_CREATED",
                "Tenant",
                saved.getId(),
                null
        );

        // ── Seed default data for the new tenant ──────────────────────────────
        dataSeeder.seedTenant(saved.getId());

        return mapToResponse(saved);
    }

    @Transactional
    public TenantResponse updateTenant(Long id, UpdateTenantRequest request) {
        Tenant tenant = tenantRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tenant not found"));

        tenant.setName(request.name());
        tenant.setStreetAddress(request.streetAddress());
        tenant.setCity(request.city());
        tenant.setState(request.state());
        tenant.setZipCode(request.zipCode());
        tenant.setPhone(request.phone());
        tenant.setEmail(request.email());
        tenant.setAccountOwner(request.accountOwner());
        tenant.setAccountUrl(request.accountUrl());

        if (request.status() != null) {
            tenant.setStatus(request.status());
        }

        Tenant saved = tenantRepository.save(tenant);
        auditService.log("TENANT_UPDATED", "Tenant", saved.getId(), null);

        return mapToResponse(saved);
    }

    public List<TenantResponse> getAllTenants() {
        return tenantRepository.findAll()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    public TenantResponse get(Long id) {
        Tenant tenant = tenantRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tenant not found"));
        TenantResponse r = mapToResponse(tenant);
        // Companies registered before the company e-mail was collected have none stored:
        // show the account owner's login e-mail instead of an empty field.
        if (r.email() == null || r.email().isBlank()) {
            String fallback = userRepository
                    .findFirstByTenantIdAndRoleOrderByIdAsc(id, Role.TENANT_ADMIN)
                    .map(u -> u.getEmail()).orElse(null);
            if (fallback != null) {
                r = new TenantResponse(r.id(), r.name(), r.subdomain(), r.status(), r.streetAddress(),
                        r.city(), r.state(), r.zipCode(), r.phone(), fallback, r.accountOwner(), r.accountUrl());
            }
        }
        return r;
    }

    /**
     * Called during signup to ensure no other tenant has the same company name.
     * Case-insensitive comparison.
     */
    public void checkCompanyNameAvailable(String companyName) {
        if (tenantRepository.existsByNameIgnoreCase(companyName)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A company with this name already exists. Please use a different company name.");
        }
    }

    /**
     * Public endpoint: check if company name is available (for signup page debounce).
     * Called by UserController GET /users/check-company.
     */
    public boolean isCompanyNameAvailable(String name) {
        return !tenantRepository.existsByNameIgnoreCase(name);
    }

    /**
     * Seeds default data (CoA, sample association, units, templates) for a
     * newly created tenant. Exposed as public so UserService can call it after
     * creating a tenant during self-signup. DataSeeder runs in REQUIRES_NEW so
     * seed failures never roll back the parent transaction.
     */
    public void seedNewTenant(Long tenantId) {
        dataSeeder.seedTenant(tenantId);
    }

    public void updateAccountInfo(Long tenantId, RegisterRequest req) {
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new RuntimeException("Tenant not found"));

        tenant.setName(req.companyName());
        tenant.setStreetAddress(req.streetAddress());
        tenant.setCity(req.city());
        tenant.setState(req.state());
        tenant.setZipCode(req.zipCode());
        tenant.setPhone(req.phone());
        tenant.setEmail(req.companyEmail());
        tenant.setAccountUrl(req.accountUrl());
        tenant.setAccountOwner(req.firstName() + " " + req.lastName());

        tenantRepository.save(tenant);
    }

    // ── Mapping ───────────────────────────────────────────────────────────────

    private TenantResponse mapToResponse(Tenant tenant) {
        return new TenantResponse(
                tenant.getId(),
                tenant.getName(),
                tenant.getSubdomain(),
                tenant.getStatus(),
                tenant.getStreetAddress(),
                tenant.getCity(),
                tenant.getState(),
                tenant.getZipCode(),
                tenant.getPhone(),
                tenant.getEmail(),
                tenant.getAccountOwner(),
                tenant.getAccountUrl()
        );
    }
}