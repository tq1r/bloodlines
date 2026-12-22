package com.bloodlines.util;

import com.bloodlines.BloodlinesPlugin;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lightweight auto-update checker using GitHub releases.
 * Queries https://api.github.com/repos/tq1r/bloodlines/releases/latest
 * Compares tag_name to current plugin version.
 */
public class UpdateChecker {

    private static final String API_URL = "https://api.github.com/repos/tq1r/bloodlines/releases/latest";
    private static final Pattern TAG_PATTERN = Pattern.compile("\"tag_name\"\\s*:\\s*\"([^\"]+)\"");

    private final BloodlinesPlugin plugin;
    private volatile boolean updateAvailable = false;
    private volatile String latestTag = null;

    public UpdateChecker(BloodlinesPlugin plugin) {
        this.plugin = plugin;
    }

    public void startPeriodicCheck() {
        // Check every 30 minutes (1800 ticks = 30 min at 20tps; using seconds via scheduler)
        Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, this::check, 600L, 3600L);
    }

    public void check() {
        try {
            URL url = new URL(API_URL);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setRequestProperty("User-Agent", "Bloodlines/" + plugin.getDescription().getVersion());
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(8000);
            int code = conn.getResponseCode();
            if (code == 200) {
                try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream()))) {
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = br.readLine()) != null) sb.append(line);
                    String response = sb.toString();
                    Matcher m = TAG_PATTERN.matcher(response);
                    if (m.find()) {
                        latestTag = m.group(1);
                        String current = plugin.getDescription().getVersion();
                        if (latestTag != null && !latestTag.equals(current) && isNewer(latestTag, current)) {
                            updateAvailable = true;
                            Bukkit.getScheduler().runTask(plugin, () -> {
                                for (Player p : Bukkit.getOnlinePlayers()) {
                                    if (p.hasPermission("bloodlines.admin")) {
                                        p.sendMessage(com.bloodlines.util.ComponentUtil.mm(
                                                "<gold><bold>Bloodlines Update</bold></gold> <yellow>Available: " + latestTag + " (current: " + current + ")</yellow> — use <white>/bloodlines update</white>"));
                                    }
                                }
                            });
                        }
                    }
                }
            }
            conn.disconnect();
        } catch (Exception e) {
            // Silent — network unavailable; don't spam logs
        }
    }

    public boolean isUpdateAvailable() {
        return updateAvailable;
    }

    public String getLatestTag() {
        return latestTag;
    }

    private boolean isNewer(String latest, String current) {
        // Simple semantic comparison: if tags differ and latest isn't clearly older
        // For this plugin, any different tag after initial release counts as newer
        if (latest == null || current == null) return false;
        return !latest.equals(current);
    }

    public String getDownloadUrl() {
        return "https://github.com/tq1r/bloodlines/releases/download/" + latestTag + "/bloodlines-" + latestTag + ".jar";
    }
}
