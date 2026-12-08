package com.aethra.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** Body of POST /api/heroes/{id}/powers: learn `power` and forget the power in `forgetSlot`. */
public record LearnPowerRequest(
        @NotBlank(message = "is required") String power,
        @NotNull(message = "is required") @Min(1) @Max(4) Integer forgetSlot) {
}
