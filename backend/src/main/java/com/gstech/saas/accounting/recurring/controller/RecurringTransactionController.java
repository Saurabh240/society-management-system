package com.gstech.saas.accounting.recurring.controller;

import com.gstech.saas.accounting.recurring.dto.RecurringTransactionRequest;
import com.gstech.saas.accounting.recurring.dto.RecurringTransactionResponse;
import com.gstech.saas.accounting.recurring.service.RecurringPostingService;
import com.gstech.saas.accounting.recurring.service.RecurringTransactionService;
import com.gstech.saas.platform.common.ApiResponse;
import com.gstech.saas.platform.tenant.multitenancy.TenantContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/units/{unitId}/recurring-transactions")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Recurring Transactions", description = "Scheduled charges, payments and credits for a unit")
public class RecurringTransactionController {

    private final RecurringTransactionService service;
    private final RecurringPostingService postingService;

    @Operation(summary = "List a unit's recurring transactions")
    @GetMapping
    public ResponseEntity<ApiResponse<List<RecurringTransactionResponse>>> list(@PathVariable Long unitId) {
        return ResponseEntity.ok(ApiResponse.success(service.list(unitId)));
    }

    @Operation(summary = "Schedule a recurring charge, payment or credit")
    @PostMapping
    public ResponseEntity<ApiResponse<RecurringTransactionResponse>> create(
            @PathVariable Long unitId, @Valid @RequestBody RecurringTransactionRequest request) {
        RecurringTransactionResponse created = service.create(unitId, request);

        // If its posting date has already arrived (e.g. starts within the advance window), do not wait for the nightly job.
        try {
            if (!created.nextDate().minusDays(created.postDaysInAdvance()).isAfter(LocalDate.now())) {
                postingService.postDue(created.id(), LocalDate.now());
            }
        } catch (Exception e) {
            log.warn("First posting of recurring transaction {} failed: {}", created.id(), e.getMessage());
            postingService.recordFailure(created.id(), LocalDate.now(), e.getMessage());
        }

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(service.list(unitId).stream()
                        .filter(r -> r.id().equals(created.id())).findFirst().orElse(created)));
    }

    @Operation(summary = "Edit a recurring transaction")
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<RecurringTransactionResponse>> update(
            @PathVariable Long unitId, @PathVariable Long id, @Valid @RequestBody RecurringTransactionRequest request) {
        return ResponseEntity.ok(ApiResponse.success(service.update(unitId, id, request)));
    }

    @Operation(summary = "Pause a recurring transaction")
    @PostMapping("/{id}/pause")
    public ResponseEntity<ApiResponse<RecurringTransactionResponse>> pause(@PathVariable Long unitId, @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(service.pause(unitId, id)));
    }

    @Operation(summary = "Resume a paused recurring transaction")
    @PostMapping("/{id}/resume")
    public ResponseEntity<ApiResponse<RecurringTransactionResponse>> resume(@PathVariable Long unitId, @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(service.resume(unitId, id)));
    }

    @Operation(summary = "Create the next occurrence now, ahead of its scheduled posting date")
    @PostMapping("/{id}/post-next")
    public ResponseEntity<ApiResponse<RecurringTransactionResponse>> postNext(@PathVariable Long unitId, @PathVariable Long id) {
        postingService.postNext(id);
        return ResponseEntity.ok(ApiResponse.success(service.list(unitId).stream()
                .filter(r -> r.id().equals(id)).findFirst().orElse(null)));
    }

    @Operation(summary = "End a recurring transaction (what was already posted stays)")
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> cancel(@PathVariable Long unitId, @PathVariable Long id) {
        service.cancel(unitId, id);
        return ResponseEntity.ok(ApiResponse.success(null));
    }
}
