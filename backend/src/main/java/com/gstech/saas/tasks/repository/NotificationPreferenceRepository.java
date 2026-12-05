package com.gstech.saas.tasks.repository;

import com.gstech.saas.tasks.model.NotificationPreference;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface NotificationPreferenceRepository extends JpaRepository<NotificationPreference, Long> {

    List<NotificationPreference> findByTenantIdAndUserId(Long tenantId, Long userId);

    Optional<NotificationPreference> findByTenantIdAndUserIdAndEventKey(Long tenantId, Long userId, String eventKey);
}
