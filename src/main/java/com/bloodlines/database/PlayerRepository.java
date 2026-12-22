package com.bloodlines.database;

import com.bloodlines.BloodlinesPlugin;
import com.bloodlines.model.PlayerProfile;
import com.bloodlines.model.RaceType;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/**
 * Async persistence for {@link PlayerProfile} + global state.
 * Lists/sets are stored as comma-joined strings (simple + portable).
 */
public class PlayerRepository {

    private final BloodlinesPlugin plugin;
    private final DatabaseManager db;

    public PlayerRepository(BloodlinesPlugin plugin, DatabaseManager db) {
        this.plugin = plugin;
        this.db = db;
    }

    public CompletableFuture<PlayerProfile> load(UUID uuid, String name) {
        return db.runAsync(() -> {
            try (Connection c = db.getConnection();
                    PreparedStatement ps = c.prepareStatement("SELECT * FROM player_profiles WHERE uuid = ?")) {
                ps.setString(1, uuid.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return fromRow(rs);
                    }
                }
                PlayerProfile fresh = new PlayerProfile(uuid);
                fresh.setName(name);
                fresh.setLastDailyReset(System.currentTimeMillis());
                saveSync(fresh);
                return fresh;
            } catch (SQLException e) {
                plugin.getLogger().severe("Load failed for " + name + ": " + e.getMessage());
                PlayerProfile fresh = new PlayerProfile(uuid);
                fresh.setName(name);
                fresh.setLastDailyReset(System.currentTimeMillis());
                return fresh;
            }
        });
    }

    public CompletableFuture<Void> save(PlayerProfile p) {
        return db.runAsync(() -> saveSync(p));
    }

    private void saveSync(PlayerProfile p) {
        String sql = """
                INSERT INTO player_profiles (uuid, name, race, race_level, race_xp, skill_points,
                    unlocked_skills, ascension_tier, resource, daily_xp, last_daily_reset,
                    quest_progress, completed_quests, skill_shards, relic_fragments, astral_shards,
                    boss_essences, essence_cores, daily_contracts_date, active_daily_contracts)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(uuid) DO UPDATE SET
                    name=excluded.name, race=excluded.race, race_level=excluded.race_level,
                    race_xp=excluded.race_xp, skill_points=excluded.skill_points,
                    unlocked_skills=excluded.unlocked_skills, ascension_tier=excluded.ascension_tier,
                    resource=excluded.resource, daily_xp=excluded.daily_xp,
                    last_daily_reset=excluded.last_daily_reset,
                    quest_progress=excluded.quest_progress, completed_quests=excluded.completed_quests,
                    skill_shards=excluded.skill_shards, relic_fragments=excluded.relic_fragments,
                    astral_shards=excluded.astral_shards, boss_essences=excluded.boss_essences,
                    essence_cores=excluded.essence_cores,
                    daily_contracts_date=excluded.daily_contracts_date,
                    active_daily_contracts=excluded.active_daily_contracts
                """;
        // SQLite uses ON CONFLICT; MySQL uses ON DUPLICATE KEY. Handle both.
        String mysqlSql = sql.replace("ON CONFLICT(uuid) DO UPDATE SET", "ON DUPLICATE KEY UPDATE")
                .replace("excluded.", "");
        String useSql = "mysql".equalsIgnoreCase(plugin.getConfigManager().getDbType()) ? mysqlSql : sql;
        try (Connection c = db.getConnection(); PreparedStatement ps = c.prepareStatement(useSql)) {
            ps.setString(1, p.getUuid().toString());
            ps.setString(2, p.getName());
            ps.setString(3, p.getRace() == null ? null : p.getRace().name());
            ps.setInt(4, p.getRaceLevel());
            ps.setDouble(5, p.getRaceXp());
            ps.setInt(6, p.getSkillPoints());
            ps.setString(7, String.join(",", p.getUnlockedSkills()));
            ps.setInt(8, p.getAscensionTier());
            ps.setDouble(9, p.getResource());
            ps.setDouble(10, p.getDailyXpEarned());
            ps.setLong(11, p.getLastDailyReset());
            ps.setString(12, encodeMap(p.getQuestProgress()));
            ps.setString(13, String.join(",", p.getCompletedQuests()));
            ps.setInt(14, p.getSkillShards());
            ps.setInt(15, p.getRelicFragments());
            ps.setInt(16, p.getAstralShards());
            ps.setInt(17, p.getBossEssences());
            ps.setInt(18, p.getEssenceCores());
            ps.setInt(19, p.getDailyContractsDate());
            ps.setString(20, String.join(",", p.getActiveDailyContracts()));
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().severe("Save failed for " + p.getName() + ": " + e.getMessage());
        }
    }

    private PlayerProfile fromRow(ResultSet rs) throws SQLException {
        PlayerProfile p = new PlayerProfile(UUID.fromString(rs.getString("uuid")));
        p.setName(rs.getString("name"));
        String race = rs.getString("race");
        p.setRace(race == null ? null : RaceType.fromString(race));
        p.setRaceLevel(rs.getInt("race_level"));
        p.setRaceXp(rs.getDouble("race_xp"));
        p.setSkillPoints(rs.getInt("skill_points"));
        p.getUnlockedSkills().addAll(split(rs.getString("unlocked_skills")));
        p.setAscensionTier(rs.getInt("ascension_tier"));
        p.setResource(rs.getDouble("resource"));
        p.setDailyXpEarned(rs.getDouble("daily_xp"));
        p.setLastDailyReset(rs.getLong("last_daily_reset"));
        p.getQuestProgress().putAll(decodeMap(rs.getString("quest_progress")));
        p.getCompletedQuests().addAll(split(rs.getString("completed_quests")));
        p.setSkillShards(rs.getInt("skill_shards"));
        p.setRelicFragments(rs.getInt("relic_fragments"));
        p.setAstralShards(rs.getInt("astral_shards"));
        p.setBossEssences(rs.getInt("boss_essences"));
        p.setEssenceCores(rs.getInt("essence_cores"));
        p.setDailyContractsDate(rs.getInt("daily_contracts_date"));
        p.getActiveDailyContracts().addAll(split(rs.getString("active_daily_contracts")));
        return p;
    }

    private Set<String> split(String s) {
        if (s == null || s.isBlank()) {
            return new HashSet<>();
        }
        return Arrays.stream(s.split(",")).filter(x -> !x.isBlank()).collect(Collectors.toSet());
    }

    private String encodeMap(Map<String, Integer> map) {
        return map.entrySet().stream()
                .map(e -> e.getKey() + ":" + e.getValue())
                .collect(Collectors.joining(","));
    }

    private Map<String, Integer> decodeMap(String s) {
        Map<String, Integer> out = new java.util.HashMap<>();
        if (s == null || s.isBlank()) {
            return out;
        }
        for (String part : s.split(",")) {
            String[] kv = part.split(":");
            if (kv.length == 2) {
                try {
                    out.put(kv[0], Integer.parseInt(kv[1]));
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return out;
    }

    // ---- Global state ----
    public CompletableFuture<Boolean> isStarted() {
        return db.runAsync(() -> {
            try (Connection c = db.getConnection();
                    PreparedStatement ps = c.prepareStatement("SELECT started FROM global_state WHERE id = 1");
                    ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) == 1;
            } catch (SQLException e) {
                return false;
            }
        });
    }

    public CompletableFuture<Void> setStarted(boolean started) {
        return db.runAsync(() -> {
            try (Connection c = db.getConnection();
                    PreparedStatement ps = c.prepareStatement("UPDATE global_state SET started = ? WHERE id = 1")) {
                ps.setInt(1, started ? 1 : 0);
                ps.executeUpdate();
            } catch (SQLException e) {
                plugin.getLogger().warning("setStarted failed: " + e.getMessage());
            }
        });
    }

    public CompletableFuture<Boolean> isDragonDefeated() {
        return db.runAsync(() -> {
            try (Connection c = db.getConnection();
                    PreparedStatement ps = c.prepareStatement("SELECT dragon_defeated FROM global_state WHERE id = 1");
                    ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) == 1;
            } catch (SQLException e) {
                return false;
            }
        });
    }

    public CompletableFuture<Void> setDragonDefeated(boolean defeated) {
        return db.runAsync(() -> {
            try (Connection c = db.getConnection();
                    PreparedStatement ps = c.prepareStatement(
                            "UPDATE global_state SET dragon_defeated = ?, dragon_defeated_at = ? WHERE id = 1")) {
                ps.setInt(1, defeated ? 1 : 0);
                ps.setLong(2, defeated ? System.currentTimeMillis() : 0L);
                ps.executeUpdate();
            } catch (SQLException e) {
                plugin.getLogger().warning("setDragonDefeated failed: " + e.getMessage());
            }
        });
    }
}
