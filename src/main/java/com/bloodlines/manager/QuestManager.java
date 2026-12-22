package com.bloodlines.manager;

import com.bloodlines.BloodlinesPlugin;
import com.bloodlines.model.PlayerProfile;
import com.bloodlines.model.RaceQuest;
import com.bloodlines.model.RaceType;
import com.bloodlines.util.ComponentUtil;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.bukkit.entity.Player;

/**
 * Story milestones + rotating daily contracts (3 random per day).
 */
public class QuestManager {

    private final BloodlinesPlugin plugin;

    public QuestManager(BloodlinesPlugin plugin) {
        this.plugin = plugin;
    }

    /** All quests visible to a race (story + race-specific + active dailies). */
    public List<RaceQuest> questsFor(Player player) {
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        List<RaceQuest> out = new ArrayList<>();
        if (p == null || !p.hasRace()) {
            return out;
        }
        for (RaceQuest q : plugin.getConfigManager().getStoryQuests()) {
            if (q.isFor(p.getRace())) {
                out.add(q);
            }
        }
        for (RaceQuest q : plugin.getConfigManager().getRaceQuests()) {
            if (q.isFor(p.getRace())) {
                out.add(q);
            }
        }
        out.addAll(activeDailies(player));
        return out;
    }

    /** Roll (or return cached) today's 3 daily contracts for this player. */
    public boolean hasStartedDaily(Player player) {
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        return p != null && !p.getActiveDailyContracts().isEmpty();
    }

    public List<RaceQuest> activeDailies(Player player) {
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        if (p == null) {
            return List.of();
        }
        int today = Integer.parseInt(LocalDate.now().format(java.time.format.DateTimeFormatter.BASIC_ISO_DATE));
        if (p.getDailyContractsDate() != today || p.getActiveDailyContracts().isEmpty()) {
            List<RaceQuest> pool = new ArrayList<>(plugin.getConfigManager().getDailyPool());
            Collections.shuffle(pool, plugin.getRandom());
            int count = Math.min(plugin.getConfigManager().getDailyCount(), pool.size());
            p.getActiveDailyContracts().clear();
            for (int i = 0; i < count; i++) {
                p.getActiveDailyContracts().add(pool.get(i).id());
            }
            p.setDailyContractsDate(today);
            plugin.getRepository().save(p);
        }
        List<RaceQuest> out = new ArrayList<>();
        for (RaceQuest q : plugin.getConfigManager().getDailyPool()) {
            if (p.getActiveDailyContracts().contains(q.id())) {
                out.add(q);
            }
        }
        return out;
    }

    public int progress(Player player, String questId) {
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        if (p == null) {
            return 0;
        }
        return p.getQuestProgress().getOrDefault(questId, 0);
    }

    public boolean isComplete(Player player, RaceQuest quest) {
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        if (p == null) {
            return false;
        }
        if (p.getCompletedQuests().contains(quest.id())) {
            return true;
        }
        return progress(player, quest.id()) >= quest.target();
    }

    /**
     * Add progress to every active quest matching the objective.
     * Completing a quest grants XP + Skill Shards + Relic Fragments.
     */
    public void addProgress(Player player, String objective, int amount) {
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        if (p == null || !p.hasRace() || amount <= 0) {
            return;
        }
        for (RaceQuest q : questsFor(player)) {
            if (!q.objective().equalsIgnoreCase(objective)) {
                continue;
            }
            if (p.getCompletedQuests().contains(q.id())) {
                continue;
            }
            int cur = p.getQuestProgress().getOrDefault(q.id(), 0);
            int next = Math.min(q.target(), cur + amount);
            p.getQuestProgress().put(q.id(), next);
            if (next >= q.target()) {
                complete(player, q);
            } else {
                player.sendMessage(ComponentUtil.mm(plugin.getConfigManager().getMsgPrefix()
                        + plugin.getConfigManager().getMessage("quest-progress", "{quest} — {current}/{target}")
                                .replace("{quest}", q.name())
                                .replace("{current}", String.valueOf(next))
                                .replace("{target}", String.valueOf(q.target()))));
            }
        }
        plugin.getRepository().save(p);
    }

    private void complete(Player player, RaceQuest q) {
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        if (p == null) {
            return;
        }
        p.getCompletedQuests().add(q.id());
        p.setSkillShards(p.getSkillShards() + q.shards());
        p.setRelicFragments(p.getRelicFragments() + q.fragments());
        player.sendMessage(ComponentUtil.mm(plugin.getConfigManager().getMsgPrefix()
                + plugin.getConfigManager().getMessage("quest-complete", "Quest complete: {quest} (+{xp} XP)")
                        .replace("{quest}", q.name())
                        .replace("{xp}", String.valueOf((int) q.xp()))));
        player.playSound(player.getLocation(), org.bukkit.Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.0f);
        plugin.getRaceManager().awardXp(player, q.xp(), "quest:" + q.id());
        // Drop physical shards/fragments for satisfaction.
        if (q.shards() > 0) {
            giveItem(player, "SKILL_SHARD", q.shards());
        }
        if (q.fragments() > 0) {
            giveItem(player, "RELIC_FRAGMENT", q.fragments());
        }
        plugin.getRepository().save(p);
    }

    private void giveItem(Player player, String itemId, int amount) {
        var item = plugin.getCustomItemManager().build(itemId, amount);
        if (item != null) {
            player.getInventory().addItem(item).values().forEach(leftover ->
                    player.getWorld().dropItemNaturally(player.getLocation(), leftover));
        }
    }

    /** Story chapter gating: Chapter N requires previous chapter complete. */
    public boolean chapterUnlocked(Player player, String chapterId) {
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        if (p == null) {
            return false;
        }
        int num = chapterNumber(chapterId);
        if (num <= 1) {
            return true;
        }
        for (RaceQuest q : plugin.getConfigManager().getStoryQuests()) {
            if (chapterNumber(q.chapter()) == num - 1 && !p.getCompletedQuests().contains(q.id())) {
                return false;
            }
        }
        return true;
    }

    private int chapterNumber(String chapterId) {
        if (chapterId == null) {
            return 0;
        }
        try {
            return Integer.parseInt(chapterId.replaceAll("[^0-9]", ""));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public RaceType raceOf(Player player) {
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        return p == null ? null : p.getRace();
    }
}
