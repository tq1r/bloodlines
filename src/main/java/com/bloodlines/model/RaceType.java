package com.bloodlines.model;

/**
 * The 8 playable races. Display names are MiniMessage strings (rendered
 * with ComponentUtil.mm()) so chat/GUI rendering stays consistent.
 */
public enum RaceType {
    HIGH_ELF("<green>High Elf</green>", "Sylvan Arcanist"),
    MOUNTAIN_DWARF("<gold>Mountain Dwarf</gold>", "Runesmith"),
    BLOOD_ORC("<dark_red>Blood Orc</dark_red>", "Warlord"),
    UNDEAD("<gray>Undead</gray>", "Crypt Lord"),
    DRAGONBORN("<red>Dragonborn</red>", "Draconic Scion"),
    SHADOW_STALKER("<dark_purple>Shadow Stalker</dark_purple>", "Void Assassin"),
    LIGHT_BEARER("<yellow>Light Bearer</yellow>", "Holy Paladin"),
    WILD_SHAMAN("<dark_green>Wild Shaman</dark_green>", "Primal Caller");

    private final String displayName;
    private final String title;

    RaceType(String displayName, String title) {
        this.displayName = displayName;
        this.title = title;
    }

    /** MiniMessage-formatted display name (render via ComponentUtil.mm). */
    public String getDisplayName() {
        return displayName;
    }

    /** Plain lore/title, e.g. "Sylvan Arcanist". */
    public String getTitle() {
        return title;
    }

    /** Flexible parse: name, stripped underscores, or display title. */
    public static RaceType fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String norm = raw.trim().toUpperCase().replace('-', '_').replace(' ', '_');
        for (RaceType r : values()) {
            if (r.name().equals(norm)) {
                return r;
            }
        }
        for (RaceType r : values()) {
            if (r.title().toUpperCase().replace(' ', '_').equals(norm)) {
                return r;
            }
        }
        return null;
    }

    private String title() {
        return title;
    }
}
