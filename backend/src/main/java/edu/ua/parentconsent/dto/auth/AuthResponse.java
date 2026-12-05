package edu.ua.parentconsent.dto.auth;

public record AuthResponse(
        String accessToken,
        String tokenType,
        long expiresInMs,
        String dashboardPath,
        UserSummaryDto user
) {
}
