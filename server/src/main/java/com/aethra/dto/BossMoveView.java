package com.aethra.dto;

/** A boss move the hero may see (name only: the damage numbers stay on the server). */
public record BossMoveView(String name, boolean unguardable, int cooldown) {
}
