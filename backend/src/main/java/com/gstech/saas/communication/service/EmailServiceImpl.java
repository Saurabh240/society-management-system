package com.gstech.saas.communication.service;

import com.gstech.saas.communication.dto.*;
import com.gstech.saas.communication.model.Delivery;
import com.gstech.saas.communication.model.Message;
import com.gstech.saas.communication.queue.CommunicationPublisher;
import com.gstech.saas.communication.repository.DeliveryRepository;
import com.gstech.saas.communication.repository.MessageRepository;
import com.gstech.saas.communication.resolver.RecipientResolver;
import com.gstech.saas.platform.tenant.multitenancy.TenantContext;
import jakarta.persistence.EntityNotFoundException;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class EmailServiceImpl implements EmailService {

    private final MessageRepository messageRepository;
    private final DeliveryRepository deliveryRepository;
    private final RecipientResolver resolver;
    private final DeliveryGenerator generator;
    private final CommunicationPublisher publisher;
    private final DeliveryStatusService deliveryStatusService;

    @org.springframework.beans.factory.annotation.Value("${communication.mailjet.from-email}")
    private String defaultFromEmail;


    /**
     * Send or schedule an email.
     * Flow A – immediate send:
     *   Save Message(SENT) → resolve recipients → generate Deliveries → publish to Kafka
     * Flow B – scheduled send:
     *   Save Message(SCHEDULED) → resolve recipients → generate Deliveries(PENDING)
     *   The MessageScheduler will publish to Kafka when scheduledAt is reached.
     */
    @Transactional
    public Long sendEmail(CreateMessageRequest request) {
        MessageStatus status = resolveStatus(request);

        Message message = Message.builder()
                .associationId(request.getAssociationId())
                .type(Channel.EMAIL)
                .subject(request.getSubject())
                .body(request.getBody())
                .status(status)
                .templateId(request.getTemplateId())
                .fromEmail(request.getFromEmail() == null || request.getFromEmail().isBlank() ? null : request.getFromEmail().trim())
                .scheduledAt(request.getScheduledAt())
                .sentAt(status == MessageStatus.SENT ? Instant.now() : null)
                .recipientLabel(request.getRecipient().getType() != null ? request.getRecipient().getType().name() : "ALL_OWNERS").build();

        messageRepository.save(message);

        // Create deliveries for SENT and SCHEDULED; DRAFT has no deliveries yet.
        // SENT  → create + publish immediately to Kafka
        // SCHEDULED → create (PENDING) now so MessageScheduler can publish them at scheduledAt
        if (status == MessageStatus.SENT || status == MessageStatus.SCHEDULED) {
            List<Recipient> recipients = resolver.resolve(request.getRecipient());
            List<Delivery> deliveries = generator.generate(message, recipients, Channel.EMAIL);
            deliveryRepository.saveAll(deliveries);
            if (status == MessageStatus.SENT) {
                publishDeliveries(message, deliveries);
            }
        }

        return message.getId();
    }

    /**
     * Returns a page of EMAIL messages for the given tenant.
     * Always sorts by createdAt DESC so that DRAFT messages (which have no
     * sentAt or scheduledAt) still appear in a sensible order alongside
     * SENT and SCHEDULED ones.
     * The incoming Pageable from the controller carries the page/size; we
     * override its sort here to enforce the createdAt rule consistently.
     */
    @Transactional
    public Page<MessageDto> listEmails(Pageable pageable) {
        Long tenantId = TenantContext.get();
        Pageable sorted = PageRequest.of(
                pageable.getPageNumber(),
                pageable.getPageSize(),
                Sort.by("createdAt").descending()
        );

        return messageRepository
                .findByTenantIdAndType(tenantId, Channel.EMAIL, sorted)
                .map(this::toDto);
    }


    @Transactional
    public MessageDetailDto getEmail(Long id) {
        Message message = messageRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Email not found with id=" + id));

        MessageDetailDto.MessageDetailDtoBuilder builder = MessageDetailDto.builder()
                .id(message.getId())
                .subject(message.getSubject())
                .body(message.getBody())
                .recipientLabel(message.getRecipientLabel())
                .sentAt(message.getSentAt())
                .scheduledAt(message.getScheduledAt())
                .createdAt(message.getCreatedAt())
                .status(message.getStatus())
                .channel(message.getType())
                .templateId(message.getTemplateId())
                .fromEmail(message.getFromEmail() != null ? message.getFromEmail() : defaultFromEmail);

        // Include delivery status summary for sent/scheduled messages
        if (message.getStatus() == MessageStatus.SENT || message.getStatus() == MessageStatus.SCHEDULED) {
            DeliveryStatusSummary deliveryStatus = deliveryStatusService.buildDeliveryStatusSummary(message.getId());
            builder.deliveryStatus(deliveryStatus);
        }

        return builder.build();
    }

    /**
     * Get per-recipient delivery details for an email.
     * Returns a list of DeliveryDto showing status and error messages for each recipient.
     */
    @Transactional
    public List<DeliveryDto> getEmailDeliveries(Long id) {
        Message message = messageRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Email not found with id=" + id));

        return deliveryRepository.findByMessageId(message.getId())
                .stream()
                .map(delivery -> new DeliveryDto(
                        delivery.getId(),
                        delivery.getMessageId(),
                        delivery.getEmail() != null ? delivery.getEmail() : "Unknown",
                        delivery.getEmail(),
                        delivery.getPhone(),
                        delivery.getStatus(),
                        delivery.getRetryCount(),
                        delivery.getErrorMessage(),
                        delivery.getDeliveredAt()
                ))
                .toList();
    }

    /**
     * Edit subject / body / scheduledAt of an existing email.
     * Only DRAFT or SCHEDULED messages can be edited.
     */
    @Transactional
    public void updateEmail(Long id, UpdateMessageRequest request) {
        Message message = findOrThrow(id);

        if (message.getStatus() == MessageStatus.SENT
                || message.getStatus() == MessageStatus.DELIVERED) {
            throw new IllegalStateException(
                    "Cannot edit a message that has already been sent (id=" + id + ")");
        }

        message.setSubject(request.getSubject());
        message.setBody(request.getBody());
        message.setTemplateId(request.getTemplateId());

        if (request.getScheduledAt() != null) {
            message.setScheduledAt(request.getScheduledAt());
            message.setStatus(MessageStatus.SCHEDULED);
        } else {
            message.setScheduledAt(null);
            // If it was previously SCHEDULED and now has no date, treat as DRAFT
            if (message.getStatus() == MessageStatus.SCHEDULED) {
                message.setStatus(MessageStatus.DRAFT);
            }
        }

        messageRepository.save(message);
    }

    /**
     * Resend an already-sent email.
     * Creates a fresh set of Delivery records and re-publishes to Kafka.
     */
    @Transactional
    public void resendEmail(Long id) {
        Message message = findOrThrow(id);

        // Build new deliveries by re-resolving recipients stored on the message
        RecipientRequest recipientRequest = buildRecipientRequestFromMessage(message);
        List<Recipient> recipients = resolver.resolve(recipientRequest);
        List<Delivery> deliveries = generator.generate(message, recipients, Channel.EMAIL);

        // Update message timestamps
        message.setSentAt(Instant.now());
        message.setStatus(MessageStatus.SENT);
        messageRepository.save(message);

        deliveryRepository.saveAll(deliveries);
        publishDeliveries(message, deliveries);
    }

    /**
     * Move a SCHEDULED email to a new future date.
     */
    @Transactional
    public void rescheduleEmail(Long id, RescheduleRequest request) {
        Message message = findOrThrow(id);

        if (message.getStatus() != MessageStatus.SCHEDULED) {
            throw new IllegalStateException(
                    "Only SCHEDULED messages can be rescheduled (id=" + id + ")");
        }

        message.setScheduledAt(request.getScheduledAt());
        messageRepository.save(message);
    }

    /**
     * Delete a message and all its associated deliveries.
     */
    @Transactional
    public void deleteEmail(Long id) {
        Message message = findOrThrow(id);

        List<Delivery> deliveries = deliveryRepository.findByMessageId(id);
        deliveryRepository.deleteAll(deliveries);
        messageRepository.delete(message);
    }

    @Override
    @Transactional
    public void deleteEmailsByIds(List<Long> ids) {
        deliveryRepository.deleteByMessageIdIn(ids); // ← delete deliveries first
        messageRepository.deleteAllById(ids);         // ← delete messages last
    }

    // ─────────────────────────────────────────────────
    // INTERNAL HELPERS
    // ─────────────────────────────────────────────────

    /** Fetch message or throw a clean 404-mappable exception */
    private Message findOrThrow(Long id) {
        return messageRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Message not found with id=" + id));
    }

    /** Publish one CommunicationEvent per delivery to Kafka */
    private void publishDeliveries(Message message, List<Delivery> deliveries) {
        for (Delivery d : deliveries) {
            publisher.publish(new CommunicationEvent(
                    message.getId(), d.getId(), Channel.EMAIL));
        }
    }



    /**
     * Reconstruct a RecipientRequest from the message so resend
     * can re-resolve recipients using the same original criteria.
     * The recipientLabel stores enough info for this reconstruction.
     * Extend this to a proper JSON column if needed.
     */
    private RecipientRequest buildRecipientRequestFromMessage(Message message) {
        RecipientRequest req = new RecipientRequest();
        req.setAssociationId(message.getAssociationId());
        // Default to ALL_OWNERS for resend; refine by persisting the original type
        req.setType(RecipientType.ALL_OWNERS);
        return req;
    }

    /** Map Message entity → MessageDto for API response */
    private MessageDto toDto(Message message) {
        MessageDto.MessageDtoBuilder builder = MessageDto.builder()
                .id(message.getId())
                .subject(message.getSubject())
                .recipientLabel(message.getRecipientLabel())
                .date(message.getStatus() == MessageStatus.SCHEDULED
                        ? message.getScheduledAt()
                        : message.getSentAt())
                .status(message.getStatus())
                .channel(message.getType());

        // Include delivery status summary for sent/scheduled messages
        if (message.getStatus() == MessageStatus.SENT || message.getStatus() == MessageStatus.SCHEDULED) {
            DeliveryStatusSummary deliveryStatus = deliveryStatusService.buildDeliveryStatusSummary(message.getId());
            builder.deliveryStatus(deliveryStatus);
        }

        return builder.build();
    }

    private MessageStatus resolveStatus(CreateMessageRequest request) {
        // Explicit scheduled status takes priority
        if (request.getScheduledAt() != null) return MessageStatus.SCHEDULED;
        // Explicit draft request
        if (request.getStatus() == MessageStatus.DRAFT) return MessageStatus.DRAFT;
        // Default — send immediately
        return MessageStatus.SENT;
    }
}
