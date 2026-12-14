package com.bloodlines.database;

import com.bloodlines.BloodlinesPlugin;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.io.File;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.CompletableFuture;

/**
 * HikariCP pool with SQLite (default) or MySQL/MariaDB.
 * All access is async — callers use {@link #runAsync}.
 */
public class DatabaseManager {

    private final BloodlinesPlugin plugin;
    private HikariDataSource pool;

    public DatabaseManager(BloodlinesPlugin plugin) {
        this.plugin = plugin;
    }

    public void init() {
        String type = plugin.getConfigManager().getDbType();
        HikariConfig cfg = new HikariConfig();
        cfg.setPoolName("BloodlinesPool");
        cfg.setMaximumPoolSize(plugin.getConfigManager().getMysqlPoolSize());
        cfg.setMinimumIdle(1);
        cfg.setConnectionTimeout(10000);
        cfg.setIdleTimeout(600000);
        cfg.setMaxLifetime(1800000);

        if ("mysql".equalsIgnoreCase(type)) {
            cfg.setJdbcUrl("jdbc:mysql://" + plugin.getConfigManager().getMysqlHost()
                    + ":" + plugin.getConfigManager().getMysqlPort()
                    + "/" + plugin.getConfigManager().getMysqlDatabase()
                    + "?useSSL=false&allowPublicKeyRetrieval=true");
            cfg.setUsername(plugin.getConfigManager().getMysqlUsername());
            cfg.setPassword(plugin.getConfigManager().getMysqlPassword());
            cfg.setDriverClassName("com.mysql.cj.jdbc.Driver");
            plugin.getLogger().info("Using MySQL database.");
        } else {
            File dbFile = new File(plugin.getDataFolder(), plugin.getConfigManager().getSqliteFile());
            cfg.setJdbcUrl("jdbc:sqlite:" + dbFile.getAbsolutePath());
            cfg.setDriverClassName("org.sqlite.JDBC");
            cfg.setMaximumPoolSize(1); // SQLite: single writer
            plugin.getLogger().info("Using SQLite database: " + dbFile.getName());
        }

        pool = new HikariDataSource(cfg);
        createTables();
    }

    private void createTables() {
        String profiles = """
                CREATE TABLE IF NOT EXISTS player_profiles (
                    uuid TEXT PRIMARY KEY,
                    name TEXT,
                    race TEXT,
                    race_level INTEGER DEFAULT 1,
                    race_xp REAL DEFAULT 0,
                    skill_points INTEGER DEFAULT 0,
                    unlocked_skills TEXT DEFAULT '',
                    ascension_tier INTEGER DEFAULT 0,
                    resource REAL DEFAULT 0,
                    daily_xp REAL DEFAULT 0,
                    last_daily_reset BIGINT DEFAULT 0,
                    quest_progress TEXT DEFAULT '',
                    completed_quests TEXT DEFAULT '',
                    skill_shards INTEGER DEFAULT 0,
                    relic_fragments INTEGER DEFAULT 0,
                    astral_shards INTEGER DEFAULT 0,
                    boss_essences INTEGER DEFAULT 0,
                    essence_cores INTEGER DEFAULT 0,
                    daily_contracts_date INTEGER DEFAULT 0,
                    active_daily_contracts TEXT DEFAULT ''
                )
                """;
        String global = """
                CREATE TABLE IF NOT EXISTS global_state (
                    id INTEGER PRIMARY KEY CHECK (id = 1),
                    started INTEGER DEFAULT 0,
                    dragon_defeated INTEGER DEFAULT 0,
                    dragon_defeated_at BIGINT DEFAULT 0
                )
                """;
        try (Connection c = pool.getConnection(); Statement s = c.createStatement()) {
            s.execute(profiles);
            s.execute(global);
            s.execute("INSERT OR IGNORE INTO global_state (id, started, dragon_defeated, dragon_defeated_at) VALUES (1, 0, 0, 0)");
        } catch (SQLException e) {
            plugin.getLogger().severe("Failed to create tables: " + e.getMessage());
            e.printStackTrace();
        }
    }

    public Connection getConnection() throws SQLException {
        return pool.getConnection();
    }

    public <T> CompletableFuture<T> runAsync(java.util.function.Supplier<T> supplier) {
        return CompletableFuture.supplyAsync(supplier);
    }

    public CompletableFuture<Void> runAsync(Runnable runnable) {
        return CompletableFuture.runAsync(runnable);
    }

    public void shutdown() {
        if (pool != null && !pool.isClosed()) {
            pool.close();
        }
    }
}
