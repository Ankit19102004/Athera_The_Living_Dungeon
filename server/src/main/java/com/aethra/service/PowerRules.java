package com.aethra.service;

import com.aethra.entity.HeroPower;
import com.aethra.error.BadRequestException;
import com.aethra.error.ConflictException;
import java.util.List;

/** Rules shared by normal and boss fights: which power may be used, and how cooldowns move. No database. */
public final class PowerRules {
    private PowerRules() {}

    /** The requested power must be one of the 4 active slots (case-insensitive) and not on cooldown. */
    public static HeroPower pick(List<HeroPower> slots, String requestedPower) {
        String wanted = requestedPower.trim();
        HeroPower chosen = slots.stream().filter(s -> s.getPower().getName().equalsIgnoreCase(wanted)).findFirst()
                .orElseThrow(() -> new BadRequestException("POWER_NOT_EQUIPPED",
                        "'" + requestedPower + "' is not one of this hero's 4 active powers"));
        if (chosen.getCooldownRemaining() > 0)
            throw new ConflictException("POWER_ON_COOLDOWN", chosen.getPower().getName() + " is on cooldown for "
                    + chosen.getCooldownRemaining() + " more turn(s).");
        return chosen;
    }

    /** The used power starts its cooldown; every other power that was cooling down loses one turn. */
    public static void updateCooldowns(List<HeroPower> slots, HeroPower used) {
        for (HeroPower s : slots) {
            if (s == used) s.setCooldownRemaining(s.getPower().getCooldown());
            else if (s.getCooldownRemaining() > 0) s.setCooldownRemaining(s.getCooldownRemaining() - 1);
        }
    }
}
