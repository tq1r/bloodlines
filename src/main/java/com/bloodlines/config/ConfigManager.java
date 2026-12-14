package com.bloodlines.config;

import com.bloodlines.BloodlinesPlugin;
import com.bloodlines.model.RaceType;
import com.bloodlines.model.RaceQuest;
import com.bloodlines.model.ResourceType;
import com.bloodlines.model.SkillNode;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * Loads and hot-reloads all YAML configs. Called on enable and on
 * {@code /bloodlines reload}. All data is cached in memory.
 */
public class ConfigManager {

    private final BloodlinesPlugin plugin;

    // config.yml
    private String dbType = "sqlite";
    private String sqliteFile = "bloodlines.db";
    private String mysqlHost = "localhost";
    private int mysqlPort = 3306;
    private String mysqlDatabase = "bloodlines";
    private String mysqlUsername = "bloodlines";
    private String mysqlPassword = "change-me";
    private int mysqlPoolSize = 10;

    private boolean awakeningWeighted = true;
    private final Map<RaceType, Double> awakeningWeights = new HashMap<>();
    private boolean awakeningAnnounce = true;

    private int maxLevel = 50;
    private double xpBase = 100.0;
    private double xpPerLevel = 40.0;
    private double dailySoftCap = 1500.0;
    private double diminishingFactor = 0.25;
    private double globalXpMultiplier = 1.0;

    private int regenPeriodTicks = 20;
    private boolean useActionbar = true;

    private boolean primaryRequiresSneak = true;
    private long doubleSneakWindowMs = 400L;
    private long globalCooldownMs = 500L;

    private int guiPageSize = 45;

    private String msgPrefix = "";
    private final Map<String, String> messages = new HashMap<>();

    private boolean debug = false;

    // races.yml
    public record RaceConfig(
            RaceType race,
            String displayName,
            String title,
            String description,
            ResourceType resourceType,
            String resourceDisplayName,
            double resourceMax,
            double resourceRegen,
            double resourceDecay,
            double moonlightBonus,
            double altitudeBonus,
            double lavaBonus,
            String catalystMaterial,
            List<String> exclusiveGear
    ) {
    }

    public record AbilityConfig(
            String id,
            String name,
            String description,
            double cost,
            int cooldownSeconds
    ) {
    }

    private final Map<RaceType, RaceConfig> raceConfigs = new HashMap<>();
    private final Map<RaceType, AbilityConfig> primaryAbilities = new HashMap<>();
    private final Map<RaceType, AbilityConfig> secondaryAbilities = new HashMap<>();
    private final Map<RaceType, String> catalysts = new HashMap<>();

    // skills.yml
    private final Map<String, SkillNode> skills = new HashMap<>();

    // quests.yml
    private final List<RaceQuest> storyQuests = new ArrayList<>();
    private final List<RaceQuest> raceQuests = new ArrayList<>();
    private final List<RaceQuest> dailyPool = new ArrayList<>();
    private int dailyCount = 3;

    // items.yml
    public record ItemConfig(
            String id,
            String material,
            String name,
            List<String> lore,
            int customModelData,
            String itemModel,
            String equippable,
            Map<String, Integer> enchantments,
            String race
    ) {
    }

    private final Map<String, ItemConfig> items = new HashMap<>();

    // endgame.yml
    private boolean endgameEnabled = true;
    private boolean requireDragonKill = true;
    private int ascensionMaxTier = 3;
    private int ascensionRequiredLevel = 50;
    private final Map<Integer, Map<String, Integer>> ascensionCosts = new HashMap<>();
    private final Map<Integer, Double> ascensionXpMultipliers = new HashMap<>();
    private final Map<Integer, Double> ascensionLuck = new HashMap<>();
    private final Map<Integer, String> ascensionPrefixes = new HashMap<>();

    private int riftIntervalMinutes = 20;
    private int riftWaves = 3;
    private int riftMobsPerWave = 8;

    public record BossConfig(String id, String name, String mob, double health, double damage, double armor, double speed) {
    }

    private final List<BossConfig> bosses = new ArrayList<>();
    private int riftAstralShards = 3;
    private double riftBossEssenceChance = 0.5;
    private double riftBlueprintChance = 0.25;

    public record ForgeRecipe(String id, String name, String race, Map<String, Integer> materials) {
    }

    private final List<ForgeRecipe> forgeRecipes = new ArrayList<>();

