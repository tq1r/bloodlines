package com.bloodlines.util;

/**
 * Race XP curve (Levels 1-50). XP to go from level N to N+1:
 * {@code base + (N * perLevel)}.
 */
public final class XpCurve {

    private XpCurve() {
    }

    public static double xpForLevel(int level, double base, double perLevel) {
        return base + (level * perLevel);
    }

    public static double xpForLevel(int level, int maxLevel, double base, double perLevel) {
        if (level >= maxLevel) {
            return Double.MAX_VALUE;
        }
        return base + (level * perLevel);
    }
}
