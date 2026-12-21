package com.gstech.saas.platform.tenantrole;

import jakarta.persistence.*;
import lombok.Data;

import java.time.Instant;

/** A role a tenant admin defines for the users of their own tenant. */
@Data
@Entity
@Table(name = "tenant_roles")
public class TenantRole {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(length = 500)
    private String description;

    /** TENANT_ADMIN / MANAGER / VIEWER for the three seeded roles, null for custom roles. */
    @Column(name = "system_key", length = 30)
    private String systemKey;

    /** The built-in Admin role: cannot be edited or deleted. */
    @Column(name = "is_default", nullable = false)
    private boolean defaultRole = false;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String permissions = "{}";

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();
}
