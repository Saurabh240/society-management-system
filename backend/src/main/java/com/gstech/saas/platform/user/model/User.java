package com.gstech.saas.platform.user.model;

import com.gstech.saas.platform.common.BaseEntity;
import com.gstech.saas.platform.security.Role;
import jakarta.persistence.*;
import lombok.Data;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Data
@Entity
@Getter
@Setter
@Table(name = "users")
public class User extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String firstName;

    @Column(nullable = false)
    private String lastName;

    @Column(nullable = false)
    private String email;

    @Column(nullable = false)
    private String password;

    private Long tenantId;

    @Column(name = "temporary_password")
    private Boolean temporaryPassword = false;

    @Column(name = "temp_password_expiry")
    private Instant tempPasswordExpiry;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private Role role;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private UserStatus status;

    // ── Platform staff (users that carry a platform role) ─────────────────────
    @Column(name = "phone", length = 30)
    private String phone;

    @Column(name = "street_name", length = 150)
    private String streetName;

    @Column(name = "apt_suite", length = 50)
    private String aptSuite;

    @Column(name = "city", length = 100)
    private String city;

    @Column(name = "state", length = 50)
    private String state;

    @Column(name = "zip_code", length = 20)
    private String zipCode;

    /** platform_roles.id; null for tenant users and for the original platform admin (full access). */
    /** Tenant-defined role (tenant_roles.id); null = the built-in role matching {@link #role}. */
    @Column(name = "tenant_role_id")
    private Long tenantRoleId;

    @Column(name = "platform_role_id")
    private Long platformRoleId;
}

