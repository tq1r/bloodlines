package com.bloodlines.command;

import com.bloodlines.BloodlinesPlugin;
import com.bloodlines.model.PlayerProfile;
import com.bloodlines.model.RaceType;
import com.bloodlines.util.ComponentUtil;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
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

    public LiteralArgumentBuilder<CommandSourceStack> build() {
        return Commands.literal("bloodlines")
                .requires(s -> s.getSender().hasPermission("bloodlines.admin"))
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

    private CommandSender sender(CommandContext<CommandSourceStack> ctx) {
        return ctx.getSource().getSender();
    }

    private int onStart(CommandContext<CommandSourceStack> ctx) {
        plugin.getRaceManager().startAwakening();
        sender(ctx).sendMessage(ComponentUtil.mm("<gold>Race Awakening started.</gold>"));
        return 1;
    }

    private int onStatus(CommandContext<CommandSourceStack> ctx) {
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
        sender(ctx).sendMessage(ComponentUtil.mm(sb.toString()));
        return 1;
    }

    private int onReload(CommandContext<CommandSourceStack> ctx) {
        plugin.getConfigManager().loadAll();
        sender(ctx).sendMessage(ComponentUtil.mm("<green>Configs reloaded.</green>"));
        return 1;
    }

    private int onSetRace(CommandContext<CommandSourceStack> ctx) {
        String targetName = StringArgumentType.getString(ctx, "player");
        String raceRaw = StringArgumentType.getString(ctx, "race");
        RaceType race = RaceType.fromString(raceRaw);
        if (race == null) {
            sender(ctx).sendMessage(ComponentUtil.mm("<red>Unknown race: " + raceRaw + "</red>"));
            return 0;
        }
        Player target = Bukkit.getPlayerExact(targetName);
        if (target == null) {
            sender(ctx).sendMessage(ComponentUtil.mm("<red>Player not online: " + targetName + "</red>"));
            return 0;
        }
        plugin.getRaceManager().assignRace(target, race);
        sender(ctx).sendMessage(ComponentUtil.mm("<green>Set " + target.getName() + " to " + race.getDisplayName() + ".</green>"));
        return 1;
    }

    private int onReset(CommandContext<CommandSourceStack> ctx) {
        String targetName = StringArgumentType.getString(ctx, "player");
        Player target = Bukkit.getPlayerExact(targetName);
        if (target == null) {
            sender(ctx).sendMessage(ComponentUtil.mm("<red>Player not online: " + targetName + "</red>"));
            return 0;
        }
        PlayerProfile p = plugin.getRaceManager().getProfile(target);
        if (p == null) {
            sender(ctx).sendMessage(ComponentUtil.mm("<red>No profile for " + targetName + "</red>"));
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
        sender(ctx).sendMessage(ComponentUtil.mm("<green>Reset " + target.getName() + " (race cleared; will re-roll on next start/join).</green>"));
        return 1;
    }

    private int onUpdate(CommandContext<CommandSourceStack> ctx) {
        if (!sender(ctx).hasPermission("bloodlines.admin")) {
            sender(ctx).sendMessage(ComponentUtil.mm("<red>You need bloodlines.admin.</red>"));
            return 0;
        }
        var checker = plugin.getUpdateChecker();
        if (checker == null) {
            sender(ctx).sendMessage(ComponentUtil.mm("<red>Update checker not initialized.</red>"));
            return 0;
        }
        checker.check();
        if (checker.isUpdateAvailable()) {
            sender(ctx).sendMessage(ComponentUtil.mm("<gold>Update available: <white>" + checker.getLatestTag() + "</white></gold> — download from GitHub releases."));
        } else {
            sender(ctx).sendMessage(ComponentUtil.mm("<green>No update available (current: " + plugin.getDescription().getVersion() + ").</green>"));
        }
        return 1;
    }

    private int onAdmin(CommandContext<CommandSourceStack> ctx) {
        if (!sender(ctx).hasPermission("bloodlines.admin")) {
            sender(ctx).sendMessage(ComponentUtil.mm("<red>Requires bloodlines.admin</red>"));
            return 0;
        }
        if (sender(ctx) instanceof Player p) {
            plugin.getAdminGui().open(p);
        } else {
            sender(ctx).sendMessage(ComponentUtil.mm("<red>Players only.</red>"));
        }
        return 1;
    }
}
