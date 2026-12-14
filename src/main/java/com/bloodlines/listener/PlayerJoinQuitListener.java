package com.bloodlines.listener;

import com.bloodlines.BloodlinesPlugin;
import com.bloodlines.model.PlayerProfile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * Async profile load on pre-login, save on quit, auto-assign on first join
 * after /bloodlines start.
 */
public class PlayerJoinQuitListener implements Listener {

    private final BloodlinesPlugin plugin;

    public PlayerJoinQuitListener(BloodlinesPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPreLogin(AsyncPlayerPreLoginEvent event) {
        if (event.getLoginResult() != AsyncPlayerPreLoginEvent.Result.ALLOWED) {
            return;
        }
        // Block until loaded (pre-login is already async).
        try {
            PlayerProfile profile = plugin.getRepository().load(event.getUniqueId(), event.getName()).join();
            plugin.getRaceManager().putProfile(profile);
        } catch (Exception e) {
            plugin.getLogger().warning("Failed to load profile for " + event.getName() + ": " + e.getMessage());
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        var player = event.getPlayer();
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        if (p == null) {
            return;
        }
        p.checkDailyReset();
        // First join after awakening: roll a permanent race.
        if (plugin.getRaceManager().isStarted() && !p.hasRace()) {
            plugin.getRaceManager().assignRace(player, plugin.getRaceManager().rollRace());
        } else if (p.hasRace()) {
            plugin.getPassiveListener().applyPassives(player);
            plugin.getSkillTreeManager().applyAll(player);
        }
        // Ascension prefix in tablist.
        if (p.getAscensionTier() > 0) {
            String prefix = plugin.getConfigManager().getAscensionPrefix(p.getAscensionTier());
            if (!prefix.isBlank()) {
                player.playerListName(com.bloodlines.util.ComponentUtil.mm(prefix + player.getName()));
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        var player = event.getPlayer();
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        if (p != null) {
            plugin.getRepository().save(p);
            plugin.getRaceManager().removeProfile(player.getUniqueId());
        }
    }
}
