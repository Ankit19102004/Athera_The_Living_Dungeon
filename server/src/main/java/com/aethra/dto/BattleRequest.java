package com.aethra.dto;

import jakarta.validation.constraints.NotBlank;

/** Body of POST /api/heroes/{id}/battles: the power the hero uses this turn. */
public record BattleRequest(@NotBlank(message = "is required") String power) {
}
