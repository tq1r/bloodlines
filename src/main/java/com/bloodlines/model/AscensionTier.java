package com.bloodlines.model;

/**
 * Ascension / prestige tiers (endgame.yml). Tier 0 = not ascended.
 */
public enum AscensionTier {
    NONE(0, "None"),
    TIER_1(1, "Ascended I"),
    TIER_2(2, "Ascended II"),
    TIER_3(3, "Ascended III");

    private final int tier;
    private final String displayName;

    AscensionTier(int tier, String displayName) {
        this.tier = tier;
        this.displayName = displayName;
    }

    public int getTier() {
        return tier;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static AscensionTier fromTier(int tier) {
        for (AscensionTier t : values()) {
            if (t.tier == tier) {
                return t;
            }
        }
        return NONE;
    }
}
