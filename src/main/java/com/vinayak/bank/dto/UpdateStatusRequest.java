package com.vinayak.bank.dto;

import com.vinayak.bank.entity.AccountStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateStatusRequest(

        @NotNull(message = "status is required")
        AccountStatus status
) {
}
