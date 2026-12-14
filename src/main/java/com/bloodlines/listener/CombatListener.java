package com.bloodlines.listener;

import com.bloodlines.BloodlinesPlugin;
import com.bloodlines.model.PlayerProfile;
import com.bloodlines.model.RaceType;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.util.Vector;
import org.bukkit.potion.PotionEffectType;

/**
 * Combat modifiers: Adrenaline Rush, Frail Constitution, Arcane
 * Susceptibility, Dragon Scales, Cold-Blooded, bleed, lifesteal,
 * Starfall Volley, boss damage tracking, XP/resource on kills.
 */
public class CombatListener implements Listener {

    private final BloodlinesPlugin plugin;

    public CombatListener(BloodlinesPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onDamageByEntity(EntityDamageByEntityEvent event) {
        Entity damager = event.getDamager();
        Entity victim = event.getEntity();

        // --- Attacker is a Bloodlines player ---
        if (damager instanceof Player attacker) {
            PlayerProfile p = plugin.getRaceManager().getProfile(attacker);
            if (p != null && p.hasRace()) {
                // Adrenaline Rush: +up to 35% as missing HP increases.
                if (p.getRace() == RaceType.BLOOD_ORC) {
                    double missing = 1.0 - (attacker.getHealth() / attacker.getMaxHealth());
                    double bonus = Math.min(0.35, missing * 0.5)
                            + plugin.getSkillTreeManager().getNumericBonus(attacker, "adrenaline-bonus");
                    event.setDamage(event.getDamage() * (1.0 + bonus));
                    plugin.getRaceManager().addResource(attacker, event.getDamage() * 0.3);
                }
                // Dwarf Runebound Edge.
                if (p.getRace() == RaceType.MOUNTAIN_DWARF) {
                    double heat = p.getResource();
                    if (heat > 50) {
                        event.setDamage(event.getDamage()
                                * (1.0 + plugin.getSkillTreeManager().getNumericBonus(attacker, "heat-damage")));
                    }
                }
                // Elf bow damage skill.
                if (p.getRace() == RaceType.HIGH_ELF && damager instanceof Player) {
                    // Arrow damage handled in EntityShootBowEvent; melee untouched.
                }
                // Gorehowl bleed.
                String heldId = plugin.getCustomItemManager().identify(attacker.getInventory().getItemInMainHand());
                if ("GOREHOWL_CLEAVER".equals(heldId) && victim instanceof LivingEntity le) {
                    applyBleed(le, attacker);
                }
                // Soulreaper lifesteal.
                if ("SOULREAPER_SCYTHE".equals(heldId)) {
                    double heal = event.getDamage() * 0.15;
                    attacker.setHealth(Math.min(attacker.getMaxHealth(), attacker.getHealth() + heal));
                }
                // Wyrmfire explosive cleave (Fire Aspect is via enchant).
                if ("WYRMFIRE_GREATSWORD".equals(heldId)) {
                    attacker.getWorld().spawnParticle(org.bukkit.Particle.FLAME,
                            victim.getLocation().add(0, 1, 0), 15, 0.5, 0.5, 0.5, 0.1);
                }
                // Shadowfang Dagger: directional backstab — lifesteal + blind if hitting from behind.
                if ("SHADOWFANG_DAGGER".equals(heldId) && attacker instanceof LivingEntity attackerEnt && victim instanceof LivingEntity) {
                    Vector attackDir = attacker.getLocation().getDirection();
                    Vector toVictim = victim.getLocation().toVector().subtract(attacker.getLocation().toVector());
                    double angle = Math.acos(Math.max(-1.0, Math.min(1.0, attackDir.dot(toVictim.normalize()))));
                    if (Math.toDegrees(angle) > 135.0) {
                        double bonus = event.getDamage() * 0.30;
                        event.setDamage(event.getDamage() + bonus);
                        attacker.setHealth(Math.min(attacker.getMaxHealth(), attacker.getHealth() + bonus * 0.25));
                        if (victim instanceof LivingEntity le) {
                            le.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 60, 0, false, false, false));
                        }
                    }
                }
                // Earthbreaker Warhammer: frontal hit = distant shockwave (custom directional)
                if ("EARTHBREAKER_WARHAMMER".equals(heldId) && attacker instanceof LivingEntity) {
                    Vector attackDir = attacker.getLocation().getDirection();
                    Vector toVictim = victim.getLocation().toVector().subtract(attacker.getLocation().toVector());
                    double angle = Math.acos(Math.max(-1.0, Math.min(1.0, attackDir.dot(toVictim.normalize()))));
                    if (Math.toDegrees(angle) < 45.0) {
                        for (Entity nearby : attacker.getWorld().getNearbyEntities(attacker.getLocation(), 3.0, 2.0, 3.0)) {
                            if (nearby != attacker && nearby != victim && nearby instanceof LivingEntity le) {
                                le.damage(4.0, attacker);
                            }
                        }
                        attacker.getWorld().spawnParticle(org.bukkit.Particle.BLOCK, victim.getLocation(), 20, 1.0, 0.5, 1.0, 0.2, org.bukkit.Material.STONE.createBlockData());
                    }
                }
                // Boss damage tracking.
                if (victim instanceof LivingEntity le && plugin.getEndgameManager().isBoss(le.getUniqueId())) {
                    plugin.getEndgameManager().recordBossDamage(attacker, event.getDamage());
                }
            }
        }

