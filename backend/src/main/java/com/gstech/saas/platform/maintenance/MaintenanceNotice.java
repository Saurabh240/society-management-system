package com.gstech.saas.platform.maintenance;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "maintenance_notices")
@Getter
@Setter
@NoArgsConstructor
public class MaintenanceNotice {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String message;

    @Column(name = "window_start", nullable = false)
    private Instant windowStart;

    @Column(name = "window_end", nullable = false)
    private Instant windowEnd;

    @Column(name = "banner_enabled", nullable = false)
    private boolean bannerEnabled = true;

    @Column(name = "email_sent_at")
    private Instant emailSentAt;

    @Column(name = "email_recipient_count")
    private Integer emailRecipientCount;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();
}
