package com.sabaa.quiz.billing;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

public final class BillingModels {

    private BillingModels() {
    }

    public enum PlanTier {
        FREE,
        PRO,
        TEAM
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AccountState {
        private String accountId;
        private String email;
        private String password;
        private PlanTier plan;
        private int aiCredits;
        /** Dernier pack crédits acheté (S / M / L) ; défaut S si jamais d’achat. */
        @Builder.Default
        private String creditPackTier = "S";
        private Instant createdAt;
        private Instant updatedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UsageDayState {
        private String accountId;
        private String day;
        private int sessionsCreated;
        private int aiSessionsUsed;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PaymentEventState {
        private String stripeEventId;
        private String accountId;
        private String type;
        private int amountCents;
        private Instant createdAt;
    }
}
