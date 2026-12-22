package com.bloodlines;

import org.bukkit.plugin.java.JavaPlugin;
import com.bloodlines.manager.*;

public class BloodlinesPlugin extends JavaPlugin {
    private RaceManager raceManager;
    private ConfigManager configManager;
    private SkillTreeManager skillTreeManager;

    @Override
    public void onEnable() {
        raceManager = new RaceManager(this);
        configManager = new ConfigManager(this);
        skillTreeManager = new SkillTreeManager(this);
        getLogger().info("Bloodlines v1.1.0 enabled.");
    }

    public RaceManager getRaceManager() { return raceManager; }
    public ConfigManager getConfigManager() { return configManager; }
    public SkillTreeManager getSkillTreeManager() { return skillTreeManager; }
}
