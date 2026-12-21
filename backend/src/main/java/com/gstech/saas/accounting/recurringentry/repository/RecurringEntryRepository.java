package com.gstech.saas.accounting.recurringentry.repository;

import com.gstech.saas.accounting.recurring.model.RecurringStatus;
import com.gstech.saas.accounting.recurringentry.model.RecurringEntry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface RecurringEntryRepository extends JpaRepository<RecurringEntry, Long> {
    List<RecurringEntry> findByTenantIdAndKindOrderByNextDateAsc(Long tenantId, RecurringEntry.Kind kind);
    List<RecurringEntry> findByTenantIdOrderByNextDateAsc(Long tenantId);
    Optional<RecurringEntry> findByIdAndTenantId(Long id, Long tenantId);
    List<RecurringEntry> findByStatusAndNextDateLessThanEqual(RecurringStatus status, LocalDate date);
}
