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
            @JsonProperty("guard_percent") Integer guardPercent) {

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
    }
}
