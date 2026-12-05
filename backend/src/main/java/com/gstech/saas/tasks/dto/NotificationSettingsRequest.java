package com.gstech.saas.tasks.dto;

import com.gstech.saas.tasks.model.NotificationChannel;
import jakarta.validation.constraints.NotNull;

import java.util.Map;

/** event key -> channel */
public record NotificationSettingsRequest(@NotNull Map<String, NotificationChannel> settings) {}
