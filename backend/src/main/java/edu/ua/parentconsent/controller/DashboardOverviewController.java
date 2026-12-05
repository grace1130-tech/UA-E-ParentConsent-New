package edu.ua.parentconsent.controller;

import edu.ua.parentconsent.security.CustomUserPrincipal;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Role-protected dashboard overview endpoints verifying backend role isolation.
 */
@RestController
public class DashboardOverviewController {

    @GetMapping("/api/director/overview")
    @PreAuthorize("hasRole('DIRECTOR')")
    public ResponseEntity<Map<String, Object>> directorOverview(@AuthenticationPrincipal CustomUserPrincipal principal) {
        return ResponseEntity.ok(Map.of(
                "role", principal.getRole().name(),
                "fullName", principal.getFullName(),
                "dashboard", "Director Dashboard"
        ));
    }

    @GetMapping("/api/president/overview")
    @PreAuthorize("hasRole('PRESIDENT')")
    public ResponseEntity<Map<String, Object>> presidentOverview(@AuthenticationPrincipal CustomUserPrincipal principal) {
        return ResponseEntity.ok(Map.of(
                "role", principal.getRole().name(),
                "fullName", principal.getFullName(),
                "dashboard", "University President Dashboard"
        ));
    }

    @GetMapping("/api/faculty/overview")
    @PreAuthorize("hasRole('FACULTY')")
    public ResponseEntity<Map<String, Object>> facultyOverview(@AuthenticationPrincipal CustomUserPrincipal principal) {
        return ResponseEntity.ok(Map.of(
                "role", principal.getRole().name(),
                "fullName", principal.getFullName(),
                "dashboard", "Faculty Dashboard"
        ));
    }

    @GetMapping("/api/student/overview")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<Map<String, Object>> studentOverview(@AuthenticationPrincipal CustomUserPrincipal principal) {
        return ResponseEntity.ok(Map.of(
                "role", principal.getRole().name(),
                "fullName", principal.getFullName(),
                "dashboard", "Student Dashboard"
        ));
    }
}
