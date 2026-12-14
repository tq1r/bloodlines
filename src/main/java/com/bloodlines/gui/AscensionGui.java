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
 * Ascension GUI — shows next-tier costs and requirements.
 */
public class AscensionGui {

    private final BloodlinesPlugin plugin;

    public AscensionGui(BloodlinesPlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player player) {
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        Inventory inv = Bukkit.createInventory(new GuiHolder(GuiHolder.Type.ASCEND, 0), 27,
                ComponentUtil.mm("<gold>Ascension</gold>"));
        if (p == null || !p.hasRace()) {
            inv.setItem(13, named(Material.BARRIER, "<red>No Race</red>", List.of()));
            player.openInventory(inv);
            return;
        }
        int next = p.getAscensionTier() + 1;
        inv.setItem(11, named(Material.BEACON,
                "<gold>Current: Tier " + p.getAscensionTier() + "</gold>",
                List.of("<gray>Level " + p.getRaceLevel() + " / " + plugin.getConfigManager().getAscensionRequiredLevel() + "</gray>",
                        "<gray>Dragon defeated: " + (plugin.getEndgameManager().getState().isDragonDefeated() ? "Yes" : "No") + "</gray>")));
        if (next > plugin.getConfigManager().getAscensionMaxTier()) {
            inv.setItem(15, named(Material.NETHER_STAR, "<gold>MAX ASCENSION</gold>", List.of()));
        } else {
            var costs = plugin.getConfigManager().getAscensionCosts().getOrDefault(next, java.util.Map.of());
            StringBuilder sb = new StringBuilder();
            costs.forEach((k, v) -> sb.append("<gray>").append(v).append("x ").append(k).append("</gray>\n"));
            boolean can = plugin.getEndgameManager().canAscend(player);
            inv.setItem(15, named(Material.DRAGON_EGG,
                    (can ? "<gold>" : "<red>") + "Ascend to Tier " + next + "</gold>",
                    List.of("<gray>Costs:</gray>", sb.toString().trim(),
                            "<gray>Resets level to 1, keeps quests/skills.</gray>",
                            can ? "<yellow>Click to ascend!</yellow>"
                                    : "<red>" + plugin.getEndgameManager().ascendFailReason(player) + "</red>")));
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
