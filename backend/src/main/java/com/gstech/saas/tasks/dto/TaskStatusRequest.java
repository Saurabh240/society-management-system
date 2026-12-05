package com.gstech.saas.tasks.dto;

import com.gstech.saas.tasks.model.TaskStatus;
import jakarta.validation.constraints.NotNull;

public record TaskStatusRequest(@NotNull TaskStatus status) {}
