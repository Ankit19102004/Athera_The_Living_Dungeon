package com.aethra.engine;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * The JSON object read from the engine's stdout:
 * {"damage":7,"heal":0,"attacker_hp":40,"defender_hp":8,"summary":"..."}.
 * Extra fields the engine may add (success, defender_defeated, ...) are ignored,
 * except `success` and `error`, which the client checks.
 * Fields are boxed so a missing field is detected (null) instead of silently becoming 0.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record EngineResponse(
        Integer damage,
        Integer heal,
        @JsonProperty("attacker_hp") Integer attackerHp,
        @JsonProperty("defender_hp") Integer defenderHp,
        String summary,
        Boolean success,
        String error) {

    /** Convenience constructor for tests and fakes. */
    public EngineResponse(int damage, int heal, int attackerHp, int defenderHp, String summary) {
        this(damage, heal, attackerHp, defenderHp, summary, null, null);
    }
}
