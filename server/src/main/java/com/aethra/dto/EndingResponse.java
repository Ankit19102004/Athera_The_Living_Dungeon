package com.aethra.dto;

/** GET /api/heroes/{id}/ending: the ending of a finished run. */
public record EndingResponse(String ending, RunSummary run) {
}