    private boolean warEnabled = true;
    private int warDailyHour = 19;
    private int warCaptureMinutes = 15;
    private double warXpMultiplier = 1.15;
    private double warLuckBonus = 0.10;
    private String warBeaconWorld = "world";
    private double warBeaconX = 0.0;
    private double warBeaconY = 80.0;
    private double warBeaconZ = 0.0;
    private double warBeaconRadius = 10.0;

    public ConfigManager(BloodlinesPlugin plugin) {
        this.plugin = plugin;
    }

    public void loadAll() {
        loadConfig();
        loadRaces();
        loadSkills();
        loadQuests();
        loadItems();
        loadEndgame();
        plugin.getLogger().info("Loaded configs: " + raceConfigs.size() + " races, "
                + skills.size() + " skills, " + storyQuests.size() + " story quests, "
                + items.size() + " items, " + forgeRecipes.size() + " forge recipes.");
    }

    private YamlConfiguration load(String file) {
        File f = new File(plugin.getDataFolder(), file);
        if (!f.exists()) {
            plugin.saveResource(file, false);
        }
        return YamlConfiguration.loadConfiguration(f);
    }

    private void loadConfig() {
        YamlConfiguration c = load("config.yml");
        dbType = c.getString("database.type", "sqlite");
        sqliteFile = c.getString("database.sqlite-file", "bloodlines.db");
        mysqlHost = c.getString("database.mysql.host", "localhost");
        mysqlPort = c.getInt("database.mysql.port", 3306);
        mysqlDatabase = c.getString("database.mysql.database", "bloodlines");
        mysqlUsername = c.getString("database.mysql.username", "bloodlines");
        mysqlPassword = c.getString("database.mysql.password", "change-me");
        mysqlPoolSize = c.getInt("database.mysql.pool-size", 10);

        awakeningWeighted = c.getBoolean("awakening.weighted", true);
        awakeningAnnounce = c.getBoolean("awakening.announce", true);
        awakeningWeights.clear();
        ConfigurationSection w = c.getConfigurationSection("awakening.weights");
        if (w != null) {
            for (String key : w.getKeys(false)) {
                RaceType rt = RaceType.fromString(key);
                if (rt != null) {
                    awakeningWeights.put(rt, w.getDouble(key, 1.0));
                }
            }
        }
        for (RaceType rt : RaceType.values()) {
            awakeningWeights.putIfAbsent(rt, 1.0);
        }

        maxLevel = c.getInt("leveling.max-level", 50);
        xpBase = c.getDouble("leveling.xp-base", 100.0);
        xpPerLevel = c.getDouble("leveling.xp-per-level", 40.0);
        dailySoftCap = c.getDouble("leveling.daily-soft-cap", 1500.0);
        diminishingFactor = c.getDouble("leveling.diminishing-factor", 0.25);
        globalXpMultiplier = c.getDouble("leveling.global-multiplier", 1.0);

        regenPeriodTicks = c.getInt("resources.regen-period-ticks", 20);
        useActionbar = c.getBoolean("resources.use-actionbar", true);

        primaryRequiresSneak = c.getBoolean("abilities.primary-requires-sneak", true);
        doubleSneakWindowMs = c.getLong("abilities.double-sneak-window-ms", 400L);
        globalCooldownMs = c.getLong("abilities.global-cooldown-ms", 500L);

        guiPageSize = c.getInt("gui.page-size", 45);

        msgPrefix = c.getString("messages.prefix", "");
        messages.clear();
        ConfigurationSection m = c.getConfigurationSection("messages");
        if (m != null) {
            for (String key : m.getKeys(false)) {
                messages.put(key, m.getString(key, ""));
            }
        }
        debug = c.getBoolean("debug", false);
    }

