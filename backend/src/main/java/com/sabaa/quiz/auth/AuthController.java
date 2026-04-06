package com.sabaa.quiz.auth;

import com.sabaa.quiz.auth.dto.AuthDtos;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthDtos.RegisterStartResponse register(@Valid @RequestBody AuthDtos.RegisterStartRequest request) {
        return authService.registerStart(request);
    }

    @PostMapping("/verify")
    public AuthDtos.TokenResponse verify(@Valid @RequestBody AuthDtos.VerifyRequest request) {
        return authService.verifyEmail(request);
    }

    @PostMapping("/login")
    public AuthDtos.TokenResponse login(@Valid @RequestBody AuthDtos.LoginRequest request) {
        return authService.login(request);
    }

    @GetMapping("/me")
    public AuthDtos.AuthUserResponse me(Authentication authentication) {
        requireAuth(authentication);
        return authService.me(authentication.getName());
    }

    @PatchMapping("/profile")
    public AuthDtos.AuthUserResponse updateProfile(
            Authentication authentication,
            @Valid @RequestBody AuthDtos.UpdateProfileRequest request
    ) {
        requireAuth(authentication);
        return authService.updateProfile(authentication.getName(), request);
    }

    @PostMapping("/password-change/request")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void requestPasswordChange(Authentication authentication) {
        requireAuth(authentication);
        authService.requestPasswordChange(authentication.getName());
    }

    @PostMapping("/password-change/confirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void confirmPasswordChange(
            Authentication authentication,
            @Valid @RequestBody AuthDtos.PasswordChangeConfirmRequest request
    ) {
        requireAuth(authentication);
        authService.confirmPasswordChange(authentication.getName(), request);
    }

    @PostMapping("/email-change/start")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void startEmailChange(
            Authentication authentication,
            @Valid @RequestBody AuthDtos.EmailChangeStartRequest request
    ) {
        requireAuth(authentication);
        authService.requestEmailChange(authentication.getName(), request);
    }

    @PostMapping("/email-change/verify-old")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void verifyEmailChangeOld(
            Authentication authentication,
            @Valid @RequestBody AuthDtos.EmailChangeVerifyCodeRequest request
    ) {
        requireAuth(authentication);
        authService.verifyEmailChangeOld(authentication.getName(), request);
    }

    @PostMapping("/email-change/verify-new")
    public AuthDtos.TokenResponse verifyEmailChangeNew(
            Authentication authentication,
            @Valid @RequestBody AuthDtos.EmailChangeVerifyCodeRequest request
    ) {
        requireAuth(authentication);
        return authService.verifyEmailChangeNew(authentication.getName(), request);
    }

    private static void requireAuth(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Connexion requise.");
        }
    }
}
