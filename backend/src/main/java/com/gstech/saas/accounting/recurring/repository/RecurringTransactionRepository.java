package com.gstech.saas.accounting.recurring.repository;

import com.gstech.saas.accounting.recurring.model.RecurringStatus;
import com.gstech.saas.accounting.recurring.model.RecurringTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface RecurringTransactionRepository extends JpaRepository<RecurringTransaction, Long> {

    List<RecurringTransaction> findByUnitIdAndTenantIdAndStatusNotOrderByNextDateAsc(
            Long unitId, Long tenantId, RecurringStatus status);

    Optional<RecurringTransaction> findByIdAndUnitIdAndTenantId(Long id, Long unitId, Long tenantId);

    Optional<RecurringTransaction> findByIdAndTenantId(Long id, Long tenantId);

    /** Across all tenants: used by the daily job only. */
    List<RecurringTransaction> findByStatusAndPostOnDateLessThanEqual(RecurringStatus status, LocalDate date);
}
