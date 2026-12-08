package com.aethra.dto;

/** The hero's current floor and the kind of enemy waiting there (no enemy stats). */
public record FloorResponse(int floor, String enemyType) {
}
