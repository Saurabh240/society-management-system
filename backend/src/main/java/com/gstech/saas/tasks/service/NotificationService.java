package com.gstech.saas.tasks.service;

import com.gstech.saas.platform.tenant.multitenancy.TenantContext;
import com.gstech.saas.platform.user.model.User;
import com.gstech.saas.platform.user.repository.UserRepository;
import com.gstech.saas.platform.user.service.MailService;
import com.gstech.saas.tasks.dto.NotificationSettingsRequest;
import com.gstech.saas.tasks.dto.NotificationSettingsResponse;
import com.gstech.saas.tasks.model.NotificationChannel;
import com.gstech.saas.tasks.model.NotificationKey;
import com.gstech.saas.tasks.model.NotificationPreference;
import com.gstech.saas.tasks.repository.NotificationPreferenceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * Per-user notification preferences, and delivery of the task notifications.
 * Only e-mail is delivered today; "SMS" is stored so it is honoured once a text gateway is wired in.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {

    private final NotificationPreferenceRepository repository;
    private final UserRepository userRepository;
    private final MailService mailService;
    private final CurrentUserService currentUser;

    // ── settings screen ────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public NotificationSettingsResponse getSettings() {
        User me = currentUser.require();
        Map<String, NotificationChannel> saved = new HashMap<>();
        repository.findByTenantIdAndUserId(TenantContext.get(), me.getId())
                .forEach(p -> saved.put(p.getEventKey(), p.getChannel()));

        Map<String, List<NotificationSettingsResponse.Item>> byGroup = new LinkedHashMap<>();
        for (NotificationKey k : NotificationKey.values()) {
            byGroup.computeIfAbsent(k.group, g -> new ArrayList<>()).add(
                    new NotificationSettingsResponse.Item(
                            k.name(), k.label, k.description, saved.getOrDefault(k.name(), k.defaultChannel)));
        }
        return new NotificationSettingsResponse(byGroup.entrySet().stream()
                .map(e -> new NotificationSettingsResponse.Group(e.getKey(), e.getValue())).toList());
    }

    @Transactional
    public NotificationSettingsResponse saveSettings(NotificationSettingsRequest request) {
        User me = currentUser.require();
        for (Map.Entry<String, NotificationChannel> e : request.settings().entrySet()) {
            final NotificationKey key = parseKey(e.getKey());
            NotificationPreference pref = repository
                    .findByTenantIdAndUserIdAndEventKey(TenantContext.get(), me.getId(), key.name())
                    .orElseGet(() -> NotificationPreference.builder()
                            .tenantId(TenantContext.get()).userId(me.getId()).eventKey(key.name()).build());
            pref.setChannel(e.getValue());
            repository.save(pref);
        }
        return getSettings();
    }

    private static NotificationKey parseKey(String raw) {
        try {
            return NotificationKey.valueOf(raw);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Unknown notification: " + raw);
        }
    }

    // ── delivery ───────────────────────────────────────────────────────────────

    /** Sends a notification if the user's preference for this event asks for e-mail. Never throws. */
    public void notifyUser(Long tenantId, Long userId, NotificationKey key, String subject, String body) {
        try {
            User user = userRepository.findByIdAndTenantId(userId, tenantId).orElse(null);
            if (user == null || user.getEmail() == null) return;

            NotificationChannel channel = repository
                    .findByTenantIdAndUserIdAndEventKey(tenantId, userId, key.name())
                    .map(NotificationPreference::getChannel)
                    .orElse(key.defaultChannel);

            if (channel == NotificationChannel.EMAIL) {
                mailService.sendNotification(user.getEmail(), subject, body, null);
            } else if (channel == NotificationChannel.SMS) {
                log.info("SMS notification '{}' for user {} not sent: no text gateway configured", key, userId);
            }
        } catch (Exception e) {
            log.warn("Could not send notification {} to user {}: {}", key, userId, e.getMessage());
        }
    }
}
