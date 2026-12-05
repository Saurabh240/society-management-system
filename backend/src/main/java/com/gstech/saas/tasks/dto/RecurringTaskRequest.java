package com.gstech.saas.tasks.dto;

import com.gstech.saas.tasks.model.RecurrenceFrequency;
import com.gstech.saas.tasks.model.TaskPriority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.DayOfWeek;
import java.time.LocalDate;

public record RecurringTaskRequest(
        @NotBlank(message = "Task title is required") @Size(max = 255) String title,
        @Size(max = 5000) String description,
        @NotNull(message = "Category is required") Long categoryId,
        @NotNull(message = "Priority is required") TaskPriority priority,
        @NotNull(message = "Assign to is required") Long assignedToUserId,
        @NotNull(message = "Start date is required") LocalDate startDate,
        @NotNull(message = "Frequency is required") RecurrenceFrequency frequency,
        /** Required for WEEKLY. */
        DayOfWeek dayOfWeek,
        /** Required for MONTHLY (1-31). */
        Integer dayOfMonth
) {}
