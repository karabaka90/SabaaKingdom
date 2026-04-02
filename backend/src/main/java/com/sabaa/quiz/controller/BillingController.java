package com.sabaa.quiz.controller;

import com.sabaa.quiz.billing.BillingModels;
import com.sabaa.quiz.dto.BillingDtos;
import com.sabaa.quiz.service.BillingService;
import com.sabaa.quiz.service.StripeBillingService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/billing")
public class BillingController {

    private final BillingService billingService;
    private final StripeBillingService stripeBillingService;

    public BillingController(BillingService billingService, StripeBillingService stripeBillingService) {
        this.billingService = billingService;
        this.stripeBillingService = stripeBillingService;
    }

    @GetMapping("/me")
    public BillingDtos.BillingMeResponse me(@RequestParam String accountId) {
        return billingService.me(accountId);
    }

    @PostMapping("/login")
    public BillingDtos.BillingMeResponse login(@Valid @RequestBody BillingDtos.BillingLoginRequest request) {
        return billingService.login(request.getAccountId(), request.getPassword());
    }

    @GetMapping("/config")
    public BillingDtos.BillingConfigResponse config() {
        var missing = stripeBillingService.missingConfigKeys();
        return BillingDtos.BillingConfigResponse.builder()
                .stripeReady(missing.isEmpty())
                .missingKeys(missing)
                .billingMode(billingService.getMonetizationMode().name())
                .paymentFlowEnabled(billingService.isPaymentFlowEnabled())
                .build();
    }

    @PostMapping("/checkout/subscription")
    public BillingDtos.CreateCheckoutResponse subscriptionCheckout(@Valid @RequestBody BillingDtos.CreateCheckoutRequest request) {
        if (!billingService.isPaymentFlowEnabled()) {
            throw new IllegalArgumentException("Le mode illimite gratuit est actif: paiement desactive.");
        }
        BillingModels.PlanTier plan = "TEAM".equalsIgnoreCase(request.getPlanCode())
                ? BillingModels.PlanTier.TEAM
                : BillingModels.PlanTier.PRO;
        String url = stripeBillingService.createSubscriptionCheckoutTagged(
                request.getAccountId(),
                plan,
                request.getSuccessUrl(),
                request.getCancelUrl()
        );
        return BillingDtos.CreateCheckoutResponse.builder().url(url).build();
    }

    @PostMapping("/checkout/credits")
    public BillingDtos.CreateCheckoutResponse creditsCheckout(@Valid @RequestBody BillingDtos.CreateCreditPackRequest request) {
        if (!billingService.isPaymentFlowEnabled()) {
            throw new IllegalArgumentException("Le mode illimite gratuit est actif: paiement desactive.");
        }
        String url = stripeBillingService.createCreditPackCheckoutWithMetadata(
                request.getAccountId(),
                request.getPackCode(),
                request.getSuccessUrl(),
                request.getCancelUrl()
        );
        return BillingDtos.CreateCheckoutResponse.builder().url(url).build();
    }

    @PostMapping("/webhook")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void webhook(
            @RequestHeader(name = "Stripe-Signature", required = false) String signature,
            @RequestBody String payload
    ) {
        stripeBillingService.handleWebhook(payload, signature);
    }
}