    private void loadRaces() {
        YamlConfiguration c = load("races.yml");
        raceConfigs.clear();
        primaryAbilities.clear();
        secondaryAbilities.clear();
        catalysts.clear();
        ConfigurationSection races = c.getConfigurationSection("races");
        if (races == null) {
            return;
        }
        for (String key : races.getKeys(false)) {
            RaceType rt = RaceType.fromString(key);
            if (rt == null) {
                continue;
            }
            ConfigurationSection r = races.getConfigurationSection(key);
            if (r == null) {
                continue;
            }
            ConfigurationSection res = r.getConfigurationSection("resource");
            ResourceType rtype = ResourceType.fromString(res == null ? null : res.getString("type"));
            if (rtype == null) {
                rtype = defaultResource(rt);
            }
            RaceConfig rc = new RaceConfig(
                    rt,
                    r.getString("display-name", rt.getDisplayName()),
                    r.getString("title", rt.getTitle()),
                    r.getString("description", ""),
                    rtype,
                    res == null ? rtype.getDisplayName() : res.getString("display-name", rtype.getDisplayName()),
                    res == null ? 100.0 : res.getDouble("max", 100.0),
                    res == null ? 0.0 : res.getDouble("regen-per-second", 0.0),
                    res == null ? 0.0 : res.getDouble("decay-per-second", 0.0),
                    res == null ? 0.0 : res.getDouble("moonlight-bonus", 0.0),
                    res == null ? 0.0 : res.getDouble("altitude-bonus", 0.0),
                    res == null ? 0.0 : res.getDouble("lava-bonus", 0.0),
                    r.getString("catalyst-material", ""),
                    r.getStringList("exclusive-gear")
            );
            raceConfigs.put(rt, rc);

            ConfigurationSection prim = r.getConfigurationSection("abilities.primary");
            if (prim != null) {
                primaryAbilities.put(rt, new AbilityConfig(
                        prim.getString("id", "PRIMARY"),
                        prim.getString("name", "Primary"),
                        prim.getString("description", ""),
                        prim.getDouble("cost", 25.0),
                        prim.getInt("cooldown-seconds", 10)));
            }
            ConfigurationSection sec = r.getConfigurationSection("abilities.secondary");
            if (sec != null) {
                secondaryAbilities.put(rt, new AbilityConfig(
                        sec.getString("id", "SECONDARY"),
                        sec.getString("name", "Secondary"),
                        sec.getString("description", ""),
                        sec.getDouble("cost", 40.0),
                        sec.getInt("cooldown-seconds", 20)));
            }
        }
        ConfigurationSection cat = c.getConfigurationSection("catalysts");
        if (cat != null) {
            for (String key : cat.getKeys(false)) {
                RaceType rt = RaceType.fromString(key);
                if (rt != null) {
                    catalysts.put(rt, cat.getString(key, ""));
                }
            }
        }
        for (RaceType rt : RaceType.values()) {
            catalysts.putIfAbsent(rt, raceConfigs.getOrDefault(rt, new RaceConfig(rt, "", "", "", ResourceType.ASTRAL_MANA, "", 100, 0, 0, 0, 0, 0, "", List.of())).catalystMaterial());
        }
    }

    private ResourceType defaultResource(RaceType rt) {
        return switch (rt) {
            case HIGH_ELF -> ResourceType.ASTRAL_MANA;
            case MOUNTAIN_DWARF -> ResourceType.FORGE_HEAT;
            case BLOOD_ORC -> ResourceType.BLOODLUST;
            case UNDEAD -> ResourceType.SOUL_ESSENCE;
            case DRAGONBORN -> ResourceType.DRACONIC_FURY;
            case SHADOW_STALKER -> ResourceType.SHADOW_ESSENCE;
            case LIGHT_BEARER -> ResourceType.DIVINE_LIGHT;
            case WILD_SHAMAN -> ResourceType.PRIMAL_SPIRIT;
        };
    }

    private void loadSkills() {
        YamlConfiguration c = load("skills.yml");
        skills.clear();
        ConfigurationSection s = c.getConfigurationSection("skills");
        if (s == null) {
            return;
        }
        for (String id : s.getKeys(false)) {
            ConfigurationSection n = s.getConfigurationSection(id);
            if (n == null) {
                continue;
            }
            RaceType rt = RaceType.fromString(n.getString("race"));
            if (rt == null) {
                continue;
            }
            skills.put(id, new SkillNode(
                    id,
                    rt,
                    n.getString("branch", "COMBAT"),
                    n.getString("name", id),
                    n.getString("description", ""),
                    n.getInt("cost", 1),
                    n.getStringList("requires"),
                    n.getString("icon", "NETHER_STAR"),
                    n.getString("effect", "")
            ));
        }
    }

