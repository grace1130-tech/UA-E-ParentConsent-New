package edu.ua.parentconsent.dto.director;

import edu.ua.parentconsent.entity.enums.AccountStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateAccountStatusRequest(
        @NotNull(message = "Account status is required")
        AccountStatus accountStatus
) {
}
