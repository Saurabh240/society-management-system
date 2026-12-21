package com.gstech.saas.platform.admin;

import com.gstech.saas.platform.tenant.multitenancy.TenantResolver;
import com.gstech.saas.platform.user.model.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.nio.charset.StandardCharsets;

/**
 * Applies the view / edit / delete switches of a platform user's role to the platform
 * endpoints. Platform users without a role (the original admin) are never restricted.
 */
@Component
@RequiredArgsConstructor
public class PlatformPermissionInterceptor implements HandlerInterceptor {

    private final PlatformAccessService access;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        String method = request.getMethod();
        if ("OPTIONS".equalsIgnoreCase(method)) return true;
        // read-only support view of a tenant: the tenant's own endpoints are used
        if (request.getHeader(TenantResolver.VIEW_HEADER) != null) return true;

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getAuthorities().stream()
                .noneMatch(a -> "ROLE_PLATFORM_ADMIN".equals(a.getAuthority()))) {
            return true; // tenant users: handled by SecurityConfig
        }

        String menu = menuFor(request.getRequestURI());
        if (menu == null) return true;

        String action = switch (method.toUpperCase()) {
            case "GET", "HEAD" -> "view";
            case "DELETE" -> "delete";
            default -> "edit";
        };

        User user;
        try {
            user = access.currentUser();
        } catch (Exception e) {
            return true; // SecurityConfig already limits these paths to platform admins
        }
        if (access.allowed(user, menu, action)) return true;

        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"message\":\"Your platform role does not allow you to "
                + action + " " + menu + ".\"}");
        return false;
    }

    static String menuFor(String path) {
        if (path == null) return null;
        if (path.startsWith("/platform/admin/dashboard")) return "dashboard";
        if (path.startsWith("/platform/admin/subscriptions") || path.startsWith("/subscription")) return "subscriptions";
        if (path.startsWith("/platform/admin/tenants") || path.startsWith("/platform/tenants")
                || path.startsWith("/platform/demo")
                || path.startsWith("/platform/admin/maintenance")) return "tenants";
        if (path.startsWith("/platform/admin/users") || path.startsWith("/platform/admin/roles")) return "settings";
        return null; // /platform/admin/me/** and anything else
    }
}
