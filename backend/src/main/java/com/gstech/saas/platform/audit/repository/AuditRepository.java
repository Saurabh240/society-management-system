package com.gstech.saas.platform.audit.repository;

import com.gstech.saas.platform.audit.model.AuditEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface AuditRepository
        extends JpaRepository<AuditEntity, Long> {

    @Modifying
    @Transactional
    @Query("DELETE FROM AuditEntity a WHERE a.timestamp < :cutoff")
    int deleteOlderThan(@Param("cutoff") java.time.Instant cutoff);
}
