package com.gstech.saas.platform.demo.service;

import com.gstech.saas.platform.demo.dto.DemoRequestCreate;
import com.gstech.saas.platform.demo.dto.DemoRequestResponse;
import com.gstech.saas.platform.demo.dto.DemoStatusRequest;
import com.gstech.saas.platform.demo.model.DemoRequest;
import com.gstech.saas.platform.demo.repository.DemoRequestRepository;
import com.gstech.saas.platform.user.service.MailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class DemoRequestService {

    private final DemoRequestRepository repo;
    private final MailService mailService;

    @Value("${app.support.notify-email:${platform.admin.email}}")
    private String notifyEmail;

    /** Public: a prospect asks for a demo. Their details are kept for follow-up and marketing. */
    public void submit(DemoRequestCreate in) {
        // Honeypot: a bot filled the hidden field. Pretend success, store nothing.
        if (in.website() != null && !in.website().isBlank()) return;

        DemoRequest r = new DemoRequest();
        r.setName(in.name().trim());
        r.setEmail(in.email().trim());
        r.setPhone(in.phone() == null ? null : in.phone().trim());
        r.setCompanyName(in.companyName().trim());
        r.setUnitCount(in.unitCount());
        r.setMessage(in.message());
        DemoRequest saved = repo.save(r);
        log.info("Demo request #{} from {} <{}>", saved.getId(), saved.getName(), saved.getEmail());

        try {
            mailService.sendNotification(notifyEmail,
                    "New demo request #" + saved.getId() + ": " + saved.getCompanyName(),
                    "A new demo was requested.\n\n"
                            + "Name: " + saved.getName() + "\n"
                            + "Email: " + saved.getEmail() + "\n"
                            + "Phone: " + (saved.getPhone() == null ? "-" : saved.getPhone()) + "\n"
                            + "Company: " + saved.getCompanyName() + "\n"
                            + "Units: " + (saved.getUnitCount() == null ? "-" : saved.getUnitCount()) + "\n\n"
                            + (saved.getMessage() == null ? "" : saved.getMessage() + "\n\n")
                            + "Review it under Demo Requests in the platform admin area.",
                    saved.getEmail());
        } catch (Exception e) {
            log.error("Could not e-mail platform admin about demo request #{}: {}", saved.getId(), e.getMessage());
        }
    }

    public List<DemoRequestResponse> list() {
        return repo.findAllByOrderByCreatedAtDesc().stream().map(this::toResponse).toList();
    }

    public DemoRequestResponse updateStatus(Long id, DemoStatusRequest in) {
        DemoRequest r = repo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Demo request not found"));
        r.setStatus(in.status());
        if (in.demoDate() != null) r.setDemoDate(in.demoDate());
        if (in.adminNotes() != null) r.setAdminNotes(in.adminNotes());
        return toResponse(repo.save(r));
    }

    public DemoRequestResponse toResponse(DemoRequest r) {
        return new DemoRequestResponse(r.getId(), r.getName(), r.getEmail(), r.getPhone(), r.getCompanyName(),
                r.getUnitCount(), r.getMessage(), r.getStatus(), r.getDemoDate(), r.getAdminNotes(),
                r.getTenantId(), r.getCreatedAt());
    }
}
