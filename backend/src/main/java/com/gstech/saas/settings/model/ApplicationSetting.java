package com.gstech.saas.settings.model;

import com.gstech.saas.platform.common.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDate;

@Entity
@Table(name = "application_settings")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class ApplicationSetting extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** ACCOUNTING or RESIDENT */
    @Column(nullable = false, length = 20)
    private String category;

    /** null = application default */
    @Column(name = "association_id")
    private Long associationId;

    @Column(name = "accounting_basis", length = 10)
    private String accountingBasis;

    @Column(name = "fy_end_date")
    private LocalDate fyEndDate;

    @Column(name = "payment_allocation", length = 30)
    private String paymentAllocation;
}
