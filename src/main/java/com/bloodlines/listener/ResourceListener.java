package com.bloodlines.listener;

import com.bloodlines.BloodlinesPlugin;
import com.bloodlines.model.PlayerProfile;
import com.bloodlines.model.RaceType;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityToggleGlideEvent;
import org.bukkit.event.inventory.FurnaceSmeltEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * Resource + XP generation: mining, smelting, eating, flying, exploring,
 * enchanting (Orc penalty), Elytra (Dwarf penalty), Earthbreaker 3x3.
 */
public class ResourceListener implements Listener {

    private final BloodlinesPlugin plugin;

    public ResourceListener(BloodlinesPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onBlockBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        if (p == null || !p.hasRace()) {
            return;
        }
        var block = event.getBlock();
        Material type = block.getType();
        boolean isOre = type.name().contains("ORE") || type == Material.ANCIENT_DEBRIS;

        // Earthbreaker 3x3 mining (sneak + mine with warhammer).
        String heldId = plugin.getCustomItemManager().identify(player.getInventory().getItemInMainHand());
        if ("EARTHBREAKER_WARHAMMER".equals(heldId) && player.isSneaking()) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dy == 0 && dz == 0) {
                            continue;
                        }
                        var b = block.getRelative(dx, dy, dz);
                        if (b.getType() != Material.AIR && b.getType() != Material.BEDROCK
                                && b.getType() != Material.BARRIER) {
                            b.breakNaturally(player.getInventory().getItemInMainHand(), true);
                        }
                    }
                }
            }
        }

        // Dwarf Stoneborn: +25% bonus ore drops.
        if (p.getRace() == RaceType.MOUNTAIN_DWARF && isOre) {
            double bonus = 0.25 + plugin.getSkillTreeManager().getNumericBonus(player, "deep-ore-bonus");
            if (block.getY() < 0) {
                bonus += plugin.getSkillTreeManager().getNumericBonus(player, "deep-ore-bonus");
            }
            if (plugin.getRandom().nextDouble() < bonus) {
                // Drop an extra ore item.
                var drops = block.getDrops(player.getInventory().getItemInMainHand());
                for (ItemStack d : drops) {
                    player.getWorld().dropItemNaturally(block.getLocation(), d);
                }
            }
            plugin.getRaceManager().addResource(player, 2.0);
            plugin.getRaceManager().awardXp(player, 2.0, "mine-ore");
            if (block.getY() < 16) {
                plugin.getQuestManager().addProgress(player, "MINE_DEEP", 1);
            }
            if (block.getWorld().getEnvironment() == org.bukkit.World.Environment.NETHER) {
                plugin.getQuestManager().addProgress(player, "MINE_NETHER", 1);
            }
        }
        // General mining XP + quest.
        plugin.getRaceManager().awardXp(player, 0.5, "mine");
        plugin.getQuestManager().addProgress(player, "MINE", 1);

        // Runic Overdrive auto-smelt.
        if (p.isOverdriveActive() && isOre) {
            autoSmelt(player, block.getType());
        }
    }

    private void autoSmelt(Player player, Material ore) {
        Material smelted = switch (ore) {
            case IRON_ORE, DEEPSLATE_IRON_ORE -> Material.IRON_INGOT;
            case GOLD_ORE, DEEPSLATE_GOLD_ORE -> Material.GOLD_INGOT;
            case COPPER_ORE, DEEPSLATE_COPPER_ORE -> Material.COPPER_INGOT;
            case ANCIENT_DEBRIS -> Material.NETHERITE_SCRAP;
            default -> null;
        };
        if (smelted != null) {
            player.getInventory().addItem(new ItemStack(smelted)).values()
                    .forEach(leftover -> player.getWorld().dropItemNaturally(player.getLocation(), leftover));
        }
    }

    @EventHandler
    public void onSmelt(FurnaceSmeltEvent event) {
        // Attribute smelting to nearby Dwarves (best-effort: nearest dwarf within 5 blocks).
        var loc = event.getBlock().getLocation();
        for (Player player : loc.getWorld().getPlayers()) {
            PlayerProfile p = plugin.getRaceManager().getProfile(player);
            if (p != null && p.getRace() == RaceType.MOUNTAIN_DWARF
                    && player.getLocation().distance(loc) < 5.0) {
                plugin.getRaceManager().addResource(player, 1.0);
                plugin.getQuestManager().addProgress(player, "SMELT", 1);
                break;
            }
        }
    }

    @EventHandler
    public void onConsume(PlayerItemConsumeEvent event) {
        Player player = event.getPlayer();
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        if (p == null || !p.hasRace()) {
            return;
        }
        Material food = event.getItem().getType();
        plugin.getQuestManager().addProgress(player, "EAT", 1);
        if (p.getRace() == RaceType.BLOOD_ORC) {
            boolean isMeat = food.name().contains("BEEF") || food.name().contains("PORK")
                    || food.name().contains("CHICKEN") || food.name().contains("MUTTON")
                    || food.name().contains("RABBIT") || food.name().contains("FISH")
                    || food == Material.ROTTEN_FLESH;
            boolean isVeg = food == Material.BREAD || food.name().contains("CARROT")
                    || food.name().contains("POTATO") || food.name().contains("BEET")
                    || food.name().contains("APPLE") || food.name().contains("BERRIES");
            if (isMeat) {
                double bonus = 1.0 + plugin.getSkillTreeManager().getNumericBonus(player, "meat-bonus");
                player.setFoodLevel(Math.min(20, player.getFoodLevel() + (int) (4 * bonus)));
                player.setSaturation(Math.min(20f, player.getSaturation() + 4f * (float) bonus));
                player.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 200, 0, false, false, false));
                plugin.getQuestManager().addProgress(player, "EAT_MEAT", 1);
            } else if (isVeg) {
                // Half nutrition.
                player.setFoodLevel(Math.max(0, player.getFoodLevel() - 1));
                player.setSaturation(Math.max(0f, player.getSaturation() - 1f));
            }
        }
    }

    @EventHandler
    public void onGlide(EntityToggleGlideEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        if (p == null || !p.hasRace()) {
            return;
        }
        // Heavy Bones: Elytra ineffective until Ascension (or skill).
        if (p.getRace() == RaceType.MOUNTAIN_DWARF && event.isGliding()) {
            double eff = plugin.getSkillTreeManager().getNumericBonus(player, "elytra-efficiency");
            if (p.getAscensionTier() < 1 && eff <= 0) {
                event.setCancelled(true);
                player.sendMessage(com.bloodlines.util.ComponentUtil.mm(
                        "<red>Heavy Bones: your Elytra is ineffective until Ascension.</red>"));
            }
        }
        if (p.getRace() == RaceType.DRAGONBORN) {
            plugin.getQuestManager().addProgress(player, "FLY", 10);
        }
    }

    @EventHandler
    public void onMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        if (p == null || !p.hasRace()) {
            return;
        }
        if (!event.hasChangedPosition()) {
            return;
        }
        double dist = event.getFrom().distance(event.getTo());
        // Throttle quest travel to avoid spam: only every ~1 block.
        if (dist > 1.0) {
            plugin.getQuestManager().addProgress(player, "TRAVEL", (int) dist);
        }
        // Dragonborn altitude XP.
        if (p.getRace() == RaceType.DRAGONBORN && event.getTo().getY() > 150) {
            plugin.getRaceManager().awardXp(player, 0.2, "altitude");
            plugin.getRaceManager().addResource(player, 0.1);
            if (event.getTo().getY() > 200 && plugin.getRandom().nextDouble() < 0.05) {
                plugin.getQuestManager().addProgress(player, "ALTITUDE", 1);
            }
        }
        // Elf long-range bow XP is handled in CombatListener via kills; add explore XP.
        if (plugin.getRandom().nextDouble() < 0.01) {
            plugin.getRaceManager().awardXp(player, 0.5, "explore");
        }
    }

    @EventHandler
    public void onEnchant(org.bukkit.event.enchantment.EnchantItemEvent event) {
        Player player = event.getEnchanter();
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        if (p == null || !p.hasRace()) {
            return;
        }
        // Arcane Susceptibility: enchanting costs +50% XP levels.
        if (p.getRace() == RaceType.BLOOD_ORC) {
            int extra = Math.max(1, event.getExpLevelCost() / 2);
            event.setExpLevelCost(event.getExpLevelCost() + extra);
        }
    }

    @EventHandler
    public void onCraft(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        // Best-effort craft quest hook (click in crafting inventory).
        if (event.getView().getType() == org.bukkit.event.inventory.InventoryType.CRAFTING
                && event.getCurrentItem() != null && !event.getCurrentItem().getType().isAir()) {
            plugin.getQuestManager().addProgress(player, "CRAFT", 1);
        }
    }
}
