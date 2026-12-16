package com.aethra.dto;

import java.util.List;

/** GET /api/heroes/{id}/boss: phase, boss hp as a percentage (never the exact hp) and the visible moves. */
public record BossStatusResponse(String name, int phase, int bossHpPercent, List<BossMoveView> moves) {
}
