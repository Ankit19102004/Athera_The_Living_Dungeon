package com.aethra.service;

import java.util.Random;

/**
 * Turns a raw seed into a well-spread java.util.Random. Battle seeds are consecutive numbers
 * (hero*1,000,000 + turn*2), and java.util.Random gives strongly correlated first values for
 * nearby seeds, which would make drops come in streaks. SplitMix64 scrambles the bits first.
 * Still fully deterministic: same seed, same sequence.
 */
public final class SeedMixer {
    private SeedMixer() {}

    /** SplitMix64 finaliser. */
    public static long mix(long seed) {
        long z = seed + 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    public static Random random(long seed) {
        return new Random(mix(seed));
    }
}
