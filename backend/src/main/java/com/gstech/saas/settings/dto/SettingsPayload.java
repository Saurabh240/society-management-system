package com.gstech.saas.settings.dto;

import java.time.LocalDate;
import java.util.List;

/** Used for both request and response. Default values plus per-association overrides. */
public record SettingsPayload(
        String accountingBasis,
        LocalDate fyEndDate,
        String paymentAllocation,
        List<Override> overrides) {

    public record Override(
            Long associationId,
            String associationName,
            boolean enabled,
            String accountingBasis,
            LocalDate fyEndDate,
            String paymentAllocation) {}
}
