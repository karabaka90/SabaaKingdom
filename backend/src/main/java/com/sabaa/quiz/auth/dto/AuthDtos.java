package com.sabaa.quiz.auth.dto;

import com.sabaa.quiz.auth.AuthUserType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

public final class AuthDtos {

    private AuthDtos() {
    }

    @Data
    public static class RegisterStartRequest {
        @NotNull
        private AuthUserType userType;

        @NotBlank
        @Email
        @Size(max = 320)
        private String email;

        @NotBlank
        /** BCrypt accepte au plus 72 octets ; on borne à 72 caractères pour éviter une erreur serveur 500. */
        @Size(min = 8, max = 72)
        private String password;

        /** Prénom / nom affiché (obligatoire pour les deux types, court). */
        @NotBlank
        @Size(max = 160)
        private String displayName;

        /** Obligatoire si userType = SCHOOL */
        @Size(max = 200)
        private String schoolName;

        @Size(max = 32)
        private String phone;

        @Size(max = 255)
        private String addressLine;

        @Size(max = 120)
        private String city;

        @Size(max = 32)
        private String postalCode;

        @Size(max = 80)
        private String country;

        @Size(max = 320)
        private String website;
    }

    @Data
    public static class VerifyRequest {
        @NotBlank
        @Email
        private String email;

        @NotBlank
        @Size(min = 4, max = 16)
        private String code;
    }

    @Data
    public static class LoginRequest {
        @NotBlank
        @Email
        private String email;

        @NotBlank
        @Size(max = 72)
        private String password;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AuthUserResponse {
        private Long id;
        private String email;
        private AuthUserType userType;
        private String displayName;
        private String schoolName;
        private String phone;
        private String addressLine;
        private String city;
        private String postalCode;
        private String country;
        private String website;
        private boolean emailVerified;
        /** Compte facturation (pack S/M/L, crédits) — ex. app-12 */
        private String billingAccountId;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TokenResponse {
        private String token;
        private AuthUserResponse user;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RegisterStartResponse {
        private String message;
        private String email;
    }

    @Data
    public static class UpdateProfileRequest {
        @Size(max = 160)
        private String displayName;
        @Size(max = 200)
        private String schoolName;
        @Size(max = 32)
        private String phone;
        @Size(max = 255)
        private String addressLine;
        @Size(max = 120)
        private String city;
        @Size(max = 32)
        private String postalCode;
        @Size(max = 80)
        private String country;
        @Size(max = 320)
        private String website;
    }

    @Data
    public static class PasswordChangeConfirmRequest {
        @NotBlank
        @Size(min = 4, max = 16)
        private String code;

        @NotBlank
        @Size(min = 8, max = 72)
        private String newPassword;
    }

    @Data
    public static class EmailChangeStartRequest {
        @NotBlank
        @Email
        @Size(max = 320)
        private String newEmail;

        /** EMAIL (défaut) ou PHONE — sans service SMS, le code est aussi envoyé / indiqué par e-mail. */
        private String channel;
    }

    @Data
    public static class EmailChangeVerifyCodeRequest {
        @NotBlank
        @Size(min = 4, max = 16)
        private String code;
    }
}
