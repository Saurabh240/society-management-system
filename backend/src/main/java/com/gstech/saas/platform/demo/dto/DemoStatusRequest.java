package com.gstech.saas.platform.demo.dto;

import com.gstech.saas.platform.demo.model.DemoRequestStatus;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;

/** demoDate and adminNotes are optional and only overwritten when sent. */
public record DemoStatusRequest(
        @NotNull DemoRequestStatus status,
        Instant demoDate,
        String adminNotes
) {}
