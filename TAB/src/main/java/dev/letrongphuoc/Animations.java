package dev.letrongphuoc;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

final class Animations {
    private static final Animations EMPTY = new Animations(false, Map.of());
    private static final List<String> DEFAULT_SHIMMER_COLORS = List.of(
            "#F2A0A8", "#EB9DB3", "#E49ABD", "#DE96C8", "#D793D3", "#D090DD",
            "#C98DE8", "#D29EE7", "#DBAFE5", "#E4C0E4", "#EDD0E3", "#F6E1E1",
            "#FFF2E0", "#FDE4D7", "#FBD7CD", "#F8C9C4", "#F6BBBB"
    );

    private final boolean enabled;
    private final Map<String, Animation> animations;

    private Animations(boolean enabled, Map<String, Animation> animations) {
        this.enabled = enabled;
        this.animations = animations;
    }

    static Animations load(tab plugin) {
        File file = new File(plugin.getDataFolder(), "animations.yml");
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        if (!yaml.getBoolean("enabled", true)) {
            return EMPTY;
        }

        ConfigurationSection section = yaml.getConfigurationSection("animations");
        if (section == null) {
            return EMPTY;
        }

        Map<String, Animation> animations = new HashMap<>();
        for (String key : section.getKeys(false)) {
            Animation animation = read(section, key);
            if (animation != null) {
                animations.put(key.toLowerCase(Locale.ROOT), animation);
            }
        }
        return animations.isEmpty() ? EMPTY : new Animations(true, Map.copyOf(animations));
    }

    String render(String text, long tick, String assigned, UUID owner, AnimationAssignments assignments) {
        if (!enabled || animations.isEmpty() || (!text.contains("{animation") && !text.contains("%animation"))) {
            return text;
        }

        Animation override = assigned == null ? null : animations.get(assigned.toLowerCase(Locale.ROOT));
        String overrideFrame = override == null ? "" : override.frame(tick);
        String rendered = text;
        rendered = rendered
                .replace("{animation}", overrideFrame)
                .replace("%animation%", overrideFrame);

        for (Map.Entry<String, Animation> entry : animations.entrySet()) {
            String frame;
            if (override != null) {
                frame = overrideFrame;
            } else if (assignments.disabled(owner, entry.getKey())) {
                frame = "";
            } else {
                frame = entry.getValue().frame(tick);
            }
            rendered = rendered
                    .replace("{animation:" + entry.getKey() + "}", frame)
                    .replace("%animation:" + entry.getKey() + "%", frame);
        }
        return rendered;
    }

    boolean contains(String animation) {
        return animation != null && animations.containsKey(animation.toLowerCase(Locale.ROOT));
    }

    List<String> names() {
        ArrayList<String> names = new ArrayList<>(animations.keySet());
        names.sort(String::compareToIgnoreCase);
        return List.copyOf(names);
    }

