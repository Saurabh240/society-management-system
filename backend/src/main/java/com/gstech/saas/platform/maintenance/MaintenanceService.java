package com.gstech.saas.platform.maintenance;

import com.gstech.saas.platform.maintenance.MaintenanceDtos.*;
import com.gstech.saas.platform.security.Role;
import com.gstech.saas.platform.tenant.model.Tenant;
import com.gstech.saas.platform.tenant.model.TenantStatus;
import com.gstech.saas.platform.tenant.repository.TenantRepository;
import com.gstech.saas.platform.user.model.User;
import com.gstech.saas.platform.user.model.UserStatus;
import com.gstech.saas.platform.user.repository.UserRepository;
import com.gstech.saas.platform.user.service.MailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class MaintenanceService {

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("EEE, MMM d yyyy 'at' HH:mm 'UTC'");

    private final MaintenanceNoticeRepository notices;
    private final UserRepository users;
    private final TenantRepository tenants;
    private final MailService mailService;

    public List<NoticeDto> list() {
        return notices.findAllByOrderByWindowStartDesc().stream().map(this::toDto).toList();
    }

    public NoticeDto create(NoticeRequest req) {
        MaintenanceNotice n = new MaintenanceNotice();
        apply(n, req);
        return toDto(notices.save(n));
    }

    public NoticeDto update(Long id, NoticeRequest req) {
        MaintenanceNotice n = find(id);
        apply(n, req);
        return toDto(notices.save(n));
    }

    public NoticeDto setBanner(Long id, boolean enabled) {
        MaintenanceNotice n = find(id);
        n.setBannerEnabled(enabled);
        return toDto(notices.save(n));
    }

    public void delete(Long id) {
        notices.delete(find(id));
    }

    /** Banners every tenant user currently sees. */
    public List<BannerDto> activeBanners() {
        return notices.findByBannerEnabledTrueAndWindowEndAfterOrderByWindowStartAsc(Instant.now()).stream()
                .map(n -> new BannerDto(n.getId(), n.getTitle(), n.getMessage(), n.getWindowStart(), n.getWindowEnd()))
                .toList();
    }

    /** E-mails every active tenant admin (one mail per address) about the maintenance window. */
    public SendResult sendEmail(Long id) {
        MaintenanceNotice n = find(id);
        Set<Long> platformTenants = new HashSet<>(users.findPlatformTenantIds());
        Map<Long, Tenant> tenantById = tenants.findAll().stream().collect(Collectors.toMap(Tenant::getId, t -> t, (a, b) -> a));

        Map<String, User> recipients = new LinkedHashMap<>();
        for (User u : users.findAllByRoleAndStatus(Role.TENANT_ADMIN, UserStatus.ACTIVE)) {
            if (u.getEmail() == null || u.getEmail().isBlank()) continue;
            if (u.getTenantId() == null || platformTenants.contains(u.getTenantId())) continue;
            Tenant t = tenantById.get(u.getTenantId());
            if (t == null || t.getStatus() != TenantStatus.ACTIVE) continue;
            recipients.putIfAbsent(u.getEmail().toLowerCase(), u);
        }
        if (recipients.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "There are no active tenant administrators to e-mail.");
        }

        String subject = "Scheduled maintenance: " + n.getTitle();
        int sent = 0, failed = 0;
        for (User u : recipients.values()) {
            String body = "Hello " + (u.getFirstName() == null ? "" : u.getFirstName()) + ",\n\n"
                    + n.getMessage() + "\n\n"
                    + "Maintenance window:\n"
                    + "  Starts: " + WHEN.format(n.getWindowStart().atZone(ZoneOffset.UTC)) + "\n"
                    + "  Ends:   " + WHEN.format(n.getWindowEnd().atZone(ZoneOffset.UTC)) + "\n\n"
                    + "The application may be unavailable during this time. Thank you for your patience.";
            try {
                mailService.sendNotification(u.getEmail(), subject, body, null);
                sent++;
            } catch (Exception e) {
                failed++;
                log.error("Maintenance e-mail to {} failed: {}", u.getEmail(), e.getMessage());
            }
        }
        if (sent > 0) {
            n.setEmailSentAt(Instant.now());
            n.setEmailRecipientCount(sent);
            notices.save(n);
        }
        return new SendResult(sent, failed, recipients.size());
    }

    private void apply(MaintenanceNotice n, NoticeRequest req) {
        if (!req.windowEnd().isAfter(req.windowStart())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The end of the window must be after its start.");
        }
        n.setTitle(req.title().trim());
        n.setMessage(req.message().trim());
        n.setWindowStart(req.windowStart());
        n.setWindowEnd(req.windowEnd());
        n.setBannerEnabled(req.bannerEnabled() == null || req.bannerEnabled());
    }

    private MaintenanceNotice find(Long id) {
        return notices.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Maintenance notice not found"));
    }

    private NoticeDto toDto(MaintenanceNotice n) {
        boolean showing = n.isBannerEnabled() && n.getWindowEnd().isAfter(Instant.now());
        return new NoticeDto(n.getId(), n.getTitle(), n.getMessage(), n.getWindowStart(), n.getWindowEnd(),
                n.isBannerEnabled(), showing, n.getEmailSentAt(), n.getEmailRecipientCount(), n.getCreatedAt());
    }
}
