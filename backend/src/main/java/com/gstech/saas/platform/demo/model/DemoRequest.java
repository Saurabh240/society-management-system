package com.gstech.saas.platform.demo.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** A prospect asking for a demo. Platform level: not tied to any tenant until a demo account is created. */
@Entity
@Table(name = "demo_requests")
@Getter
@Setter
@NoArgsConstructor
public class DemoRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(nullable = false)
    private String email;

    @Column(length = 50)
    private String phone;

    @Column(name = "company_name", nullable = false)
    private String companyName;

    @Column(name = "unit_count")
    private Integer unitCount;

    @Column(columnDefinition = "TEXT")
    private String message;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private DemoRequestStatus status = DemoRequestStatus.NEW;

    /** Date agreed with the prospect for the walkthrough. */
    @Column(name = "demo_date")
    private Instant demoDate;

    @Column(name = "admin_notes", columnDefinition = "TEXT")
    private String adminNotes;

    /** Set once the admin created the demo account. */
    @Column(name = "tenant_id")
    private Long tenantId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = Instant.now();
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }
}
