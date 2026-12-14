package com.bloodlines.manager;

import com.bloodlines.BloodlinesPlugin;
import com.bloodlines.model.PlayerProfile;
import com.bloodlines.model.RaceType;
import com.bloodlines.util.ComponentUtil;
import com.bloodlines.util.XpCurve;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

/**
 * Core race service: profile cache, awakening, weighted race rolls, XP /
 * level-ups with the daily soft-cap, and the custom resource pool.
 * All DB writes are async via {@code plugin.getRepository()}.
 */
public class RaceManager {

    private final BloodlinesPlugin plugin;
    private final Map<UUID, PlayerProfile> profiles = new ConcurrentHashMap<>();
    private volatile boolean started = false;

    public RaceManager(BloodlinesPlugin plugin) {
        this.plugin = plugin;
    }

    /** Loads the global "awakening started" flag from the database. */
    public void init() {
        plugin.getRepository().isStarted().thenAccept(s -> started = s);
    }

    // ---- Profile cache ----

    public PlayerProfile getProfile(Player player) {
        return profiles.get(player.getUniqueId());
    }

    public void putProfile(PlayerProfile profile) {
        profiles.put(profile.getUuid(), profile);
    }

    public void removeProfile(UUID uuid) {
        profiles.remove(uuid);
    }

    // ---- Awakening ----

    public boolean isStarted() {
        return started;
    }

    public void setStarted(boolean started) {
        this.started = started;
    }

    /** /bloodlines start - flips the global flag and rolls races for everyone online. */
    public void startAwakening() {
        started = true;
        plugin.getRepository().setStarted(true);
        for (Player player : Bukkit.getOnlinePlayers()) {
            PlayerProfile p = getProfile(player);
            if (p != null && !p.hasRace()) {
                assignRace(player, rollRace());
            }
        }
        Bukkit.broadcast(ComponentUtil.mm(plugin.getConfigManager().getMsgPrefix()
                + plugin.getConfigManager().getMessage("awakening-started",
                "The Bloodlines awakening has begun! Your race is chosen.")));
    }

    /** Weighted (config.yml) or uniform race roll. */
    public RaceType rollRace() {
        if (plugin.getConfigManager().isAwakeningWeighted()) {
            Map<RaceType, Double> weights = plugin.getConfigManager().getAwakeningWeights();
            double total = 0.0;
            for (RaceType r : RaceType.values()) {
                total += Math.max(0.0, weights.getOrDefault(r, 1.0));
            }
            if (total > 0.0) {
                double roll = plugin.getRandom().nextDouble() * total;
                double acc = 0.0;
                for (RaceType r : RaceType.values()) {
                    acc += Math.max(0.0, weights.getOrDefault(r, 1.0));
                    if (roll <= acc) {
                        return r;
                    }
                }
            }
        }
        RaceType[] races = RaceType.values();
        return races[plugin.getRandom().nextInt(races.length)];
    }

    public void assignRace(Player player, RaceType race) {
        PlayerProfile p = getProfile(player);
        if (p == null) {
            return;
        }
        p.setRace(race);
        p.setRaceLevel(1);
        p.setRaceXp(0.0);
        p.setSkillPoints(1);
        p.setResource(0.0);
        Bukkit.broadcast(ComponentUtil.mm(plugin.getConfigManager().getMsgPrefix()
                + plugin.getConfigManager().getMessage("race-assigned", "{player} awakened as {race}!")
                        .replace("{player}", player.getName())
                        .replace("{race}", race.getDisplayName())));
        player.playSound(player.getLocation(), Sound.ENTITY_ENDER_DRAGON_AMBIENT, 0.5f, 1.4f);
        plugin.getPassiveListener().applyPassives(player);
        plugin.getSkillTreeManager().applyAll(player);
        plugin.getRepository().save(p);
    }

    /** AdminGui/console status: players-per-race from the live cache. */
    public Map<RaceType, Integer> raceDistribution() {
        Map<RaceType, Integer> dist = new EnumMap<>(RaceType.class);
        for (PlayerProfile p : profiles.values()) {
            if (p.hasRace()) {
                dist.merge(p.getRace(), 1, Integer::sum);
            }
        }
        return dist;
    }

    // ---- Resource ----

