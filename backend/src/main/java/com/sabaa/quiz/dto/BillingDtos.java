package com.sabaa.quiz.dto;

import com.sabaa.quiz.billing.BillingModels;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

public final class BillingDtos {

    private BillingDtos() {
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BillingMeResponse {
        private String accountId;
        private BillingModels.PlanTier plan;
        private int aiCredits;
        /** Dernier pack crédits (S / M / L), défaut S. */
        private String creditPackTier;
        private int todaySessions;
        private int todayAiSessions;
        private boolean openAiAllowed;
    }

    @Data
    public static class CreateCheckoutRequest {
        @NotBlank
        private String accountId;
        private String planCode;
        private String successUrl;
        private String cancelUrl;
    }

    @Data
    public static class CreateCreditPackRequest {
        @NotBlank
        private String accountId;
        @NotBlank
        private String packCode;
        private String successUrl;
        private String cancelUrl;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreateCheckoutResponse {
        private String url;
    }

    @Data
    public static class BillingLoginRequest {
        @NotBlank
        private String accountId;
        @NotBlank
        private String password;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BillingConfigResponse {
        private boolean stripeReady;
        private java.util.List<String> missingKeys;
        private String billingMode;
        private boolean paymentFlowEnabled;
    }
}
