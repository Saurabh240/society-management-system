package com.gstech.saas.tasks.dto;

import com.gstech.saas.tasks.model.TaskPriority;
import com.gstech.saas.tasks.model.TaskStatus;

import java.time.Instant;
import java.time.LocalDate;

public record TaskResponse(
        Long id,
        String title,
        String description,
        Long categoryId,
        String categoryName,
        TaskPriority priority,
        TaskStatus status,
        Long assignedToUserId,
        String assignedToName,
        String createdByName,
        LocalDate dueDate,
        Instant completedAt,
        boolean recurring,
        boolean overdue
) {}
