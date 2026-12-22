package com.bloodlines.listener;

import com.bloodlines.BloodlinesPlugin;
import com.bloodlines.gui.GuiHolder;
import com.bloodlines.model.PlayerProfile;
import com.bloodlines.model.SkillNode;
import com.bloodlines.util.ComponentUtil;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.ItemStack;

/**
 * Routes all Bloodlines chest GUI clicks. Bedrock-safe: plain item names,
 * lore progress bars, click-to-unlock — no custom fonts.
 */
public class GuiListener implements Listener {

    private final BloodlinesPlugin plugin;

    public GuiListener(BloodlinesPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof GuiHolder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType().isAir()) {
            return;
        }
        switch (holder.getType()) {
            case HUB -> handleHub(player, clicked);
            case SKILLS -> handleSkills(player, clicked);
            case QUESTS -> handleQuests(player, holder, clicked);
            case FORGE -> handleForge(player, holder, clicked);
            case ASCEND -> handleAscend(player, clicked);
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        // Nothing to persist here; profiles save on quit/periodically.
    }

    private void handleHub(Player player, ItemStack clicked) {
        Material t = clicked.getType();
        if (t == Material.DIAMOND_SWORD) {
            plugin.getSkillTreeGui().open(player);
        } else if (t == Material.PAPER) {
            plugin.getQuestGui().open(player, 0);
        } else if (t == Material.ANVIL) {
            plugin.getForgeGui().open(player, 0);
        } else if (t == Material.BEACON) {
            plugin.getAscensionGui().open(player);
        }
    }

    private void handleSkills(Player player, ItemStack clicked) {
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        if (p == null || !p.hasRace()) {
            return;
        }
        // Match by display name (stripped of color codes via MiniMessage strip).
        String name = clicked.getItemMeta() == null ? "" : ComponentUtil.plain(
                net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(
                        clicked.getItemMeta().displayName()));
        for (SkillNode node : plugin.getSkillTreeManager().skillsForRace(p.getRace())) {
            if (node.name().equalsIgnoreCase(name)) {
                if (plugin.getSkillTreeManager().unlock(player, node)) {
                    plugin.getSkillTreeGui().open(player);
                } else {
                    player.sendMessage(ComponentUtil.mm(plugin.getConfigManager().getMsgPrefix()
                            + plugin.getConfigManager().getMessage("skill-locked", "Cannot unlock: {reason}")
                                    .replace("{reason}", plugin.getSkillTreeManager().unlockFailReason(player, node))));
                }
                return;
            }
        }
    }

    private void handleQuests(Player player, GuiHolder holder, ItemStack clicked) {
        if (clicked.getType() == Material.ARROW) {
            String name = clicked.getItemMeta() == null ? "" : ComponentUtil.plain(
                    net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(
                            clicked.getItemMeta().displayName()));
            int next = name.toLowerCase().contains("next") ? holder.getPage() + 1 : holder.getPage() - 1;
            plugin.getQuestGui().open(player, next);
        }
    }

    private void handleForge(Player player, GuiHolder holder, ItemStack clicked) {
        if (clicked.getType() == Material.ARROW) {
            String name = clicked.getItemMeta() == null ? "" : ComponentUtil.plain(
                    net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(
                            clicked.getItemMeta().displayName()));
            int next = name.toLowerCase().contains("next") ? holder.getPage() + 1 : holder.getPage() - 1;
            plugin.getForgeGui().open(player, next);
            return;
        }
        String name = clicked.getItemMeta() == null ? "" : ComponentUtil.plain(
                net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(
                        clicked.getItemMeta().displayName()));
        for (var recipe : plugin.getConfigManager().getForgeRecipes()) {
            if (recipe.name().equalsIgnoreCase(name)) {
                craft(player, recipe.id());
                return;
            }
        }
    }

    private void craft(Player player, String recipeId) {
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        if (p == null) {
            return;
        }
        var recipe = plugin.getConfigManager().getForgeRecipes().stream()
                .filter(r -> r.id().equals(recipeId)).findFirst().orElse(null);
        if (recipe == null) {
            return;
        }
        // Race check.
        if (!recipe.race().equalsIgnoreCase("ANY") && p.getRace() != null
                && !recipe.race().equalsIgnoreCase(p.getRace().name())) {
            player.sendMessage(ComponentUtil.mm("<red>Wrong race for this recipe.</red>"));
            return;
        }
        // Material check (profile currencies + inventory).
        for (var e : recipe.materials().entrySet()) {
            String key = e.getKey().toUpperCase();
            int need = e.getValue();
            boolean ok = switch (key) {
                case "ASTRAL_SHARD" -> p.getAstralShards() >= need;
                case "BOSS_ESSENCE" -> p.getBossEssences() >= need;
                case "ESSENCE_CORE" -> p.getEssenceCores() >= need;
                case "RELIC_FRAGMENT" -> p.getRelicFragments() >= need;
                case "SKILL_SHARD" -> p.getSkillShards() >= need;
                default -> countInInventory(player, key) >= need;
            };
            if (!ok) {
                player.sendMessage(ComponentUtil.mm("<red>Missing " + need + "x " + e.getKey() + ".</red>"));
                return;
            }
        }
        // Take materials.
        for (var e : recipe.materials().entrySet()) {
            String key = e.getKey().toUpperCase();
            int need = e.getValue();
            switch (key) {
                case "ASTRAL_SHARD" -> p.setAstralShards(p.getAstralShards() - need);
                case "BOSS_ESSENCE" -> p.setBossEssences(p.getBossEssences() - need);
                case "ESSENCE_CORE" -> p.setEssenceCores(p.getEssenceCores() - need);
                case "RELIC_FRAGMENT" -> p.setRelicFragments(p.getRelicFragments() - need);
                case "SKILL_SHARD" -> p.setSkillShards(p.getSkillShards() - need);
                default -> removeFromInventory(player, key, need);
            }
        }
        var item = plugin.getCustomItemManager().build(recipeId);
        if (item != null) {
            player.getInventory().addItem(item).values().forEach(leftover ->
                    player.getWorld().dropItemNaturally(player.getLocation(), leftover));
            player.sendMessage(ComponentUtil.mm("<gold>Crafted: " + recipe.name() + "</gold>"));
            player.playSound(player.getLocation(), org.bukkit.Sound.BLOCK_ANVIL_USE, 0.8f, 1.0f);
        }
        plugin.getRepository().save(p);
        plugin.getForgeGui().open(player, 0);
    }

    private int countInInventory(Player player, String material) {
        try {
            var mat = Material.valueOf(material.toUpperCase());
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
            var mat = Material.valueOf(material.toUpperCase());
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

    private void handleAscend(Player player, ItemStack clicked) {
        if (clicked.getType() == Material.DRAGON_EGG) {
            if (plugin.getEndgameManager().ascend(player)) {
                player.closeInventory();
            } else {
                player.sendMessage(ComponentUtil.mm("<red>" + plugin.getEndgameManager().ascendFailReason(player) + "</red>"));
            }
        }
    }
}
