package com.bloodlines.model;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Mutable endgame world state (persisted in global_state table).
 */
public class EndgameState {

    private boolean dragonDefeated = false;
    private long dragonDefeatedAt = 0L;
    private String activeRiftWorld = null;
    private double riftX;
    private double riftY;
    private double riftZ;
    private String activeBossId = null;
    private UUID activeBossUuid = null;
    private int riftWave = 0;
    private boolean warActive = false;
    private RaceType warWinningRace = null;
    private long warEndsAt = 0L;
    private RaceType warBuffRace = null;
    private long warBuffUntil = 0L;
    private final Map<UUID, Double> bossDamage = new HashMap<>();

    public boolean isDragonDefeated() {
        return dragonDefeated;
    }

    public void setDragonDefeated(boolean dragonDefeated) {
        this.dragonDefeated = dragonDefeated;
    }

    public long getDragonDefeatedAt() {
        return dragonDefeatedAt;
    }

    public void setDragonDefeatedAt(long dragonDefeatedAt) {
        this.dragonDefeatedAt = dragonDefeatedAt;
    }

    public String getActiveRiftWorld() {
        return activeRiftWorld;
    }

    public void setActiveRiftWorld(String activeRiftWorld) {
        this.activeRiftWorld = activeRiftWorld;
    }

    public double getRiftX() {
        return riftX;
    }

    public void setRiftX(double riftX) {
        this.riftX = riftX;
    }

    public double getRiftY() {
        return riftY;
    }

    public void setRiftY(double riftY) {
        this.riftY = riftY;
    }

    public double getRiftZ() {
        return riftZ;
    }

    public void setRiftZ(double riftZ) {
        this.riftZ = riftZ;
    }

    public String getActiveBossId() {
        return activeBossId;
    }

    public void setActiveBossId(String activeBossId) {
        this.activeBossId = activeBossId;
    }

    public UUID getActiveBossUuid() {
        return activeBossUuid;
    }

    public void setActiveBossUuid(UUID activeBossUuid) {
        this.activeBossUuid = activeBossUuid;
    }

    public int getRiftWave() {
        return riftWave;
    }

    public void setRiftWave(int riftWave) {
        this.riftWave = riftWave;
    }

    public boolean isWarActive() {
        return warActive;
    }

    public void setWarActive(boolean warActive) {
        this.warActive = warActive;
    }

    public RaceType getWarWinningRace() {
        return warWinningRace;
    }

    public void setWarWinningRace(RaceType warWinningRace) {
        this.warWinningRace = warWinningRace;
    }

    public long getWarEndsAt() {
        return warEndsAt;
    }

    public void setWarEndsAt(long warEndsAt) {
        this.warEndsAt = warEndsAt;
    }

    public RaceType getWarBuffRace() {
        return warBuffRace;
    }

    public void setWarBuffRace(RaceType warBuffRace) {
        this.warBuffRace = warBuffRace;
    }

    public long getWarBuffUntil() {
        return warBuffUntil;
    }

    public void setWarBuffUntil(long warBuffUntil) {
        this.warBuffUntil = warBuffUntil;
    }

    public Map<UUID, Double> getBossDamage() {
        return bossDamage;
    }

    public boolean hasActiveBuff(RaceType race) {
        return warBuffRace == race && System.currentTimeMillis() < warBuffUntil;
    }
}
