package com.gstech.saas.platform.maintenance;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface MaintenanceNoticeRepository extends JpaRepository<MaintenanceNotice, Long> {

    List<MaintenanceNotice> findAllByOrderByWindowStartDesc();

    List<MaintenanceNotice> findByBannerEnabledTrueAndWindowEndAfterOrderByWindowStartAsc(Instant now);
}
