package com.gstech.saas.settings.controller;

import com.gstech.saas.platform.common.ApiResponse;
import com.gstech.saas.settings.dto.SettingsPayload;
import com.gstech.saas.settings.service.ApplicationSettingService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/application-settings")
@RequiredArgsConstructor
@Tag(name = "Application Settings", description = "Accounting and resident settings with association overrides")
public class ApplicationSettingController {

    private final ApplicationSettingService service;

    @GetMapping("/{category}")
    public ResponseEntity<ApiResponse<SettingsPayload>> get(@PathVariable String category) {
        return ResponseEntity.ok(ApiResponse.success(service.get(category)));
    }

    @PutMapping("/{category}")
    public ResponseEntity<ApiResponse<SettingsPayload>> save(@PathVariable String category, @RequestBody SettingsPayload body) {
        return ResponseEntity.ok(ApiResponse.success(service.save(category, body)));
    }
}
