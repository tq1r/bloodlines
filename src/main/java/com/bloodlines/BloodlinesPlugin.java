package com.bloodlines;

import com.bloodlines.command.BloodlinesCommand;
import com.bloodlines.command.RaceCommand;
import com.bloodlines.config.ConfigManager;
import com.bloodlines.database.DatabaseManager;
import com.bloodlines.database.PlayerRepository;
import com.bloodlines.gui.AdminGui;
import com.bloodlines.gui.AscensionGui;
import com.bloodlines.gui.ForgeGui;
import com.bloodlines.gui.QuestGui;
import com.bloodlines.gui.RaceHubGui;
import com.bloodlines.gui.SkillTreeGui;
import com.bloodlines.listener.ActionTriggerListener;
import com.bloodlines.listener.CombatListener;
import com.bloodlines.listener.DragonDeathListener;
import com.bloodlines.listener.GuiListener;
import com.bloodlines.listener.PassiveListener;
import com.bloodlines.listener.PlayerJoinQuitListener;
import com.bloodlines.listener.ResourceListener;
import com.bloodlines.manager.AbilityManager;
import com.bloodlines.manager.CustomItemManager;
import com.bloodlines.manager.EndgameManager;
import com.bloodlines.manager.QuestManager;
import com.bloodlines.manager.RaceManager;
import com.bloodlines.manager.SkillTreeManager;
import com.bloodlines.util.UpdateChecker;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Bloodlines - Paper 26.3 / Java 25. Wires all managers, listeners, GUIs,
 * Brigadier commands and the async database layer.
 */
public class BloodlinesPlugin extends JavaPlugin {

    private ConfigManager configManager;
    private DatabaseManager databaseManager;
    private PlayerRepository repository;
    private RaceManager raceManager;
    private SkillTreeManager skillTreeManager;
    private QuestManager questManager;
    private AbilityManager abilityManager;
    private EndgameManager endgameManager;
    private CustomItemManager customItemManager;
    private PassiveListener passiveListener;
    private UpdateChecker updateChecker;

    private AdminGui adminGui;
    private RaceHubGui raceHubGui;
    private SkillTreeGui skillTreeGui;
    private QuestGui questGui;
    private ForgeGui forgeGui;
    private AscensionGui ascensionGui;

    private final Map<java.util.UUID, BossBar> bossBars = new ConcurrentHashMap<>();
    private final Random random = new Random();

    @Override
    public void onEnable() {
        // Defaults + config load.
        saveDefaultConfig();
        saveResource("races.yml", false);
        saveResource("skills.yml", false);
        saveResource("items.yml", false);
        saveResource("quests.yml", false);
        saveResource("endgame.yml", false);

        configManager = new ConfigManager(this);
        configManager.loadAll();

        // Database + persistence.
        databaseManager = new DatabaseManager(this);
        databaseManager.init();
        repository = new PlayerRepository(this, databaseManager);

        // Managers.
        raceManager = new RaceManager(this);
        raceManager.init();
        skillTreeManager = new SkillTreeManager(this);
        questManager = new QuestManager(this);
        abilityManager = new AbilityManager(this);
        endgameManager = new EndgameManager(this);
        endgameManager.loadState();
        customItemManager = new CustomItemManager(this);

        // Listeners.
        passiveListener = new PassiveListener(this);
        passiveListener.start();
        var pm = getServer().getPluginManager();
        pm.registerEvents(new PlayerJoinQuitListener(this), this);
        pm.registerEvents(new CombatListener(this), this);
        pm.registerEvents(new ResourceListener(this), this);
        pm.registerEvents(new ActionTriggerListener(this), this);
        pm.registerEvents(new GuiListener(this), this);
        pm.registerEvents(new DragonDeathListener(this), this);

        // GUIs.
        adminGui = new AdminGui(this);
        raceHubGui = new RaceHubGui(this);
        skillTreeGui = new SkillTreeGui(this);
        questGui = new QuestGui(this);
        forgeGui = new ForgeGui(this);
        ascensionGui = new AscensionGui(this);

        // Commands (Brigadier via Paper LifecycleEvents).
        var bloodlinesCommand = new BloodlinesCommand(this);
        var raceCommand = new RaceCommand(this);
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            event.registrar().register(bloodlinesCommand.build().build(), "Bloodlines admin", List.of("raceadmin"));
            event.registrar().register(raceCommand.build().build());
        });

        // Update checker (GitHub releases).
        updateChecker = new UpdateChecker(this);
        updateChecker.startPeriodicCheck();

        getLogger().info("Bloodlines v" + getDescription().getVersion() + " enabled (Paper 26.3, Java 25).");
    }

    @Override
    public void onDisable() {
        endgameManager.shutdown();
        raceManager.shutdown();
        databaseManager.shutdown();
        getLogger().info("Bloodlines disabled - profiles flushed.");
    }

    // ---- Accessors ----

    public ConfigManager getConfigManager() {
        return configManager;
    }

    public DatabaseManager getDatabaseManager() {
        return databaseManager;
    }

    public PlayerRepository getRepository() {
        return repository;
    }

    public RaceManager getRaceManager() {
        return raceManager;
    }

    public SkillTreeManager getSkillTreeManager() {
        return skillTreeManager;
    }

    public QuestManager getQuestManager() {
        return questManager;
    }

    public AbilityManager getAbilityManager() {
        return abilityManager;
    }

    public EndgameManager getEndgameManager() {
        return endgameManager;
    }

    public CustomItemManager getCustomItemManager() {
        return customItemManager;
    }

    public PassiveListener getPassiveListener() {
        return passiveListener;
    }

    public UpdateChecker getUpdateChecker() {
        return updateChecker;
    }

    public AdminGui getAdminGui() {
        return adminGui;
    }

    public RaceHubGui getRaceHubGui() {
        return raceHubGui;
    }

    public SkillTreeGui getSkillTreeGui() {
        return skillTreeGui;
    }

    public QuestGui getQuestGui() {
        return questGui;
    }

    public ForgeGui getForgeGui() {
        return forgeGui;
    }

    public AscensionGui getAscensionGui() {
        return ascensionGui;
    }

    /** Persistent per-player resource BossBars (used when ActionBar is off). */
    public Map<java.util.UUID, BossBar> getBossBars() {
        return bossBars;
    }

    public Random getRandom() {
        return random;
    }
}
