package edu.ua.parentconsent.controller;

import edu.ua.parentconsent.dto.auth.AuthResponse;
import edu.ua.parentconsent.dto.auth.ForgotPasswordRequest;
import edu.ua.parentconsent.dto.auth.LoginRequest;
import edu.ua.parentconsent.dto.auth.MessageResponse;
import edu.ua.parentconsent.dto.auth.ResendOtpRequest;
import edu.ua.parentconsent.dto.auth.ResetPasswordRequest;
import edu.ua.parentconsent.dto.auth.StudentRegisterRequest;
import edu.ua.parentconsent.dto.auth.UserSummaryDto;
import edu.ua.parentconsent.dto.auth.VerifyOtpRequest;
import edu.ua.parentconsent.security.CustomUserPrincipal;
import edu.ua.parentconsent.service.AuthService;
import edu.ua.parentconsent.util.ClientIpUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Shared authentication, student registration, email OTP verification,
 * and password reset endpoints.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register/student")
    public ResponseEntity<MessageResponse> registerStudent(
            @Valid @RequestBody StudentRegisterRequest request,
            HttpServletRequest httpRequest
    ) {
        MessageResponse response = authService.registerStudent(request, ClientIpUtil.extractClientIp(httpRequest));
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/verify-email")
    public ResponseEntity<MessageResponse> verifyEmail(
            @Valid @RequestBody VerifyOtpRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(authService.verifyEmail(request, ClientIpUtil.extractClientIp(httpRequest)));
    }

    @PostMapping("/resend-otp")
    public ResponseEntity<MessageResponse> resendOtp(
            @Valid @RequestBody ResendOtpRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(authService.resendOtp(request, ClientIpUtil.extractClientIp(httpRequest)));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(authService.login(request, ClientIpUtil.extractClientIp(httpRequest)));
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<MessageResponse> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(authService.forgotPassword(request, ClientIpUtil.extractClientIp(httpRequest)));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<MessageResponse> resetPassword(
            @Valid @RequestBody ResetPasswordRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(authService.resetPassword(request, ClientIpUtil.extractClientIp(httpRequest)));
    }

    @PostMapping("/logout")
    public ResponseEntity<MessageResponse> logout(
            @AuthenticationPrincipal CustomUserPrincipal principal,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(authService.logout(principal, ClientIpUtil.extractClientIp(httpRequest)));
    }

    @GetMapping("/me")
    public ResponseEntity<UserSummaryDto> currentUser(@AuthenticationPrincipal CustomUserPrincipal principal) {
        return ResponseEntity.ok(authService.getCurrentUser(principal));
    }
}
