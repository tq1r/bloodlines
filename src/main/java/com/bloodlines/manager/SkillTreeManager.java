package com.bloodlines.manager;

import com.bloodlines.BloodlinesPlugin;
import com.bloodlines.model.PlayerProfile;
import com.bloodlines.model.RaceType;
import com.bloodlines.model.SkillNode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;

/**
 * Skill tree service: per-race node lists, unlock gating (cost +
 * prerequisites), numeric effect bonuses parsed from skills.yml
 * {@code effect: "key:value,key:value"} strings, and the recurring
 * application of permanent stat effects (max HP) via attributes.
 */
public class SkillTreeManager {

    private final BloodlinesPlugin plugin;

    public SkillTreeManager(BloodlinesPlugin plugin) {
        this.plugin = plugin;
    }

    /** All nodes defined for the race (across COMBAT/UTILITY/PASSIVE branches). */
    public List<SkillNode> skillsForRace(RaceType race) {
        List<SkillNode> out = new ArrayList<>();
        if (race == null) {
            return out;
        }
        for (SkillNode node : plugin.getConfigManager().getSkills().values()) {
            if (node.race() == race) {
                out.add(node);
            }
        }
        out.sort((a, b) -> Integer.compare(a.cost(), b.cost()));
        return out;
    }

    public boolean hasSkill(Player player, String nodeId) {
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        return p != null && p.getUnlockedSkills().contains(nodeId);
    }

    /**
     * Sum of every unlocked skill effect matching {@code key}.
     * Example: effect "max-hp:2.0" -> getNumericBonus(player, "max-hp") == 2.0.
     */
    public double getNumericBonus(Player player, String key) {
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        if (p == null || !p.hasRace()) {
            return 0.0;
        }
        double total = 0.0;
        for (SkillNode node : skillsForRace(p.getRace())) {
            if (!p.getUnlockedSkills().contains(node.id())) {
                continue;
            }
            total += effectValue(node.effect(), key);
        }
        return total;
    }

    /** Absolute (first-match) value of an effect key, e.g. starfall arrow count. */
    public double getNumericEffect(Player player, String key) {
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        if (p == null || !p.hasRace()) {
            return 0.0;
        }
        for (SkillNode node : skillsForRace(p.getRace())) {
            if (p.getUnlockedSkills().contains(node.id())) {
                double v = effectValue(node.effect(), key);
                if (v != 0.0) {
                    return v;
                }
            }
        }
        return 0.0;
    }

    private double effectValue(String effect, String key) {
        if (effect == null || effect.isBlank()) {
            return 0.0;
        }
        for (String part : effect.split(",")) {
            String[] kv = part.split(":");
            if (kv.length == 2 && kv[0].trim().equalsIgnoreCase(key)) {
                try {
                    return Double.parseDouble(kv[1].trim());
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return 0.0;
    }

    // ---- Unlocking ----

    public boolean canUnlock(Player player, SkillNode node) {
        return unlockFailReason(player, node) == null;
    }

    /** Null = allowed, otherwise a human-readable reason for the GUI. */
    public String unlockFailReason(Player player, SkillNode node) {
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        if (p == null || !p.hasRace()) {
            return "No race.";
        }
        if (p.getUnlockedSkills().contains(node.id())) {
            return "Already unlocked.";
        }
        for (String req : node.requires()) {
            if (!p.getUnlockedSkills().contains(req)) {
                return "Requires " + req;
            }
        }
        if (p.getSkillPoints() < node.cost()) {
            return "Needs " + node.cost() + " skill point(s) (you have " + p.getSkillPoints() + ").";
        }
        return null;
    }

    /** Spends points, records the node, re-applies passives and persists. */
    public boolean unlock(Player player, SkillNode node) {
        String reason = unlockFailReason(player, node);
        if (reason != null) {
            return false;
        }
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        p.setSkillPoints(p.getSkillPoints() - node.cost());
        p.getUnlockedSkills().add(node.id());
        applyAll(player);
        plugin.getRepository().save(p);
        return true;
    }

    // ---- Permanent stat application ----

    /**
     * Re-applies permanent attributes: max HP from PASSIVE skills and race
     * debuffs (Elf -4, Shadow Stalker -4). Called on join, unlock, ascension
     * and level-up.
     */
    public void applyAll(Player player) {
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        if (p == null || !p.hasRace()) {
            return;
        }
        double baseHp = 20.0;
        // Race debuffs.
        switch (p.getRace()) {
            case HIGH_ELF -> baseHp -= 4.0;      // Frail Constitution
            case SHADOW_STALKER -> baseHp -= 4.0; // Light Burned
            default -> {
            }
        }
        double hpBonus = getNumericBonus(player, "max-hp");
        AttributeInstance attr = player.getAttribute(Attribute.MAX_HEALTH);
        if (attr != null) {
            double target = Math.max(1.0, baseHp + hpBonus);
            attr.setBaseValue(target);
            if (player.getHealth() > target) {
                player.setHealth(target);
            }
        }
        if (plugin.getConfigManager().isDebug()) {
            Bukkit.getLogger().info("[Bloodlines] applyAll " + player.getName()
                    + ": hp=" + (baseHp + hpBonus));
        }
    }

    /** Debug helper: parsed effect map for a player's unlocked skills. */
    public Map<String, Double> allBonuses(Player player) {
        Map<String, Double> out = new HashMap<>();
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        if (p == null || !p.hasRace()) {
            return out;
        }
        for (SkillNode node : skillsForRace(p.getRace())) {
            if (!p.getUnlockedSkills().contains(node.id()) || node.effect() == null) {
                continue;
            }
            for (String part : node.effect().split(",")) {
                String[] kv = part.split(":");
                if (kv.length == 2) {
                    try {
                        out.merge(kv[0].trim(), Double.parseDouble(kv[1].trim()), Double::sum);
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        }
        return out;
    }
}
