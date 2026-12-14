package com.bloodlines.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.potion.PotionEffect;

/**
 * Mutable per-player profile cached in memory (RaceManager) and persisted
 * async by PlayerRepository. Also holds transient ability state that is
 * never written to disk (cooldowns, armed Starfall, Overdrive timer).
 */
public class PlayerProfile {

    private final UUID uuid;
    private String name;

    // Persisted
    private RaceType race;
    private int raceLevel = 1;
    private double raceXp = 0.0;
    private int skillPoints = 0;
    private final Set<String> unlockedSkills = new HashSet<>();
    private int ascensionTier = 0;
    private double resource = 0.0;
    private double dailyXpEarned = 0.0;
    private long lastDailyReset = 0L;
    private final Map<String, Integer> questProgress = new HashMap<>();
    private final Set<String> completedQuests = new HashSet<>();
    private int skillShards = 0;
    private int relicFragments = 0;
    private int astralShards = 0;
    private int bossEssences = 0;
    private int essenceCores = 0;
    private int dailyContractsDate = 0;
    private final Set<String> activeDailyContracts = new HashSet<>();

    // Transient (not persisted)
    private long lastAbilityPrimary = 0L;
    private long lastAbilitySecondary = 0L;
    private long overdriveUntil = 0L;
    private boolean starfallArmed = false;
    private final List<PotionEffect> activePotionEffects = new ArrayList<>();

    public PlayerProfile(UUID uuid) {
        this.uuid = uuid;
    }

    public UUID getUuid() {
        return uuid;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    // ---- Race ----

    public RaceType getRace() {
        return race;
    }

    public void setRace(RaceType race) {
        this.race = race;
    }

    public boolean hasRace() {
        return race != null;
    }

    // ---- Level / XP ----

    public int getRaceLevel() {
        return raceLevel;
    }

    public void setRaceLevel(int raceLevel) {
        this.raceLevel = raceLevel;
    }

    public double getRaceXp() {
        return raceXp;
    }

    public void setRaceXp(double raceXp) {
        this.raceXp = raceXp;
    }

    public int getSkillPoints() {
        return skillPoints;
    }

    public void setSkillPoints(int skillPoints) {
        this.skillPoints = skillPoints;
    }

    public Set<String> getUnlockedSkills() {
        return unlockedSkills;
    }

    public int getAscensionTier() {
        return ascensionTier;
    }

    public void setAscensionTier(int ascensionTier) {
        this.ascensionTier = ascensionTier;
    }

    // ---- Resource ----

    public double getResource() {
        return resource;
    }

    public void setResource(double resource) {
        this.resource = resource;
    }

    // ---- Daily XP / reset ----

    public double getDailyXpEarned() {
        return dailyXpEarned;
    }

    public void setDailyXpEarned(double dailyXpEarned) {
        this.dailyXpEarned = dailyXpEarned;
    }

    public long getLastDailyReset() {
        return lastDailyReset;
    }

    public void setLastDailyReset(long lastDailyReset) {
        this.lastDailyReset = lastDailyReset;
    }

    /** Resets the daily XP counter when the calendar day changes. */
    public void checkDailyReset() {
        long today = LocalDate.now().toEpochDay();
        long lastDay = lastDailyReset / 86_400_000L; // ms-epoch day
        if (lastDailyReset == 0L || lastDay != today) {
            dailyXpEarned = 0.0;
            lastDailyReset = System.currentTimeMillis();
        }
    }

    // ---- Quests ----

    public Map<String, Integer> getQuestProgress() {
        return questProgress;
    }

    public Set<String> getCompletedQuests() {
        return completedQuests;
    }

    public int getDailyContractsDate() {
        return dailyContractsDate;
    }

    public void setDailyContractsDate(int dailyContractsDate) {
        this.dailyContractsDate = dailyContractsDate;
    }

    public Set<String> getActiveDailyContracts() {
        return activeDailyContracts;
    }

    // ---- Currencies ----

    public int getSkillShards() {
        return skillShards;
    }

    public void setSkillShards(int skillShards) {
        this.skillShards = skillShards;
    }

    public int getRelicFragments() {
        return relicFragments;
    }

    public void setRelicFragments(int relicFragments) {
        this.relicFragments = relicFragments;
    }

    public int getAstralShards() {
        return astralShards;
    }

    public void setAstralShards(int astralShards) {
        this.astralShards = astralShards;
    }

    public int getBossEssences() {
        return bossEssences;
    }

    public void setBossEssences(int bossEssences) {
        this.bossEssences = bossEssences;
    }

    public int getEssenceCores() {
        return essenceCores;
    }

    public void setEssenceCores(int essenceCores) {
        this.essenceCores = essenceCores;
    }

    // ---- Transient ability state ----

    public long getLastAbilityPrimary() {
        return lastAbilityPrimary;
    }

    public void setLastAbilityPrimary(long lastAbilityPrimary) {
        this.lastAbilityPrimary = lastAbilityPrimary;
    }

    public long getLastAbilitySecondary() {
        return lastAbilitySecondary;
    }

    public void setLastAbilitySecondary(long lastAbilitySecondary) {
        this.lastAbilitySecondary = lastAbilitySecondary;
    }

    public long getOverdriveUntil() {
        return overdriveUntil;
    }

    public void setOverdriveUntil(long overdriveUntil) {
        this.overdriveUntil = overdriveUntil;
    }

    public boolean isOverdriveActive() {
        return System.currentTimeMillis() < overdriveUntil;
    }

    public boolean isStarfallArmed() {
        return starfallArmed;
    }

    public void setStarfallArmed(boolean starfallArmed) {
        this.starfallArmed = starfallArmed;
    }

    /** Snapshot of currently-applied effects (for /race info). */
    public List<PotionEffect> getActivePotionEffects() {
        return activePotionEffects;
    }

    public void setActivePotionEffects(List<PotionEffect> effects) {
        activePotionEffects.clear();
        if (effects != null) {
            activePotionEffects.addAll(effects);
        }
    }
}
