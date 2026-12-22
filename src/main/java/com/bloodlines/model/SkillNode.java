package com.bloodlines.model;

import java.util.List;

/**
 * One node in a race's branching skill tree (skills.yml).
 * Branches: COMBAT / UTILITY / PASSIVE.
 */
public record SkillNode(
        String id,
        RaceType race,
        String branch,
        String name,
        String description,
        int cost,
        List<String> requires,
        String icon,
        String effect
) {
    public boolean isCombat() {
        return "COMBAT".equalsIgnoreCase(branch);
    }

    public boolean isUtility() {
        return "UTILITY".equalsIgnoreCase(branch);
    }

    public boolean isPassive() {
        return "PASSIVE".equalsIgnoreCase(branch);
    }
}
