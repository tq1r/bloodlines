package com.bloodlines.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

/**
 * MiniMessage + progress-bar helpers. All chat/GUI text goes through
 * {@link #mm(String)} so no raw legacy color codes are used anywhere.
 */
public final class ComponentUtil {

    private static final MiniMessage MM = MiniMessage.miniMessage();

    private ComponentUtil() {
    }

    /** Parses a MiniMessage string into an Adventure Component. */
    public static Component mm(String s) {
        return MM.deserialize(s == null ? "" : s);
    }

    /** Plain-text form of a component (for GUI title comparisons). */
    public static String plain(Component c) {
        return PlainTextComponentSerializer.plainText().serialize(c);
    }

    /**
     * ASCII progress bar (vanilla-font safe): {@code [#######-------]}.
     */
    public static String progressBar(double current, double max, int width) {
        return bar(current, max, width, '#', '-');
    }

    /**
     * Progress bar wrapped in the given MiniMessage color tag for filled
     * portion plus gray for the empty portion, e.g. coloredBar(x, y, 20, "aqua").
     */
    public static String coloredBar(double current, double max, int width, String color) {
        int filled = segments(current, max, width);
        StringBuilder sb = new StringBuilder();
        sb.append('<').append(color).append('>');
        repeat(sb, '#', filled);
        sb.append("</").append(color).append("><gray>");
        repeat(sb, '-', width - filled);
        sb.append("</gray>");
        return sb.toString();
    }

    private static String bar(double current, double max, int width, char full, char empty) {
        int filled = segments(current, max, width);
        StringBuilder sb = new StringBuilder("[");
        repeat(sb, full, filled);
        repeat(sb, empty, width - filled);
        return sb.append(']').toString();
    }

    private static int segments(double current, double max, int width) {
        if (max <= 0) {
            return 0;
        }
        double ratio = Math.max(0.0, Math.min(1.0, current / max));
        return (int) Math.round(ratio * width);
    }

    private static void repeat(StringBuilder sb, char c, int count) {
        for (int i = 0; i < count; i++) {
            sb.append(c);
        }
    }
}
