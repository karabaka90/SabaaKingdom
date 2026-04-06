package com.sabaa.quiz.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sabaa.quiz.billing.BillingModels;
import com.stripe.Stripe;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.exception.StripeException;
import com.stripe.model.Event;
import com.stripe.model.StripeObject;
import com.stripe.model.checkout.Session;
import com.stripe.net.Webhook;
import com.stripe.param.checkout.SessionCreateParams;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class StripeBillingService {

    private final BillingStore billingStore;
    private final BillingService billingService;
    private final String webhookSecret;
    private final String appBaseUrl;
    private final String priceProMonthly;
    private final String priceTeamMonthly;
    private final Map<String, String> creditPackPriceByCode = new HashMap<>();
    private final String stripeSecretKey;
    private final ObjectMapper objectMapper;

    public StripeBillingService(
            BillingStore billingStore,
            BillingService billingService,
            ObjectMapper objectMapper,
            @Value("${app.stripe.secret-key:}") String stripeSecretKey,
            @Value("${app.stripe.webhook-secret:}") String webhookSecret,
            @Value("${app.stripe.app-base-url:http://localhost:5179}") String appBaseUrl,
            @Value("${app.stripe.price-pro-monthly:}") String priceProMonthly,
            @Value("${app.stripe.price-team-monthly:}") String priceTeamMonthly,
            @Value("${app.stripe.price-credits-s:}") String priceCreditsS,
            @Value("${app.stripe.price-credits-m:}") String priceCreditsM,
            @Value("${app.stripe.price-credits-l:}") String priceCreditsL
    ) {
        this.billingStore = billingStore;
        this.billingService = billingService;
        this.objectMapper = objectMapper;
        this.stripeSecretKey = stripeSecretKey == null ? "" : stripeSecretKey.trim();
        this.webhookSecret = webhookSecret == null ? "" : webhookSecret.trim();
        this.appBaseUrl = appBaseUrl == null ? "http://localhost:5179" : appBaseUrl.trim();
        this.priceProMonthly = priceProMonthly == null ? "" : priceProMonthly.trim();
        this.priceTeamMonthly = priceTeamMonthly == null ? "" : priceTeamMonthly.trim();
        this.creditPackPriceByCode.put("S", priceCreditsS == null ? "" : priceCreditsS.trim());
        this.creditPackPriceByCode.put("M", priceCreditsM == null ? "" : priceCreditsM.trim());
        this.creditPackPriceByCode.put("L", priceCreditsL == null ? "" : priceCreditsL.trim());
        if (!this.stripeSecretKey.isBlank()) {
            Stripe.apiKey = this.stripeSecretKey;
        }
    }

    public List<String> missingConfigKeys() {
        java.util.ArrayList<String> missing = new java.util.ArrayList<>();
        if (stripeSecretKey.isBlank()) missing.add("STRIPE_SECRET_KEY");
        if (webhookSecret.isBlank()) missing.add("STRIPE_WEBHOOK_SECRET");
        if (priceProMonthly.isBlank()) missing.add("STRIPE_PRICE_PRO_MONTHLY");
        if (priceTeamMonthly.isBlank()) missing.add("STRIPE_PRICE_TEAM_MONTHLY");
        if (creditPackPriceByCode.getOrDefault("S", "").isBlank()) missing.add("STRIPE_PRICE_CREDITS_S");
        if (creditPackPriceByCode.getOrDefault("M", "").isBlank()) missing.add("STRIPE_PRICE_CREDITS_M");
        if (creditPackPriceByCode.getOrDefault("L", "").isBlank()) missing.add("STRIPE_PRICE_CREDITS_L");
        return missing;
    }

    public String createSubscriptionCheckout(String accountId, BillingModels.PlanTier plan, String successUrl, String cancelUrl) {
        String priceId = switch (plan) {
            case PRO -> priceProMonthly;
            case TEAM -> priceTeamMonthly;
            default -> throw new IllegalArgumentException("Plan invalide pour abonnement");
        };
        if (priceId == null || priceId.isBlank()) {
            throw new IllegalArgumentException("Stripe price id manquant pour " + plan);
        }
        return createCheckoutUrl(accountId, priceId, "subscription", successUrl, cancelUrl);
    }

    public String createCreditPackCheckout(String accountId, String packCode, String successUrl, String cancelUrl) {
        String code = packCode == null ? "" : packCode.trim().toUpperCase();
        String priceId = creditPackPriceByCode.getOrDefault(code, "");
        if (priceId.isBlank()) {
            throw new IllegalArgumentException("Pack credits invalide ou non configure");
        }
        return createCheckoutUrl(accountId, priceId, "payment", successUrl, cancelUrl);
    }

    public void handleWebhook(String payload, String signatureHeader) {
        if (webhookSecret.isBlank()) {
            throw new IllegalArgumentException("Webhook Stripe non configure");
        }
        Event event;
        try {
            event = Webhook.constructEvent(payload, signatureHeader, webhookSecret);
        } catch (SignatureVerificationException e) {
            throw new IllegalArgumentException("Signature webhook Stripe invalide");
        }

        if ("checkout.session.completed".equals(event.getType())) {
            handleCheckoutSessionCompleted(event, payload);
        }
    }

    private void handleCheckoutSessionCompleted(Event event, String payload) {
        StripeObject stripeObject = event.getDataObjectDeserializer().getObject().orElse(null);
        if (stripeObject instanceof Session session) {
            String accountId = session.getMetadata() == null ? null : session.getMetadata().get("accountId");
            String kind = session.getMetadata() == null ? "" : session.getMetadata().getOrDefault("kind", "");
            String packCode = session.getMetadata() == null ? "" : session.getMetadata().getOrDefault("packCode", "");
            String plan = session.getMetadata() == null ? "" : session.getMetadata().getOrDefault("plan", "");
            processCheckoutMetadata(event.getId(), accountId, kind, packCode, plan);
            return;
        }
        // Fallback parser to support future Stripe API versions.
        try {
            JsonNode root = objectMapper.readTree(payload);
            JsonNode metadata = root.path("data").path("object").path("metadata");
            String accountId = metadata.path("accountId").asText("");
            String kind = metadata.path("kind").asText("");
            String packCode = metadata.path("packCode").asText("");
            String plan = metadata.path("plan").asText("");
            processCheckoutMetadata(event.getId(), accountId, kind, packCode, plan);
        } catch (Exception ignored) {
        }
    }

    private void processCheckoutMetadata(String eventId, String accountId, String kind, String packCode, String plan) {
        if (accountId == null || accountId.isBlank()) {
            return;
        }
        String normalized = billingService.normalizeAccountId(accountId);
        if (!billingStore.markStripeEventProcessed(eventId, normalized, "checkout.session.completed", 0)) {
            return;
        }
        if ("credit_pack".equals(kind)) {
            billingService.grantCredits(normalized, creditsForPack(packCode));
            billingService.setCreditPackTier(normalized, packCode);
            return;
        }
        if ("subscription".equals(kind)) {
            BillingModels.PlanTier tier = "TEAM".equalsIgnoreCase(plan)
                    ? BillingModels.PlanTier.TEAM
                    : BillingModels.PlanTier.PRO;
            billingService.setPlan(normalized, tier);
        }
    }

    private String createCheckoutUrl(String accountId, String priceId, String mode, String successUrl, String cancelUrl) {
        String normalized = billingService.normalizeAccountId(accountId);
        String okUrl = (successUrl == null || successUrl.isBlank())
                ? appBaseUrl + "/dashboard?checkout=success"
                : successUrl;
        String koUrl = (cancelUrl == null || cancelUrl.isBlank())
                ? appBaseUrl + "/dashboard?checkout=cancel"
                : cancelUrl;
        SessionCreateParams params = SessionCreateParams.builder()
                .setMode("subscription".equals(mode)
                        ? SessionCreateParams.Mode.SUBSCRIPTION
                        : SessionCreateParams.Mode.PAYMENT)
                .setSuccessUrl(okUrl)
                .setCancelUrl(koUrl)
                .addLineItem(
                        SessionCreateParams.LineItem.builder()
                                .setPrice(priceId)
                                .setQuantity(1L)
                                .build()
                )
                .putMetadata("accountId", normalized)
                .build();
        try {
            Session created = Session.create(params);
            return created.getUrl();
        } catch (StripeException e) {
            throw new IllegalArgumentException("Impossible de creer la session Stripe: " + e.getMessage());
        }
    }

    public String createSubscriptionCheckoutWithMetadata(String accountId, BillingModels.PlanTier plan, String successUrl, String cancelUrl) {
        String url = createSubscriptionCheckout(accountId, plan, successUrl, cancelUrl);
        return url;
    }

    public String createCreditPackCheckoutWithMetadata(String accountId, String packCode, String successUrl, String cancelUrl) {
        String normalized = billingService.normalizeAccountId(accountId);
        String code = packCode == null ? "" : packCode.trim().toUpperCase();
        String priceId = creditPackPriceByCode.getOrDefault(code, "");
        if (priceId.isBlank()) {
            throw new IllegalArgumentException("Pack credits invalide ou non configure");
        }
        String okUrl = (successUrl == null || successUrl.isBlank())
                ? appBaseUrl + "/dashboard?checkout=success"
                : successUrl;
        String koUrl = (cancelUrl == null || cancelUrl.isBlank())
                ? appBaseUrl + "/dashboard?checkout=cancel"
                : cancelUrl;
        SessionCreateParams params = SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.PAYMENT)
                .setSuccessUrl(okUrl)
                .setCancelUrl(koUrl)
                .addLineItem(
                        SessionCreateParams.LineItem.builder()
                                .setPrice(priceId)
                                .setQuantity(1L)
                                .build()
                )
                .putMetadata("accountId", normalized)
                .putMetadata("kind", "credit_pack")
                .putMetadata("packCode", code)
                .build();
        try {
            Session created = Session.create(params);
            return created.getUrl();
        } catch (StripeException e) {
            throw new IllegalArgumentException("Impossible de creer la session Stripe: " + e.getMessage());
        }
    }

    public String createSubscriptionCheckoutTagged(String accountId, BillingModels.PlanTier plan, String successUrl, String cancelUrl) {
        String normalized = billingService.normalizeAccountId(accountId);
        String priceId = switch (plan) {
            case PRO -> priceProMonthly;
            case TEAM -> priceTeamMonthly;
            default -> throw new IllegalArgumentException("Plan invalide pour abonnement");
        };
        if (priceId == null || priceId.isBlank()) {
            throw new IllegalArgumentException("Stripe price id manquant pour " + plan);
        }
        String okUrl = (successUrl == null || successUrl.isBlank())
                ? appBaseUrl + "/dashboard?checkout=success"
                : successUrl;
        String koUrl = (cancelUrl == null || cancelUrl.isBlank())
                ? appBaseUrl + "/dashboard?checkout=cancel"
                : cancelUrl;
        SessionCreateParams params = SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.SUBSCRIPTION)
                .setSuccessUrl(okUrl)
                .setCancelUrl(koUrl)
                .addLineItem(
                        SessionCreateParams.LineItem.builder()
                                .setPrice(priceId)
                                .setQuantity(1L)
                                .build()
                )
                .putMetadata("accountId", normalized)
                .putMetadata("kind", "subscription")
                .putMetadata("plan", plan.name())
                .build();
        try {
            Session created = Session.create(params);
            return created.getUrl();
        } catch (StripeException e) {
            throw new IllegalArgumentException("Impossible de creer la session Stripe: " + e.getMessage());
        }
    }

    private int creditsForPack(String code) {
        return switch (code == null ? "" : code.toUpperCase()) {
            case "L" -> 5000;
            case "M" -> 2000;
            default -> 500;
        };
    }
}
