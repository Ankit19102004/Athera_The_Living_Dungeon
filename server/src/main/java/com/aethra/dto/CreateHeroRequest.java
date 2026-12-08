package com.aethra.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Body of POST /api/heroes. Gender and class are accepted in any letter case. */
public record CreateHeroRequest(
        @NotBlank @Size(min = 1, max = 40, message = "must be between 1 and 40 characters") String name,
        @NotBlank @Pattern(regexp = "(?i)male|female", message = "must be male or female") String gender,
        @NotBlank @Pattern(regexp = "(?i)warrior|mage|healer|rogue",
                message = "must be Warrior, Mage, Healer or Rogue") String heroClass) {
}
