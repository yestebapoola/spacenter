package com.spacentra.backend.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import jakarta.mail.internet.MimeMessage;

@Slf4j
@Service
public class EmailService {
    
    private final JavaMailSender mailSender;
    
    @org.springframework.beans.factory.annotation.Value("${spring.mail.username:spacentra@gmail.com}")
    private String fromEmail;

    public EmailService(@Autowired(required = false) JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    public void sendEmail(String to, String subject, String text) {
        sendHtmlEmail(to, subject, text);
    }

    public void sendHtmlEmail(String to, String subject, String htmlContent) {
        if (mailSender != null) {
            try {
                MimeMessage message = mailSender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
                
                helper.setFrom(fromEmail, "Spacentra");
                helper.setTo(to);
                helper.setSubject(subject);
                helper.setText(htmlContent, true); // true indicates HTML
                
                mailSender.send(message);
                log.info("Real email sent to {}", to);
            } catch (Exception e) {
                log.error("Failed to send real email to {}: {}", to, e.getMessage());
            }
        } else {
            log.info("================ EMAIL MOCK ================");
            log.info("SMTP NOT CONFIGURED. MOCKING EMAIL TO: {}", to);
            log.info("SUBJECT: {}", subject);
            log.info("BODY (HTML):\n{}", htmlContent);
            log.info("==========================================");
        }
    }
}
