package com.gstech.saas.platform.tenantrole;

import com.gstech.saas.platform.admin.PlatformAccessService;
import com.gstech.saas.platform.tenantrole.TenantRoleDtos.MyAccess;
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

/** Applies the view / edit / delete switches of a tenant user's role to the tenant API. */
@Component
@RequiredArgsConstructor
public class TenantPermissionInterceptor implements HandlerInterceptor {

    private final PlatformAccessService access;
    private final TenantRoleService roles;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String method = request.getMethod();
        if ("OPTIONS".equalsIgnoreCase(method)) return true;

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getAuthorities().stream().noneMatch(a ->
                "ROLE_MANAGER".equals(a.getAuthority()) || "ROLE_VIEWER".equals(a.getAuthority()))) {
            return true; // admins are unrestricted; unauthenticated calls are handled by SecurityConfig
        }
        String menu = TenantPermissions.menuFor(request.getRequestURI());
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
            return true;
        }
        MyAccess my = roles.accessOf(user);
        if (my.permissions() == null || TenantPermissions.allows(my.permissions(), menu, action)) return true;

        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"message\":\"Your role does not allow you to " + action + " this section.\"}");
        return false;
    }
}
