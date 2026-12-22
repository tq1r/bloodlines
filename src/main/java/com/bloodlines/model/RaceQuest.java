package com.bloodlines.model;

/**
 * A story milestone or daily contract (quests.yml).
 */
public record RaceQuest(
        String id,
        RaceType race, // null = ANY
        String chapter,
        String name,
        String description,
        String objective,
        int target,
        double xp,
        int shards,
        int fragments,
        boolean daily
) {
    public boolean isFor(RaceType playerRace) {
        return race == null || race == playerRace;
    }
}
