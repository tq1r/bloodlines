package com.bloodlines.command;

import com.bloodlines.BloodlinesPlugin;
import com.bloodlines.model.PlayerProfile;
import com.bloodlines.util.ComponentUtil;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * /race [skills|quests|forge|ascend|info] — player hub + sub-menus.
 */
public class RaceCommand {

    private final BloodlinesPlugin plugin;

    public RaceCommand(BloodlinesPlugin plugin) {
        this.plugin = plugin;
    }

    public LiteralArgumentBuilder<CommandSourceStack> build() {
        return Commands.literal("race")
                .requires(s -> s.getSender() instanceof Player)
                .executes(this::onHub)
                .then(Commands.literal("skills").executes(this::onSkills))
                .then(Commands.literal("quests").executes(this::onQuests))
                .then(Commands.literal("forge").executes(this::onForge))
                .then(Commands.literal("ascend").executes(this::onAscend))
                .then(Commands.literal("guide").executes(this::onGuide))
                .then(Commands.literal("info").executes(this::onInfo));
    }

    private Player player(CommandContext<CommandSourceStack> ctx) {
        return (Player) ctx.getSource().getExecutor();
    }

    private CommandSender sender(CommandContext<CommandSourceStack> ctx) {
        return ctx.getSource().getSender();
    }

    private boolean checkRace(CommandContext<CommandSourceStack> ctx) {
        Player p = player(ctx);
        PlayerProfile prof = plugin.getRaceManager().getProfile(p);
        if (prof == null || !prof.hasRace()) {
            p.sendMessage(ComponentUtil.mm(plugin.getConfigManager().getMsgPrefix()
                    + plugin.getConfigManager().getMessage("no-race", "No race yet.")));
            return false;
        }
        return true;
    }

    private int onHub(CommandContext<CommandSourceStack> ctx) {
        if (!checkRace(ctx)) {
            return 0;
        }
        plugin.getRaceHubGui().open(player(ctx));
        return 1;
    }

    private int onSkills(CommandContext<CommandSourceStack> ctx) {
        if (!checkRace(ctx)) {
            return 0;
        }
        plugin.getSkillTreeGui().open(player(ctx));
        return 1;
    }

    private int onQuests(CommandContext<CommandSourceStack> ctx) {
        if (!checkRace(ctx)) {
            return 0;
        }
        plugin.getQuestGui().open(player(ctx), 0);
        return 1;
    }

    private int onForge(CommandContext<CommandSourceStack> ctx) {
        if (!checkRace(ctx)) {
            return 0;
        }
        plugin.getForgeGui().open(player(ctx), 0);
        return 1;
    }

    private int onAscend(CommandContext<CommandSourceStack> ctx) {
        if (!checkRace(ctx)) {
            return 0;
        }
        plugin.getAscensionGui().open(player(ctx));
        return 1;
    }

    private int onInfo(CommandContext<CommandSourceStack> ctx) {
        Player p = player(ctx);
        PlayerProfile prof = plugin.getRaceManager().getProfile(p);
        if (prof == null || !prof.hasRace()) {
            p.sendMessage(ComponentUtil.mm(plugin.getConfigManager().getMsgPrefix()
                    + plugin.getConfigManager().getMessage("no-race", "No race yet.")));
            return 0;
        }
        var cfg = plugin.getConfigManager().getRaceConfig(prof.getRace());
        double max = plugin.getRaceManager().getResourceMax(p);
        double xpNeed = com.bloodlines.util.XpCurve.xpForLevel(prof.getRaceLevel(),
                plugin.getConfigManager().getMaxLevel(),
                plugin.getConfigManager().getXpBase(), plugin.getConfigManager().getXpPerLevel());
        StringBuilder sb = new StringBuilder();
        sb.append("<gold><bold>Race Info</bold></gold>\n");
        sb.append("<gray>Race: ").append(prof.getRace().getDisplayName()).append(" (").append(prof.getRace().getTitle()).append(")</gray>\n");
        sb.append("<gray>Level: ").append(prof.getRaceLevel()).append(" / ").append(plugin.getConfigManager().getMaxLevel()).append("</gray>\n");
        sb.append("<gray>XP: ").append(ComponentUtil.progressBar(prof.getRaceXp(), xpNeed, 20)).append("</gray>\n");
        sb.append("<gray>").append(cfg == null ? "Resource" : cfg.resourceDisplayName()).append(": ")
                .append(ComponentUtil.progressBar(prof.getResource(), max, 20)).append("</gray>\n");
        sb.append("<gray>Skill points: ").append(prof.getSkillPoints()).append(" | Unlocked: ").append(prof.getUnlockedSkills().size()).append("</gray>\n");
        sb.append("<gray>Ascension: Tier ").append(prof.getAscensionTier()).append("</gray>\n");
        sb.append("<gray>Shards: ").append(prof.getSkillShards()).append(" | Fragments: ").append(prof.getRelicFragments())
                .append(" | Astral: ").append(prof.getAstralShards()).append(" | Cores: ").append(prof.getEssenceCores()).append("</gray>\n");
        sb.append("<gray>Active effects:</gray>\n");
        for (var e : prof.getActivePotionEffects()) {
            sb.append("<gray> - ").append(e.getType().key().value()).append(" ").append(e.getAmplifier() + 1).append("</gray>\n");
        }
        if (prof.getActivePotionEffects().isEmpty()) {
            sb.append("<gray> - None</gray>\n");
        }
        p.sendMessage(ComponentUtil.mm(sb.toString()));
        return 1;
    }

    private int onGuide(CommandContext<CommandSourceStack> ctx) {
        Player p = player(ctx);
        StringBuilder sb = new StringBuilder();
        sb.append("<gold><bold>Bloodlines Guide</bold></gold>\n");
        sb.append("<gray>1. Race assigned? Check /race info</gray>\n");
        sb.append("<gray>2. Skills? Open /race skills (Red=Locked, Yellow=Avail, Lime=Unlocked)</gray>\n");
        sb.append("<gray>3. Quests? /race quests — Chapters I-V + 3 daily contracts</gray>\n");
        sb.append("<gray>4. Abilities: right-click your race catalyst = Primary; sneak+right-click = Secondary</gray>\n");
        sb.append("<gray>5. Gear: /race forge -> craft race weapon/armor with forge materials</gray>\n");
        sb.append("<gray>6. Endgame: reach Level 50 + kill Ender Dragon -> /race ascend for Ascension</gray>\n");
        sb.append("<gray>7. Stuck on quest? Check daily contracts rollover at midnight; restart if forgot start</gray>\n");
        p.sendMessage(ComponentUtil.mm(sb.toString()));
        return 1;
    }
}
