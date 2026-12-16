package com.aethra.engine;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/**
 * The JSON object written to the engine's stdin:
 * {"attacker":{...},"defender":{...},"seed":42}.
 * `name`, `hp` and `power` are the contract fields; the other combatant fields are optional
 * extras the engine understands (class, level, floor, ...). Null fields are left out.
 */
public record EngineRequest(Combatant attacker, Combatant defender, long seed) {

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Combatant(
            String name,
            Integer hp,
            @JsonProperty("max_hp") Integer maxHp,
            String power,
            @JsonProperty("class") String heroClass,   // heroes only
            Integer level,                              // heroes only
            List<String> powers,                        // heroes only: the 4 active slots
            String type,                                // enemies only: slime, skeleton, ...
            Integer floor,                              // enemies only
            Boolean guarding,
            @JsonProperty("guard_percent") Integer guardPercent,
            @JsonProperty("power_value") Integer powerValue,   // enemies only: replaces the engine's own power value
            @JsonProperty("power_type") String powerType) {    // enemies only: damage | heal | guard

        /** The 11-field form (no power override). */
        public Combatant(String name, Integer hp, Integer maxHp, String power, String heroClass, Integer level,
                         List<String> powers, String type, Integer floor, Boolean guarding, Integer guardPercent) {
            this(name, hp, maxHp, power, heroClass, level, powers, type, floor, guarding, guardPercent, null, null);
        }

        /** A hero. `power` is the power used this turn (null when the hero is the defender). */
        public static Combatant hero(String name, String heroClass, int level, int hp, int maxHp,
                                     List<String> powers, String power, boolean guarding, int guardPercent) {
            return new Combatant(name, hp, maxHp, power, heroClass, level, powers, null, null,
                    guarding ? Boolean.TRUE : null, guarding ? guardPercent : null);
        }

        /** An enemy of the given type living on `floor`. `power` is null when it is the defender. */
        public static Combatant enemy(String name, String type, int floor, int hp, int maxHp, String power) {
            return new Combatant(name, hp, maxHp, power, null, null, null, type, floor, null, null);
        }

        /** An enemy using a move whose name, type and power value come from the database (boss moves). */
        public static Combatant enemyMove(String name, String type, int floor, int hp, int maxHp,
                                          String moveName, String powerType, int powerValue) {
            return new Combatant(name, hp, maxHp, moveName, null, null, null, type, floor, null, null, powerValue, powerType);
        }
    }
}
