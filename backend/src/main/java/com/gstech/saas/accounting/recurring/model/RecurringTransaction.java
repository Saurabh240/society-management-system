package com.gstech.saas.accounting.recurring.model;

import com.gstech.saas.platform.common.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A scheduled charge, payment or credit for one unit. "nextDate" is the date the
 * transaction is booked under; it is created "postDaysInAdvance" days earlier
 * (postOnDate), by the daily RecurringTransactionJob.
 */
@Entity
@Table(name = "recurring_transactions")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class RecurringTransaction extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long unitId;

    @Column(nullable = false)
    private Long associationId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private RecurringType type;

    /** CHARGE and CREDIT: the income account. */
    private Long incomeAccountId;

    /** PAYMENT: the bank account the money lands in. */
    private Long bankAccountId;

    private String memo;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RecurringFrequency frequency;

    @Column(nullable = false)
    private LocalDate startDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RecurringEndType endType;

    private Integer occurrences;

    private LocalDate endDate;

    @Column(nullable = false)
    private int postDaysInAdvance;

    /** CHARGE only: invoice is due this many days after the transaction date. */
    @Column(name = "payment_due_days", nullable = false)
    @Builder.Default
    private int paymentDueDays = 0;

    @Column(nullable = false)
    private LocalDate nextDate;

    @Column(nullable = false)
    private LocalDate postOnDate;

    @Column(nullable = false)
    private int occurrencesPosted;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private RecurringStatus status;

    private LocalDate lastRunDate;

    @Column(length = 500)
    private String lastRunMessage;
}
