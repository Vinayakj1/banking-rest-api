package com.vinayak.bank.dto;

import com.vinayak.bank.entity.AccountType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreateAccountRequest(

        @NotBlank(message = "holderName is required")
        @Size(max = 100, message = "holderName must be at most 100 characters")
        String holderName,

        @NotBlank(message = "email is required")
        @Email(message = "email must be a valid email address")
        @Size(max = 150, message = "email must be at most 150 characters")
        String email,

        @NotNull(message = "accountType is required")
        AccountType accountType,

        @PositiveOrZero(message = "initialDeposit must be zero or positive")
        BigDecimal initialDeposit
) {
}
