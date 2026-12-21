package com.gstech.saas.accounting.invoice.controller;

import com.gstech.saas.accounting.invoice.dto.UnitAdjustmentRequest;
import com.gstech.saas.accounting.invoice.service.UnitAdjustmentService;
import com.gstech.saas.associations.unit.service.UnitStatusGuard;
import com.gstech.saas.platform.common.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;

@RestController
@RequestMapping("/api/v1/units/{unitId}")
@RequiredArgsConstructor
@Tag(name = "Unit Credits & Refunds", description = "Issue a credit or a refund on a unit ledger")
public class UnitAdjustmentController {

    private final UnitAdjustmentService service;
    private final UnitStatusGuard unitStatusGuard;

    @PostMapping("/credits")
    public ResponseEntity<ApiResponse<BigDecimal>> credit(@PathVariable Long unitId, @RequestBody UnitAdjustmentRequest request) {
        unitStatusGuard.requireActive(unitId);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(service.issueCredit(unitId, request)));
    }

    @PostMapping("/refunds")
    public ResponseEntity<ApiResponse<BigDecimal>> refund(@PathVariable Long unitId, @RequestBody UnitAdjustmentRequest request) {
        unitStatusGuard.requireActive(unitId);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(service.issueRefund(unitId, request)));
    }
}
