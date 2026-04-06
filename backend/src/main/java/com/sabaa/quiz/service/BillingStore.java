package com.sabaa.quiz.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sabaa.quiz.billing.BillingModels;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class BillingStore {

    private static class BillingSnapshot {
        public Map<String, BillingModels.AccountState> accounts = new HashMap<>();
        public Map<String, BillingModels.UsageDayState> usageByDay = new HashMap<>();
        public Map<String, BillingModels.PaymentEventState> paymentEvents = new HashMap<>();
        public String monetizationMode = "UNLIMITED_FREE";
    }

    private final ObjectMapper objectMapper;
    private final Path dataPath;
    private final Map<String, BillingModels.AccountState> accounts = new ConcurrentHashMap<>();
    private final Map<String, BillingModels.UsageDayState> usageByDay = new ConcurrentHashMap<>();
    private final Map<String, BillingModels.PaymentEventState> paymentEvents = new ConcurrentHashMap<>();
    private String monetizationMode = "UNLIMITED_FREE";

    public BillingStore(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.dataPath = Paths.get(System.getProperty("user.home"), ".sabaa-billing.json");
        load();
    }

    public synchronized BillingModels.AccountState getOrCreateAccount(String accountId) {
        BillingModels.AccountState existing = accounts.get(accountId);
        if (existing != null) {
            if (existing.getCreditPackTier() == null || existing.getCreditPackTier().isBlank()) {
                existing.setCreditPackTier("S");
                save();
            }
            return existing;
        }
        Instant now = Instant.now();
        BillingModels.AccountState created = BillingModels.AccountState.builder()
                .accountId(accountId)
                .plan(BillingModels.PlanTier.FREE)
                .aiCredits(0)
                .creditPackTier("S")
                .createdAt(now)
                .updatedAt(now)
                .build();
        accounts.put(accountId, created);
        save();
        return created;
    }

    public synchronized BillingModels.AccountState findAccount(String accountId) {
        if (accountId == null || accountId.isBlank()) {
            return null;
        }
        return accounts.get(accountId);
    }

    public synchronized void saveAccount(BillingModels.AccountState account) {
        account.setUpdatedAt(Instant.now());
        accounts.put(account.getAccountId(), account);
        save();
    }

    public synchronized BillingModels.UsageDayState getOrCreateUsage(String accountId, LocalDate day) {
        String key = usageKey(accountId, day);
        BillingModels.UsageDayState state = usageByDay.get(key);
        if (state != null) {
            return state;
        }
        state = BillingModels.UsageDayState.builder()
                .accountId(accountId)
                .day(day.toString())
                .sessionsCreated(0)
                .aiSessionsUsed(0)
                .build();
        usageByDay.put(key, state);
        save();
        return state;
    }

    public synchronized void saveUsage(BillingModels.UsageDayState usage) {
        usageByDay.put(usageKey(usage.getAccountId(), LocalDate.parse(usage.getDay())), usage);
        save();
    }

    public synchronized boolean markStripeEventProcessed(String eventId, String accountId, String type, int amountCents) {
        if (eventId == null || eventId.isBlank()) {
            return false;
        }
        if (paymentEvents.containsKey(eventId)) {
            return false;
        }
        paymentEvents.put(eventId, BillingModels.PaymentEventState.builder()
                .stripeEventId(eventId)
                .accountId(accountId)
                .type(type)
                .amountCents(amountCents)
                .createdAt(Instant.now())
                .build());
        save();
        return true;
    }

    public synchronized String getMonetizationMode() {
        return monetizationMode == null || monetizationMode.isBlank() ? "UNLIMITED_FREE" : monetizationMode;
    }

    public synchronized void setMonetizationMode(String mode) {
        if (mode == null || mode.isBlank()) {
            return;
        }
        monetizationMode = mode;
        save();
    }

    private String usageKey(String accountId, LocalDate day) {
        return accountId + "::" + day;
    }

    private void load() {
        if (!Files.exists(dataPath)) {
            return;
        }
        try {
            BillingSnapshot snapshot = objectMapper.readValue(dataPath.toFile(), new TypeReference<>() {});
            if (snapshot.accounts != null) {
                accounts.putAll(snapshot.accounts);
            }
            if (snapshot.usageByDay != null) {
                usageByDay.putAll(snapshot.usageByDay);
            }
            if (snapshot.paymentEvents != null) {
                paymentEvents.putAll(snapshot.paymentEvents);
            }
            monetizationMode = snapshot.monetizationMode == null ? "UNLIMITED_FREE" : snapshot.monetizationMode;
        } catch (IOException ignored) {
        }
    }

    private synchronized void save() {
        BillingSnapshot snapshot = new BillingSnapshot();
        snapshot.accounts.putAll(accounts);
        snapshot.usageByDay.putAll(usageByDay);
        snapshot.paymentEvents.putAll(paymentEvents);
        snapshot.monetizationMode = monetizationMode;
        try {
            objectMapper.writeValue(dataPath.toFile(), snapshot);
        } catch (IOException ignored) {
        }
    }
}
