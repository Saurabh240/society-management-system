package com.gstech.saas.tasks.controller;

import com.gstech.saas.platform.common.ApiResponse;
import com.gstech.saas.tasks.dto.*;
import com.gstech.saas.tasks.model.TaskStatus;
import com.gstech.saas.tasks.service.NotificationService;
import com.gstech.saas.tasks.service.RecurringTaskService;
import com.gstech.saas.tasks.service.TaskCategoryService;
import com.gstech.saas.tasks.service.TaskService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/tasks")
@RequiredArgsConstructor
@Tag(name = "Tasks", description = "Task management: tasks, categories, recurring tasks, notification settings")
public class TaskController {

    private final TaskService taskService;
    private final TaskCategoryService categoryService;
    private final RecurringTaskService recurringService;
    private final NotificationService notificationService;

    // ── tasks ──────────────────────────────────────────────────────────────────

    @GetMapping
    public ResponseEntity<ApiResponse<List<TaskResponse>>> list(@RequestParam(required = false) TaskStatus status) {
        return ResponseEntity.ok(ApiResponse.success(taskService.list(status)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<TaskResponse>> get(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(taskService.get(id)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<TaskResponse>> create(@Valid @RequestBody TaskRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(taskService.create(request)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<TaskResponse>> update(@PathVariable Long id, @Valid @RequestBody TaskRequest request) {
        return ResponseEntity.ok(ApiResponse.success(taskService.update(id, request)));
    }

    @PutMapping("/{id}/status")
    public ResponseEntity<ApiResponse<TaskResponse>> setStatus(@PathVariable Long id, @Valid @RequestBody TaskStatusRequest request) {
        return ResponseEntity.ok(ApiResponse.success(taskService.setStatus(id, request.status())));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long id) {
        taskService.delete(id);
        return ResponseEntity.ok(ApiResponse.success(null));
    }

    @GetMapping("/assignees")
    public ResponseEntity<ApiResponse<List<AssigneeResponse>>> assignees() {
        return ResponseEntity.ok(ApiResponse.success(taskService.assignees()));
    }

    // ── categories ─────────────────────────────────────────────────────────────

    @GetMapping("/categories")
    public ResponseEntity<ApiResponse<List<CategoryResponse>>> categories() {
        return ResponseEntity.ok(ApiResponse.success(categoryService.list()));
    }

    @PostMapping("/categories")
    public ResponseEntity<ApiResponse<CategoryResponse>> createCategory(@Valid @RequestBody CategoryRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(categoryService.create(request)));
    }

    @PutMapping("/categories/{id}")
    public ResponseEntity<ApiResponse<CategoryResponse>> renameCategory(@PathVariable Long id, @Valid @RequestBody CategoryRequest request) {
        return ResponseEntity.ok(ApiResponse.success(categoryService.rename(id, request)));
    }

    @DeleteMapping("/categories/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteCategory(@PathVariable Long id) {
        categoryService.delete(id);
        return ResponseEntity.ok(ApiResponse.success(null));
    }

    // ── recurring tasks ────────────────────────────────────────────────────────

    @GetMapping("/recurring")
    public ResponseEntity<ApiResponse<List<RecurringTaskResponse>>> recurring() {
        return ResponseEntity.ok(ApiResponse.success(recurringService.list()));
    }

    @PostMapping("/recurring")
    public ResponseEntity<ApiResponse<RecurringTaskResponse>> createRecurring(@Valid @RequestBody RecurringTaskRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(recurringService.create(request)));
    }

    @DeleteMapping("/recurring/{id}")
    public ResponseEntity<ApiResponse<Void>> stopRecurring(@PathVariable Long id) {
        recurringService.stop(id);
        return ResponseEntity.ok(ApiResponse.success(null));
    }

    // ── notification settings (the signed-in user's own) ───────────────────────

    @GetMapping("/notification-settings")
    public ResponseEntity<ApiResponse<NotificationSettingsResponse>> getNotificationSettings() {
        return ResponseEntity.ok(ApiResponse.success(notificationService.getSettings()));
    }

    @PutMapping("/notification-settings")
    public ResponseEntity<ApiResponse<NotificationSettingsResponse>> saveNotificationSettings(
            @Valid @RequestBody NotificationSettingsRequest request) {
        return ResponseEntity.ok(ApiResponse.success(notificationService.saveSettings(request)));
    }
}