        // --- Victim is a Bloodlines player ---
        if (victim instanceof Player defender) {
            PlayerProfile p = plugin.getRaceManager().getProfile(defender);
            if (p != null && p.hasRace()) {
                // Frail Constitution: +15% axe/blunt damage taken.
                if (p.getRace() == RaceType.HIGH_ELF && damager instanceof Player atk) {
                    var held = atk.getInventory().getItemInMainHand();
                    if (held != null && held.getType().name().contains("AXE")) {
                        event.setDamage(event.getDamage() * 1.15);
                    }
                }
                // Arcane Susceptibility: +25% magic/potion/dragon-breath damage.
                if (p.getRace() == RaceType.BLOOD_ORC) {
                    if (isMagicDamage(event)) {
                        event.setDamage(event.getDamage() * 1.25);
                    }
                }
                // Cold-Blooded: +25% freezing/trident damage.
                if (p.getRace() == RaceType.DRAGONBORN) {
                    if (event.getCause() == EntityDamageEvent.DamageCause.FREEZE
                            || event.getCause() == EntityDamageEvent.DamageCause.PROJECTILE) {
                        event.setDamage(event.getDamage() * 1.25);
                    }
                }
                // Jagged Boneplate thorns + rage generation.
                String chestId = plugin.getCustomItemManager().identify(defender.getInventory().getChestplate());
                if ("JAGGED_BONEPLATE_CHESTPLATE".equals(chestId) && damager instanceof LivingEntity le) {
                    le.damage(2.0, defender);
                    plugin.getRaceManager().addResource(defender, 2.0);
                }
                // Dwarf Forge Heat on taking melee hits.
                if (p.getRace() == RaceType.MOUNTAIN_DWARF && event.getCause() == EntityDamageEvent.DamageCause.ENTITY_ATTACK) {
                    plugin.getRaceManager().addResource(defender, 1.0);
                }
                // Orc Bloodlust on taking damage.
                if (p.getRace() == RaceType.BLOOD_ORC) {
                    plugin.getRaceManager().addResource(defender, event.getDamage() * 0.2);
                }
            }
        }
    }

    private boolean isMagicDamage(EntityDamageByEntityEvent event) {
        if (event.getCause() == EntityDamageEvent.DamageCause.MAGIC
                || event.getCause() == EntityDamageEvent.DamageCause.DRAGON_BREATH
                || event.getCause() == EntityDamageEvent.DamageCause.POISON
                || event.getCause() == EntityDamageEvent.DamageCause.WITHER) {
            return true;
        }
        // Potion-effect damage: check if damager applied a harmful effect recently.
        return false;
    }

    private void applyBleed(LivingEntity victim, Player attacker) {
        // 4 ticks of 1.0 damage over 2s.
        for (int i = 0; i < 4; i++) {
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                if (victim.isValid() && !victim.isDead()) {
                    victim.damage(1.0, attacker);
                    victim.getWorld().spawnParticle(org.bukkit.Particle.CRIT,
                            victim.getLocation().add(0, 1, 0), 5, 0.3, 0.3, 0.3, 0.1);
                }
            }, (i + 1) * 10L);
        }
    }

    @EventHandler
    public void onBowShoot(EntityShootBowEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        if (p == null || !p.hasRace()) {
            return;
        }
        if (!(event.getProjectile() instanceof Arrow arrow)) {
            return;
        }
        // Elf Keen Sight: bonus velocity.
        if (p.getRace() == RaceType.HIGH_ELF) {
            double velBonus = 0.15 + plugin.getSkillTreeManager().getNumericBonus(player, "bow-velocity");
            arrow.setVelocity(arrow.getVelocity().multiply(1.0 + velBonus));
            arrow.setGlowing(true);
        }
        // Starfall Volley.
        if (p.isStarfallArmed()) {
            p.setStarfallArmed(false);
            plugin.getAbilityManager().fireStarfall(player, arrow);
        }
    }

    @EventHandler
    public void onDeath(EntityDeathEvent event) {
        LivingEntity dead = event.getEntity();
        // Boss kill hook.
        if (plugin.getEndgameManager().isBoss(dead.getUniqueId())) {
            plugin.getEndgameManager().onBossKilled(dead);
        }
        Player killer = dead.getKiller();
        if (killer == null) {
            return;
        }
        PlayerProfile p = plugin.getRaceManager().getProfile(killer);
        if (p == null || !p.hasRace()) {
            return;
        }
        // Race XP for kills.
        double xp = dead instanceof Monster ? 8.0 : 5.0;
        plugin.getRaceManager().awardXp(killer, xp, "kill");
        // Undead Soul Essence from living mobs/players.
        if (p.getRace() == RaceType.UNDEAD && !(dead instanceof org.bukkit.entity.Skeleton)
                && !(dead instanceof org.bukkit.entity.Zombie)) {
            double gain = 5.0 + plugin.getSkillTreeManager().getNumericBonus(killer, "soul-per-kill");
            plugin.getRaceManager().addResource(killer, gain);
        }
        // Orc Bloodlust on kill.
        if (p.getRace() == RaceType.BLOOD_ORC) {
            plugin.getRaceManager().addResource(killer, 5.0);
        }
        // Quest hooks.
        plugin.getQuestManager().addProgress(killer, "KILL", 1);
        if (dead.getWorld().getEnvironment() == org.bukkit.World.Environment.NETHER) {
            plugin.getQuestManager().addProgress(killer, "KILL_NETHER", 1);
        }
        if (dead.getWorld().getEnvironment() == org.bukkit.World.Environment.THE_END) {
            plugin.getQuestManager().addProgress(killer, "KILL_END", 1);
        }
        if (dead instanceof org.bukkit.entity.Warden) {
            plugin.getQuestManager().addProgress(killer, "BOSS_KILL", 1);
        }
        // Melee kill (Orc).
        if (p.getRace() == RaceType.BLOOD_ORC) {
            plugin.getQuestManager().addProgress(killer, "MELEE_KILL", 1);
        }
    }

    @EventHandler
    public void onPlayerDeath(org.bukkit.event.entity.PlayerDeathEvent event) {
        Player dead = event.getEntity();
        Player killer = dead.getKiller();
        if (killer != null) {
            plugin.getQuestManager().addProgress(killer, "PVP_WIN", 1);
            PlayerProfile p = plugin.getRaceManager().getProfile(killer);
            if (p != null && p.getRace() == RaceType.UNDEAD) {
                plugin.getRaceManager().addResource(killer, 10.0);
            }
        }
    }

    @EventHandler
    public void onFall(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        if (event.getCause() != EntityDamageEvent.DamageCause.FALL) {
            return;
        }
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        if (p == null || !p.hasRace()) {
            return;
        }
        // Nature's Grace: no fall damage on leaves/grass.
        if (p.getRace() == RaceType.HIGH_ELF) {
            var below = player.getLocation().clone().subtract(0, 1, 0).getBlock();
            if (below.getType().name().contains("LEAVES") || below.getType().name().contains("GRASS")
                    || below.getType().name().contains("VINE")) {
                event.setCancelled(true);
                return;
            }
            if (plugin.getSkillTreeManager().getNumericBonus(player, "fall-immunity") > 0) {
                event.setCancelled(true);
                return;
            }
        }
        // Winged Momentum: reduced fall damage.
        if (p.getRace() == RaceType.DRAGONBORN) {
            event.setDamage(event.getDamage() * 0.5);
        }
    }
}
