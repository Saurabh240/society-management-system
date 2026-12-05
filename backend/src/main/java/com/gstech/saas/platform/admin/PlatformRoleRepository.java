package com.gstech.saas.platform.admin;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PlatformRoleRepository extends JpaRepository<PlatformRole, Long> {

    boolean existsByNameIgnoreCase(String name);
}
