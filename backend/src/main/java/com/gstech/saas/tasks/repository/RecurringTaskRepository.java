package com.gstech.saas.tasks.repository;

import com.gstech.saas.tasks.model.RecurringTask;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface RecurringTaskRepository extends JpaRepository<RecurringTask, Long> {

    List<RecurringTask> findByTenantIdAndActiveTrueOrderByNextRunDateAsc(Long tenantId);

    Optional<RecurringTask> findByIdAndTenantId(Long id, Long tenantId);

    /** Across tenants - used by the daily job only. */
    List<RecurringTask> findByActiveTrueAndNextRunDateLessThanEqual(LocalDate date);
}
