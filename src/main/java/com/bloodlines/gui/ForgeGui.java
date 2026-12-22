package com.bloodlines.gui;

import com.bloodlines.BloodlinesPlugin;
import com.bloodlines.model.PlayerProfile;
import com.bloodlines.util.ComponentUtil;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * /race forge — multi-step crafting. Click a recipe to craft if you have
 * the materials (cross-dimension + boss drops).
 */
public class ForgeGui {

    private final BloodlinesPlugin plugin;

    public ForgeGui(BloodlinesPlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player player, int page) {
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        var recipes = plugin.getConfigManager().getForgeRecipes();
        int pageSize = plugin.getConfigManager().getGuiPageSize();
        int pages = Math.max(1, (int) Math.ceil(recipes.size() / (double) pageSize));
        page = Math.max(0, Math.min(page, pages - 1));
        Inventory inv = Bukkit.createInventory(new GuiHolder(GuiHolder.Type.FORGE, page), 54,
                ComponentUtil.mm("<light_purple>Race Forge — page " + (page + 1) + "/" + pages + "</light_purple>"));
        int start = page * pageSize;
        int end = Math.min(recipes.size(), start + pageSize);
        for (int i = start; i < end; i++) {
            var r = recipes.get(i);
            boolean raceOk = r.race().equalsIgnoreCase("ANY")
                    || (p != null && p.getRace() != null && r.race().equalsIgnoreCase(p.getRace().name()));
            var preview = plugin.getCustomItemManager().build(r.id());
            Material icon = preview == null ? Material.ANVIL : preview.getType();
            StringBuilder mats = new StringBuilder();
            r.materials().forEach((k, v) -> mats.append("<gray>").append(v).append("x ").append(k).append("</gray>\n"));
            inv.setItem(i - start, named(icon, (raceOk ? "<light_purple>" : "<gray>") + r.name() + "</light_purple>",
                    List.of("<gray>Race: " + r.race() + "</gray>",
                            "<gray>Materials:</gray>",
                            mats.toString().trim(),
                            raceOk ? "<yellow>Click to craft</yellow>" : "<red>Wrong race</red>")));
        }
        if (page > 0) {
            inv.setItem(48, named(Material.ARROW, "<yellow>Previous</yellow>", List.of()));
        }
        if (page < pages - 1) {
            inv.setItem(50, named(Material.ARROW, "<yellow>Next</yellow>", List.of()));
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
