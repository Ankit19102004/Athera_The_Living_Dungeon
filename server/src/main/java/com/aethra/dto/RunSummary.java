package com.aethra.dto;

/** The summary of a finished run, returned when the run ends and by GET /ending. No private fields. */
public record RunSummary(String heroName, String heroClass, int level, int floor, String ending,
                         int totalTurns, long timeSeconds, boolean won) {
}