    static boolean hasToken(List<String> lines) {
        for (String line : lines) {
            if (hasToken(line)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasToken(String text) {
        return text.contains("{animation") || text.contains("%animation");
    }

    private static Animation read(ConfigurationSection parent, String key) {
        ConfigurationSection section = parent.getConfigurationSection(key);
        if (section == null) {
            List<String> frames = parent.getStringList(key);
            return frames.isEmpty() ? null : new Animation(20L, color(frames));
        }

        List<String> frames = section.getStringList("frames");
        if (frames.isEmpty()) {
            String frame = section.getString("frame");
            if (frame != null && !frame.isBlank()) {
                frames = List.of(frame);
            }
        }
        if (frames.isEmpty()) {
            frames = generatedFrames(section);
        }
        if (frames.isEmpty()) {
            return null;
        }
        frames = wrap(frames, section.getString("prefix", section.getString("tag-prefix", "")), section.getString("suffix", section.getString("tag-suffix", "")));

        long interval = Math.max(1L, section.getLong("interval", section.getLong("update-interval", 20L)));
        return new Animation(interval, color(frames));
    }

    private static List<String> color(List<String> frames) {
        ArrayList<String> colored = new ArrayList<>(frames.size());
        for (String frame : frames) {
            colored.add(Color.color(frame));
        }
        return List.copyOf(colored);
    }

    private static List<String> generatedFrames(ConfigurationSection section) {
        String style = section.getString("style", "").toLowerCase(Locale.ROOT);
        if (style.isBlank()) {
            return List.of();
        }

        String text = section.getString("text", "");
        if (text.isBlank()) {
            return List.of();
        }

        List<String> colors = colors(section);
        int steps = Math.max(1, section.getInt("steps", colors.size()));
        colors = palette(colors, steps);
        String format = section.getString("format", section.getString("formats", ""));
        return switch (style) {
            case "shimmer", "shine", "sweep" -> shimmer(text, colors, steps, format);
            case "pulse", "blink" -> pulse(text, colors, steps, format);
            default -> List.of();
        };
    }

    private static List<String> shimmer(String text, List<String> colors, int steps, String format) {
        ArrayList<String> frames = new ArrayList<>(steps);
        for (int frame = 0; frame < steps; frame++) {
            StringBuilder out = new StringBuilder(text.length() * 12);
            int coloredIndex = 0;
            for (int i = 0; i < text.length(); i++) {
                char c = text.charAt(i);
                if (Character.isWhitespace(c)) {
                    out.append(c);
                    continue;
                }
                out.append(colors.get((coloredIndex + frame) % colors.size())).append(format).append(c);
                coloredIndex++;
            }
            frames.add(out.toString());
        }
        return frames;
    }

    private static List<String> pulse(String text, List<String> colors, int steps, String format) {
        ArrayList<String> frames = new ArrayList<>(steps);
        for (int frame = 0; frame < steps; frame++) {
            frames.add(colors.get(frame % colors.size()) + format + text);
        }
        return frames;
    }

    private static List<String> wrap(List<String> frames, String prefix, String suffix) {
        if (frames.isEmpty() || (prefix.isEmpty() && suffix.isEmpty())) {
            return frames;
        }

        ArrayList<String> wrapped = new ArrayList<>(frames.size());
        for (String frame : frames) {
            wrapped.add(prefix + frame + suffix);
        }
        return List.copyOf(wrapped);
    }

    private static List<String> colors(ConfigurationSection section) {
        List<String> values = section.getStringList("colors");
        if (values.isEmpty()) {
            String value = section.getString("color");
            values = value == null || value.isBlank() ? DEFAULT_SHIMMER_COLORS : List.of(value);
        }

        ArrayList<String> colors = new ArrayList<>(values.size());
        for (String value : values) {
            if (!value.isBlank()) {
                colors.add(colorToken(value));
            }
        }
        return colors.isEmpty() ? DEFAULT_SHIMMER_COLORS : List.copyOf(colors);
    }

    private static String colorToken(String value) {
        String token = value.trim();
        return token.length() == 1 && "0123456789abcdefklmnor".indexOf(Character.toLowerCase(token.charAt(0))) >= 0
                ? "&" + token
                : token;
    }

    private static List<String> palette(List<String> colors, int steps) {
        if (colors.size() < 2 || steps <= colors.size()) {
            return colors;
        }

        int[] stops = new int[colors.size()];
        for (int i = 0; i < colors.size(); i++) {
            int rgb = rgb(colors.get(i));
            if (rgb < 0) {
                return colors;
            }
            stops[i] = rgb;
        }

        ArrayList<String> palette = new ArrayList<>(steps);
        for (int i = 0; i < steps; i++) {
            double position = (double) i * stops.length / steps;
            int index = (int) position;
            double blend = position - index;
            palette.add(hex(mix(stops[index], stops[(index + 1) % stops.length], blend)));
        }
        return List.copyOf(palette);
    }

    private static int rgb(String color) {
        String hex = color.trim();
        if (hex.startsWith("<#") && hex.endsWith(">")) {
            hex = hex.substring(2, hex.length() - 1);
        } else if (hex.startsWith("#")) {
            hex = hex.substring(1);
        }
        if (hex.length() != 6) {
            return -1;
        }

        try {
            return Integer.parseInt(hex, 16);
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    private static int mix(int from, int to, double blend) {
        int r = mixChannel(from >> 16, to >> 16, blend);
        int g = mixChannel(from >> 8, to >> 8, blend);
        int b = mixChannel(from, to, blend);
        return (r << 16) | (g << 8) | b;
    }

    private static int mixChannel(int from, int to, double blend) {
        return (int) Math.round((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * blend);
    }

    private static String hex(int rgb) {
        return String.format(Locale.ROOT, "#%06X", rgb & 0xFFFFFF);
    }

    private record Animation(long interval, List<String> frames) {
        String frame(long tick) {
            return frames.get((int) ((tick / interval) % frames.size()));
        }
    }
}
