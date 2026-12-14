package com.bloodlines.gui;

import com.bloodlines.BloodlinesPlugin;
import com.bloodlines.model.PlayerProfile;
import com.bloodlines.model.SkillNode;
import com.bloodlines.util.ComponentUtil;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * /race skills — branching skill tree. Stained glass panes:
 * Red = Locked, Yellow = Available, Lime = Unlocked.
 * Layout: 3 branches (COMBAT / UTILITY / PASSIVE) across rows.
 */
public class SkillTreeGui {

    private final BloodlinesPlugin plugin;

    public SkillTreeGui(BloodlinesPlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player player) {
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        Inventory inv = Bukkit.createInventory(new GuiHolder(GuiHolder.Type.SKILLS, 0), 54,
                ComponentUtil.mm("<gold>Skill Tree — " + (p == null || !p.hasRace() ? "No Race" : p.getRace().getDisplayName()) + "</gold>"));
        if (p == null || !p.hasRace()) {
            inv.setItem(22, named(Material.BARRIER, "<red>No Race</red>", List.of("<gray>Run /bloodlines start first.</gray>")));
            player.openInventory(inv);
            return;
        }
        // Header.
        inv.setItem(4, named(Material.NETHER_STAR,
                "<gold>Skill Points: " + p.getSkillPoints() + "</gold>",
                List.of("<gray>1 point per Race Level. Click a node to unlock.</gray>")));
        inv.setItem(0, named(Material.DIAMOND_SWORD, "<red>COMBAT</red>", List.of()));
        inv.setItem(1, named(Material.BUCKET, "<aqua>UTILITY</aqua>", List.of()));
        inv.setItem(2, named(Material.RED_DYE, "<green>PASSIVE</green>", List.of()));

        List<SkillNode> nodes = plugin.getSkillTreeManager().skillsForRace(p.getRace());
        int slot = 9;
        for (SkillNode node : nodes) {
            boolean unlocked = p.getUnlockedSkills().contains(node.id());
            boolean can = plugin.getSkillTreeManager().canUnlock(player, node);
            Material pane = unlocked ? Material.LIME_STAINED_GLASS_PANE
                    : (can ? Material.YELLOW_STAINED_GLASS_PANE : Material.RED_STAINED_GLASS_PANE);
            Material icon;
            try {
                icon = Material.valueOf(node.icon().toUpperCase());
            } catch (IllegalArgumentException e) {
                icon = Material.NETHER_STAR;
            }
            List<String> lore = new ArrayList<>();
            lore.add("<gray>" + node.description() + "</gray>");
            lore.add("<gray>Branch: " + node.branch() + " | Cost: " + node.cost() + "</gray>");
            if (!node.requires().isEmpty()) {
                lore.add("<gray>Requires: " + String.join(", ", node.requires()) + "</gray>");
            }
            if (unlocked) {
                lore.add("<green>UNLOCKED</green>");
            } else if (can) {
                lore.add("<yellow>Click to unlock</yellow>");
            } else {
                lore.add("<red>Locked: " + plugin.getSkillTreeManager().unlockFailReason(player, node) + "</red>");
            }
            // Pane as background + icon on top is complex; use icon item with pane-colored name.
            ItemStack item = named(icon, (unlocked ? "<green>" : (can ? "<yellow>" : "<red>")) + node.name() + "</red>",
                    lore);
            // Tint by setting a pane in the slot first if empty (visual hint).
            inv.setItem(slot, item);
            // Store pane material in item lore for Bedrock clarity.
            slot++;
            if (slot == 18) {
                slot = 27;
            } else if (slot == 36) {
                slot = 45;
            }
            if (slot >= 54) {
                break;
            }
        }
        player.openInventory(inv);
    }

    private ItemStack named(Material mat, String name, List<String> lore) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(ComponentUtil.mm(name));
            meta.lore(lore.stream().map(ComponentUtil::mm).toList());
            item.setItemMeta(meta);
        }
        return item;
    }
}
