package com.gstech.saas.platform.admin;

import jakarta.persistence.*;
import lombok.Data;

import java.time.Instant;

/** A role that can be given to platform users (not to be confused with security.Role). */
@Data
@Entity
@Table(name = "platform_roles")
public class PlatformRole {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String name;

    @Column(length = 500)
    private String description;

    /** The built-in Platform Administrator role: cannot be renamed, edited or deleted. */
    @Column(name = "is_default", nullable = false)
    private boolean defaultRole = false;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String permissions = "{}";

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();
}
