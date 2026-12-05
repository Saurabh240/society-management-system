package com.gstech.saas.platform.demo.dto;

import com.gstech.saas.platform.demo.model.DemoRequestStatus;

import java.time.Instant;

public record DemoRequestResponse(
        Long id,
        String name,
        String email,
        String phone,
        String companyName,
        Integer unitCount,
        String message,
        DemoRequestStatus status,
        Instant demoDate,
        String adminNotes,
        Long tenantId,
        Instant createdAt
) {}