    private void loadQuests() {
        YamlConfiguration c = load("quests.yml");
        storyQuests.clear();
        raceQuests.clear();
        dailyPool.clear();
        ConfigurationSection chapters = c.getConfigurationSection("chapters");
        if (chapters != null) {
            for (String chId : chapters.getKeys(false)) {
                ConfigurationSection ch = chapters.getConfigurationSection(chId);
                if (ch == null) {
                    continue;
                }
                List<?> list = ch.getList("quests", List.of());
                for (Object o : list) {
                    if (o instanceof Map<?, ?> map) {
                        storyQuests.add(parseQuest(map, chId));
                    }
                }
            }
        }
        ConfigurationSection rq = c.getConfigurationSection("race-quests");
        if (rq != null) {
            for (String key : rq.getKeys(false)) {
                RaceType rt = RaceType.fromString(key);
                List<?> list = rq.getList(key, List.of());
                for (Object o : list) {
                    if (o instanceof Map<?, ?> map) {
                        RaceQuest q = parseQuest(map, "RACE");
                        // Race-specific quests carry their race.
                        raceQuests.add(new RaceQuest(q.id(), rt, q.chapter(), q.name(),
                                q.description(), q.objective(), q.target(), q.xp(),
                                q.shards(), q.fragments(), false));
                    }
                }
            }
        }
        List<?> pool = c.getList("daily-contracts.pool", List.of());
        for (Object o : pool) {
            if (o instanceof Map<?, ?> map) {
                RaceQuest q = parseQuest(map, "DAILY");
                dailyPool.add(new RaceQuest(q.id(), null, "DAILY", q.name(), q.description(),
                        q.objective(), q.target(), q.xp(), q.shards(), q.fragments(), true));
            }
        }
        dailyCount = c.getInt("daily-contracts.count", 3);
    }

    private static Object cfg_(Map<?, ?> map, String key, Object def) {
        Object v = map.get(key);
        return v == null ? def : v;
    }

    private RaceQuest parseQuest(Map<?, ?> map, String chapter) {
        String id = String.valueOf(cfg_(map, "id", "QUEST"));
        String raceRaw = map.get("race") == null ? null : String.valueOf(map.get("race"));
        RaceType rt = raceRaw == null || raceRaw.equalsIgnoreCase("ANY") ? null : RaceType.fromString(raceRaw);
        return new RaceQuest(
                id,
                rt,
                chapter,
                String.valueOf(cfg_(map, "name", id)),
                String.valueOf(cfg_(map, "description", "")),
                String.valueOf(cfg_(map, "objective", "KILL")),
                toInt(cfg_(map, "target", 1)),
                toDouble(cfg_(map, "xp", 100)),
                toInt(cfg_(map, "shards", 1)),
                toInt(cfg_(map, "fragments", 0)),
                "DAILY".equals(chapter)
        );
    }

