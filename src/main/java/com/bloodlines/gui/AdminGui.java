package com.bloodlines.gui;

import com.bloodlines.BloodlinesPlugin;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.HumanEntity;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import com.bloodlines.util.ComponentUtil;
import net.kyori.adventure.text.Component;

public class AdminGui implements InventoryHolder {

    private final BloodlinesPlugin plugin;
    private final Inventory inv;

    public AdminGui(BloodlinesPlugin plugin) {
        this.plugin = plugin;
        this.inv = Bukkit.createInventory(this, 54, ComponentUtil.mm("<dark_red><bold>Bloodlines Admin</bold></dark_red>"));
        build();
    }

    private void build() {
        // Row 1 — Actions
        setItem(11, Material.RED_WOOL, "<red><bold>Reset Player Data</bold></red>", "Click to confirm reset (select player then confirm)");
        setItem(13, Material.LIME_WOOL, "<green><bold>Set Race</bold></green>", "/bloodlines setrace <player> <race>");
        setItem(15, Material.YELLOW_WOOL, "<yellow><bold>Give Weapon / Item</bold></yellow>", "/race forge or manual give");

        // Row 2 — Server
        setItem(20, Material.ORANGE_WOOL, "<gold><bold>Start / Status Awakening</bold></gold>", "/bloodlines start | /bloodlines status");
        setItem(22, Material.CYAN_WOOL, "<aqua><bold>Reload Configs</bold></aqua>", "/bloodlines reload");
        setItem(24, Material.PURPLE_WOOL, "<light_purple><bold>View Server Status</bold></light_purple>", "Race distribution + endgame state");

        // Row 3 — Confirm / Info
        setItem(30, Material.BARRIER, "<red><bold>CONFIRM RESET (click after selecting player)</bold></red>", "Requires 2-step: first click Reset, then this");
        setItem(32, Material.BOOK, "<white><bold>Guide / Help</bold></white>", "Plugin info and setup notes");
        setItem(34, Material.PAPER, "<gray><bold>Version / Build</bold></gray>", plugin.getDescription().getFullName());
    }

    private void setItem(int slot, Material mat, String name, String lore) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(ComponentUtil.mm(name));
        meta.lore(java.util.List.of(ComponentUtil.mm("<gray>" + lore + "</gray>")));
        item.setItemMeta(meta);
        inv.setItem(slot, item);
    }

    public void open(HumanEntity player) {
        player.openInventory(inv);
    }

    @Override
    public Inventory getInventory() {
        return inv;
    }

    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        HumanEntity clicker = event.getWhoClicked();
        int slot = event.getSlot();
        if (slot == 11) {
            clicker.sendMessage(ComponentUtil.mm("<red>Confirm reset: use command /bloodlines reset &lt;player&gt; (or select player then click BARRIER to confirm).</red>"));
        } else if (slot == 13) {
            clicker.sendMessage(ComponentUtil.mm("<green>Set race: /bloodlines setrace &lt;player&gt; &lt;race&gt;</green>"));
        } else if (slot == 15) {
            clicker.sendMessage(ComponentUtil.mm("<yellow>Give item: use /race forge (player GUI) or server command to spawn item.</yellow>"));
        } else if (slot == 20) {
            ((org.bukkit.entity.Player) clicker).performCommand("bloodlines start");
            clicker.sendMessage(ComponentUtil.mm("<gold>Awakening started (or check status).</gold>"));
        } else if (slot == 22) {
            ((org.bukkit.entity.Player) clicker).performCommand("bloodlines reload");
            clicker.sendMessage(ComponentUtil.mm("<cyan>Configs reloaded.</cyan>"));
        } else if (slot == 24) {
            ((org.bukkit.entity.Player) clicker).performCommand("bloodlines status");
        } else if (slot == 30) {
            clicker.sendMessage(ComponentUtil.mm("<red><bold>RESET CONFIRM</bold></red> — run <yellow>/bloodlines reset &lt;player&gt;</yellow> in chat to complete. This button is the second-step confirmation."));
        } else if (slot == 32) {
            clicker.sendMessage(ComponentUtil.mm("<white>Guide: /race guide and /guide. Abilities: right-click NETHER_STAR catalyst = Primary; sneak+right-click = Secondary.</white>"));
        } else if (slot == 34) {
            clicker.sendMessage(ComponentUtil.mm("<gray>Bloodlines v" + plugin.getDescription().getVersion() + " — Paper 26.3 / Java 25 / 8 races.</gray>"));
        }
    }
}
