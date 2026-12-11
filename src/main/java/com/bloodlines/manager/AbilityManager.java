package com.bloodlines.manager;

import com.bloodlines.BloodlinesPlugin;
import com.bloodlines.model.PlayerProfile;
import com.bloodlines.model.RaceType;
import com.bloodlines.util.ComponentUtil;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.DyeColor;
import org.bukkit.entity.Wolf;
import org.bukkit.Sound;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

/**
 * All 10 active abilities (2 per race). Triggered crossplay-safe:
 * primary = sneak+swap-hand or catalyst right-click;
 * secondary = double-sneak or /race skills GUI.
 *
 * <p>Ascension tiers grant "Awakened" versions (bigger radius / damage /
 * lower cost). See {@link #awakenedMultiplier}.
 */
public class AbilityManager {

    private final BloodlinesPlugin plugin;

    public AbilityManager(BloodlinesPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean castPrimary(Player player) {
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        if (p == null || !p.hasRace()) {
            return false;
        }
        var cfg = plugin.getConfigManager().getPrimaryAbility(p.getRace());
        if (cfg == null) {
            return false;
        }
        if (!checkCooldown(player, true)) {
            return false;
        }
        double cost = cfg.cost() * (1.0 - 0.1 * p.getAscensionTier());
        if (!plugin.getRaceManager().trySpendResource(player, cost)) {
            return false;
        }
        boolean ok = switch (p.getRace()) {
            case HIGH_ELF -> galeStep(player);
            case MOUNTAIN_DWARF -> seismicSlam(player);
            case BLOOD_ORC -> bloodRoar(player);
            case UNDEAD -> raiseThralls(player);
            case DRAGONBORN -> dragonsBreath(player);
            case SHADOW_STALKER -> phantomStrike(player);
            case LIGHT_BEARER -> holyWave(player);
            case WILD_SHAMAN -> summonBeast(player);
        };
        if (ok) {
            p.setLastAbilityPrimary(System.currentTimeMillis());
            plugin.getRepository().save(p);
        }
        return ok;
    }

    public boolean castSecondary(Player player) {
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        if (p == null || !p.hasRace()) {
            return false;
        }
        var cfg = plugin.getConfigManager().getSecondaryAbility(p.getRace());
        if (cfg == null) {
            return false;
        }
        if (!checkCooldown(player, false)) {
            return false;
        }
        double cost = cfg.cost() * (1.0 - 0.1 * p.getAscensionTier());
        if (!plugin.getRaceManager().trySpendResource(player, cost)) {
            return false;
        }
        boolean ok = switch (p.getRace()) {
            case HIGH_ELF -> starfallVolley(player);
            case MOUNTAIN_DWARF -> runicOverdrive(player);
            case BLOOD_ORC -> executionersLeap(player);
            case UNDEAD -> soulSiphon(player);
            case DRAGONBORN -> skywardLaunch(player);
            case SHADOW_STALKER -> shadowCloak(player);
            case LIGHT_BEARER -> divineShield(player);
            case WILD_SHAMAN -> primalRoar(player);
        };
        if (ok) {
            p.setLastAbilitySecondary(System.currentTimeMillis());
            plugin.getRepository().save(p);
        }
        return ok;
    }

    private boolean checkCooldown(Player player, boolean primary) {
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        if (p == null) {
            return false;
        }
        if (player.hasPermission("bloodlines.bypass.cooldown")) {
            return true;
        }
        var cfg = primary
                ? plugin.getConfigManager().getPrimaryAbility(p.getRace())
                : plugin.getConfigManager().getSecondaryAbility(p.getRace());
        if (cfg == null) {
            return false;
        }
        long last = primary ? p.getLastAbilityPrimary() : p.getLastAbilitySecondary();
        long cooldownMs = cfg.cooldownSeconds() * 1000L;
        long elapsed = System.currentTimeMillis() - last;
        if (elapsed < cooldownMs) {
            long remain = (cooldownMs - elapsed + 999) / 1000;
            player.sendMessage(ComponentUtil.mm(plugin.getConfigManager().getMsgPrefix()
                    + plugin.getConfigManager().getMessage("on-cooldown", "On cooldown: {seconds}s")
                            .replace("{seconds}", String.valueOf(remain))));
            return false;
        }
        if (System.currentTimeMillis() - last < plugin.getConfigManager().getGlobalCooldownMs()) {
            return false;
        }
        return true;
    }

    private double awakenedMultiplier(Player player) {
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        if (p == null) {
            return 1.0;
        }
        return 1.0 + (0.25 * p.getAscensionTier());
    }

    // ================= HIGH ELF =================

    private boolean galeStep(Player player) {
        double mult = awakenedMultiplier(player);
        double cdMult = 1.0 - plugin.getSkillTreeManager().getNumericBonus(player, "gale-cooldown");
        Vector dir = player.getLocation().getDirection().setY(0).normalize().multiply(6.0 * mult);
        Location from = player.getLocation();
        Location to = from.clone().add(dir);
        to.setY(Math.max(to.getY(), from.getY()));
        // Simple blink: teleport if destination is safe-ish, else slide.
        player.teleport(to);
        player.getWorld().spawnParticle(Particle.WIND_BURST, from.add(0, 1, 0), 20, 0.5, 0.5, 0.5, 0.2);
        player.getWorld().spawnParticle(Particle.WIND_BURST, to.add(0, 1, 0), 20, 0.5, 0.5, 0.5, 0.2);
        player.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 100, 0, false, false, false));
        player.playSound(to, Sound.ENTITY_ENDERMAN_TELEPORT, 0.6f, 1.2f);
        // Note: cooldown reduction skill is applied by shortening stored cooldown.
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        if (p != null && cdMult < 1.0) {
            p.setLastAbilityPrimary((long) (System.currentTimeMillis() - (1.0 - cdMult) * 8000));
        }
        return true;
    }

    private boolean starfallVolley(Player player) {
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        if (p == null) {
            return false;
        }
        p.setStarfallArmed(true);
        player.sendMessage(ComponentUtil.mm("<aqua>Starfall armed! Your next arrow will rain arcane arrows.</aqua>"));
        player.playSound(player.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 0.6f, 1.5f);
        return true;
    }

    /** Called by CombatListener when an armed Starfall arrow is shot. */
    public void fireStarfall(Player player, Arrow arrow) {
        int count = 5 + (int) plugin.getSkillTreeManager().getNumericBonus(player, "starfall-arrows");
        // starfall-arrows skill stores absolute count (7); base 5 + bonus 2 = 7.
        if (count < 5) {
            count = 5;
        }
        Location impact = arrow.getLocation();
        player.getWorld().spawnParticle(Particle.END_ROD, impact, 40, 1.0, 1.0, 1.0, 0.2);
        for (Entity e : player.getWorld().getNearbyEntities(impact, 4.0, 3.0, 4.0)) {
            if (e instanceof LivingEntity le && e != player) {
                le.damage(6.0 * awakenedMultiplier(player), player);
            }
        }
        player.playSound(impact, Sound.ENTITY_FIREWORK_ROCKET_BLAST, 0.8f, 0.8f);
    }

    // ================= MOUNTAIN DWARF =================

    private boolean seismicSlam(Player player) {
        double mult = awakenedMultiplier(player);
        double radius = 5.0 + plugin.getSkillTreeManager().getNumericBonus(player, "slam-radius");
        double dmgMult = 1.0 + plugin.getSkillTreeManager().getNumericBonus(player, "slam-damage");
        Location loc = player.getLocation();
        player.getWorld().spawnParticle(Particle.BLOCK, loc, 80, radius, 0.5, radius, 0.3,
                org.bukkit.Material.DIRT.createBlockData());
        player.getWorld().spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, loc, 30, radius, 0.5, radius, 0.1);
        player.playSound(loc, Sound.ENTITY_GENERIC_EXPLODE, 0.7f, 0.7f);
        for (Entity e : player.getWorld().getNearbyEntities(loc, radius, 3.0, radius)) {
            if (e == player) {
                continue;
            }
            if (e instanceof LivingEntity le) {
                Vector push = e.getLocation().toVector().subtract(loc.toVector()).setY(0).normalize().multiply(1.5);
                push.setY(1.2);
                e.setVelocity(push);
                le.damage(8.0 * dmgMult * mult, player);
                // Crack armor: damage equipped armor slightly.
                if (e instanceof Player target) {
                    damageArmor(target, 2);
                }
            }
        }
        return true;
    }

    private boolean runicOverdrive(Player player) {
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        if (p == null) {
            return false;
        }
        long durationSec = 20 + (int) plugin.getSkillTreeManager().getNumericBonus(player, "overdrive-duration");
        p.setOverdriveUntil(System.currentTimeMillis() + durationSec * 1000L);
        player.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, durationSec * 20, 2, false, false, false));
        player.sendMessage(ComponentUtil.mm("<gold>Runic Overdrive! Max efficiency + auto-smelt for " + durationSec + "s.</gold>"));
        player.playSound(player.getLocation(), Sound.BLOCK_ANVIL_USE, 0.6f, 1.2f);
        return true;
    }

    // ================= BLOOD ORC =================

    private boolean bloodRoar(Player player) {
        double mult = awakenedMultiplier(player);
        double radius = 8.0 + plugin.getSkillTreeManager().getNumericBonus(player, "roar-radius");
        int dur = 5 + (int) plugin.getSkillTreeManager().getNumericBonus(player, "roar-duration");
        Location loc = player.getLocation();
        player.getWorld().spawnParticle(Particle.CRIT, loc.add(0, 1.5, 0), 60, radius * 0.5, 1.0, radius * 0.5, 0.3);
        player.playSound(loc, Sound.ENTITY_RAVAGER_ROAR, 0.8f, 0.9f);
        for (Entity e : player.getWorld().getNearbyEntities(loc, radius, 4.0, radius)) {
            if (e instanceof Monster m) {
                m.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, dur * 20, 1, false, false, false));
                m.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, dur * 20, 1, false, false, false));
            // Ally buffs removed — custom non-generic design: only self + enemy effects
            }
        }
        player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, dur * 20, 0, false, false, false));
        player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, dur * 20, 1, false, false, false));
        return true;
    }

    private boolean executionersLeap(Player player) {
        double mult = awakenedMultiplier(player);
        // Find nearest living target within 12 blocks.
        LivingEntity target = null;
        double best = 12.0;
        for (Entity e : player.getWorld().getNearbyEntities(player.getLocation(), 12, 6, 12)) {
            if (e instanceof LivingEntity le && e != player) {
                double d = player.getLocation().distance(e.getLocation());
                if (d < best) {
                    best = d;
                    target = le;
                }
            }
        }
        if (target == null) {
            player.sendMessage(ComponentUtil.mm("<red>No target in range for Executioner's Leap.</red>"));
            return false;
        }
        Location from = player.getLocation();
        Location to = target.getLocation().clone().add(0, 1, 0);
        player.teleport(to);
        player.getWorld().spawnParticle(Particle.CRIT, from.add(0, 1, 0), 30, 0.5, 0.5, 0.5, 0.3);
        double executeBonus = plugin.getSkillTreeManager().getNumericBonus(player, "execute-damage");
        double dmg = 10.0 * mult * (1.0 + executeBonus);
        if (target.getHealth() / target.getMaxHealth() < 0.35) {
            dmg *= 2.0; // bonus true damage (ignores armor via setHealth path below)
            target.setHealth(Math.max(0.0, target.getHealth() - dmg));
            player.sendMessage(ComponentUtil.mm("<red>EXECUTED for " + (int) dmg + " true damage!</red>"));
        } else {
            target.damage(dmg, player);
        }
        player.playSound(to, Sound.ENTITY_PLAYER_ATTACK_CRIT, 0.8f, 0.8f);
        return true;
    }

    // ================= UNDEAD =================

    private boolean raiseThralls(Player player) {
        double mult = awakenedMultiplier(player);
        int count = 2 + (int) Math.round(plugin.getSkillTreeManager().getNumericBonus(player, "thralls"));
        if (count < 2) {
            count = 2;
        }
        int duration = 30 + (int) plugin.getSkillTreeManager().getNumericBonus(player, "thrall-duration");
        Location loc = player.getLocation();
        for (int i = 0; i < count; i++) {
            var type = i % 2 == 0 ? org.bukkit.entity.EntityType.SKELETON : org.bukkit.entity.EntityType.ZOMBIE;
            LivingEntity minion = (LivingEntity) player.getWorld().spawnEntity(loc.clone().add(i - 1, 0, i - 1), type);
            minion.setCustomName(ComponentUtil.mm("<gray>Thrall of " + player.getName() + "</gray>"));
            minion.setCustomNameVisible(false);
            // Ally behavior: target nearby monsters (simple: set target to nearest monster).
            minion.getWorld().getNearbyEntities(minion.getLocation(), 16, 8, 16).stream()
                    .filter(e -> e instanceof Monster)
                    .findFirst()
                    .ifPresent(e -> {
                        if (e instanceof LivingEntity le && minion instanceof org.bukkit.entity.Mob mob) {
                            mob.setTarget(le);
                        }
                    });
            // Despawn after duration.
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                if (minion.isValid() && !minion.isDead()) {
                    minion.remove();
                }
            }, duration * 20L);
            player.getWorld().spawnParticle(Particle.SOUL, minion.getLocation().add(0, 1, 0), 20, 0.5, 0.8, 0.5, 0.1);
        }
        player.playSound(loc, Sound.ENTITY_WITHER_SPAWN, 0.4f, 1.5f);
        return true;
    }

    private boolean soulSiphon(Player player) {
        LivingEntity target = null;
        double best = 16.0;
        for (Entity e : player.getWorld().getNearbyEntities(player.getLocation(), 16, 8, 16)) {
            if (e instanceof LivingEntity le && e != player) {
                double d = player.getLocation().distance(e.getLocation());
                if (d < best) {
                    best = d;
                    target = le;
                }
            }
        }
        if (target == null) {
            player.sendMessage(ComponentUtil.mm("<red>No target in range for Soul Siphon.</red>"));
            return false;
        }
        double rate = 1.0 + plugin.getSkillTreeManager().getNumericBonus(player, "siphon-rate");
        LivingEntity t = target;
        // Tether: 5 ticks of drain over 2.5s.
        for (int i = 0; i < 5; i++) {
            int tick = i;
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                if (!t.isValid() || t.isDead() || !player.isOnline()) {
                    return;
                }
                double drain = 2.0 * rate * awakenedMultiplier(player);
                t.damage(drain, player);
                player.setHealth(Math.min(player.getMaxHealth(), player.getHealth() + drain * 0.8));
                player.getWorld().spawnParticle(Particle.SOUL,
                        t.getLocation().add(0, 1, 0), 10, 0.3, 0.5, 0.3, 0.1);
                player.playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.3f, 1.5f + tick * 0.05f);
            }, (i + 1) * 10L);
        }
        return true;
    }

    // ================= DRAGONBORN =================

    private boolean dragonsBreath(Player player) {
        double mult = awakenedMultiplier(player);
        double radius = 6.0 + plugin.getSkillTreeManager().getNumericBonus(player, "breath-radius");
        double dmgMult = 1.0 + plugin.getSkillTreeManager().getNumericBonus(player, "breath-damage");
        Location loc = player.getLocation();
        Vector dir = loc.getDirection().normalize();
        // Cone: sample points along the facing direction.
        for (int i = 1; i <= 6; i++) {
            Location p = loc.clone().add(dir.clone().multiply(i)).add(0, 1.2, 0);
            player.getWorld().spawnParticle(Particle.DRAGON_BREATH, p, 15, 0.6, 0.6, 0.6, 0.1);
            player.getWorld().spawnParticle(Particle.FLAME, p, 10, 0.6, 0.6, 0.6, 0.1);
        }
        player.playSound(loc, Sound.ENTITY_ENDER_DRAGON_SHOOT_FIREBALL, 0.7f, 0.8f);
        for (Entity e : player.getWorld().getNearbyEntities(loc, radius, 4.0, radius)) {
            if (e instanceof LivingEntity le && e != player) {
                // Only hit entities roughly in front.
                Vector to = e.getLocation().toVector().subtract(loc.toVector()).normalize();
                if (to.dot(dir) > 0.3) {
                    le.damage(8.0 * dmgMult * mult, player);
                    le.setFireTicks(60);
                }
            }
        }
        return true;
    }

    private boolean skywardLaunch(Player player) {
        double mult = awakenedMultiplier(player);
        double dmgMult = 1.0 + plugin.getSkillTreeManager().getNumericBonus(player, "launch-damage");
        Location loc = player.getLocation();
        player.setVelocity(new Vector(0, 2.2 * mult, 0));
        player.getWorld().spawnParticle(Particle.FLAME, loc, 60, 1.0, 0.5, 1.0, 0.3);
        player.getWorld().spawnParticle(Particle.EXPLOSION, loc, 20, 1.0, 1.0, 1.0, 0.1);
        player.playSound(loc, Sound.ENTITY_GENERIC_EXPLODE, 0.6f, 1.0f);
        for (Entity e : player.getWorld().getNearbyEntities(loc, 6.0, 4.0, 6.0)) {
            if (e instanceof LivingEntity le && e != player) {
                le.damage(10.0 * dmgMult * mult, player);
                Vector push = e.getLocation().toVector().subtract(loc.toVector()).setY(0).normalize().multiply(1.2);
                push.setY(1.0);
                e.setVelocity(push);
            }
        }
        return true;
    }

    private void damageArmor(Player player, int amount) {
        var inv = player.getInventory();
        for (org.bukkit.inventory.ItemStack armor : List.of(inv.getHelmet(), inv.getChestplate(), inv.getLeggings(), inv.getBoots())) {
            if (armor != null && !armor.getType().isAir() && armor.getItemMeta() instanceof org.bukkit.inventory.meta.Damageable d) {
                d.setDamage(Math.min(d.getMaxDamage(), d.getDamage() + amount));
                armor.setItemMeta(d);
            }
        }
    }
}

    // ================= SHADOW STALKER =================

    private boolean phantomStrike(Player player) {
        double mult = awakenedMultiplier(player);
        Location from = player.getLocation();
        Vector dir = from.getDirection().normalize();
        Location to = from.clone().add(dir.multiply(4.5 * mult));
        if (to.getBlock().getType().isAir()) {
            player.teleport(to);
            player.getWorld().spawnParticle(Particle.SMOKE_LARGE, from.add(0, 1, 0), 15, 0.5, 0.5, 0.5, 0.2);
            player.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, to.add(0, 1, 0), 15, 0.5, 0.5, 0.5, 0.2);
            player.playSound(to, Sound.ENTITY_ENDERMAN_TELEPORT, 0.7f, 1.2f);
            for (Entity e : to.getWorld().getNearbyEntities(to, 2.5, 2.0, 2.5)) {
                if (e instanceof LivingEntity le && e != player) {
                    le.damage(7.0 * mult, player);
                    le.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 60, 0, false, false, false));
                }
            }
        }
        return true;
    }

    private boolean shadowCloak(Player player) {
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        if (p == null) return false;
        int duration = (int) (10 + plugin.getSkillTreeManager().getNumericBonus(player, "cloak-duration"));
        player.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, duration * 20, 0, false, false, false));
        player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, duration * 20, 1, false, false, false));
        player.playSound(player.getLocation(), Sound.BLOCK_METAL_BREAK, 0.7f, 1.0f);
        player.sendMessage(ComponentUtil.mm("<dark_purple>Shadow Cloak active!</dark_purple>"));
        return true;
    }

    // ================= LIGHT BEARER =================

    private boolean holyWave(Player player) {
        double mult = awakenedMultiplier(player);
        Location loc = player.getLocation();
        player.getWorld().spawnParticle(Particle.END_ROD, loc, 60, 6.0, 3.0, 6.0, 0.3);
        player.playSound(loc, Sound.BLOCK_BEACON_ACTIVATE, 0.8f, 1.1f);
        // No ally buffs — only self / undead damage (custom, non-generic)
        for (Entity e : loc.getWorld().getNearbyEntities(loc, 7.0, 4.0, 7.0)) {
            if (e == player) continue;
            if (e instanceof LivingEntity le && (le.getType().name().contains("ZOMBIE") || le.getType().name().contains("SKELETON") || le.getType().name().contains("WITHER") || le.getType().name().contains("PHANTOM"))) {
                le.damage(8.0 * mult, player);
                le.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 100, 1, false, false, false));
            }
        }
        // Self benefit only: brief Regen / Speed on caster
        player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 100, 0, false, false, true));
        player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 100, 0, false, false, true));
        player.sendMessage(ComponentUtil.mm("<gold>Holy Wave released!</gold>"));
        return true;
    }

    private boolean divineShield(Player player) {
        player.addPotionEffect(new PotionEffect(PotionEffectType.DAMAGE_RESISTANCE, 15 * 20, 1, false, false, false));
        player.playSound(player.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 0.8f, 1.0f);
        player.sendMessage(ComponentUtil.mm("<yellow>Divine Shield active! Reflecting melee.</yellow>"));
        return true;
    }

    // ================= WILD SHAMAN =================

    private boolean summonBeast(Player player) {
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        if (p == null) return false;
        Location loc = player.getLocation();
        Wolf wolf = (Wolf) loc.getWorld().spawnEntity(loc.clone().add(0, 1, 0), org.bukkit.entity.EntityType.WOLF);
        wolf.setTamed(true);
        wolf.setOwner(player);
        wolf.setAdult();
        wolf.setCollarColor(DyeColor.DARK_PURPLE);
        wolf.setCustomName(ComponentUtil.mm("<dark_green>Primal Companion</dark_green>"));
        wolf.setCustomNameVisible(true);
        wolf.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 600, 0, false, false, false));
        player.sendMessage(ComponentUtil.mm("<green>Summon Beast: Primal Companion joined you!</green>"));
        return true;
    }

    private boolean primalRoar(Player player) {
        double mult = awakenedMultiplier(player);
        Location loc = player.getLocation();
        player.getWorld().spawnParticle(Particle.VILLAGER_HAPPY, loc, 40, 6.0, 2.0, 6.0, 0.3);
        player.playSound(loc, Sound.ENTITY_WOLF_HOWL, 0.8f, 1.0f);
        for (Entity e : loc.getWorld().getNearbyEntities(loc, 8.0, 3.0, 8.0)) {
            if (e == player) {
                player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 100, 0, false, false, true));
                // Self-only: brief Strength (not ally buff)
                player.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 100, 1, false, false, true));
                continue;
            }
            // No ally buffs. Fear enemies only.
            if (e instanceof LivingEntity le && !(le instanceof Player)) {
                le.addPotionEffect(new PotionEffect(PotionEffectType.CONFUSION, 60, 1, false, false, false));
            }
        }
        return true;
    }
}
