package com.gstech.saas.platform.maintenance;

import com.gstech.saas.platform.maintenance.MaintenanceDtos.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

public final class MaintenanceControllers {
    private MaintenanceControllers() {}

    /** Platform admin: manage notices, toggle the banner and e-mail all tenant admins. */
    @RestController
    @RequestMapping("/platform/admin/maintenance")
    @RequiredArgsConstructor
    public static class Admin {
        private final MaintenanceService service;

        @GetMapping
        public List<NoticeDto> list() { return service.list(); }

        @PostMapping
        public ResponseEntity<NoticeDto> create(@Valid @RequestBody NoticeRequest req) {
            return ResponseEntity.status(HttpStatus.CREATED).body(service.create(req));
        }

        @PutMapping("/{id}")
        public NoticeDto update(@PathVariable Long id, @Valid @RequestBody NoticeRequest req) {
            return service.update(id, req);
        }

        @PutMapping("/{id}/banner")
        public NoticeDto banner(@PathVariable Long id, @RequestParam boolean enabled) {
            return service.setBanner(id, enabled);
        }

        @PostMapping("/{id}/send-email")
        public SendResult sendEmail(@PathVariable Long id) { return service.sendEmail(id); }

        @DeleteMapping("/{id}")
        public ResponseEntity<Void> delete(@PathVariable Long id) {
            service.delete(id);
            return ResponseEntity.noContent().build();
        }
    }

    /** Tenant users: the banners to show right now. */
    @RestController
    @RequestMapping("/api/v1/maintenance")
    @RequiredArgsConstructor
    public static class Tenant {
        private final MaintenanceService service;

        @GetMapping("/active")
        public List<BannerDto> active() { return service.activeBanners(); }
    }
}
