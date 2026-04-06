package com.sabaa.quiz.auth;

import com.sabaa.quiz.auth.dto.AuthDtos;
import com.sabaa.quiz.auth.mail.AuthMailService;
import com.sabaa.quiz.service.BillingStore;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Service
public class AuthService {

    private final AppUserRepository appUserRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthMailService authMailService;
    private final com.sabaa.quiz.auth.config.AuthProperties authProperties;
    private final BillingStore billingStore;
    private final SecureRandom random = new SecureRandom();

    public AuthService(
            AppUserRepository appUserRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            AuthMailService authMailService,
            com.sabaa.quiz.auth.config.AuthProperties authProperties,
            BillingStore billingStore
    ) {
        this.appUserRepository = appUserRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.authMailService = authMailService;
        this.authProperties = authProperties;
        this.billingStore = billingStore;
    }

    @Transactional
    public AuthDtos.RegisterStartResponse registerStart(AuthDtos.RegisterStartRequest req) {
        String email = req.getEmail().trim().toLowerCase();
        if (req.getUserType() == AuthUserType.SCHOOL) {
            if (req.getSchoolName() == null || req.getSchoolName().isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le nom de l'établissement est obligatoire pour une école.");
            }
        }

        if (appUserRepository.findByEmailIgnoreCase(email).isPresent()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cette adresse e-mail est déjà utilisée. Connectez-vous ou choisissez un autre e-mail.");
        }

        String code = generateSixDigitCode();
        Instant exp = Instant.now().plus(authProperties.getVerificationCodeTtlMinutes(), ChronoUnit.MINUTES);

        Instant now = Instant.now();
        AppUserEntity user = AppUserEntity.builder()
                .email(email)
                .passwordHash(passwordEncoder.encode(req.getPassword()))
                .userType(req.getUserType())
                .displayName(req.getDisplayName().trim())
                .schoolName(req.getUserType() == AuthUserType.SCHOOL ? req.getSchoolName().trim() : null)
                .phone(trimOrNull(req.getPhone()))
                .addressLine(trimOrNull(req.getAddressLine()))
                .city(trimOrNull(req.getCity()))
                .postalCode(trimOrNull(req.getPostalCode()))
                .country(trimOrNull(req.getCountry()))
                .website(trimOrNull(req.getWebsite()))
                .emailVerified(false)
                .verificationCode(code)
                .verificationExpiresAt(exp)
                .createdAt(now)
                .updatedAt(now)
                .build();

        user = appUserRepository.save(user);
        String bid = "app-" + user.getId();
        user.setBillingAccountId(bid);
        billingStore.getOrCreateAccount(bid);
        user.setUpdatedAt(Instant.now());
        appUserRepository.save(user);

        authMailService.sendVerificationCode(email, code);

        return AuthDtos.RegisterStartResponse.builder()
                .message("Un code de validation a été envoyé à votre adresse e-mail.")
                .email(maskEmail(email))
                .build();
    }

    @Transactional
    public AuthDtos.TokenResponse verifyEmail(AuthDtos.VerifyRequest req) {
        String email = req.getEmail().trim().toLowerCase();
        AppUserEntity u = appUserRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Aucune inscription en cours pour cet e-mail."));

        if (u.isEmailVerified()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ce compte est déjà validé. Connectez-vous.");
        }
        if (u.getVerificationCode() == null || u.getVerificationExpiresAt() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Aucun code actif. Relancez l'inscription.");
        }
        if (Instant.now().isAfter(u.getVerificationExpiresAt())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Code expiré. Demandez un nouveau code en vous réinscrivant.");
        }
        if (!req.getCode().trim().equals(u.getVerificationCode())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Code incorrect.");
        }

        u.setEmailVerified(true);
        u.setVerificationCode(null);
        u.setVerificationExpiresAt(null);
        u.setUpdatedAt(Instant.now());
        appUserRepository.save(u);
        ensureBillingAccount(u);

        String token = jwtService.createToken(u.getId(), u.getEmail(), u.getUserType());
        return AuthDtos.TokenResponse.builder()
                .token(token)
                .user(toUserResponse(u))
                .build();
    }

