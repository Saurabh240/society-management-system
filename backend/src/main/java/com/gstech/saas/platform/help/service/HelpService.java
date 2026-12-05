package com.gstech.saas.platform.help.service;

import com.gstech.saas.platform.help.dto.FeatureSuggestionRequest;
import com.gstech.saas.platform.help.dto.FeatureSuggestionResponse;
import com.gstech.saas.platform.help.dto.SupportTicketRequest;
import com.gstech.saas.platform.help.dto.SupportTicketResponse;
import com.gstech.saas.platform.help.model.FeatureSuggestion;
import com.gstech.saas.platform.help.model.SupportTicket;
import com.gstech.saas.platform.help.repository.FeatureSuggestionRepository;
import com.gstech.saas.platform.help.repository.SupportTicketRepository;
import com.gstech.saas.platform.tenant.model.Tenant;
import com.gstech.saas.platform.tenant.multitenancy.TenantContext;
import com.gstech.saas.platform.tenant.repository.TenantRepository;
import com.gstech.saas.platform.user.model.User;
import com.gstech.saas.platform.user.repository.UserRepository;
import com.gstech.saas.platform.user.service.MailService;
import org.springframework.beans.factory.annotation.Value;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@Slf4j
@RequiredArgsConstructor
public class HelpService {

    private final SupportTicketRepository supportTicketRepository;
    private final FeatureSuggestionRepository featureSuggestionRepository;
    private final MailService mailService;
    private final UserRepository userRepository;
    private final TenantRepository tenantRepository;

    /** Who is told about new tickets/suggestions. Defaults to the platform admin account. */
    @Value("${app.support.notify-email:${platform.admin.email}}")
    private String notifyEmail;

    @Transactional
    public SupportTicketResponse submitTicket(SupportTicketRequest request, Long userId) {
        Long tenantId = TenantContext.get();

        SupportTicket ticket = SupportTicket.builder()
                .userId(userId)
                .subject(request.subject())
                .description(request.description())
                .build();

        SupportTicket saved = supportTicketRepository.save(ticket);
        log.info("Support ticket created: id={}, tenantId={}, userId={}", saved.getId(), tenantId, userId);

        notifyAdmin("Support ticket #" + saved.getId() + ": " + request.subject(),
                "A new support ticket was submitted.\n\n"
                        + "Subject: " + request.subject() + "\n\n"
                        + request.description() + "\n\n"
                        + submitterDetails(userId, tenantId), userId);

        return toTicketResponse(saved);
    }

    @Transactional
    public FeatureSuggestionResponse submitSuggestion(FeatureSuggestionRequest request, Long userId) {
        Long tenantId = TenantContext.get();

        FeatureSuggestion suggestion = FeatureSuggestion.builder()
                .userId(userId)
                .title(request.title())
                .description(request.description())
                .build();

        FeatureSuggestion saved = featureSuggestionRepository.save(suggestion);
        log.info("Feature suggestion created: id={}, tenantId={}, userId={}", saved.getId(), tenantId, userId);

        notifyAdmin("Feature suggestion #" + saved.getId() + ": " + request.title(),
                "A new feature suggestion was submitted.\n\n"
                        + "Title: " + request.title() + "\n\n"
                        + request.description() + "\n\n"
                        + submitterDetails(userId, tenantId), userId);

        return toSuggestionResponse(saved);
    }

    private SupportTicketResponse toTicketResponse(SupportTicket t) {
        return new SupportTicketResponse(
                t.getId(),
                t.getUserId(),
                t.getSubject(),
                t.getDescription(),
                t.getStatus(),
                t.getCreatedAt()
        );
    }

    private FeatureSuggestionResponse toSuggestionResponse(FeatureSuggestion f) {
        return new FeatureSuggestionResponse(
                f.getId(),
                f.getUserId(),
                f.getTitle(),
                f.getDescription(),
                f.getCreatedAt()
        );
    }

    private String submitterDetails(Long userId, Long tenantId) {
        String who = "user #" + userId;
        try {
            User u = userRepository.findById(userId).orElse(null);
            if (u != null) who = u.getFirstName() + " " + u.getLastName() + " <" + u.getEmail() + ">";
        } catch (Exception ignored) { }
        String org = "tenant #" + tenantId;
        try {
            Tenant t = tenantId == null ? null : tenantRepository.findById(tenantId).orElse(null);
            if (t != null) org = t.getName() + " (#" + tenantId + ")";
        } catch (Exception ignored) { }
        return "Submitted by: " + who + "\nOrganization: " + org;
    }

    /** Best effort: a mail problem must never make the user's submission fail. */
    private void notifyAdmin(String subject, String body, Long userId) {
        try {
            String replyTo = userRepository.findById(userId).map(User::getEmail).orElse(null);
            mailService.sendNotification(notifyEmail, subject, body, replyTo);
            log.info("Notification e-mail sent to {} ({})", notifyEmail, subject);
        } catch (Exception e) {
            log.error("Could not e-mail platform admin ({}): {}", subject, e.getMessage(), e);
        }
    }
}
