package edu.ua.parentconsent.exception;

import org.springframework.http.HttpStatus;

/**
 * Custom runtime exception carrying an HTTP status code and safe user-facing message.
 */
public class ApiException extends RuntimeException {

    private final HttpStatus status;

    public ApiException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
