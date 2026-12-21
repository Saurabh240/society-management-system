package com.gstech.saas.platform.tenantrole;

import com.gstech.saas.platform.security.Role;
import com.gstech.saas.platform.tenant.multitenancy.TenantContext;
import com.gstech.saas.platform.tenantrole.TenantRoleDtos.MyAccess;
import com.gstech.saas.platform.tenantrole.TenantRoleDtos.RoleDto;
import com.gstech.saas.platform.tenantrole.TenantRoleDtos.RoleRequest;
import com.gstech.saas.platform.user.model.User;
import com.gstech.saas.platform.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class TenantRoleService {

    private final TenantRoleRepository roles;
    private final UserRepository users;

    private Long tenant() {
        Long id = TenantContext.get();
        if (id == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tenant not resolved");
        return id;
    }

    /** Creates the Admin / Manager / Viewer roles of a tenant the first time they are needed. */
    @Transactional
    public void ensureDefaults(Long tenantId) {
        if (!roles.findAllByTenantIdOrderByIdAsc(tenantId).isEmpty()) return;
        seed(tenantId, "Admin", "Full access to all features and settings", "TENANT_ADMIN", true, TenantPermissions.full());
        seed(tenantId, "Manager", "Can view and edit most features, limited delete access", "MANAGER", false, TenantPermissions.manager());
        seed(tenantId, "Viewer", "Read-only access to all features", "VIEWER", false, TenantPermissions.viewOnly());
    }

    private void seed(Long tenantId, String name, String desc, String key, boolean def, Map<String, Map<String, Boolean>> perms) {
        TenantRole r = new TenantRole();
        r.setTenantId(tenantId);
        r.setName(name);
        r.setDescription(desc);
        r.setSystemKey(key);
        r.setDefaultRole(def);
        r.setPermissions(TenantPermissions.toJson(perms));
        roles.save(r);
    }

    @Transactional
    public List<RoleDto> list() {
        Long tenantId = tenant();
        ensureDefaults(tenantId);
        List<User> all = users.findAllByTenantId(tenantId);
        return roles.findAllByTenantIdOrderByIdAsc(tenantId).stream().map(r -> toDto(r, all)).toList();
    }

    @Transactional
    public RoleDto create(RoleRequest req) {
        Long tenantId = tenant();
        ensureDefaults(tenantId);
        String name = clean(req.name());
        if (roles.existsByTenantIdAndNameIgnoreCase(tenantId, name))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A role named \"" + name + "\" already exists.");
        TenantRole r = new TenantRole();
        r.setTenantId(tenantId);
        r.setName(name);
        r.setDescription(req.description() == null ? null : req.description().trim());
        r.setPermissions(TenantPermissions.toJson(req.permissions()));
        return toDto(roles.save(r), List.of());
    }

    @Transactional
    public RoleDto update(Long id, RoleRequest req) {
        Long tenantId = tenant();
        TenantRole r = find(id, tenantId);
        if (r.isDefaultRole())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The default Admin role cannot be edited.");
        if (r.getSystemKey() == null) { // custom roles may be renamed
            String name = clean(req.name());
            if (!name.equalsIgnoreCase(r.getName()) && roles.existsByTenantIdAndNameIgnoreCase(tenantId, name))
                throw new ResponseStatusException(HttpStatus.CONFLICT, "A role named \"" + name + "\" already exists.");
            r.setName(name);
            r.setDescription(req.description() == null ? null : req.description().trim());
        }
        Map<String, Map<String, Boolean>> perms = TenantPermissions.normalize(req.permissions());
        r.setPermissions(TenantPermissions.toJson(perms));
        roles.save(r);

        // keep the base security role of the people in this role in line with what it now allows
        Role base = TenantPermissions.canWrite(perms) ? Role.MANAGER : Role.VIEWER;
        List<User> all = users.findAllByTenantId(tenantId);
        for (User u : all) {
            if (u.getRole() == Role.TENANT_ADMIN || u.getRole() == Role.PLATFORM_ADMIN) continue;
            boolean mine = id.equals(u.getTenantRoleId())
                    || (u.getTenantRoleId() == null && r.getSystemKey() != null && r.getSystemKey().equals(u.getRole().name()));
            if (mine) {
                u.setTenantRoleId(id);
                u.setRole(base);
                users.save(u);
            }
        }
        return toDto(r, users.findAllByTenantId(tenantId));
    }

    @Transactional
    public void delete(Long id) {
        Long tenantId = tenant();
        TenantRole r = find(id, tenantId);
        if (r.isDefaultRole())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The default Admin role cannot be deleted.");
        long assigned = users.findAllByTenantId(tenantId).stream().filter(u -> belongsTo(u, r)).count();
        if (assigned > 0)
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    assigned + " user(s) still have the role \"" + r.getName() + "\". Move them to another role first.");
        roles.delete(r);
    }

    /** Role chosen when inviting: returns the role row (seeded roles are created on demand). */
    @Transactional
    public TenantRole resolveForInvite(Long tenantId, Long roleId) {
        ensureDefaults(tenantId);
        return find(roleId, tenantId);
    }

    /** The base security role a tenant role maps to. */
    public static Role baseRole(TenantRole r) {
        if (r.isDefaultRole()) return Role.TENANT_ADMIN;
        return TenantPermissions.canWrite(TenantPermissions.parse(r.getPermissions())) ? Role.MANAGER : Role.VIEWER;
    }

    /** Permissions that apply to a user; null = unrestricted. */
    @Transactional
    public MyAccess accessOf(User user) {
        if (user.getRole() == Role.TENANT_ADMIN || user.getRole() == Role.PLATFORM_ADMIN || user.getTenantId() == null)
            return new MyAccess(user.getRole() == Role.PLATFORM_ADMIN ? "Platform Administrator" : "Admin", null);
        ensureDefaults(user.getTenantId());
        TenantRole r = null;
        if (user.getTenantRoleId() != null) r = roles.findByIdAndTenantId(user.getTenantRoleId(), user.getTenantId()).orElse(null);
        if (r == null) r = roles.findFirstByTenantIdAndSystemKey(user.getTenantId(), user.getRole().name()).orElse(null);
        if (r == null) return new MyAccess(user.getRole().name(), TenantPermissions.none());
        return new MyAccess(r.getName(), TenantPermissions.parse(r.getPermissions()));
    }

    public String roleNameOf(User user) {
        return accessOf(user).roleName();
    }

    private boolean belongsTo(User u, TenantRole r) {
        if (r.getId().equals(u.getTenantRoleId())) return true;
        return u.getTenantRoleId() == null && r.getSystemKey() != null && r.getSystemKey().equals(u.getRole().name());
    }

    private RoleDto toDto(TenantRole r, List<User> all) {
        long count = all.stream().filter(u -> belongsTo(u, r)).count();
        return new RoleDto(r.getId(), r.getName(), r.getDescription(), r.isDefaultRole(), r.getSystemKey() != null,
                count, TenantPermissions.parse(r.getPermissions()));
    }

    private TenantRole find(Long id, Long tenantId) {
        return roles.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Role not found"));
    }

    private String clean(String name) {
        if (name == null || name.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Role name is required");
        return name.trim();
    }
}
