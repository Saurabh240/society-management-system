package com.gstech.saas.associations.notes.repository;

import com.gstech.saas.associations.notes.model.EntityFile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EntityFileRepository extends JpaRepository<EntityFile, Long> {
    List<EntityFile> findByTenantIdAndEntityTypeAndEntityIdOrderByCreatedAtDesc(Long tenantId, String entityType, Long entityId);
    Optional<EntityFile> findByIdAndTenantId(Long id, Long tenantId);
}
