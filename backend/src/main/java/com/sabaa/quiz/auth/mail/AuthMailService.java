package com.sabaa.quiz.auth.mail;

import com.sabaa.quiz.auth.config.AuthProperties;
import jakarta.annotation.PostConstruct;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

@Service
public class AuthMailService {

    private static final Logger log = LoggerFactory.getLogger(AuthMailService.class);

    private final JavaMailSender mailSender;
    private final AuthProperties authProperties;

    @Value("${spring.mail.username:}")
    private String mailFrom;

    @Value("${spring.mail.host:}")
    private String mailHost;

    @Value("${spring.mail.password:}")
    private String mailPassword;

    public AuthMailService(@Autowired(required = false) JavaMailSender mailSender, AuthProperties authProperties) {
        this.mailSender = mailSender;
        this.authProperties = authProperties;
    }

    @PostConstruct
    void logSmtpStatus() {
        if (!authProperties.isMailEnabled()) {
            log.info("E-mails désactivés (app.auth.mail-enabled=false) : codes d'inscription uniquement dans les logs.");
            return;
        }
        if (mailHost == null || mailHost.isBlank()) {
            log.info(
                    "SMTP non configuré (définissez SPRING_MAIL_HOST ou MAIL_HOST, ex. smtp.gmail.com) : codes uniquement dans les logs."
            );
            return;
        }
        if (mailPassword == null || mailPassword.isBlank()) {
            log.warn(
                    "SPRING_MAIL_PASSWORD / MAIL_PASSWORD vide : pas d'envoi. Pour Gmail : créer un mot de passe d'application (16 caractères) sur https://myaccount.google.com/apppasswords — le mot de passe du compte seul ne suffit souvent pas."
            );
            return;
        }
        log.info("SMTP prêt (hôte : {}, expéditeur : {}).", mailHost, mailFrom);
    }

    public void sendVerificationCode(String toEmail, String code) {
        String body = "Royaume de Sabaa — code de validation : " + code + "\n\n"
                + "Ce code expire dans " + authProperties.getVerificationCodeTtlMinutes() + " minutes."
                + "\n\nSi vous n'avez pas demandé ce code, ignorez ce message.";
        sendAuthMessage(toEmail, "Royaume de Sabaa — votre code de validation", body, code);
    }

    public void sendPasswordChangeCode(String toEmail, String code) {
        String body = "Royaume de Sabaa — code pour changer votre mot de passe : " + code + "\n\n"
                + "Ce code expire dans " + authProperties.getVerificationCodeTtlMinutes() + " minutes."
                + "\n\nSi vous n'avez pas demandé ce changement, ignorez ce message.";
        sendAuthMessage(toEmail, "Royaume de Sabaa — code de changement de mot de passe", body, code);
    }

    /** Étape 1 changement d’e-mail : code vers l’adresse actuelle (ou notification « téléphone »). */
    public void sendEmailChangeOldCode(String toEmail, String code, boolean phoneChannel) {
        String extra = phoneChannel
                ? "\n\n(Validation téléphone : en production, un SMS pourrait être envoyé ; pour l’instant ce message remplace l’envoi SMS.)"
                : "";
        String body = "Royaume de Sabaa — code pour confirmer le changement d’adresse e-mail : " + code + "\n\n"
                + "Ce code expire dans " + authProperties.getVerificationCodeTtlMinutes() + " minutes."
                + extra
                + "\n\nSi vous n'avez pas demandé ce changement, ignorez ce message.";
        sendAuthMessage(toEmail, "Royaume de Sabaa — confirmer le changement d’e-mail (étape 1)", body, code);
    }

    /** Étape 2 : code vers la nouvelle adresse. */
    public void sendEmailChangeNewCode(String toEmail, String code) {
        String body = "Royaume de Sabaa — code final pour valider votre nouvelle adresse e-mail : " + code + "\n\n"
                + "Ce code expire dans " + authProperties.getVerificationCodeTtlMinutes() + " minutes."
                + "\n\nSi vous n'avez pas demandé ce changement, ignorez ce message.";
        sendAuthMessage(toEmail, "Royaume de Sabaa — valider la nouvelle e-mail (étape 2)", body, code);
    }

    private void sendAuthMessage(String toEmail, String subject, String body, String codeForLog) {
        if (!authProperties.isMailEnabled()) {
            log.warn("[AUTH EMAIL désactivé] À : {} | Code : {}", toEmail, codeForLog);
            return;
        }
        if (!smtpReadyForSend()) {
            log.warn(
                    "[AUTH EMAIL non envoyé — définissez SPRING_MAIL_PASSWORD.] À : {} | Code : {}",
                    toEmail,
                    codeForLog
            );
            return;
        }

        try {
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, "UTF-8");
            helper.setFrom(mailFrom);
            helper.setTo(toEmail);
            helper.setSubject(subject);
            helper.setText(body, false);
            mailSender.send(mimeMessage);
            log.info("E-mail envoyé vers {} ({}).", toEmail, subject);
        } catch (Exception e) {
            Throwable root = e;
            while (root.getCause() != null) {
                root = root.getCause();
            }
            log.error(
                    "Échec envoi e-mail vers {} — {} : {}. Code : {}",
                    toEmail,
                    root.getClass().getSimpleName(),
                    root.getMessage(),
                    codeForLog,
                    e
            );
            log.warn("[AUTH] Code de secours pour {} : {}", toEmail, codeForLog);
        }
    }

    private boolean smtpReadyForSend() {
        if (mailSender == null) {
            return false;
        }
        if (mailFrom == null || mailFrom.isBlank()) {
            return false;
        }
        if (mailHost == null || mailHost.isBlank()) {
            return false;
        }
        if (mailPassword == null || mailPassword.isBlank()) {
            return false;
        }
        return true;
    }
}
