package com.gstech.saas.tasks.repository;

import com.gstech.saas.tasks.model.Task;
import com.gstech.saas.tasks.model.TaskStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface TaskRepository extends JpaRepository<Task, Long> {

    List<Task> findByTenantIdOrderByDueDateAscIdAsc(Long tenantId);

    List<Task> findByTenantIdAndStatusOrderByDueDateAscIdAsc(Long tenantId, TaskStatus status);

    Optional<Task> findByIdAndTenantId(Long id, Long tenantId);

    boolean existsByTenantIdAndCategoryId(Long tenantId, Long categoryId);

    long countByTenantIdAndCategoryIdAndStatusNot(Long tenantId, Long categoryId, TaskStatus status);

    boolean existsByRecurringTaskIdAndDueDate(Long recurringTaskId, LocalDate dueDate);

    /** Across tenants - used by the notification job only. */
    @Query("SELECT t FROM Task t WHERE t.status <> :done AND t.dueDate <= :until "
            + "AND (t.dueSoonNotified = false OR t.overdueNotified = false)")
    List<Task> findOpenDueUntil(@Param("done") TaskStatus done, @Param("until") LocalDate until);
}
