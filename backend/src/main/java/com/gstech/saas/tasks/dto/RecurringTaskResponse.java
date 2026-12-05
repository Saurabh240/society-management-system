package com.gstech.saas.tasks.dto;

import com.gstech.saas.tasks.model.RecurrenceFrequency;
import com.gstech.saas.tasks.model.TaskPriority;

import java.time.DayOfWeek;
import java.time.LocalDate;

public record RecurringTaskResponse(
        Long id,
        String title,
        String categoryName,
        TaskPriority priority,
        String assignedToName,
        RecurrenceFrequency frequency,
        DayOfWeek dayOfWeek,
        Integer dayOfMonth,
        LocalDate nextRunDate
) {}
