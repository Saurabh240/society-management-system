package com.gstech.saas.associations.notes.repository;

import com.gstech.saas.associations.notes.model.EntityNote;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EntityNoteRepository extends JpaRepository<EntityNote, Long> {
    List<EntityNote> findByTenantIdAndEntityTypeAndEntityIdOrderByCreatedAtDesc(Long tenantId, String entityType, Long entityId);
    Optional<EntityNote> findByIdAndTenantId(Long id, Long tenantId);
}
