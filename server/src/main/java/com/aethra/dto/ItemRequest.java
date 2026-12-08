package com.aethra.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** Body of POST .../store/buy and .../store/sell: {"itemId": 3}. */
public record ItemRequest(@NotNull(message = "is required") @Positive Integer itemId) {
}
