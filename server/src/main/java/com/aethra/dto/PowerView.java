package com.aethra.dto;

/** One active power slot as the client sees it. */
public record PowerView(int slot, String name, String type, int value, int cooldown, int cooldownRemaining) {
}
