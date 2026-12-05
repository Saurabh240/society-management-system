package com.gstech.saas.platform.subscription;

import com.gstech.saas.platform.subscription.model.ModuleKeys;
import com.gstech.saas.platform.subscription.service.SubscriptionService;
import com.gstech.saas.platform.tenant.multitenancy.TenantContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.nio.charset.StandardCharsets;
import java.util.Set;

/** Blocks API calls into modules the platform admin switched off for the tenant. */
@Component
@RequiredArgsConstructor
public class ModuleAccessInterceptor implements HandlerInterceptor {

    private final SubscriptionService subscriptionService;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) return true;

        String module = ModuleKeys.forPath(request.getRequestURI());
        if (module == null) return true;

        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_PLATFORM_ADMIN".equals(a.getAuthority()))) {
            return true;
        }

        Long tenantId = TenantContext.get();
        if (tenantId == null || tenantId == 0L) return true;

        Set<String> disabled = subscriptionService.getDisabledModules(tenantId);
        if (!disabled.contains(module)) return true;

        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType("application/json");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"success\":false,\"error\":\"This module is not enabled for your account.\","
                + "\"errorCode\":\"MODULE_DISABLED\",\"message\":\"This module is not enabled for your account.\"}");
        return false;
    }
}
