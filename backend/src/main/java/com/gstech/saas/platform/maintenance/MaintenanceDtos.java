package com.gstech.saas.platform.maintenance;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class MaintenanceDtos {
    private MaintenanceDtos() {}

    public record NoticeRequest(
            @NotBlank(message = "Title is required") @Size(max = 200) String title,
            @NotBlank(message = "Message is required") String message,
            @NotNull(message = "Start of the maintenance window is required") Instant windowStart,
            @NotNull(message = "End of the maintenance window is required") Instant windowEnd,
            Boolean bannerEnabled
    ) {}

    public record NoticeDto(
            Long id, String title, String message, Instant windowStart, Instant windowEnd,
            boolean bannerEnabled, boolean bannerShowing, Instant emailSentAt, Integer emailRecipientCount,
            Instant createdAt
    ) {}

    public record BannerDto(Long id, String title, String message, Instant windowStart, Instant windowEnd) {}

    public record SendResult(int sent, int failed, int total) {}
}
