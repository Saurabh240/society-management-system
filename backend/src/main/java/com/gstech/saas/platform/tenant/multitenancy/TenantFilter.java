package com.gstech.saas.platform.tenant.multitenancy;

import com.gstech.saas.platform.audit.service.AuditService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

import static com.gstech.saas.platform.audit.model.AuditEvent.TENANT_RESOLVED;

@Component
@Order(1)
public class TenantFilter extends OncePerRequestFilter {

    private final TenantResolver resolver;
    private final AuditService auditService;

    public TenantFilter(TenantResolver resolver,AuditService auditService) {
        this.resolver = resolver;
        this.auditService =auditService;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain chain
    ) throws IOException, ServletException {

        try {
            // The read-only support view must never change anything.
            if (resolver.viewTenant(request) != null && !TenantResolver.isReadOnly(request.getMethod())) {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                response.setContentType("application/json");
                response.getWriter().write("{\"message\":\"Read-only access: changes are not allowed while viewing a tenant.\"}");
                return;
            }
            Long tenantId = resolver.resolve(request);
            TenantContext.set(tenantId);

            auditService.log(
                    TENANT_RESOLVED.name(),
                    "Tenant",
                    tenantId,
                    null
            );

            chain.doFilter(request, response);
        } finally {
            TenantContext.clear();
        }

    }
}

