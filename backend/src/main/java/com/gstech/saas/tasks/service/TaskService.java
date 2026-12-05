package com.gstech.saas.tasks.service;

import com.gstech.saas.platform.tenant.multitenancy.TenantContext;
import com.gstech.saas.platform.user.model.User;
import com.gstech.saas.platform.user.model.UserStatus;
import com.gstech.saas.platform.user.repository.UserRepository;
import com.gstech.saas.tasks.dto.AssigneeResponse;
import com.gstech.saas.tasks.dto.TaskRequest;
import com.gstech.saas.tasks.dto.TaskResponse;
import com.gstech.saas.tasks.model.*;
import com.gstech.saas.tasks.repository.TaskCategoryRepository;
import com.gstech.saas.tasks.repository.TaskRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TaskService {

    private final TaskRepository taskRepository;
    private final TaskCategoryRepository categoryRepository;
    private final TaskCategoryService categoryService;
    private final UserRepository userRepository;
    private final CurrentUserService currentUser;
    private final NotificationService notifications;

    @Transactional
    public List<TaskResponse> list(TaskStatus status) {
        Long tenantId = TenantContext.get();
        categoryService.ensureDefaults(tenantId);
        List<Task> tasks = status == null
                ? taskRepository.findByTenantIdOrderByDueDateAscIdAsc(tenantId)
                : taskRepository.findByTenantIdAndStatusOrderByDueDateAscIdAsc(tenantId, status);
        return toResponses(tasks, tenantId);
    }

    @Transactional(readOnly = true)
    public TaskResponse get(Long id) {
        Long tenantId = TenantContext.get();
        return toResponses(List.of(find(id, tenantId)), tenantId).get(0);
    }

    @Transactional
    public TaskResponse create(TaskRequest req) {
        Long tenantId = TenantContext.get();
        User me = currentUser.require();
        requireCategory(req.categoryId(), tenantId);
        User assignee = requireAssignee(req.assignedToUserId(), tenantId);

        Task task = taskRepository.save(Task.builder()
                .tenantId(tenantId)
                .title(req.title().trim())
                .description(blankToNull(req.description()))
                .categoryId(req.categoryId())
                .priority(req.priority())
                .status(TaskStatus.PENDING)
                .assignedToUserId(assignee.getId())
                .createdByUserId(me.getId())
                .dueDate(req.dueDate())
                .build());

        if (!assignee.getId().equals(me.getId())) {
            notifyAssigned(task, assignee, me);
        }
        return toResponses(List.of(task), tenantId).get(0);
    }

    @Transactional
    public TaskResponse update(Long id, TaskRequest req) {
        Long tenantId = TenantContext.get();
        Task task = find(id, tenantId);
        requireCategory(req.categoryId(), tenantId);
        User assignee = requireAssignee(req.assignedToUserId(), tenantId);
        boolean reassigned = !assignee.getId().equals(task.getAssignedToUserId());

        task.setTitle(req.title().trim());
        task.setDescription(blankToNull(req.description()));
        task.setCategoryId(req.categoryId());
        task.setPriority(req.priority());
        if (!req.dueDate().equals(task.getDueDate())) {
            task.setDueDate(req.dueDate());
            task.setDueSoonNotified(false);
            task.setOverdueNotified(false);
        }
        task.setAssignedToUserId(assignee.getId());
        Task saved = taskRepository.save(task);

        User me = currentUser.require();
        if (reassigned && !assignee.getId().equals(me.getId())) {
            notifyAssigned(saved, assignee, me);
        }
        return toResponses(List.of(saved), tenantId).get(0);
    }

    @Transactional
    public TaskResponse setStatus(Long id, TaskStatus status) {
        Long tenantId = TenantContext.get();
        Task task = find(id, tenantId);
        boolean becameCompleted = status == TaskStatus.COMPLETED && task.getStatus() != TaskStatus.COMPLETED;

        task.setStatus(status);
        task.setCompletedAt(status == TaskStatus.COMPLETED ? Instant.now() : null);
        Task saved = taskRepository.save(task);

        if (becameCompleted && saved.getCreatedByUserId() != null
                && !saved.getCreatedByUserId().equals(saved.getAssignedToUserId())) {
            notifications.notifyUser(tenantId, saved.getCreatedByUserId(), NotificationKey.TASK_COMPLETED,
                    "Task completed: " + saved.getTitle(),
                    "The task \"" + saved.getTitle() + "\" you created has been marked as completed.");
        }
        return toResponses(List.of(saved), tenantId).get(0);
    }

    @Transactional
    public void delete(Long id) {
        Long tenantId = TenantContext.get();
        taskRepository.delete(find(id, tenantId));
    }

    /** Active users of this tenant a task can be assigned to. */
    @Transactional(readOnly = true)
    public List<AssigneeResponse> assignees() {
        return userRepository.findAllByTenantId(TenantContext.get()).stream()
                .filter(u -> u.getStatus() == UserStatus.ACTIVE)
                .map(u -> new AssigneeResponse(u.getId(), fullName(u), u.getEmail()))
                .toList();
    }

    // ── helpers ────────────────────────────────────────────────────────────────

    private Task find(Long id, Long tenantId) {
        return taskRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new EntityNotFoundException("Task not found: " + id));
    }

    private void requireCategory(Long categoryId, Long tenantId) {
        categoryRepository.findByIdAndTenantId(categoryId, tenantId)
                .orElseThrow(() -> new EntityNotFoundException("Category not found: " + categoryId));
    }

    private User requireAssignee(Long userId, Long tenantId) {
        return userRepository.findByIdAndTenantId(userId, tenantId)
                .orElseThrow(() -> new EntityNotFoundException("User not found: " + userId));
    }

    private void notifyAssigned(Task task, User assignee, User by) {
        notifications.notifyUser(task.getTenantId(), assignee.getId(), NotificationKey.TASK_ASSIGNED,
                "New task assigned: " + task.getTitle(),
                fullName(by) + " assigned you a task.\n\nTitle: " + task.getTitle()
                        + "\nPriority: " + task.getPriority()
                        + "\nDue: " + task.getDueDate()
                        + (task.getDescription() != null ? "\n\n" + task.getDescription() : ""));
    }

    private List<TaskResponse> toResponses(List<Task> tasks, Long tenantId) {
        Map<Long, String> categories = categoryRepository.findByTenantIdOrderByIdAsc(tenantId).stream()
                .collect(Collectors.toMap(TaskCategory::getId, TaskCategory::getName));
        Map<Long, String> users = new HashMap<>();
        userRepository.findAllByTenantId(tenantId).forEach(u -> users.put(u.getId(), fullName(u)));
        LocalDate today = LocalDate.now();

        return tasks.stream().map(t -> new TaskResponse(
                t.getId(), t.getTitle(), t.getDescription(),
                t.getCategoryId(), categories.getOrDefault(t.getCategoryId(), "-"),
                t.getPriority(), t.getStatus(),
                t.getAssignedToUserId(), users.getOrDefault(t.getAssignedToUserId(), "-"),
                t.getCreatedByUserId() == null ? null : users.get(t.getCreatedByUserId()),
                t.getDueDate(), t.getCompletedAt(),
                t.getRecurringTaskId() != null,
                t.getStatus() != TaskStatus.COMPLETED && t.getDueDate().isBefore(today))).toList();
    }

    static String fullName(User u) {
        return ((u.getFirstName() == null ? "" : u.getFirstName()) + " "
                + (u.getLastName() == null ? "" : u.getLastName())).trim();
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
