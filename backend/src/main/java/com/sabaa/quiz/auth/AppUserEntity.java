package com.sabaa.quiz.auth;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(
        name = "app_users",
        indexes = @Index(name = "idx_app_users_email", columnList = "email", unique = true)
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AppUserEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 320, unique = true)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 200)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "user_type", nullable = false, length = 32)
    private AuthUserType userType;

    /** Prénom ou nom affiché (utilisateur simple) ; contact pour une école. */
    @Column(name = "display_name", nullable = false, length = 160)
    private String displayName;

    /** Renseigné si userType = SCHOOL */
    @Column(name = "school_name", length = 200)
    private String schoolName;

    /** Téléphone (E.164 ou format libre court). */
    @Column(name = "phone", length = 32)
    private String phone;

    /** Adresse postale (ligne unique). */
    @Column(name = "address_line", length = 255)
    private String addressLine;

    @Column(name = "city", length = 120)
    private String city;

    @Column(name = "postal_code", length = 32)
    private String postalCode;

    @Column(name = "country", length = 80)
    private String country;

    /** Site web de l’établissement (SCHOOL) ou page perso (optionnel). */
    @Column(name = "website", length = 320)
    private String website;

    @Column(name = "email_verified", nullable = false)
    private boolean emailVerified;

    @Column(name = "verification_code", length = 16)
    private String verificationCode;

    @Column(name = "verification_expires_at")
    private Instant verificationExpiresAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    /** Identifiant facturation (ex. app-42) — crédits / packs Stripe. */
    @Column(name = "billing_account_id", length = 64)
    private String billingAccountId;

    @Column(name = "password_change_code", length = 16)
    private String passwordChangeCode;

    @Column(name = "password_change_expires_at")
    private Instant passwordChangeExpiresAt;

    /** Changement d’e-mail — étape 1. */
    @Column(name = "pending_new_email", length = 320)
    private String pendingNewEmail;

    @Column(name = "email_change_old_code", length = 16)
    private String emailChangeOldCode;

    @Column(name = "email_change_new_code", length = 16)
    private String emailChangeNewCode;

    @Column(name = "email_change_expires_at")
    private Instant emailChangeExpiresAt;

    /** EMAIL = code envoyé à l’e-mail actuel ; PHONE = même code (affichage SMS à intégrer : pour l’instant notification par e-mail). */
    @Column(name = "email_change_channel", length = 16)
    private String emailChangeChannel;
}
