package com.aethra.dto;

/** POST /api/heroes/{id}/restart: the id of the brand-new hero. */
public record RestartResponse(long newHeroId) {
}
