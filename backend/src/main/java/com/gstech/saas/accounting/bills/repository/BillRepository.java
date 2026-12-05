package com.gstech.saas.accounting.bills.repository;

import com.gstech.saas.accounting.bills.dto.BillSummaryResponse;
import com.gstech.saas.accounting.bills.model.Bill;
import com.gstech.saas.accounting.bills.model.BillStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface BillRepository extends JpaRepository<Bill, Long>,
        JpaSpecificationExecutor<Bill> {

    Optional<Bill> findByIdAndTenantId(Long id, Long tenantId);

    long countByTenantId(Long tenantId);

    /** Open (unpaid / partly paid / overdue) bills of one vendor, oldest due date first. */
    @Query("""
        SELECT b FROM Bill b
        WHERE b.tenantId = :tenantId
          AND b.vendorId = :vendorId
          AND b.associationId = :associationId
          AND b.status IN (com.gstech.saas.accounting.bills.model.BillStatus.UNPAID,
                           com.gstech.saas.accounting.bills.model.BillStatus.PARTIALLY_PAID,
                           com.gstech.saas.accounting.bills.model.BillStatus.OVERDUE)
        ORDER BY b.dueDate ASC NULLS LAST, b.issueDate ASC, b.id ASC
    """)
    List<Bill> findOutstandingByVendor(
            @Param("tenantId")      Long tenantId,
            @Param("vendorId")      Long vendorId,
            @Param("associationId") Long associationId
    );

    /** Same as above, but row-locked so two concurrent payments cannot double-apply. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT b FROM Bill b
        WHERE b.tenantId = :tenantId
          AND b.vendorId = :vendorId
          AND b.associationId = :associationId
          AND b.status IN (com.gstech.saas.accounting.bills.model.BillStatus.UNPAID,
                           com.gstech.saas.accounting.bills.model.BillStatus.PARTIALLY_PAID,
                           com.gstech.saas.accounting.bills.model.BillStatus.OVERDUE)
        ORDER BY b.dueDate ASC NULLS LAST, b.issueDate ASC, b.id ASC
    """)
    List<Bill> findOutstandingByVendorForUpdate(
            @Param("tenantId")      Long tenantId,
            @Param("vendorId")      Long vendorId,
            @Param("associationId") Long associationId
    );

    @Query("""
        SELECT b FROM Bill b
        WHERE b.tenantId = :tenantId
          AND (:associationId IS NULL OR b.associationId = :associationId)
          AND (:status IS NULL OR b.status = :status)
          AND b.issueDate >= COALESCE(:from, b.issueDate)
          AND b.issueDate <= COALESCE(:to, b.issueDate)
        ORDER BY b.issueDate DESC
    """)
    Page<Bill> findFiltered(
            @Param("tenantId")      Long       tenantId,
            @Param("associationId") Long       associationId,
            @Param("status")        BillStatus status,
            @Param("from")          LocalDate  from,
            @Param("to")            LocalDate  to,
            Pageable pageable
    );

    @Modifying
    @Query("""
        UPDATE Bill b
        SET b.status = 'OVERDUE'
        WHERE b.status = 'UNPAID' AND b.dueDate < :today
    """)
    int markOverdue(@Param("today") LocalDate today);

    /** Money the association still owes vendors: total minus paid, for every open bill. */
    @Query("""
        SELECT COALESCE(SUM(b.totalAmount - b.amountPaid), 0)
        FROM Bill b
        WHERE b.tenantId = :tenantId
          AND (:associationId IS NULL OR b.associationId = :associationId)
          AND b.status IN (com.gstech.saas.accounting.bills.model.BillStatus.UNPAID,
                           com.gstech.saas.accounting.bills.model.BillStatus.PARTIALLY_PAID,
                           com.gstech.saas.accounting.bills.model.BillStatus.OVERDUE)
    """)
    java.math.BigDecimal sumOutstandingPayables(
            @Param("tenantId")      Long tenantId,
            @Param("associationId") Long associationId);

    @Query("""
        SELECT NEW com.gstech.saas.accounting.bills.dto.BillSummaryResponse(
            COUNT(b),
            COALESCE(SUM(b.totalAmount), 0),
            COALESCE(SUM(CASE WHEN b.status = com.gstech.saas.accounting.bills.model.BillStatus.UNPAID  THEN b.totalAmount ELSE 0 END), 0),
            COALESCE(SUM(CASE WHEN b.status = com.gstech.saas.accounting.bills.model.BillStatus.OVERDUE THEN b.totalAmount ELSE 0 END), 0)
        )
        FROM Bill b
        WHERE b.tenantId = :tenantId
          AND (:associationId IS NULL OR b.associationId = :associationId)
    """)
    BillSummaryResponse getBillSummary(
            @Param("tenantId")      Long tenantId,
            @Param("associationId") Long associationId
    );

    @Query("""
        SELECT b FROM Bill b
        WHERE b.tenantId = :tenantId
          AND b.issueDate BETWEEN :from AND :to
          AND b.associationId = COALESCE(:associationId, b.associationId)
    """)
    List<Bill> findBillsForVendorSpending(
            @Param("tenantId")      Long      tenantId,
            @Param("from")          LocalDate from,
            @Param("to")            LocalDate to,
            @Param("associationId") Long      associationId
    );

    @Query("""
        SELECT b FROM Bill b
        WHERE b.tenantId       = :tenantId
          AND b.issueDate BETWEEN :from AND :to
          AND b.associationId  = COALESCE(:associationId, b.associationId)
          AND b.vendorId       = COALESCE(:vendorId, b.vendorId)
        ORDER BY b.issueDate ASC
    """)
    List<Bill> findBillsForVendorLedger(
            @Param("tenantId")      Long      tenantId,
            @Param("from")          LocalDate from,
            @Param("to")            LocalDate to,
            @Param("vendorId")      Long      vendorId,
            @Param("associationId") Long      associationId
    );

    @Query("SELECT COALESCE(SUM(b.totalAmount), 0) FROM Bill b " +
            "WHERE b.tenantId = :tenantId " +
            "  AND b.associationId = COALESCE(:associationId, b.associationId) " +
            "  AND b.issueDate BETWEEN :from AND :to")
    BigDecimal sumTotalByAssociationIdAndDateRange(
            @Param("tenantId") Long tenantId,
            @Param("associationId") Long associationId,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to);
}