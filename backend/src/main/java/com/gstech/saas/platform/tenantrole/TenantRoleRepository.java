package com.gstech.saas.platform.tenantrole;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TenantRoleRepository extends JpaRepository<TenantRole, Long> {
    List<TenantRole> findAllByTenantIdOrderByIdAsc(Long tenantId);
    Optional<TenantRole> findByIdAndTenantId(Long id, Long tenantId);
    Optional<TenantRole> findFirstByTenantIdAndSystemKey(Long tenantId, String systemKey);
    boolean existsByTenantIdAndNameIgnoreCase(Long tenantId, String name);
}
