package com.gstech.saas.accounting.recurringentry.controller;

import com.gstech.saas.accounting.recurring.model.RecurringStatus;
import com.gstech.saas.accounting.recurringentry.model.RecurringEntry;
import com.gstech.saas.accounting.recurringentry.service.RecurringEntryService;
import com.gstech.saas.platform.common.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/accounting/recurring-entries")
@RequiredArgsConstructor
@Tag(name = "Recurring Bills & Journal Entries", description = "Schedules that create bills and journal entries automatically")
public class RecurringEntryController {

    private final RecurringEntryService service;

    @GetMapping
    public ResponseEntity<ApiResponse<List<RecurringEntry>>> list(@RequestParam(required = false) RecurringEntry.Kind kind) {
        return ResponseEntity.ok(ApiResponse.success(service.list(kind)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<RecurringEntry>> create(@RequestBody RecurringEntryService.Request request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(service.create(request)));
    }

    @PostMapping("/{id}/pause")
    public ResponseEntity<ApiResponse<RecurringEntry>> pause(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(service.setStatus(id, RecurringStatus.PAUSED)));
    }

    @PostMapping("/{id}/resume")
    public ResponseEntity<ApiResponse<RecurringEntry>> resume(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(service.setStatus(id, RecurringStatus.ACTIVE)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.ok(ApiResponse.success(null));
    }
}
