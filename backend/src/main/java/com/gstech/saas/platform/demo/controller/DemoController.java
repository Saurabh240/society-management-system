package com.gstech.saas.platform.demo.controller;

import com.gstech.saas.platform.demo.dto.*;
import com.gstech.saas.platform.demo.service.DemoAccountService;
import com.gstech.saas.platform.demo.service.DemoRequestService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class DemoController {

    private final DemoRequestService requestService;
    private final DemoAccountService accountService;

    /** Public (see SecurityConfig): "Book a demo" form. */
    @PostMapping("/public/demo-requests")
    public ResponseEntity<Map<String, String>> submit(@Valid @RequestBody DemoRequestCreate request) {
        requestService.submit(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Map.of("message", "Thank you! Our team will contact you shortly to schedule your demo."));
    }

    // ── Platform admin only (/platform/** is restricted in SecurityConfig) ─────

    @GetMapping("/platform/demo-requests")
    public List<DemoRequestResponse> list() {
        return requestService.list();
    }

    @PutMapping("/platform/demo-requests/{id}/status")
    public DemoRequestResponse updateStatus(@PathVariable Long id, @Valid @RequestBody DemoStatusRequest request) {
        return requestService.updateStatus(id, request);
    }

    /** Approve: creates the demo tenant with test data and the prospect's login. */
    @PostMapping("/platform/demo-requests/{id}/create-account")
    public DemoAccountResult createAccount(@PathVariable Long id,
                                           @RequestBody(required = false) CreateDemoAccountRequest request) {
        return accountService.create(id, request == null ? null : request.days());
    }
}
