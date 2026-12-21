package com.gstech.saas.platform.admin;

import com.gstech.saas.platform.admin.PlatformDtos.*;
import com.gstech.saas.platform.security.Role;
import com.gstech.saas.platform.user.model.User;
import com.gstech.saas.platform.user.model.UserStatus;
import com.gstech.saas.platform.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Platform staff (users that carry a platform role) and the roles themselves. */
@Service
@RequiredArgsConstructor
public class PlatformUserService {

    private final UserRepository users;
    private final PlatformRoleRepository roles;
    private final PlatformAccessService access;
    private final PlatformInviteService invites;
    private final PasswordEncoder encoder;

    // ── Users ──────────────────────────────────────────────────────────────────

    public List<UserDto> listUsers() {
        Map<Long, PlatformRole> byId = roles.findAll().stream()
                .collect(Collectors.toMap(PlatformRole::getId, Function.identity()));
        return users.findAllByPlatformRoleIdNotNullOrderByIdAsc().stream()
                .map(u -> toDto(u, byId.get(u.getPlatformRoleId())))
                .toList();
    }

    @Transactional
    public UserDto createUser(UserRequest req) {
        String email = req.email().trim().toLowerCase();
        if (users.findFirstByEmailIgnoreCase(email).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A user with this email already exists.");
        }
        PlatformRole role = roles.findById(req.roleId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Role not found"));
        User admin = access.currentUser();

        String tempPassword = invites.newTempPassword();
        User u = new User();
        u.setEmail(email);
        u.setPassword(encoder.encode(tempPassword));
        u.setRole(Role.PLATFORM_ADMIN);
        u.setTenantId(admin.getTenantId());
        u.setStatus(req.status() != null ? req.status() : UserStatus.ACTIVE);
        u.setTemporaryPassword(true);
        u.setTempPasswordExpiry(Instant.now().plus(72, ChronoUnit.HOURS));
        u.setPlatformRoleId(role.getId());
        apply(u, req);
        User saved = users.save(u);

        PlatformInviteService.Invite inv = invites.sendInvite(saved, saved.getTenantId(),
                saved.getFirstName() + " " + saved.getLastName(), tempPassword, Duration.ofHours(72));
        if (!inv.emailSent()) {
            // rolls the user back so the same person can simply be added again
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "The invitation email could not be sent. Please check the email settings and try again.");
        }
        return toDto(saved, role);
    }

    @Transactional
    public UserDto updateUser(Long id, UserRequest req) {
        User u = platformUser(id);
        PlatformRole role = roles.findById(req.roleId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Role not found"));
        User me = access.currentUser();
        if (me.getId().equals(u.getId())) {
            if (!role.getId().equals(u.getPlatformRoleId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot change your own role.");
            }
            if (req.status() == UserStatus.INACTIVE) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot deactivate your own account.");
            }
        }
        u.setPlatformRoleId(role.getId());
        if (req.status() != null) u.setStatus(req.status());
        apply(u, req);
        return toDto(users.save(u), role);
    }

    @Transactional
    public void deleteUser(Long id) {
        User u = platformUser(id);
        if (access.currentUser().getId().equals(u.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot delete your own account.");
        }
        users.delete(u);
    }

    private User platformUser(Long id) {
        User u = users.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        if (u.getRole() != Role.PLATFORM_ADMIN || u.getPlatformRoleId() == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found");
        }
        return u;
    }

    private static void apply(User u, UserRequest r) {
        u.setFirstName(r.firstName().trim());
        u.setLastName(r.lastName().trim());
        u.setPhone(blank(r.phone()));
        u.setStreetName(blank(r.streetName()));
        u.setAptSuite(blank(r.aptSuite()));
        u.setCity(blank(r.city()));
        u.setState(blank(r.state()));
        u.setZipCode(blank(r.zipCode()));
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static UserDto toDto(User u, PlatformRole role) {
        return new UserDto(u.getId(), u.getFirstName(), u.getLastName(), u.getEmail(), u.getPhone(),
                u.getPlatformRoleId(), role != null ? role.getName() : null, u.getStatus(),
                u.getStreetName(), u.getAptSuite(), u.getCity(), u.getState(), u.getZipCode());
    }

    // ── Roles ──────────────────────────────────────────────────────────────────

    public List<RoleDto> listRoles() {
        return roles.findAll().stream()
                .sorted((a, b) -> {
                    if (a.isDefaultRole() != b.isDefaultRole()) return a.isDefaultRole() ? -1 : 1;
                    return Long.compare(a.getId(), b.getId());
                })
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public RoleDto createRole(RoleRequest req) {
        String name = req.name().trim();
        if (roles.existsByNameIgnoreCase(name)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A role with this name already exists.");
        }
        PlatformRole r = new PlatformRole();
        r.setName(name);
        r.setDescription(blank(req.description()));
        r.setPermissions(PlatformPermissions.toJson(req.permissions()));
        return toDto(roles.save(r));
    }

    @Transactional
    public RoleDto updateRole(Long id, RoleRequest req) {
        PlatformRole r = roles.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Role not found"));
        if (r.isDefaultRole()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "The default Platform Administrator role cannot be changed.");
        }
        String name = req.name().trim();
        if (!name.equalsIgnoreCase(r.getName()) && roles.existsByNameIgnoreCase(name)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A role with this name already exists.");
        }
        r.setName(name);
        r.setDescription(blank(req.description()));
        if (req.permissions() != null) r.setPermissions(PlatformPermissions.toJson(req.permissions()));
        return toDto(roles.save(r));
    }

    @Transactional
    public void deleteRole(Long id) {
        PlatformRole r = roles.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Role not found"));
        if (r.isDefaultRole()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "The default Platform Administrator role cannot be deleted.");
        }
        if (users.countByPlatformRoleId(id) > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "This role is assigned to users. Move them to another role first.");
        }
        roles.delete(r);
    }

    private RoleDto toDto(PlatformRole r) {
        Map<String, Map<String, Boolean>> perms = r.isDefaultRole()
                ? PlatformPermissions.full() : PlatformPermissions.parse(r.getPermissions());
        return new RoleDto(r.getId(), r.getName(), r.getDescription(), r.isDefaultRole(),
                users.countByPlatformRoleId(r.getId()), perms);
    }
}
