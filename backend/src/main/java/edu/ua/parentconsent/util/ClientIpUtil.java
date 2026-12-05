package edu.ua.parentconsent.util;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Extracts client IP addresses consistently for audit logging and rate limiting.
 */
public final class ClientIpUtil {

    private ClientIpUtil() {
    }

    public static String extractClientIp(HttpServletRequest request) {
        if (request == null) {
            return "unknown";
        }
        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (forwardedFor != null && !forwardedFor.isBlank()) {
            return forwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr() != null ? request.getRemoteAddr() : "unknown";
    }
}
