package com.bloodlines.gui;

import com.bloodlines.BloodlinesPlugin;
import com.bloodlines.model.PlayerProfile;
import com.bloodlines.model.RaceType;
import com.bloodlines.util.ComponentUtil;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * /race — main hub: stats, passives/debuffs, skill tree, quests, forge, ascend.
 */
public class RaceHubGui {

    private final BloodlinesPlugin plugin;

    public RaceHubGui(BloodlinesPlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player player) {
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        Inventory inv = Bukkit.createInventory(new GuiHolder(GuiHolder.Type.HUB, 0), 27,
                ComponentUtil.mm("<gold>Race Hub</gold>"));
        if (p == null || !p.hasRace()) {
            inv.setItem(13, named(Material.BARRIER, "<red>No Race</red>",
                    List.of("<gray>An admin must run /bloodlines start first.</gray>")));
            player.openInventory(inv);
            return;
        }
        var cfg = plugin.getConfigManager().getRaceConfig(p.getRace());
        String resName = cfg == null ? "Resource" : cfg.resourceDisplayName();
        double resMax = plugin.getRaceManager().getResourceMax(player);
        double xpNeed = com.bloodlines.util.XpCurve.xpForLevel(p.getRaceLevel(),
                plugin.getConfigManager().getMaxLevel(),
                plugin.getConfigManager().getXpBase(), plugin.getConfigManager().getXpPerLevel());

        inv.setItem(10, named(Material.NETHER_STAR,
                "<gold>" + p.getRace().getDisplayName() + "</gold>",
                List.of("<gray>" + p.getRace().getTitle() + "</gray>",
                        "<gray>Level " + p.getRaceLevel() + " / " + plugin.getConfigManager().getMaxLevel() + "</gray>",
                        ComponentUtil.coloredBar(p.getRaceXp(), xpNeed, 20, "aqua"),
                        "<gray>Ascension: Tier " + p.getAscensionTier() + "</gray>")));
        inv.setItem(11, named(Material.EXPERIENCE_BOTTLE,
                "<aqua>" + resName + "</aqua>",
                List.of(ComponentUtil.coloredBar(p.getResource(), resMax, 20, "light_purple"),
                        "<gray>Skill points: " + p.getSkillPoints() + "</gray>",
                        "<gray>Skill Shards: " + p.getSkillShards() + "</gray>",
                        "<gray>Relic Fragments: " + p.getRelicFragments() + "</gray>")));
        inv.setItem(12, named(Material.BOOK,
                "<green>Passives & Debuff</green>",
                List.of("<gray>Keen Sight / Stoneborn / etc. — see /race info</gray>",
                        "<gray>Debuffs can be mitigated via the PASSIVE skill branch.</gray>")));
        inv.setItem(13, named(Material.DIAMOND_SWORD, "<red>Skill Tree</red>",
                List.of("<gray>Click to open /race skills</gray>")));
        inv.setItem(14, named(Material.PAPER, "<gold>Quests</gold>",
                List.of("<gray>Click to open /race quests</gray>")));
        inv.setItem(15, named(Material.ANVIL, "<light_purple>Race Forge</light_purple>",
                List.of("<gray>Click to open /race forge</gray>")));
        inv.setItem(16, named(Material.BEACON, "<gold>Ascension</gold>",
                List.of("<gray>Click to open ascension</gray>",
                        "<gray>Requires Level " + plugin.getConfigManager().getAscensionRequiredLevel()
                                + " + Dragon kill + materials.</gray>")));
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
