package com.sabaa.quiz.service;

import com.sabaa.quiz.billing.BillingModels;
import com.sabaa.quiz.dto.BillingDtos;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDate;

@Service
public class BillingService {

    private final BillingStore billingStore;
    private final int freeMaxSessionsPerDay;
    private final boolean freeOpenAiEnabled;
    private final int openAiCreditsPerSession;

    public BillingService(
            BillingStore billingStore,
            @Value("${app.billing.free-max-sessions-per-day:3}") int freeMaxSessionsPerDay,
            @Value("${app.billing.free-openai-enabled:false}") boolean freeOpenAiEnabled,
            @Value("${app.billing.openai-credits-per-session:1}") int openAiCreditsPerSession
    ) {
        this.billingStore = billingStore;
        this.freeMaxSessionsPerDay = Math.max(1, freeMaxSessionsPerDay);
        this.freeOpenAiEnabled = freeOpenAiEnabled;
        this.openAiCreditsPerSession = Math.max(1, openAiCreditsPerSession);
    }

    public BillingDtos.BillingMeResponse me(String accountId) {
        String normalized = normalizeAccountId(accountId);
        BillingModels.AccountState account = billingStore.getOrCreateAccount(normalized);
        BillingModels.UsageDayState usage = billingStore.getOrCreateUsage(normalized, LocalDate.now());
        boolean openAiAllowed = canUseOpenAi(account);
        return BillingDtos.BillingMeResponse.builder()
                .accountId(normalized)
                .plan(account.getPlan())
                .aiCredits(account.getAiCredits())
                .todaySessions(usage.getSessionsCreated())
                .todayAiSessions(usage.getAiSessionsUsed())
                .openAiAllowed(openAiAllowed)
                .build();
    }

    public void assertSessionAllowed(String accountId, boolean useOpenAi) {
        String normalized = normalizeAccountId(accountId);
        BillingModels.AccountState account = billingStore.getOrCreateAccount(normalized);
        BillingModels.UsageDayState usage = billingStore.getOrCreateUsage(normalized, LocalDate.now());

        if (account.getPlan() == BillingModels.PlanTier.FREE && usage.getSessionsCreated() >= freeMaxSessionsPerDay) {
            throw new IllegalArgumentException("Limite gratuite atteinte aujourd'hui. Passe en Pro ou reviens demain.");
        }
        if (useOpenAi && !canUseOpenAi(account)) {
            throw new IllegalArgumentException("Mode OpenAI indisponible pour ce compte (credits insuffisants ou plan Free).");
        }
    }

    public void consumeForSession(String accountId, boolean useOpenAi) {
        String normalized = normalizeAccountId(accountId);
        BillingModels.AccountState account = billingStore.getOrCreateAccount(normalized);
        BillingModels.UsageDayState usage = billingStore.getOrCreateUsage(normalized, LocalDate.now());

        usage.setSessionsCreated(usage.getSessionsCreated() + 1);
        if (useOpenAi) {
            usage.setAiSessionsUsed(usage.getAiSessionsUsed() + 1);
            int left = Math.max(0, account.getAiCredits() - openAiCreditsPerSession);
            account.setAiCredits(left);
        }
        billingStore.saveUsage(usage);
        billingStore.saveAccount(account);
    }

    public void grantCredits(String accountId, int credits) {
        if (credits <= 0) {
            return;
        }
        String normalized = normalizeAccountId(accountId);
        BillingModels.AccountState account = billingStore.getOrCreateAccount(normalized);
        account.setAiCredits(account.getAiCredits() + credits);
        billingStore.saveAccount(account);
    }

    public void setPlan(String accountId, BillingModels.PlanTier plan) {
        String normalized = normalizeAccountId(accountId);
        BillingModels.AccountState account = billingStore.getOrCreateAccount(normalized);
        account.setPlan(plan == null ? BillingModels.PlanTier.FREE : plan);
        billingStore.saveAccount(account);
    }

    public String normalizeAccountId(String accountId) {
        if (accountId == null || accountId.isBlank()) {
            throw new IllegalArgumentException("accountId est obligatoire");
        }
        return accountId.trim().toLowerCase();
    }

    private boolean canUseOpenAi(BillingModels.AccountState account) {
        if (account.getPlan() == BillingModels.PlanTier.FREE && !freeOpenAiEnabled) {
            return false;
        }
        return account.getAiCredits() >= openAiCreditsPerSession;
    }
}