    @Transactional
    public AuthDtos.TokenResponse login(AuthDtos.LoginRequest req) {
        String email = req.getEmail().trim().toLowerCase();
        AppUserEntity u = appUserRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "E-mail ou mot de passe incorrect."));

        if (!u.isEmailVerified()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Validez d'abord votre e-mail avec le code reçu.");
        }
        if (!passwordEncoder.matches(req.getPassword(), u.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "E-mail ou mot de passe incorrect.");
        }

        u.setUpdatedAt(Instant.now());
        appUserRepository.save(u);
        ensureBillingAccount(u);

        String token = jwtService.createToken(u.getId(), u.getEmail(), u.getUserType());
        return AuthDtos.TokenResponse.builder()
                .token(token)
                .user(toUserResponse(u))
                .build();
    }

    public AuthDtos.AuthUserResponse me(String emailFromJwt) {
        String email = emailFromJwt.trim().toLowerCase();
        AppUserEntity u = appUserRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Utilisateur introuvable."));
        ensureBillingAccount(u);
        return toUserResponse(u);
    }

    @Transactional
    public AuthDtos.AuthUserResponse updateProfile(String emailFromJwt, AuthDtos.UpdateProfileRequest req) {
        AppUserEntity u = appUserRepository.findByEmailIgnoreCase(emailFromJwt.trim().toLowerCase())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Utilisateur introuvable."));
        if (req.getDisplayName() != null && !req.getDisplayName().isBlank()) {
            u.setDisplayName(req.getDisplayName().trim());
        }
        if (u.getUserType() == AuthUserType.SCHOOL && req.getSchoolName() != null) {
            if (req.getSchoolName().isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le nom de l'établissement ne peut pas être vide.");
            }
            u.setSchoolName(req.getSchoolName().trim());
        }
        u.setPhone(trimOrNull(req.getPhone()));
        u.setAddressLine(trimOrNull(req.getAddressLine()));
        u.setCity(trimOrNull(req.getCity()));
        u.setPostalCode(trimOrNull(req.getPostalCode()));
        u.setCountry(trimOrNull(req.getCountry()));
        u.setWebsite(trimOrNull(req.getWebsite()));
        u.setUpdatedAt(Instant.now());
        appUserRepository.save(u);
        return toUserResponse(u);
    }

    @Transactional
    public void requestPasswordChange(String emailFromJwt) {
        AppUserEntity u = appUserRepository.findByEmailIgnoreCase(emailFromJwt.trim().toLowerCase())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Utilisateur introuvable."));
        String code = generateSixDigitCode();
        Instant exp = Instant.now().plus(authProperties.getVerificationCodeTtlMinutes(), ChronoUnit.MINUTES);
        u.setPasswordChangeCode(code);
        u.setPasswordChangeExpiresAt(exp);
        u.setUpdatedAt(Instant.now());
        appUserRepository.save(u);
        authMailService.sendPasswordChangeCode(u.getEmail(), code);
    }

    @Transactional
    public void confirmPasswordChange(String emailFromJwt, AuthDtos.PasswordChangeConfirmRequest req) {
        AppUserEntity u = appUserRepository.findByEmailIgnoreCase(emailFromJwt.trim().toLowerCase())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Utilisateur introuvable."));
        if (u.getPasswordChangeCode() == null || u.getPasswordChangeExpiresAt() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Aucune demande de changement de mot de passe en cours.");
        }
        if (Instant.now().isAfter(u.getPasswordChangeExpiresAt())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Code expiré. Relancez une demande.");
        }
        if (!req.getCode().trim().equals(u.getPasswordChangeCode())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Code incorrect.");
        }
        u.setPasswordHash(passwordEncoder.encode(req.getNewPassword()));
        u.setPasswordChangeCode(null);
        u.setPasswordChangeExpiresAt(null);
        u.setUpdatedAt(Instant.now());
        appUserRepository.save(u);
    }

    @Transactional
    public void requestEmailChange(String emailFromJwt, AuthDtos.EmailChangeStartRequest req) {
        AppUserEntity u = appUserRepository.findByEmailIgnoreCase(emailFromJwt.trim().toLowerCase())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Utilisateur introuvable."));
        String newEmail = req.getNewEmail().trim().toLowerCase();
        if (newEmail.equals(u.getEmail())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La nouvelle adresse est identique à l’actuelle.");
        }
        if (appUserRepository.existsByEmailIgnoreCase(newEmail)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cette nouvelle adresse e-mail est déjà utilisée.");
        }
        boolean phoneChannel = req.getChannel() != null && "PHONE".equalsIgnoreCase(req.getChannel().trim());
        if (phoneChannel && (u.getPhone() == null || u.getPhone().isBlank())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ajoutez un numéro de téléphone au profil pour ce mode de validation.");
        }

        String code = generateSixDigitCode();
        Instant exp = Instant.now().plus(authProperties.getVerificationCodeTtlMinutes(), ChronoUnit.MINUTES);
        u.setPendingNewEmail(newEmail);
        u.setEmailChangeOldCode(code);
        u.setEmailChangeNewCode(null);
        u.setEmailChangeExpiresAt(exp);
        u.setEmailChangeChannel(phoneChannel ? "PHONE" : "EMAIL");
        u.setUpdatedAt(Instant.now());
        appUserRepository.save(u);

        authMailService.sendEmailChangeOldCode(u.getEmail(), code, phoneChannel);
    }

    @Transactional
    public void verifyEmailChangeOld(String emailFromJwt, AuthDtos.EmailChangeVerifyCodeRequest req) {
        AppUserEntity u = appUserRepository.findByEmailIgnoreCase(emailFromJwt.trim().toLowerCase())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Utilisateur introuvable."));
        if (u.getPendingNewEmail() == null || u.getEmailChangeOldCode() == null || u.getEmailChangeExpiresAt() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Aucun changement d’e-mail en cours.");
        }
        if (Instant.now().isAfter(u.getEmailChangeExpiresAt())) {
            clearEmailChange(u);
            appUserRepository.save(u);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Code expiré. Recommencez le changement d’e-mail.");
        }
        if (!req.getCode().trim().equals(u.getEmailChangeOldCode())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Code incorrect.");
        }
        String newCode = generateSixDigitCode();
        u.setEmailChangeOldCode(null);
        u.setEmailChangeNewCode(newCode);
        u.setEmailChangeExpiresAt(Instant.now().plus(authProperties.getVerificationCodeTtlMinutes(), ChronoUnit.MINUTES));
        u.setUpdatedAt(Instant.now());
        appUserRepository.save(u);
        authMailService.sendEmailChangeNewCode(u.getPendingNewEmail(), newCode);
    }

    @Transactional
    public AuthDtos.TokenResponse verifyEmailChangeNew(String emailFromJwt, AuthDtos.EmailChangeVerifyCodeRequest req) {
        AppUserEntity u = appUserRepository.findByEmailIgnoreCase(emailFromJwt.trim().toLowerCase())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Utilisateur introuvable."));
        if (u.getPendingNewEmail() == null || u.getEmailChangeNewCode() == null || u.getEmailChangeExpiresAt() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Validez d’abord l’étape 1 (code envoyé à l’ancienne adresse).");
        }
        if (Instant.now().isAfter(u.getEmailChangeExpiresAt())) {
            clearEmailChange(u);
            appUserRepository.save(u);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Code expiré. Recommencez le changement d’e-mail.");
        }
        if (!req.getCode().trim().equals(u.getEmailChangeNewCode())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Code incorrect.");
        }
        String newEmail = u.getPendingNewEmail();
        clearEmailChange(u);
        u.setEmail(newEmail);
        u.setUpdatedAt(Instant.now());
        appUserRepository.save(u);

        String token = jwtService.createToken(u.getId(), u.getEmail(), u.getUserType());
        return AuthDtos.TokenResponse.builder()
                .token(token)
                .user(toUserResponse(u))
                .build();
    }

    private void clearEmailChange(AppUserEntity u) {
        u.setPendingNewEmail(null);
        u.setEmailChangeOldCode(null);
        u.setEmailChangeNewCode(null);
        u.setEmailChangeExpiresAt(null);
        u.setEmailChangeChannel(null);
    }

    private void ensureBillingAccount(AppUserEntity u) {
        if (u.getBillingAccountId() == null || u.getBillingAccountId().isBlank()) {
            u.setBillingAccountId("app-" + u.getId());
        }
        billingStore.getOrCreateAccount(u.getBillingAccountId());
        u.setUpdatedAt(Instant.now());
        appUserRepository.save(u);
    }

    private static AuthDtos.AuthUserResponse toUserResponse(AppUserEntity u) {
        return AuthDtos.AuthUserResponse.builder()
                .id(u.getId())
                .email(u.getEmail())
                .userType(u.getUserType())
                .displayName(u.getDisplayName())
                .schoolName(u.getSchoolName())
                .phone(u.getPhone())
                .addressLine(u.getAddressLine())
                .city(u.getCity())
                .postalCode(u.getPostalCode())
                .country(u.getCountry())
                .website(u.getWebsite())
                .emailVerified(u.isEmailVerified())
                .billingAccountId(u.getBillingAccountId())
                .build();
    }

    private static String trimOrNull(String s) {
        if (s == null) {
            return null;
        }
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private static String maskEmail(String email) {
        int at = email.indexOf('@');
        if (at <= 1) {
            return "***" + email.substring(at);
        }
        return email.charAt(0) + "***" + email.substring(at);
    }

    private String generateSixDigitCode() {
        int n = 100_000 + random.nextInt(900_000);
        return String.valueOf(n);
    }
}
