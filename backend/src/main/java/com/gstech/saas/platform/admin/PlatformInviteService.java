package com.gstech.saas.platform.admin;

import com.gstech.saas.platform.user.model.PasswordResetToken;
import com.gstech.saas.platform.user.model.User;
import com.gstech.saas.platform.user.repository.PasswordResetTokenRepository;
import com.gstech.saas.platform.user.service.MailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/** Temporary password + "set your password" e-mail for users created by the platform admin. */
@Service
@RequiredArgsConstructor
@Slf4j
public class PlatformInviteService {

    private final PasswordResetTokenRepository resetTokens;
    private final MailService mailService;

    @Value("${app.frontend.base-url}")
    private String frontendBaseUrl;

    public record Invite(String link, boolean emailSent) {}

    public String newTempPassword() {
        String upper = "ABCDEFGHJKLMNPQRSTUVWXYZ";
        String lower = "abcdefghijkmnopqrstuvwxyz";
        String digits = "23456789";
        String all = upper + lower + digits;
        SecureRandom r = new SecureRandom();
        List<Character> chars = new ArrayList<>();
        chars.add(upper.charAt(r.nextInt(upper.length())));
        chars.add(lower.charAt(r.nextInt(lower.length())));
        chars.add(digits.charAt(r.nextInt(digits.length())));
        for (int i = 0; i < 7; i++) chars.add(all.charAt(r.nextInt(all.length())));
        Collections.shuffle(chars, r);
        StringBuilder sb = new StringBuilder();
        for (char c : chars) sb.append(c);
        return sb.toString();
    }

    /** Saves a one-time reset token for the saved user and e-mails the invitation. */
    public Invite sendInvite(User saved, Long tenantId, String displayName, String tempPassword, Duration ttl) {
        String rawToken = UUID.randomUUID().toString();
        PasswordResetToken token = new PasswordResetToken();
        token.setUserId(saved.getId());
        token.setTenantId(tenantId);
        token.setTokenHash(sha256Hex(rawToken));
        token.setExpiresAt(Instant.now().plus(ttl));
        token.setUsed(false);
        resetTokens.save(token);

        String base = frontendBaseUrl.endsWith("/")
                ? frontendBaseUrl.substring(0, frontendBaseUrl.length() - 1) : frontendBaseUrl;
        String link = base + "/reset-password?token=" + rawToken;

        boolean sent = true;
        try {
            mailService.sendInviteEmail(saved.getEmail(), displayName, tempPassword, link);
        } catch (Exception e) {
            sent = false;
            log.error("Invitation e-mail to {} failed: {}", saved.getEmail(), e.getMessage());
        }
        return new Invite(link, sent);
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            StringBuilder sb = new StringBuilder();
            for (byte b : md.digest(input.getBytes(StandardCharsets.UTF_8))) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
