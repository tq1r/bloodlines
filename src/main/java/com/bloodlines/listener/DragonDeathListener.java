package com.bloodlines.listener;

import com.bloodlines.BloodlinesPlugin;
import org.bukkit.entity.EnderDragon;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;

/**
 * First Ender Dragon kill triggers the server-wide World Awakening Event.
 */
public class DragonDeathListener implements Listener {

    private final BloodlinesPlugin plugin;

    public DragonDeathListener(BloodlinesPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onDragonDeath(EntityDeathEvent event) {
        if (!(event.getEntity() instanceof EnderDragon)) {
            return;
        }
        plugin.getEndgameManager().onDragonDefeated();
    }
}
