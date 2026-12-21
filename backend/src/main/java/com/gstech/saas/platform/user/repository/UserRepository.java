package com.gstech.saas.platform.user.repository;

import com.gstech.saas.platform.security.Role;
import com.gstech.saas.platform.user.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmailIgnoreCaseAndTenantId(String email, Long tenantId);

    Optional<User> findFirstByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndTenantId(String email, Long tenantId);

    List<User> findAllByTenantId(Long tenantId);

    List<User> findAllByRoleAndStatus(Role role, com.gstech.saas.platform.user.model.UserStatus status);

    Optional<User> findByIdAndTenantId(Long id, Long tenantId);

    long countByRoleAndTenantId(Role role, Long tenantId);

    Optional<User> findFirstByTenantIdAndRoleOrderByIdAsc(Long tenantId, Role role);

    // ── platform admin console ───────────────────────────────────────────────
    List<User> findAllByPlatformRoleIdNotNullOrderByIdAsc();

    long countByPlatformRoleId(Long platformRoleId);

    @org.springframework.data.jpa.repository.Query(
            "select distinct u.tenantId from User u where u.role = com.gstech.saas.platform.security.Role.PLATFORM_ADMIN")
    List<Long> findPlatformTenantIds();
}