    /** Race resource cap: config base +10% per Ascension tier + skill bonuses. */
    public double getResourceMax(Player player) {
        PlayerProfile p = getProfile(player);
        if (p == null || !p.hasRace()) {
            return 0.0;
        }
        var cfg = plugin.getConfigManager().getRaceConfig(p.getRace());
        double base = cfg == null ? 100.0 : cfg.resourceMax();
        double bonus = plugin.getSkillTreeManager().getNumericBonus(player, "mana-max")
                + plugin.getSkillTreeManager().getNumericBonus(player, "heat-max")
                + plugin.getSkillTreeManager().getNumericBonus(player, "rage-max")
                + plugin.getSkillTreeManager().getNumericBonus(player, "soul-max")
                + plugin.getSkillTreeManager().getNumericBonus(player, "fury-max")
                + plugin.getSkillTreeManager().getNumericBonus(player, "shadow-max")
                + plugin.getSkillTreeManager().getNumericBonus(player, "light-max")
                + plugin.getSkillTreeManager().getNumericBonus(player, "spirit-max");
        return base * (1.0 + 0.10 * p.getAscensionTier()) + bonus;
    }

    public void addResource(Player player, double amount) {
        PlayerProfile p = getProfile(player);
        if (p == null || !p.hasRace() || amount <= 0) {
            return;
        }
        p.setResource(Math.min(getResourceMax(player), p.getResource() + amount));
    }

    /** Attempt to pay an ability cost; false (with a message) if insufficient. */
    public boolean trySpendResource(Player player, double cost) {
        PlayerProfile p = getProfile(player);
        if (p == null || !p.hasRace()) {
            return false;
        }
        if (p.getResource() < cost) {
            player.sendMessage(ComponentUtil.mm(plugin.getConfigManager().getMsgPrefix()
                    + plugin.getConfigManager().getMessage("not-enough-resource",
                    "Not enough resource for this ability.")));
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.6f, 1.0f);
            return false;
        }
        p.setResource(p.getResource() - cost);
        return true;
    }

    // ---- XP / leveling ----

    /**
     * Awards Race XP with global multiplier, active Race War buff, and the
     * daily soft-cap (over cap: x diminishing factor unless bypassed).
     */
    public void awardXp(Player player, double amount, String source) {
        PlayerProfile p = getProfile(player);
        if (p == null || !p.hasRace() || amount <= 0) {
            return;
        }
        double xp = amount * plugin.getConfigManager().getGlobalXpMultiplier();

        // Race War buff (24h winner bonus).
        var endgameState = plugin.getEndgameManager().getState();
        if (endgameState.hasActiveBuff(p.getRace())) {
            xp *= plugin.getConfigManager().getWarXpMultiplier();
        }

        // Daily soft-cap.
        p.checkDailyReset();
        double cap = plugin.getConfigManager().getDailySoftCap();
        if (p.getDailyXpEarned() >= cap && !player.hasPermission("bloodlines.bypass.daily-cap")) {
            xp *= plugin.getConfigManager().getDiminishingFactor();
        }
        p.setDailyXpEarned(p.getDailyXpEarned() + xp);

        // Level-ups: 1 skill point per level.
        double base = plugin.getConfigManager().getXpBase();
        double perLevel = plugin.getConfigManager().getXpPerLevel();
        int maxLevel = plugin.getConfigManager().getMaxLevel();
        p.setRaceXp(p.getRaceXp() + xp);
        boolean leveled = false;
        while (p.getRaceLevel() < maxLevel) {
            double need = XpCurve.xpForLevel(p.getRaceLevel(), base, perLevel);
            if (p.getRaceXp() < need) {
                break;
            }
            p.setRaceXp(p.getRaceXp() - need);
            p.setRaceLevel(p.getRaceLevel() + 1);
            p.setSkillPoints(p.getSkillPoints() + 1);
            leveled = true;
        }
        if (p.getRaceXp() > XpCurve.xpForLevel(maxLevel, base, perLevel)) {
            p.setRaceXp(0.0); // maxed: don't hoard XP
        }

        if (plugin.getConfigManager().isDebug()) {
            player.sendMessage(ComponentUtil.mm("<dark_gray>[debug] +" + String.format("%.1f", xp)
                    + " XP (" + source + ") -> lvl " + p.getRaceLevel() + "</dark_gray>"));
        }
        if (leveled) {
            player.sendMessage(ComponentUtil.mm(plugin.getConfigManager().getMsgPrefix()
                    + plugin.getConfigManager().getMessage("level-up", "Race level {level}! +1 skill point (/race skills)")
                            .replace("{level}", String.valueOf(p.getRaceLevel()))));
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.7f, 1.2f);
            plugin.getSkillTreeManager().applyAll(player);
            plugin.getQuestManager().addProgress(player, "REACH_LEVEL", 1);
        }
        plugin.getRepository().save(p);
    }

    public void shutdown() {
        // Final flush of all cached profiles.
        for (PlayerProfile p : profiles.values()) {
            plugin.getRepository().save(p);
        }
    }
}
