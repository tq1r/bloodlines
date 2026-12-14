package com.bloodlines.command;

import com.bloodlines.BloodlinesPlugin;
import com.bloodlines.gui.AdminGui;
import com.bloodlines.model.PlayerProfile;
import com.bloodlines.model.RaceType;
import com.bloodlines.util.ComponentUtil;
import io.papermc.paper.command.brigadier.Commands;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.tree.LiteralArgumentBuilder;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * /bloodlines (alias /raceadmin): start | status | reload | setrace | reset.
 * Registered via LifecycleEvents.COMMANDS (Brigadier).
 */
public class BloodlinesCommand {

    private final BloodlinesPlugin plugin;

    public BloodlinesCommand(BloodlinesPlugin plugin) {
        this.plugin = plugin;
    }

    public LiteralArgumentBuilder<CommandSender> build() {
        return Commands.literal("bloodlines")
                .requires(s -> s.hasPermission("bloodlines.admin"))
                .then(Commands.literal("start").executes(this::onStart))
                .then(Commands.literal("status").executes(this::onStatus))
                .then(Commands.literal("reload").executes(this::onReload))
                .then(Commands.literal("setrace")
                        .then(Commands.argument("player", StringArgumentType.word())
                                .then(Commands.argument("race", StringArgumentType.word())
                                        .executes(this::onSetRace))))
                .then(Commands.literal("update").executes(this::onUpdate))
                .then(Commands.literal("admin").executes(this::onAdmin))
                .then(Commands.literal("reset")
                        .then(Commands.argument("player", StringArgumentType.word())
                                .executes(this::onReset)));
    }

    private int onStart(CommandContext<CommandSender> ctx) {
        plugin.getRaceManager().startAwakening();
        ctx.getSource().sendMessage(ComponentUtil.mm("<gold>Race Awakening started.</gold>"));
        return 1;
    }

    private int onStatus(CommandContext<CommandSender> ctx) {
        var dist = plugin.getRaceManager().raceDistribution();
        StringBuilder sb = new StringBuilder();
        sb.append("<gold><bold>Bloodlines Status</bold></gold>\n");
        sb.append("<gray>Awakening: ").append(plugin.getRaceManager().isStarted() ? "Started" : "Not started").append("</gray>\n");
        sb.append("<gray>Dragon defeated: ").append(plugin.getEndgameManager().getState().isDragonDefeated() ? "Yes" : "No").append("</gray>\n");
        sb.append("<gray>World Tier: ").append(plugin.getEndgameManager().getState().isDragonDefeated() ? "Endgame (Awakened)" : "Overworld").append("</gray>\n");
        for (RaceType rt : RaceType.values()) {
            sb.append("<gray>").append(rt.getDisplayName()).append(": ").append(dist.getOrDefault(rt, 0)).append("</gray>\n");
        }
        if (plugin.getEndgameManager().getState().isWarActive()) {
            sb.append("<gold>Race War ACTIVE</gold>\n");
        }
        ctx.getSource().sendMessage(ComponentUtil.mm(sb.toString()));
        return 1;
    }

    private int onReload(CommandContext<CommandSender> ctx) {
        plugin.getConfigManager().loadAll();
        ctx.getSource().sendMessage(ComponentUtil.mm("<green>Configs reloaded.</green>"));
        return 1;
    }

    private int onSetRace(CommandContext<CommandSender> ctx) {
        String targetName = StringArgumentType.getString(ctx, "player");
        String raceRaw = StringArgumentType.getString(ctx, "race");
        RaceType race = RaceType.fromString(raceRaw);
        if (race == null) {
            ctx.getSource().sendMessage(ComponentUtil.mm("<red>Unknown race: " + raceRaw + "</red>"));
            return 0;
        }
        Player target = Bukkit.getPlayerExact(targetName);
        if (target == null) {
            ctx.getSource().sendMessage(ComponentUtil.mm("<red>Player not online: " + targetName + "</red>"));
            return 0;
        }
        plugin.getRaceManager().assignRace(target, race);
        ctx.getSource().sendMessage(ComponentUtil.mm("<green>Set " + target.getName() + " to " + race.getDisplayName() + ".</green>"));
        return 1;
    }

    private int onReset(CommandContext<CommandSender> ctx) {
        String targetName = StringArgumentType.getString(ctx, "player");
        Player target = Bukkit.getPlayerExact(targetName);
        if (target == null) {
            ctx.getSource().sendMessage(ComponentUtil.mm("<red>Player not online: " + targetName + "</red>"));
            return 0;
        }
        PlayerProfile p = plugin.getRaceManager().getProfile(target);
        if (p == null) {
            ctx.getSource().sendMessage(ComponentUtil.mm("<red>No profile for " + targetName + "</red>"));
            return 0;
        }
        p.setRace(null);
        p.setRaceLevel(1);
        p.setRaceXp(0.0);
        p.setSkillPoints(0);
        p.getUnlockedSkills().clear();
        p.setAscensionTier(0);
        p.setResource(0.0);
        plugin.getRepository().save(p);
        ctx.getSource().sendMessage(ComponentUtil.mm("<green>Reset " + target.getName() + " (race cleared; will re-roll on next start/join).</green>"));
        return 1;
    }

    private int onUpdate(CommandContext<CommandSender> ctx) {
        if (!ctx.getSource().hasPermission("bloodlines.admin")) {
            ctx.getSource().sendMessage(ComponentUtil.mm("<red>You need bloodlines.admin.</red>"));
            return 0;
        }
        var checker = plugin.getUpdateChecker();
        if (checker == null) {
            ctx.getSource().sendMessage(ComponentUtil.mm("<red>Update checker not initialized.</red>"));
            return 0;
        }
        checker.check();
        if (checker.isUpdateAvailable()) {
            ctx.getSource().sendMessage(ComponentUtil.mm("<gold>Update available: <white>" + checker.getLatestTag() + "</white></gold> — download from GitHub releases or use /bloodlines update to fetch."));
        } else {
            ctx.getSource().sendMessage(ComponentUtil.mm("<green>No update available (current: " + plugin.getDescription().getVersion() + ").</green>"));
        }
        return 1;
    }

    private int onAdmin(CommandContext<CommandSender> ctx) {
        if (!ctx.getSource().hasPermission("bloodlines.admin")) {
            ctx.getSource().sendMessage(ComponentUtil.mm("<red>Requires bloodlines.admin</red>"));
            return 0;
        }
        if (ctx.getSource() instanceof org.bukkit.entity.Player p) {
            plugin.getAdminGui().open(p);
        } else {
            ctx.getSource().sendMessage(ComponentUtil.mm("<red>Players only.</red>"));
        }
        return 1;
    }
}
