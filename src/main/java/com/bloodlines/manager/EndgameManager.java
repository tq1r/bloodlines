package com.bloodlines.manager;

import com.bloodlines.BloodlinesPlugin;
import com.bloodlines.model.EndgameState;
import com.bloodlines.model.PlayerProfile;
import com.bloodlines.model.RaceType;
import com.bloodlines.util.ComponentUtil;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

/**
 * Post-Ender-Dragon endgame: World Awakening, Ascension, Dimension Rifts +
 * Mythic World Bosses, Race Wars / Astral Beacons.
 */
public class EndgameManager {

    private final BloodlinesPlugin plugin;
    private final EndgameState state = new EndgameState();
    private int riftTaskId = -1;
    private int warTaskId = -1;

    public EndgameManager(BloodlinesPlugin plugin) {
        this.plugin = plugin;
    }

    public EndgameState getState() {
        return state;
    }

    public void loadState() {
        plugin.getRepository().isDragonDefeated().thenAccept(defeated -> {
            state.setDragonDefeated(defeated);
            if (defeated) {
                startRiftLoop();
            }
        });
        plugin.getRaceManager().setStarted(false);
        plugin.getRepository().isStarted().thenAccept(s -> plugin.getRaceManager().setStarted(s));
    }

    /** Fired by DragonDeathListener on first Ender Dragon kill. */
    public void onDragonDefeated() {
        if (state.isDragonDefeated()) {
            return;
        }
        state.setDragonDefeated(true);
        state.setDragonDefeatedAt(System.currentTimeMillis());
        plugin.getRepository().setDragonDefeated(true);
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.showTitle(net.kyori.adventure.title.Title.title(
                    ComponentUtil.mm("<gradient:#8b5cf6:#ec4899><bold>WORLD AWAKENING</bold></gradient>"),
                    ComponentUtil.mm("<gray>The Dragon has fallen. Endgame unlocked!</gray>"),
                    net.kyori.adventure.title.Title.Times.times(
                            java.time.Duration.ofMillis(500),
                            java.time.Duration.ofMillis(4000),
                            java.time.Duration.ofMillis(1000))));
            player.playSound(player.getLocation(), Sound.ENTITY_ENDER_DRAGON_DEATH, 0.7f, 1.0f);
            player.getWorld().spawnParticle(Particle.END_ROD, player.getLocation().add(0, 2, 0), 80, 2, 2, 2, 0.2);
        }
        Bukkit.broadcast(ComponentUtil.mm(plugin.getConfigManager().getMsgPrefix()
                + plugin.getConfigManager().getMessage("dragon-defeated", "World Awakening!")));
        startRiftLoop();
        // Quest hook.
        for (Player player : Bukkit.getOnlinePlayers()) {
            plugin.getQuestManager().addProgress(player, "DRAGON_KILL", 1);
        }
    }

    // ---- Ascension ----

    public boolean canAscend(Player player) {
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        if (p == null || !p.hasRace()) {
            return false;
        }
        if (!state.isDragonDefeated() && plugin.getConfigManager().isRequireDragonKill()) {
            return false;
        }
        if (p.getRaceLevel() < plugin.getConfigManager().getAscensionRequiredLevel()) {
            return false;
        }
        int next = p.getAscensionTier() + 1;
        if (next > plugin.getConfigManager().getAscensionMaxTier()) {
            return false;
        }
        var costs = plugin.getConfigManager().getAscensionCosts().getOrDefault(next, java.util.Map.of());
        for (var e : costs.entrySet()) {
            if (!hasMaterials(player, e.getKey(), e.getValue())) {
                return false;
            }
        }
        return true;
    }

    public String ascendFailReason(Player player) {
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        if (p == null || !p.hasRace()) {
            return "No race.";
        }
        if (!state.isDragonDefeated() && plugin.getConfigManager().isRequireDragonKill()) {
            return "Defeat the Ender Dragon first.";
        }
        if (p.getRaceLevel() < plugin.getConfigManager().getAscensionRequiredLevel()) {
            return "Requires Race Level " + plugin.getConfigManager().getAscensionRequiredLevel()
                    + ". You are " + p.getRaceLevel() + ".";
        }
        int next = p.getAscensionTier() + 1;
        if (next > plugin.getConfigManager().getAscensionMaxTier()) {
            return "Max ascension reached.";
        }
        var costs = plugin.getConfigManager().getAscensionCosts().getOrDefault(next, java.util.Map.of());
        for (var e : costs.entrySet()) {
            if (!hasMaterials(player, e.getKey(), e.getValue())) {
                return "Missing " + e.getValue() + "x " + e.getKey() + ".";
            }
        }
        return "Unknown.";
    }

    public boolean ascend(Player player) {
        if (!canAscend(player)) {
            return false;
        }
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        int next = p.getAscensionTier() + 1;
        var costs = plugin.getConfigManager().getAscensionCosts().getOrDefault(next, java.util.Map.of());
        for (var e : costs.entrySet()) {
            takeMaterials(player, e.getKey(), e.getValue());
        }
        p.setAscensionTier(next);
        p.setRaceLevel(1);
        p.setRaceXp(0.0);
        // Keep unlocked skills/quests; grant fresh skill points for the new climb.
        p.setSkillPoints(p.getSkillPoints() + 10);
        plugin.getRepository().save(p);
        plugin.getRaceManager().getProfile(player);
        Bukkit.broadcast(ComponentUtil.mm(plugin.getConfigManager().getMsgPrefix()
                + plugin.getConfigManager().getMessage("ascended", "{player} ascended to Tier {tier}")
                        .replace("{player}", player.getName())
                        .replace("{tier}", String.valueOf(next))));
        for (Player online : Bukkit.getOnlinePlayers()) {
            online.playSound(online.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.5f, 1.0f);
        }
        player.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, player.getLocation().add(0, 1.5, 0), 60, 1, 1.5, 1, 0.2);
        plugin.getSkillTreeManager().applyAll(player);
        return true;
    }

    private boolean hasMaterials(Player player, String key, int amount) {
        // Custom currencies live on the profile; vanilla mats live in inventory.
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        if (p == null) {
            return false;
        }
        return switch (key.toUpperCase()) {
            case "ESSENCE_CORE" -> p.getEssenceCores() >= amount;
            case "ASTRAL_SHARD" -> p.getAstralShards() >= amount;
            case "BOSS_ESSENCE" -> p.getBossEssences() >= amount;
            default -> countInInventory(player, key) >= amount;
        };
    }

    private void takeMaterials(Player player, String key, int amount) {
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        if (p == null) {
            return;
        }
        switch (key.toUpperCase()) {
            case "ESSENCE_CORE" -> p.setEssenceCores(p.getEssenceCores() - amount);
            case "ASTRAL_SHARD" -> p.setAstralShards(p.getAstralShards() - amount);
            case "BOSS_ESSENCE" -> p.setBossEssences(p.getBossEssences() - amount);
            default -> removeFromInventory(player, key, amount);
        }
        plugin.getRepository().save(p);
    }

    private int countInInventory(Player player, String material) {
        try {
            var mat = org.bukkit.Material.valueOf(material.toUpperCase());
            int total = 0;
            for (var stack : player.getInventory().getContents()) {
                if (stack != null && stack.getType() == mat) {
                    total += stack.getAmount();
                }
            }
            return total;
        } catch (IllegalArgumentException e) {
            return 0;
        }
    }

    private void removeFromInventory(Player player, String material, int amount) {
        try {
            var mat = org.bukkit.Material.valueOf(material.toUpperCase());
            var inv = player.getInventory();
            int remaining = amount;
            for (int i = 0; i < inv.getContents().length && remaining > 0; i++) {
                var stack = inv.getContents()[i];
                if (stack != null && stack.getType() == mat) {
                    int take = Math.min(remaining, stack.getAmount());
                    stack.setAmount(stack.getAmount() - take);
                    remaining -= take;
                }
            }
        } catch (IllegalArgumentException ignored) {
        }
    }

    // ---- Rifts & Bosses ----

    private void startRiftLoop() {
        if (riftTaskId != -1 || !plugin.getConfigManager().isEndgameEnabled()) {
            return;
        }
        long period = plugin.getConfigManager().getRiftIntervalMinutes() * 60L * 20L;
        riftTaskId = Bukkit.getScheduler().runTaskTimer(plugin, this::spawnRift, period, period).getTaskId();
        // First rift soon after awakening.
        Bukkit.getScheduler().runTaskLater(plugin, this::spawnRift, 60L);
    }

    public void spawnRift() {
        if (state.getActiveBossId() != null) {
            return; // one at a time
        }
        List<World> worlds = new ArrayList<>(Bukkit.getWorlds());
        if (worlds.isEmpty()) {
            return;
        }
        World world = worlds.get(plugin.getRandom().nextInt(worlds.size()));
        double x = (plugin.getRandom().nextDouble() - 0.5) * 400.0;
        double z = (plugin.getRandom().nextDouble() - 0.5) * 400.0;
        double y = world.getHighestBlockYAt((int) x, (int) z) + 1;
        state.setActiveRiftWorld(world.getName());
        state.setRiftX(x);
        state.setRiftY(y);
        state.setRiftZ(z);
        state.setRiftWave(0);
        Location loc = new Location(world, x, y, z);
        world.spawnParticle(Particle.PORTAL, loc.clone().add(0, 2, 0), 100, 2, 3, 2, 0.3);
        world.playSound(loc, Sound.BLOCK_PORTAL_TRAVEL, 0.7f, 0.8f);
        Bukkit.broadcast(ComponentUtil.mm(plugin.getConfigManager().getMsgPrefix()
                + plugin.getConfigManager().getMessage("rift-spawned", "Rift at {coords}")
                        .replace("{rift}", world.getEnvironment().name())
                        .replace("{coords}", (int) x + ", " + (int) y + ", " + (int) z)
                        .replace("{world}", world.getName())));
        spawnRiftWave();
    }

    private void spawnRiftWave() {
        if (state.getActiveRiftWorld() == null) {
            return;
        }
        World world = Bukkit.getWorld(state.getActiveRiftWorld());
        if (world == null) {
            return;
        }
        Location center = new Location(world, state.getRiftX(), state.getRiftY(), state.getRiftZ());
        int wave = state.getRiftWave() + 1;
        state.setRiftWave(wave);
        if (wave > plugin.getConfigManager().getRiftWaves()) {
            spawnBoss(center);
            return;
        }
        EntityType[] pool = {EntityType.ZOMBIE, EntityType.SKELETON, EntityType.SPIDER,
                EntityType.PHANTOM, EntityType.BLAZE, EntityType.ENDERMAN};
        for (int i = 0; i < plugin.getConfigManager().getRiftMobsPerWave(); i++) {
            EntityType type = pool[plugin.getRandom().nextInt(pool.length)];
            Location at = center.clone().add((plugin.getRandom().nextDouble() - 0.5) * 12, 1,
                    (plugin.getRandom().nextDouble() - 0.5) * 12);
            Entity e = world.spawnEntity(at, type);
            if (e instanceof LivingEntity le) {
                le.setCustomName(ComponentUtil.mm("<dark_purple>Riftspawn</dark_purple>"));
            }
        }
        Bukkit.broadcast(ComponentUtil.mm("<dark_purple>Rift wave " + wave + "/" + plugin.getConfigManager().getRiftWaves() + " at "
                + (int) state.getRiftX() + ", " + (int) state.getRiftZ() + "</dark_purple>"));
        // Next wave in 45s (or immediately if cleared — checked by listener task).
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (state.getActiveRiftWorld() != null && state.getActiveBossId() == null) {
                spawnRiftWave();
            }
        }, 45L * 20L);
    }

    private void spawnBoss(Location center) {
        var bosses = plugin.getConfigManager().getBosses();
        if (bosses.isEmpty()) {
            clearRift();
            return;
        }
        var cfg = bosses.get(plugin.getRandom().nextInt(bosses.size()));
        EntityType type;
        try {
            type = EntityType.valueOf(cfg.mob().toUpperCase());
        } catch (IllegalArgumentException e) {
            type = EntityType.WARDEN;
        }
        Entity e = center.getWorld().spawnEntity(center.clone().add(0, 1, 0), type);
        if (!(e instanceof LivingEntity boss)) {
            clearRift();
            return;
        }
        boss.setCustomName(ComponentUtil.mm("<red><bold>" + cfg.name() + "</bold></red>"));
        boss.setCustomNameVisible(true);
        var hp = boss.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH);
        if (hp != null) {
            hp.setBaseValue(cfg.health());
            boss.setHealth(cfg.health());
        }
        var dmg = boss.getAttribute(org.bukkit.attribute.Attribute.ATTACK_DAMAGE);
        if (dmg != null) {
            dmg.setBaseValue(cfg.damage());
        }
        var armor = boss.getAttribute(org.bukkit.attribute.Attribute.ARMOR);
        if (armor != null) {
            armor.setBaseValue(cfg.armor());
        }
        var speed = boss.getAttribute(org.bukkit.attribute.Attribute.MOVEMENT_SPEED);
        if (speed != null) {
            speed.setBaseValue(cfg.speed());
        }
        state.setActiveBossId(cfg.id());
        state.setActiveBossUuid(boss.getUniqueId());
        state.getBossDamage().clear();
        Bukkit.broadcast(ComponentUtil.mm(plugin.getConfigManager().getMsgPrefix()
                + plugin.getConfigManager().getMessage("boss-spawned", "{boss} emerged!")
                        .replace("{boss}", cfg.name())
                        .replace("{coords}", (int) center.getX() + ", " + (int) center.getY() + ", " + (int) center.getZ())));
        for (Player p : Bukkit.getOnlinePlayers()) {
            BossBar bar = BossBar.bossBar(ComponentUtil.mm("<red>" + cfg.name() + "</red>"),
                    1.0f, BossBar.Color.RED, BossBar.Overlay.PROGRESS);
            p.showBossBar(bar);
            Bukkit.getScheduler().runTaskLater(plugin, () -> p.hideBossBar(bar), 30L * 20L);
        }
    }

    /** Called by CombatListener when the active boss takes damage. */
    public void recordBossDamage(Player attacker, double damage) {
        if (state.getActiveBossId() == null) {
            return;
        }
        state.getBossDamage().merge(attacker.getUniqueId(), damage, Double::sum);
    }

    /** Called by CombatListener when the active boss dies. */
    public void onBossKilled(LivingEntity boss) {
        if (state.getActiveBossId() == null || !boss.getUniqueId().equals(state.getActiveBossUuid())) {
            return;
        }
        // Reward top contributors.
        List<UUID> sorted = new ArrayList<>(state.getBossDamage().keySet());
        sorted.sort(Comparator.comparingDouble((UUID id) -> -state.getBossDamage().getOrDefault(id, 0.0)));
        int rewards = Math.min(5, sorted.size());
        for (int i = 0; i < rewards; i++) {
            Player p = Bukkit.getPlayer(sorted.get(i));
            if (p == null) {
                continue;
            }
            PlayerProfile prof = plugin.getRaceManager().getProfile(p);
            if (prof != null) {
                prof.setAstralShards(prof.getAstralShards() + plugin.getConfigManager().getRiftAstralShards());
                if (plugin.getRandom().nextDouble() < plugin.getConfigManager().getRiftBossEssenceChance()) {
                    prof.setBossEssences(prof.getBossEssences() + 1);
                }
                if (plugin.getRandom().nextDouble() < plugin.getConfigManager().getRiftBlueprintChance()) {
                    prof.setEssenceCores(prof.getEssenceCores() + 1);
                }
                plugin.getRepository().save(prof);
            }
            plugin.getQuestManager().addProgress(p, "WORLD_BOSS_KILL", 1);
            p.sendMessage(ComponentUtil.mm("<gold>Boss loot: +" + plugin.getConfigManager().getRiftAstralShards() + " Astral Shards!</gold>"));
        }
        Bukkit.broadcast(ComponentUtil.mm("<gold><bold>" + state.getActiveBossId() + " slain!</bold></gold> <gray>Top fighters rewarded.</gray>"));
        clearRift();
    }

    private void clearRift() {
        state.setActiveRiftWorld(null);
        state.setActiveBossId(null);
        state.setActiveBossUuid(null);
        state.setRiftWave(0);
        state.getBossDamage().clear();
    }

    public boolean isBoss(UUID uuid) {
        return uuid != null && uuid.equals(state.getActiveBossUuid());
    }

    // ---- Race Wars / Astral Beacons ----

    public void startWar() {
        if (state.isWarActive() || !plugin.getConfigManager().isWarEnabled()) {
            return;
        }
        state.setWarActive(true);
        state.setWarWinningRace(null);
        state.setWarEndsAt(System.currentTimeMillis() + plugin.getConfigManager().getWarCaptureMinutes() * 60_000L);
        Bukkit.broadcast(ComponentUtil.mm(plugin.getConfigManager().getMsgPrefix()
                + plugin.getConfigManager().getMessage("war-started", "Race War started!")
                        .replace("{race}", "???")));
        // Capture ticker: most players of one race inside radius wins.
        warTaskId = Bukkit.getScheduler().runTaskTimer(plugin, this::tickWar, 20L, 20L).getTaskId();
    }

    private void tickWar() {
        if (!state.isWarActive()) {
            return;
        }
        World world = Bukkit.getWorld(plugin.getConfigManager().getWarBeaconWorld());
        if (world == null) {
            endWar(null);
            return;
        }
        Location beacon = new Location(world, plugin.getConfigManager().getWarBeaconX(),
                plugin.getConfigManager().getWarBeaconY(), plugin.getConfigManager().getWarBeaconZ());
        world.spawnParticle(Particle.END_ROD, beacon, 20, 1, 2, 1, 0.1);
        // Count per race inside radius.
        java.util.EnumMap<RaceType, Integer> counts = new java.util.EnumMap<>(RaceType.class);
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!p.getWorld().equals(world)) {
                continue;
            }
            if (p.getLocation().distance(beacon) <= plugin.getConfigManager().getWarBeaconRadius()) {
                PlayerProfile prof = plugin.getRaceManager().getProfile(p);
                if (prof != null && prof.getRace() != null) {
                    counts.merge(prof.getRace(), 1, Integer::sum);
                }
            }
        }
        RaceType leader = null;
        int best = 0;
        for (var e : counts.entrySet()) {
            if (e.getValue() > best) {
                best = e.getValue();
                leader = e.getKey();
            }
        }
        state.setWarWinningRace(leader);
        if (System.currentTimeMillis() >= state.getWarEndsAt()) {
            endWar(leader);
        }
    }

    private void endWar(RaceType winner) {
        state.setWarActive(false);
        if (warTaskId != -1) {
            Bukkit.getScheduler().cancelTask(warTaskId);
            warTaskId = -1;
        }
        if (winner == null) {
            Bukkit.broadcast(ComponentUtil.mm("<gray>The Race War ended in a stalemate.</gray>"));
            return;
        }
        state.setWarBuffRace(winner);
        state.setWarBuffUntil(System.currentTimeMillis() + 24L * 60 * 60 * 1000);
        Bukkit.broadcast(ComponentUtil.mm(plugin.getConfigManager().getMsgPrefix()
                + plugin.getConfigManager().getMessage("war-won", "{race} wins!")
                        .replace("{race}", winner.getDisplayName())
                        .replace("{buff}", "+" + (int) ((plugin.getConfigManager().getWarXpMultiplier() - 1) * 100) + "% XP")));
        for (Player p : Bukkit.getOnlinePlayers()) {
            PlayerProfile prof = plugin.getRaceManager().getProfile(p);
            if (prof != null && prof.getRace() == winner) {
                plugin.getQuestManager().addProgress(p, "BEACON_WIN", 1);
            }
        }
    }

    public void shutdown() {
        if (riftTaskId != -1) {
            Bukkit.getScheduler().cancelTask(riftTaskId);
        }
        if (warTaskId != -1) {
            Bukkit.getScheduler().cancelTask(warTaskId);
        }
    }
}
