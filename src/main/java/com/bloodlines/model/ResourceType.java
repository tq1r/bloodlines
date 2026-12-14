package com.bloodlines.model;

/**
 * Per-race custom resource. Each race has exactly one.
 */
public enum ResourceType {
    ASTRAL_MANA("Astral Mana"),
    FORGE_HEAT("Forge Heat"),
    BLOODLUST("Bloodlust"),
    SOUL_ESSENCE("Soul Essence"),
    DRACONIC_FURY("Draconic Fury"),
    SHADOW_ESSENCE("Shadow Essence"),
    DIVINE_LIGHT("Divine Light"),
    PRIMAL_SPIRIT("Primal Spirit");

    private final String displayName;

    ResourceType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static ResourceType fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return ResourceType.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** Which race owns this resource (1:1 mapping). */
    public RaceType race() {
        return switch (this) {
            case ASTRAL_MANA -> RaceType.HIGH_ELF;
            case FORGE_HEAT -> RaceType.MOUNTAIN_DWARF;
            case BLOODLUST -> RaceType.BLOOD_ORC;
            case SOUL_ESSENCE -> RaceType.UNDEAD;
            case DRACONIC_FURY -> RaceType.DRAGONBORN;
            case SHADOW_ESSENCE -> RaceType.SHADOW_STALKER;
            case DIVINE_LIGHT -> RaceType.LIGHT_BEARER;
            case PRIMAL_SPIRIT -> RaceType.WILD_SHAMAN;
        };
    }
}
