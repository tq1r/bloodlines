package com.bloodlines.gui;

import com.bloodlines.BloodlinesPlugin;
import com.bloodlines.model.RaceQuest;
import com.bloodlines.util.ComponentUtil;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * /race quests — active story milestones + today's daily contracts.
 */
public class QuestGui {

    private final BloodlinesPlugin plugin;

    public QuestGui(BloodlinesPlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player player, int page) {
        List<RaceQuest> quests = plugin.getQuestManager().questsFor(player);
        int pageSize = plugin.getConfigManager().getGuiPageSize();
        int pages = Math.max(1, (int) Math.ceil(quests.size() / (double) pageSize));
        page = Math.max(0, Math.min(page, pages - 1));
        Inventory inv = Bukkit.createInventory(new GuiHolder(GuiHolder.Type.QUESTS, page), 54,
                ComponentUtil.mm("<gold>Quests — page " + (page + 1) + "/" + pages + "</gold>"));
        int start = page * pageSize;
        int end = Math.min(quests.size(), start + pageSize);
        for (int i = start; i < end; i++) {
            RaceQuest q = quests.get(i);
            int prog = plugin.getQuestManager().progress(player, q.id());
            boolean done = plugin.getQuestManager().isComplete(player, q);
            boolean unlocked = plugin.getQuestManager().chapterUnlocked(player, q.chapter());
            Material icon = done ? Material.LIME_WOOL : (unlocked ? Material.PAPER : Material.BARRIER);
            String color = done ? "<green>" : (unlocked ? "<gold>" : "<red>");
            inv.setItem(i - start, named(icon, color + q.name() + "</red>",
                    List.of("<gray>" + q.description() + "</gray>",
                            "<gray>Chapter: " + q.chapter() + " | Objective: " + q.objective() + "</gray>",
                            ComponentUtil.coloredBar(prog, q.target(), 20, done ? "green" : "aqua"),
                            "<gray>Rewards: " + (int) q.xp() + " XP, " + q.shards() + " Shards, " + q.fragments() + " Fragments</gray>",
                            done ? "<green>COMPLETE</green>" : (unlocked ? "<yellow>In progress</yellow>" : "<red>Locked (finish previous chapter)</red>"))));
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
