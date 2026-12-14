package com.bloodlines.listener;

import com.bloodlines.BloodlinesPlugin;
import com.bloodlines.model.PlayerProfile;
import com.bloodlines.model.RaceType;
import com.bloodlines.util.ComponentUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * Repeating task (every regen-period ticks): applies all race passives and
 * debuffs, regenerates/decays the custom resource, and renders the
 * ActionBar/BossBar resource display.
 */
public class PassiveListener implements Runnable {

    private final BloodlinesPlugin plugin;

    public PassiveListener(BloodlinesPlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        long period = Math.max(10L, plugin.getConfigManager().getRegenPeriodTicks());
        Bukkit.getScheduler().runTaskTimer(plugin, this, period, period);
    }

    @Override
    public void run() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            PlayerProfile p = plugin.getRaceManager().getProfile(player);
            if (p == null || !p.hasRace()) {
                continue;
            }
            tickResource(player, p);
            applyPassives(player);
            renderResource(player, p);
        }
    }

    private void tickResource(Player player, PlayerProfile p) {
        var cfg = plugin.getConfigManager().getRaceConfig(p.getRace());
        if (cfg == null) {
            return;
        }
        double perTick = cfg.resourceRegen() * (plugin.getConfigManager().getRegenPeriodTicks() / 20.0);
        double decay = cfg.resourceDecay() * (plugin.getConfigManager().getRegenPeriodTicks() / 20.0);

        // Elf moonlight bonus: open sky at night.
        if (p.getRace() == RaceType.HIGH_ELF) {
            if (isNight(player) && player.getLocation().getBlock().getType().isAir()) {
                perTick += cfg.moonlightBonus() * (plugin.getConfigManager().getRegenPeriodTicks() / 20.0);
            }
            perTick *= 1.0 + plugin.getSkillTreeManager().getNumericBonus(player, "mana-regen");
        }
        // Dragonborn altitude/lava bonuses.
        if (p.getRace() == RaceType.DRAGONBORN) {
            if (player.getLocation().getY() > 150) {
                perTick += cfg.altitudeBonus() * (plugin.getConfigManager().getRegenPeriodTicks() / 20.0);
            }
            if (isNearLavaOrFire(player)) {
                perTick += cfg.lavaBonus() * (plugin.getConfigManager().getRegenPeriodTicks() / 20.0);
                perTick *= 1.0 + plugin.getSkillTreeManager().getNumericBonus(player, "lava-regen");
            }
            perTick *= 1.0 + plugin.getSkillTreeManager().getNumericBonus(player, "fury-regen");
        }
        // Orc decay slower with skill.
        if (p.getRace() == RaceType.BLOOD_ORC) {
            decay *= 1.0 - plugin.getSkillTreeManager().getNumericBonus(player, "rage-decay");
        }

        double next = p.getResource() + perTick - decay;
        double max = plugin.getRaceManager().getResourceMax(player);
        p.setResource(Math.max(0.0, Math.min(max, next)));
    }

    private boolean isNight(Player player) {
        long time = player.getWorld().getTime();
        return time > 12500 && time < 23500;
    }

    private boolean isNearLavaOrFire(Player player) {
        var loc = player.getLocation();
        for (int dx = -3; dx <= 3; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -3; dz <= 3; dz++) {
                    var t = loc.clone().add(dx, dy, dz).getBlock().getType();
                    if (t == org.bukkit.Material.LAVA || t == org.bukkit.Material.FIRE
                            || t == org.bukkit.Material.CAMPFIRE) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** Apply all passives + debuffs for the player's race. */
    public void applyPassives(Player player) {
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        if (p == null || !p.hasRace()) {
            return;
        }
        RaceType race = p.getRace();
        int dur = plugin.getConfigManager().getRegenPeriodTicks() + 40;
        switch (race) {
            case HIGH_ELF -> {
                player.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, dur, 0, false, false, false));
                player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, dur, 0, false, false, false));
                // Frail Constitution max HP handled in SkillTreeManager.applyAll.
            }
            case MOUNTAIN_DWARF -> {
                int haste = p.getRaceLevel() >= 25 ? 1 : 0;
                player.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, dur, haste, false, false, false));
                // Poison/Nausea immunity: remove if present.
                player.removePotionEffect(PotionEffectType.POISON);
                player.removePotionEffect(PotionEffectType.NAUSEA);
                // Knockback resistance via attribute.
                var kb = player.getAttribute(org.bukkit.attribute.Attribute.KNOCKBACK_RESISTANCE);
                if (kb != null && Math.abs(kb.getBaseValue() - 0.3) > 0.01) {
                    kb.setBaseValue(0.3);
                }
                // Heavy Bones: swim penalty.
                double swim = plugin.getSkillTreeManager().getNumericBonus(player, "swim-penalty");
                if (swim == 0.0 && !plugin.getSkillTreeManager().hasSkill(player, "DWARF_UTILITY_2")) {
                    player.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, dur, 0, false, false, false));
                }
            }
            case BLOOD_ORC -> {
                // Passives are event-driven (Adrenaline/Carnivore); nothing per-tick.
            }
            case UNDEAD -> {
                // Graveborn immunities.
                player.removePotionEffect(PotionEffectType.WITHER);
                player.removePotionEffect(PotionEffectType.POISON);
                // Nocturnal Predator.
                int light = player.getLocation().getBlock().getLightFromSky();
                if (isNight(player) || light < 7) {
                    player.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, dur, 0, false, false, false));
                    player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, dur, 0, false, false, false));
                }
                // Curse of the Sun.
                boolean helmet = player.getInventory().getHelmet() != null;
                String chestId = plugin.getCustomItemManager().identify(player.getInventory().getChestplate());
                String offId = plugin.getCustomItemManager().identify(player.getInventory().getItemInOffHand());
                boolean protectedFromSun = helmet || "SHADOW_CLOAK".equals(chestId) || "SHADE_UMBRELLA".equals(offId)
                        || "NECROTIC_SHROUD_HELMET".equals(plugin.getCustomItemManager().identify(player.getInventory().getHelmet()));
                if (isSunlight(player) && !protectedFromSun) {
                    double sunMult = plugin.getSkillTreeManager().getNumericBonus(player, "sun-damage");
                    if (sunMult == 0.0) {
                        sunMult = 1.0;
                    }
                    player.setFireTicks(20);
                    player.damage(1.0 * sunMult);
                    if (plugin.getSkillTreeManager().getNumericBonus(player, "sun-weakness") != 0.0) {
                        player.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, dur, 0, false, false, false));
                    }
                }
            }
            case DRAGONBORN -> {
                // Dragon Scales: natural armor (visualized via Resistance at low level).
                // Full armor is granted via attribute in SkillTreeManager; here we add fire resist.
                player.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, dur, 0, false, false, false));
                // Cold-Blooded Lethargy.
                if (isFreezingBiome(player)) {
                    if (plugin.getSkillTreeManager().getNumericBonus(player, "cold-penalty") == 0.0
                            && !plugin.getSkillTreeManager().hasSkill(player, "DRAGON_UTILITY_2")) {
                        player.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, dur, 0, false, false, false));
                        player.addPotionEffect(new PotionEffect(PotionEffectType.MINING_FATIGUE, dur, 0, false, false, false));
                    }
                }
            }
        }
    }

    private boolean isSunlight(Player player) {
        if (isNight(player)) {
            return false;
        }
        var loc = player.getLocation();
        // Direct sunlight: sky visible above.
        return loc.getBlock().getLightFromSky() > 12;
    }

    private boolean isFreezingBiome(Player player) {
        var biome = player.getLocation().getBlock().getBiome();
        String name = biome.key().value().toUpperCase();
        return name.contains("SNOW") || name.contains("ICE") || name.contains("FROZEN")
                || player.getLocation().getBlock().getType() == org.bukkit.Material.POWDER_SNOW;
    }

    private void renderResource(Player player, PlayerProfile p) {
        var cfg = plugin.getConfigManager().getRaceConfig(p.getRace());
        if (cfg == null) {
            return;
        }
        double max = plugin.getRaceManager().getResourceMax(player);
        String bar = ComponentUtil.progressBar(p.getResource(), max, 20);
        Component text = ComponentUtil.mm("<light_purple>" + cfg.resourceDisplayName() + "</light_purple> <aqua>" + bar + "</aqua>");
        if (plugin.getConfigManager().isUseActionbar()) {
            player.sendActionBar(text);
        } else {
            // BossBar fallback (persistent per-player bar stored on plugin).
            plugin.getBossBars().computeIfAbsent(player.getUniqueId(),
                    id -> net.kyori.adventure.bossbar.BossBar.bossBar(text, 1.0f,
                            net.kyori.adventure.bossbar.BossBar.Color.PURPLE,
                            net.kyori.adventure.bossbar.BossBar.Overlay.PROGRESS));
            var barObj = plugin.getBossBars().get(player.getUniqueId());
            barObj.name(text);
            barObj.progress((float) Math.max(0.0, Math.min(1.0, p.getResource() / Math.max(1.0, max))));
            player.showBossBar(barObj);
        }
    }
}
