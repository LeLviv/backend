package ua.garage.lelviv.leocard.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AddLeocardRequest(
        @NotBlank(message = "Card number must not be blank")
        @Size(max = 32, message = "Card number is too long")
        String cardNumber,

        @Size(max = 64, message = "Label must not exceed 64 characters")
        String label) {}