package edu.ua.parentconsent.exception;

import java.time.Instant;
import java.util.Map;

/**
 * Standardized JSON error payload returned by the backend API.
 */
public record ApiErrorResponse(
        Instant timestamp,
        int status,
        String error,
        String message,
        Map<String, String> fieldErrors
) {
}
