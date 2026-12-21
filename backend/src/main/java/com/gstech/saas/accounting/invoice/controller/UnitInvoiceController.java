package com.gstech.saas.accounting.invoice.controller;

import com.gstech.saas.accounting.invoice.dto.*;
import com.gstech.saas.accounting.invoice.service.UnitInvoiceService;
import com.gstech.saas.platform.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/v1/units/{unitId}/invoices")
@RequiredArgsConstructor
@Tag(name = "Unit Invoices", description = "Charge owners for HOA fees and assessments")
public class UnitInvoiceController {

    private final UnitInvoiceService invoiceService;
    private final com.gstech.saas.accounting.invoice.service.InvoiceDocumentService documentService;
    private final com.gstech.saas.associations.unit.service.UnitStatusGuard unitStatusGuard;

    @Operation(
            summary = "Create invoice for a unit",
            description = "Charges an owner by creating an income journal entry (DEBIT Accounts Receivable, CREDIT Income accounts) and increases unit balance."
    )
    @PostMapping
    public ResponseEntity<ApiResponse<InvoiceResponse>> create(
            @PathVariable Long unitId,
            @Valid @RequestBody CreateInvoiceRequest request) {
        unitStatusGuard.requireActive(unitId);
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.success(invoiceService.create(unitId, request)));
    }

    @Operation(
            summary = "List invoices for a unit",
            description = "Returns all invoices for the specified unit, ordered by invoice date descending."
    )
    @GetMapping
    public ResponseEntity<ApiResponse<List<InvoiceResponse>>> list(
            @PathVariable Long unitId) {
        return ResponseEntity.ok(ApiResponse.success(invoiceService.list(unitId)));
    }

    @Operation(summary = "Record a payment against an invoice",
            description = "Posts Dr Cash / Cr AR / Cr Income (prorated), as a separate journal entry from the original charge.")
    @PostMapping("/{invoiceId}/payments")
    public ResponseEntity<ApiResponse<InvoicePaymentResponse>> recordPayment(
            @PathVariable Long unitId,
            @PathVariable Long invoiceId,
            @Valid @RequestBody RecordInvoicePaymentRequest request) {
        unitStatusGuard.requireActive(unitId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(invoiceService.recordPayment(invoiceId, request)));
    }

    @Operation(summary = "Get one invoice with its account summary")
    @GetMapping("/{invoiceId}")
    public ResponseEntity<ApiResponse<InvoiceDetailResponse>> detail(@PathVariable Long unitId, @PathVariable Long invoiceId) {
        return ResponseEntity.ok(ApiResponse.success(invoiceService.detail(unitId, invoiceId)));
    }

    @Operation(summary = "Edit an invoice (only while no payment has been applied)")
    @PutMapping("/{invoiceId}")
    public ResponseEntity<ApiResponse<InvoiceResponse>> update(@PathVariable Long unitId, @PathVariable Long invoiceId,
                                                               @Valid @RequestBody CreateInvoiceRequest request) {
        unitStatusGuard.requireActive(unitId);
        return ResponseEntity.ok(ApiResponse.success(invoiceService.update(unitId, invoiceId, request)));
    }

    @Operation(summary = "Delete an invoice and its ledger charge (only while no payment has been applied)")
    @DeleteMapping("/{invoiceId}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long unitId, @PathVariable Long invoiceId) {
        unitStatusGuard.requireActive(unitId);
        invoiceService.delete(unitId, invoiceId);
        return ResponseEntity.ok(ApiResponse.success(null));
    }

    @Operation(summary = "Edit a payment")
    @PutMapping("/payments/{paymentId}")
    public ResponseEntity<ApiResponse<InvoicePaymentResponse>> updatePayment(
            @PathVariable Long unitId, @PathVariable Long paymentId,
            @Valid @RequestBody RecordInvoicePaymentRequest request) {
        unitStatusGuard.requireActive(unitId);
        return ResponseEntity.ok(ApiResponse.success(invoiceService.updatePayment(unitId, paymentId, request)));
    }

    @Operation(summary = "Pre-filled values for the Send by Email dialog")
    @GetMapping("/{invoiceId}/email-draft")
    public ResponseEntity<ApiResponse<InvoiceEmailDraft>> emailDraft(@PathVariable Long unitId, @PathVariable Long invoiceId) {
        return ResponseEntity.ok(ApiResponse.success(documentService.emailDraft(unitId, invoiceId)));
    }

    @Operation(summary = "Download (print) an invoice as PDF")
    @GetMapping("/{invoiceId}/pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable Long unitId, @PathVariable Long invoiceId,
                                      @RequestParam(defaultValue = "true") boolean download) {
        byte[] bytes = documentService.pdf(unitId, invoiceId);
        return ResponseEntity.ok()
                .header("Content-Type", "application/pdf")
                .header("Content-Disposition", (download ? "attachment" : "inline") + "; filename=\"" + documentService.fileName(unitId, invoiceId) + "\"")
                .body(bytes);
    }

    @Operation(summary = "E-mail the invoice PDF (to the given addresses, or the unit's current owners)")
    @PostMapping("/{invoiceId}/email")
    public ResponseEntity<ApiResponse<List<String>>> email(@PathVariable Long unitId, @PathVariable Long invoiceId,
                                                           @RequestBody(required = false) InvoiceEmailRequest request) {
        return ResponseEntity.ok(ApiResponse.success(documentService.email(unitId, invoiceId, request)));
    }

    @Operation(summary = "Get payment history for an invoice")
    @GetMapping("/{invoiceId}/payments")
    public ResponseEntity<ApiResponse<List<InvoicePaymentResponse>>> getPayments(
            @PathVariable Long unitId,
            @PathVariable Long invoiceId) {
        return ResponseEntity.ok(ApiResponse.success(invoiceService.getPayments(invoiceId)));
    }
}