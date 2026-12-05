package com.gstech.saas.platform.tenant.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
@Entity
@Table(name = "tenants")
public class Tenant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, unique = true)
    private String subdomain;

    @Enumerated(EnumType.STRING)
    @NotNull
    @Column(nullable = false, length = 20)
    private TenantStatus status = TenantStatus.ACTIVE;

    // ── Account Info Fields ───────────────────────────────
    @Column
    private String streetAddress;

    @Column
    private String city;

    @Column
    private String state;

    @Column(length = 10)
    private String zipCode;

    @Column(length = 20)
    private String phone;

    @Column
    private String email;

    @Column
    private String accountOwner;

    @Column
    private String accountUrl;

    /** Demo account created by the platform admin for a prospect. */
    @Column(name = "is_demo", nullable = false)
    private boolean demo = false;

    @Column(name = "demo_expires_at")
    private java.time.Instant demoExpiresAt;
}