package com.gstech.saas.accounting.recurringentry.model;

import com.gstech.saas.accounting.recurring.model.RecurringEndType;
import com.gstech.saas.accounting.recurring.model.RecurringFrequency;
import com.gstech.saas.accounting.recurring.model.RecurringStatus;
import com.gstech.saas.platform.common.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A scheduled bill or journal entry. The daily job turns it into a real Bill / Journal Entry. */
@Entity
@Table(name = "recurring_entries")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class RecurringEntry extends BaseEntity {

    public enum Kind { BILL, JOURNAL }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Kind kind;

    @Column(name = "association_id", nullable = false)
    private Long associationId;

    @Column(name = "vendor_id")
    private Long vendorId;

    @Column(name = "expense_account_id")
    private Long expenseAccountId;

    @Column(name = "debit_account_id")
    private Long debitAccountId;

    @Column(name = "credit_account_id")
    private Long creditAccountId;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    @Column(length = 500)
    private String memo;

    @Column(name = "due_days", nullable = false)
    @Builder.Default
    private int dueDays = 30;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RecurringFrequency frequency;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "end_type", nullable = false, length = 20)
    @Builder.Default
    private RecurringEndType endType = RecurringEndType.NEVER;

    private Integer occurrences;

    @Column(name = "end_date")
    private LocalDate endDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    @Builder.Default
    private RecurringStatus status = RecurringStatus.ACTIVE;

    @Column(name = "next_date", nullable = false)
    private LocalDate nextDate;

    @Column(name = "occurrences_posted", nullable = false)
    @Builder.Default
    private int occurrencesPosted = 0;

    @Column(name = "last_error", length = 500)
    private String lastError;
}
