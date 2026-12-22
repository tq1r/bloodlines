package com.bloodlines.listener;

import com.bloodlines.BloodlinesPlugin;
import com.bloodlines.model.PlayerProfile;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;

/**
 * New trigger model (non-generic, catalyst-first):
 * Primary ability = interact (right-click) — ideally with race catalyst.
 * Secondary ability = sneak + interact (sneak while right-clicking).
 * No swap-hand / double-sneak / ally-buffing mechanics.
 */
public class ActionTriggerListener implements Listener {

    private final BloodlinesPlugin plugin;

    public ActionTriggerListener(BloodlinesPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onSwapHand(PlayerSwapHandItemsEvent event) {
        // Disabled: trigger is catalyst + interact / sneak+interact only.
    }

    @EventHandler
    public void onToggleSneak(PlayerToggleSneakEvent event) {
        // Disabled: secondary is sneak + interact, not double-sneak.
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Player player = event.getPlayer();
        PlayerProfile p = plugin.getRaceManager().getProfile(player);
        if (p == null || !p.hasRace()) {
            return;
        }
        // New model: Primary = interact (with catalyst preferred); Secondary = sneak + interact
        boolean sneaking = player.isSneaking();
        var held = event.getItem();
        // Require catalyst for ability; if none held, ignore (vanilla item use preserved if not catalyst)
        if (held == null || held.getType().isAir()) {
            return;
        }
        String catalyst = plugin.getConfigManager().getCatalysts().get(p.getRace());
        if (catalyst == null) return;
        Material catMat;
        try { catMat = Material.valueOf(catalyst.toUpperCase()); } catch (IllegalArgumentException e) { return; }
        if (held.getType() != catMat) return;
        event.setCancelled(true);
        if (sneaking) {
            plugin.getAbilityManager().castSecondary(player);
        } else {
            plugin.getAbilityManager().castPrimary(player);
        }
    }
}
