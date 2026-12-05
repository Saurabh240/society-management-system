package com.gstech.saas.platform.demo.dto;

import java.time.Instant;

/**
 * Credentials are returned so the admin can pass them on by hand if the
 * e-mail could not be delivered. emailSent tells which case it is.
 */
public record DemoAccountResult(
        Long tenantId,
        String tenantName,
        String loginEmail,
        String temporaryPassword,
        String setPasswordLink,
        Instant expiresAt,
        boolean emailSent
) {}
