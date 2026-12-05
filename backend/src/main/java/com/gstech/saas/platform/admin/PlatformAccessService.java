package com.gstech.saas.platform.admin;

import com.gstech.saas.platform.user.model.User;
import com.gstech.saas.platform.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

/** Who is the logged-in platform user and what may they do. */
@Service
@RequiredArgsConstructor
public class PlatformAccessService {

    private final UserRepository users;
    private final PlatformRoleRepository roles;

    /** The user id the JwtFilter put on the request (it works while a tenant is being viewed, too). */
    public User currentUser() {
        Object id = null;
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            id = attrs.getRequest().getAttribute("x-user-id");
        }
        if (!(id instanceof Long userId)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Not signed in");
        }
        return users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
    }

    /** Platform users without a role (the original admin account) have full access. */
    public Map<String, Map<String, Boolean>> permissionsOf(User user) {
        if (user.getPlatformRoleId() == null) return PlatformPermissions.full();
        return roles.findById(user.getPlatformRoleId())
                .map(r -> PlatformPermissions.parse(r.getPermissions()))
                .orElseGet(PlatformPermissions::none);
    }

    public String roleNameOf(User user) {
        if (user.getPlatformRoleId() == null) return "Platform Administrator";
        return roles.findById(user.getPlatformRoleId()).map(PlatformRole::getName).orElse("No role");
    }

    public boolean allowed(User user, String menu, String action) {
        return PlatformPermissions.allows(permissionsOf(user), menu, action);
    }
}
