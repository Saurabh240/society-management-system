package com.gstech.saas.platform.user.service;

import com.mailjet.client.ClientOptions;
import com.mailjet.client.MailjetClient;
import com.mailjet.client.MailjetRequest;
import com.mailjet.client.errors.MailjetException;
import com.mailjet.client.resource.Emailv31;
import org.json.JSONArray;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class MailService {

    @Value("${communication.mailjet.api-key}")
    private String apiKey;

    @Value("${communication.mailjet.api-secret}")
    private String apiSecret;

    @Value("${communication.mailjet.from-email}")
    private String fromEmail;

    @Value("${communication.mailjet.from-name}")
    private String fromName;

    public void sendInviteEmail(
            String toEmail,
            String name,
            String tempPassword,
            String resetLink) {

        ClientOptions options = ClientOptions.builder()
                .apiKey(apiKey)
                .apiSecretKey(apiSecret)
                .build();

        MailjetClient client = new MailjetClient(options);

        JSONObject message = new JSONObject();
        message.put("From", new JSONObject()
                .put("Email", fromEmail)
                .put("Name", fromName));

        message.put("To", new JSONArray()
                .put(new JSONObject()
                        .put("Email", toEmail)
                        .put("Name", name)));

        message.put("Subject", "You're invited");

        message.put("TextPart",
                "Hello " + name + ",\n\n" +

                        "Your account has been created.\n\n" +

                        "Temporary Login Credentials:\n" +
                        "Email: " + toEmail + "\n" +
                        "Password: " + tempPassword + "\n\n" +

                        "You can login using this temporary password.\n" +
                        "This password is valid for 24 hours.\n\n" +

                        "Please set your own password using the link below:\n\n" +
                        resetLink +

                        "\n\nThank you.");

        MailjetRequest request = new MailjetRequest(Emailv31.resource)
                .property(Emailv31.MESSAGES, new JSONArray().put(message));

        post(client, request);
    }

    /** Plain-text notification e-mail (support tickets, feature suggestions, ...). */
    public void sendNotification(String toEmail, String subject, String body, String replyTo) {
        ClientOptions options = ClientOptions.builder()
                .apiKey(apiKey)
                .apiSecretKey(apiSecret)
                .build();
        MailjetClient client = new MailjetClient(options);

        JSONObject message = new JSONObject();
        message.put("From", new JSONObject().put("Email", fromEmail).put("Name", fromName));
        message.put("To", new JSONArray().put(new JSONObject().put("Email", toEmail)));
        if (replyTo != null && !replyTo.isBlank()) {
            message.put("ReplyTo", new JSONObject().put("Email", replyTo));
        }
        message.put("Subject", subject);
        message.put("TextPart", body);

        MailjetRequest request = new MailjetRequest(Emailv31.resource)
                .property(Emailv31.MESSAGES, new JSONArray().put(message));
        post(client, request);
    }

    /** E-mail with one attachment (e.g. an invoice PDF). */
    public void sendWithAttachment(String toEmail, String subject, String body,
                                   String filename, String contentType, byte[] content) {
        ClientOptions options = ClientOptions.builder().apiKey(apiKey).apiSecretKey(apiSecret).build();
        MailjetClient client = new MailjetClient(options);

        JSONObject message = new JSONObject();
        message.put("From", new JSONObject().put("Email", fromEmail).put("Name", fromName));
        message.put("To", new JSONArray().put(new JSONObject().put("Email", toEmail)));
        message.put("Subject", subject);
        message.put("TextPart", body);
        message.put("Attachments", new JSONArray().put(new JSONObject()
                .put("ContentType", contentType)
                .put("Filename", filename)
                .put("Base64Content", java.util.Base64.getEncoder().encodeToString(content))));

        MailjetRequest request = new MailjetRequest(Emailv31.resource)
                .property(Emailv31.MESSAGES, new JSONArray().put(message));
        post(client, request);
    }

    /** Sends and surfaces the real reason (network error, 401 bad keys, 400 bad sender ...). */
    private void post(MailjetClient client, MailjetRequest request) {
        try {
            com.mailjet.client.MailjetResponse response = client.post(request);
            int status = response.getStatus();
            if (status < 200 || status >= 300) {
                throw new RuntimeException("Mailjet rejected the email: HTTP " + status + " " + response.getData());
            }
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("Failed to send email: "
                    + e.getClass().getSimpleName() + ": " + e.getMessage(), e);
        }
    }
}
