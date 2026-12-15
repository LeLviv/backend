package ua.garage.lelviv.ai.entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public record DayPlanRequest(
        @NotNull(message = "Час обов'язковий")
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm")
        LocalDateTime time,

        @NotNull(message = "Запит не може бути порожнім")
        @Size(max = 500, message = "Запит занадто довгий")
        String query,

        String region) {}