    private int toInt(Object o) {
        if (o instanceof Number n) {
            return n.intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(o));
        } catch (Exception e) {
            return 1;
        }
    }

    private double toDouble(Object o) {
        if (o instanceof Number n) {
            return n.doubleValue();
        }
        try {
            return Double.parseDouble(String.valueOf(o));
        } catch (Exception e) {
            return 100.0;
        }
    }

    private void loadItems() {
        YamlConfiguration c = load("items.yml");
        items.clear();
        ConfigurationSection s = c.getConfigurationSection("items");
        if (s == null) {
            return;
        }
        for (String id : s.getKeys(false)) {
            ConfigurationSection n = s.getConfigurationSection(id);
            if (n == null) {
                continue;
            }
            Map<String, Integer> ench = new HashMap<>();
            ConfigurationSection e = n.getConfigurationSection("enchantments");
            if (e != null) {
                for (String k : e.getKeys(false)) {
                    ench.put(k, e.getInt(k, 1));
                }
            }
            items.put(id, new ItemConfig(
                    id,
                    n.getString("material", "NETHER_STAR"),
                    n.getString("name", id),
                    n.getStringList("lore"),
                    n.getInt("custom-model-data", 0),
                    n.getString("item-model", ""),
                    n.getString("equippable", ""),
                    ench,
                    n.getString("race", "")
            ));
        }
    }

    private void loadEndgame() {
        YamlConfiguration c = load("endgame.yml");
        endgameEnabled = c.getBoolean("endgame.enabled", true);
        requireDragonKill = c.getBoolean("endgame.require-dragon-kill", true);

        ascensionMaxTier = c.getInt("ascension.max-tier", 3);
        ascensionRequiredLevel = c.getInt("ascension.required-level", 50);
        ascensionCosts.clear();
        ascensionXpMultipliers.clear();
        ascensionLuck.clear();
        ascensionPrefixes.clear();
        ConfigurationSection costs = c.getConfigurationSection("ascension.costs");
        if (costs != null) {
            for (String t : costs.getKeys(false)) {
                int tier = Integer.parseInt(t);
                ConfigurationSection m = costs.getConfigurationSection(t);
                Map<String, Integer> mat = new HashMap<>();
                if (m != null) {
                    for (String k : m.getKeys(false)) {
                        mat.put(k, m.getInt(k, 1));
                    }
                }
                ascensionCosts.put(tier, mat);
            }
        }
        ConfigurationSection perks = c.getConfigurationSection("ascension.perks");
        if (perks != null) {
            for (String t : perks.getKeys(false)) {
                int tier = Integer.parseInt(t);
                ConfigurationSection p = perks.getConfigurationSection(t);
                if (p == null) {
                    continue;
                }
                ascensionXpMultipliers.put(tier, p.getDouble("xp-multiplier", 1.0));
                ascensionLuck.put(tier, p.getDouble("luck-bonus", 0.0));
                ascensionPrefixes.put(tier, p.getString("prefix", ""));
            }
        }

        riftIntervalMinutes = c.getInt("rifts.spawn-interval-minutes", 20);
        riftWaves = c.getInt("rifts.waves", 3);
        riftMobsPerWave = c.getInt("rifts.mobs-per-wave", 8);
        bosses.clear();
        List<?> bl = c.getList("rifts.bosses", List.of());
        for (Object o : bl) {
            if (o instanceof Map<?, ?> map) {
                bosses.add(new BossConfig(
                        String.valueOf(cfg_(map, "id", "BOSS")),
                        String.valueOf(cfg_(map, "name", "Boss")),
                        String.valueOf(cfg_(map, "mob", "WARDEN")),
                        toDouble(cfg_(map, "health", 500)),
                        toDouble(cfg_(map, "damage", 12)),
                        toDouble(cfg_(map, "armor", 20)),
                        toDouble(cfg_(map, "speed", 0.25))));
            }
        }
        riftAstralShards = c.getInt("rifts.drops.astral-shards", 3);
        riftBossEssenceChance = c.getDouble("rifts.drops.boss-essence-chance", 0.5);
        riftBlueprintChance = c.getDouble("rifts.drops.blueprint-chance", 0.25);

        forgeRecipes.clear();
        List<?> fl = c.getList("forge.recipes", List.of());
        for (Object o : fl) {
            if (o instanceof Map<?, ?> map) {
                @SuppressWarnings("unchecked")
                Map<String, Integer> mats = (Map<String, Integer>) cfg_(map, "materials", Map.of());
                forgeRecipes.add(new ForgeRecipe(
                        String.valueOf(cfg_(map, "id", "RECIPE")),
                        String.valueOf(cfg_(map, "name", "Recipe")),
                        String.valueOf(cfg_(map, "race", "ANY")),
                        mats));
            }
        }

        warEnabled = c.getBoolean("race-wars.enabled", true);
        warDailyHour = c.getInt("race-wars.daily-hour", 19);
        warCaptureMinutes = c.getInt("race-wars.capture-minutes", 15);
        warXpMultiplier = c.getDouble("race-wars.buffs.xp-multiplier", 1.15);
        warLuckBonus = c.getDouble("race-wars.buffs.luck-bonus", 0.10);
        warBeaconWorld = c.getString("race-wars.beacon.world", "world");
        warBeaconX = c.getDouble("race-wars.beacon.x", 0.0);
        warBeaconY = c.getDouble("race-wars.beacon.y", 80.0);
        warBeaconZ = c.getDouble("race-wars.beacon.z", 0.0);
        warBeaconRadius = c.getDouble("race-wars.beacon.radius", 10.0);
    }

    // ---- Accessors ----
    public String getDbType() {
        return dbType;
    }

    public String getSqliteFile() {
        return sqliteFile;
    }

    public String getMysqlHost() {
        return mysqlHost;
    }

    public int getMysqlPort() {
        return mysqlPort;
    }

    public String getMysqlDatabase() {
        return mysqlDatabase;
    }

    public String getMysqlUsername() {
        return mysqlUsername;
    }

    public String getMysqlPassword() {
        return mysqlPassword;
    }

    public int getMysqlPoolSize() {
        return mysqlPoolSize;
    }

    public boolean isAwakeningWeighted() {
        return awakeningWeighted;
    }

    public Map<RaceType, Double> getAwakeningWeights() {
        return awakeningWeights;
    }

    public boolean isAwakeningAnnounce() {
        return awakeningAnnounce;
    }

    public int getMaxLevel() {
        return maxLevel;
    }

    public double getXpBase() {
        return xpBase;
    }

    public double getXpPerLevel() {
        return xpPerLevel;
    }

    public double getDailySoftCap() {
        return dailySoftCap;
    }

    public double getDiminishingFactor() {
        return diminishingFactor;
    }

    public double getGlobalXpMultiplier() {
        return globalXpMultiplier;
    }

    public int getRegenPeriodTicks() {
        return regenPeriodTicks;
    }

    public boolean isUseActionbar() {
        return useActionbar;
    }

    public boolean isPrimaryRequiresSneak() {
        return primaryRequiresSneak;
    }

    public long getDoubleSneakWindowMs() {
        return doubleSneakWindowMs;
    }

    public long getGlobalCooldownMs() {
        return globalCooldownMs;
    }

    public int getGuiPageSize() {
        return guiPageSize;
    }

    public String getMsgPrefix() {
        return msgPrefix;
    }

    public String getMessage(String key, String fallback) {
        return messages.getOrDefault(key, fallback);
    }

    public boolean isDebug() {
        return debug;
    }

    public Map<RaceType, RaceConfig> getRaceConfigs() {
        return raceConfigs;
    }

    public RaceConfig getRaceConfig(RaceType rt) {
        return raceConfigs.get(rt);
    }

    public Map<RaceType, AbilityConfig> getPrimaryAbilities() {
        return primaryAbilities;
    }

    public Map<RaceType, AbilityConfig> getSecondaryAbilities() {
        return secondaryAbilities;
    }

    public AbilityConfig getPrimaryAbility(RaceType rt) {
        return primaryAbilities.get(rt);
    }

    public AbilityConfig getSecondaryAbility(RaceType rt) {
        return secondaryAbilities.get(rt);
    }

    public Map<RaceType, String> getCatalysts() {
        return catalysts;
    }

    public Map<String, SkillNode> getSkills() {
        return skills;
    }

    public List<RaceQuest> getStoryQuests() {
        return storyQuests;
    }

    public List<RaceQuest> getRaceQuests() {
        return raceQuests;
    }

    public List<RaceQuest> getDailyPool() {
        return dailyPool;
    }

    public int getDailyCount() {
        return dailyCount;
    }

    public Map<String, ItemConfig> getItems() {
        return items;
    }

    public ItemConfig getItem(String id) {
        return items.get(id);
    }

    public boolean isEndgameEnabled() {
        return endgameEnabled;
    }

    public boolean isRequireDragonKill() {
        return requireDragonKill;
    }

    public int getAscensionMaxTier() {
        return ascensionMaxTier;
    }

    public int getAscensionRequiredLevel() {
        return ascensionRequiredLevel;
    }

    public Map<Integer, Map<String, Integer>> getAscensionCosts() {
        return ascensionCosts;
    }

    public double getAscensionXpMultiplier(int tier) {
        return ascensionXpMultipliers.getOrDefault(tier, 1.0);
    }

    public double getAscensionLuck(int tier) {
        return ascensionLuck.getOrDefault(tier, 0.0);
    }

    public String getAscensionPrefix(int tier) {
        return ascensionPrefixes.getOrDefault(tier, "");
    }

    public int getRiftIntervalMinutes() {
        return riftIntervalMinutes;
    }

    public int getRiftWaves() {
        return riftWaves;
    }

    public int getRiftMobsPerWave() {
        return riftMobsPerWave;
    }

    public List<BossConfig> getBosses() {
        return bosses;
    }

    public int getRiftAstralShards() {
        return riftAstralShards;
    }

    public double getRiftBossEssenceChance() {
        return riftBossEssenceChance;
    }

    public double getRiftBlueprintChance() {
        return riftBlueprintChance;
    }

    public List<ForgeRecipe> getForgeRecipes() {
        return forgeRecipes;
    }

    public boolean isWarEnabled() {
        return warEnabled;
    }

    public int getWarDailyHour() {
        return warDailyHour;
    }

    public int getWarCaptureMinutes() {
        return warCaptureMinutes;
    }

    public double getWarXpMultiplier() {
        return warXpMultiplier;
    }

    public double getWarLuckBonus() {
        return warLuckBonus;
    }

    public String getWarBeaconWorld() {
        return warBeaconWorld;
    }

    public double getWarBeaconX() {
        return warBeaconX;
    }

    public double getWarBeaconY() {
        return warBeaconY;
    }

    public double getWarBeaconZ() {
        return warBeaconZ;
    }

    public double getWarBeaconRadius() {
        return warBeaconRadius;
    }
}
