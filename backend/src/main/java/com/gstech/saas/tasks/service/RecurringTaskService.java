package com.gstech.saas.tasks.service;

import com.gstech.saas.platform.tenant.multitenancy.TenantContext;
import com.gstech.saas.platform.user.model.User;
import com.gstech.saas.platform.user.repository.UserRepository;
import com.gstech.saas.tasks.dto.RecurringTaskRequest;
import com.gstech.saas.tasks.dto.RecurringTaskResponse;
import com.gstech.saas.tasks.model.*;
import com.gstech.saas.tasks.repository.RecurringTaskRepository;
import com.gstech.saas.tasks.repository.TaskCategoryRepository;
import com.gstech.saas.tasks.repository.TaskRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class RecurringTaskService {

    private final RecurringTaskRepository repository;
    private final TaskRepository taskRepository;
    private final TaskCategoryRepository categoryRepository;
    private final TaskCategoryService categoryService;
    private final UserRepository userRepository;
    private final CurrentUserService currentUser;
    private final NotificationService notifications;

    @Transactional
    public RecurringTaskResponse create(RecurringTaskRequest req) {
        Long tenantId = TenantContext.get();
        User me = currentUser.require();
        categoryService.ensureDefaults(tenantId);
        categoryRepository.findByIdAndTenantId(req.categoryId(), tenantId)
                .orElseThrow(() -> new EntityNotFoundException("Category not found: " + req.categoryId()));
        userRepository.findByIdAndTenantId(req.assignedToUserId(), tenantId)
                .orElseThrow(() -> new EntityNotFoundException("User not found: " + req.assignedToUserId()));

        if (req.frequency() == RecurrenceFrequency.WEEKLY && req.dayOfWeek() == null) {
            throw new IllegalArgumentException("Choose the day of the week");
        }
        if (req.frequency() == RecurrenceFrequency.MONTHLY
                && (req.dayOfMonth() == null || req.dayOfMonth() < 1 || req.dayOfMonth() > 31)) {
            throw new IllegalArgumentException("Choose a day of the month (1-31)");
        }
        if (req.startDate().isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("The start date cannot be in the past");
        }

        RecurringTask rt = RecurringTask.builder()
                .tenantId(tenantId)
                .title(req.title().trim())
                .description(req.description() == null || req.description().isBlank() ? null : req.description().trim())
                .categoryId(req.categoryId())
                .priority(req.priority())
                .assignedToUserId(req.assignedToUserId())
                .createdByUserId(me.getId())
                .startDate(req.startDate())
                .frequency(req.frequency())
                .dayOfWeek(req.frequency() == RecurrenceFrequency.WEEKLY ? req.dayOfWeek() : null)
                .dayOfMonth(req.frequency() == RecurrenceFrequency.MONTHLY ? req.dayOfMonth()
                        : req.frequency() == RecurrenceFrequency.QUARTERLY ? req.startDate().getDayOfMonth() : null)
                .active(true)
                .build();
        rt.setNextRunDate(firstRun(rt));
        RecurringTask saved = repository.save(rt);

        // The first run may be today: do not make people wait for the nightly job.
        generateDue(saved.getId(), LocalDate.now());
        return toResponse(repository.findById(saved.getId()).orElse(saved));
    }

    @Transactional(readOnly = true)
    public List<RecurringTaskResponse> list() {
        return repository.findByTenantIdAndActiveTrueOrderByNextRunDateAsc(TenantContext.get())
                .stream().map(this::toResponse).toList();
    }

    /** Stops future tasks. Tasks already created stay. */
    @Transactional
    public void stop(Long id) {
        RecurringTask rt = repository.findByIdAndTenantId(id, TenantContext.get())
                .orElseThrow(() -> new EntityNotFoundException("Recurring task not found: " + id));
        rt.setActive(false);
        repository.save(rt);
    }

    /** Creates the task for every run that has come due (normally one; more if the server was down). */
    @Transactional
    public int generateDue(Long id, LocalDate today) {
        RecurringTask rt = repository.findById(id).orElse(null);
        if (rt == null || !rt.isActive()) return 0;

        int created = 0;
        while (!rt.getNextRunDate().isAfter(today) && created < 31) {
            LocalDate runDate = rt.getNextRunDate();
            if (!taskRepository.existsByRecurringTaskIdAndDueDate(rt.getId(), runDate)) {
                Task task = taskRepository.save(Task.builder()
                        .tenantId(rt.getTenantId())
                        .title(rt.getTitle())
                        .description(rt.getDescription())
                        .categoryId(rt.getCategoryId())
                        .priority(rt.getPriority())
                        .status(TaskStatus.PENDING)
                        .assignedToUserId(rt.getAssignedToUserId())
                        .createdByUserId(rt.getCreatedByUserId())
                        .dueDate(runDate)
                        .recurringTaskId(rt.getId())
                        .build());
                created++;
                notifications.notifyUser(rt.getTenantId(), rt.getAssignedToUserId(), NotificationKey.TASK_ASSIGNED,
                        "New task assigned: " + task.getTitle(),
                        "A recurring task was created for you.\n\nTitle: " + task.getTitle()
                                + "\nPriority: " + task.getPriority() + "\nDue: " + task.getDueDate());
            }
            rt.setNextRunDate(nextAfter(rt, runDate));
        }
        repository.save(rt);
        return created;
    }

    // ── schedule maths ─────────────────────────────────────────────────────────

    private static LocalDate firstRun(RecurringTask rt) {
        LocalDate start = rt.getStartDate();
        return switch (rt.getFrequency()) {
            case DAILY -> start;
            case WEEKLY -> start.with(TemporalAdjusters.nextOrSame(rt.getDayOfWeek()));
            case QUARTERLY, ANNUALLY -> start;
            case MONTHLY -> {
                LocalDate candidate = monthDay(start.getYear(), start.getMonthValue(), rt.getDayOfMonth());
                yield candidate.isBefore(start) ? monthDay(start.plusMonths(1).getYear(),
                        start.plusMonths(1).getMonthValue(), rt.getDayOfMonth()) : candidate;
            }
        };
    }

    private static LocalDate nextAfter(RecurringTask rt, LocalDate last) {
        return switch (rt.getFrequency()) {
            case DAILY -> last.plusDays(1);
            case WEEKLY -> last.plusWeeks(1);
            case ANNUALLY -> last.plusYears(1);
            case QUARTERLY -> {
                LocalDate next = last.plusMonths(3);
                yield monthDay(next.getYear(), next.getMonthValue(), rt.getDayOfMonth());
            }
            case MONTHLY -> {
                LocalDate next = last.plusMonths(1);
                yield monthDay(next.getYear(), next.getMonthValue(), rt.getDayOfMonth());
            }
        };
    }

    private static LocalDate monthDay(int year, int month, int day) {
        LocalDate first = LocalDate.of(year, month, 1);
        return first.withDayOfMonth(Math.min(day, first.lengthOfMonth()));
    }

    private RecurringTaskResponse toResponse(RecurringTask rt) {
        Long tenantId = rt.getTenantId();
        String category = categoryRepository.findByIdAndTenantId(rt.getCategoryId(), tenantId)
                .map(TaskCategory::getName).orElse("-");
        String assignee = userRepository.findByIdAndTenantId(rt.getAssignedToUserId(), tenantId)
                .map(TaskService::fullName).orElse("-");
        return new RecurringTaskResponse(rt.getId(), rt.getTitle(), category, rt.getPriority(), assignee,
                rt.getFrequency(), rt.getDayOfWeek(), rt.getDayOfMonth(), rt.getNextRunDate());
    }
}
