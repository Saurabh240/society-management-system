package com.gstech.saas.platform.tenantrole;

import java.util.Map;

public final class TenantRoleDtos {
    private TenantRoleDtos() {}

    public record RoleRequest(String name, String description, Map<String, Map<String, Boolean>> permissions) {}

    public record RoleDto(Long id, String name, String description, boolean defaultRole, boolean system,
                          long userCount, Map<String, Map<String, Boolean>> permissions) {}

    /** The signed-in user's own role. permissions == null means unrestricted. */
    public record MyAccess(String roleName, Map<String, Map<String, Boolean>> permissions) {}
}
