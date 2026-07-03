package dev.letrongphuoc;

import java.util.List;
import org.bukkit.configuration.ConfigurationSection;

record TabListConfig(
        boolean enabled,
        boolean aboveName,
        boolean hideDefaultNametag,
        double aboveNameYOffset,
        double aboveNameLineSpacing,
        org.bukkit.Color aboveNameBackground,
        long updateInterval,
        boolean placeholderApi,
        List<String> header,
        List<String> footer
) {
    private static final org.bukkit.Color DEFAULT_ABOVE_NAME_BACKGROUND = org.bukkit.Color.fromARGB(110, 96, 96, 96);
    private static final org.bukkit.Color TRANSPARENT_BACKGROUND = org.bukkit.Color.fromARGB(0, 0, 0, 0);

    static TabListConfig load(tab plugin) {
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("tablist");
        if (section == null) {
            return disabled(plugin);
        }
        ConfigurationSection aboveName = section.getConfigurationSection("abovename");
        boolean aboveNameEnabled = aboveNameEnabled(section, aboveName);

        return new TabListConfig(
                section.getBoolean("enabled", false),
                aboveNameEnabled,
                aboveNameEnabled && hideDefaultNametag(section, aboveName),
                aboveNameYOffset(aboveName),
                aboveNameLineSpacing(aboveName),
                aboveNameBackground(aboveName),
                Math.max(1L, section.getLong("update-interval", 20L)),
                plugin.getServer().getPluginManager().isPluginEnabled("PlaceholderAPI"),
                List.copyOf(section.getStringList("header")),
                List.copyOf(section.getStringList("footer"))
        );
    }

    private static TabListConfig disabled(tab plugin) {
        return new TabListConfig(
                false,
                false,
                false,
                0.45D,
                0.28D,
                DEFAULT_ABOVE_NAME_BACKGROUND,
                20L,
                plugin.getServer().getPluginManager().isPluginEnabled("PlaceholderAPI"),
                List.of(),
                List.of()
        );
    }

    private static boolean aboveNameEnabled(ConfigurationSection tablist, ConfigurationSection aboveName) {
        return aboveName == null
                ? tablist.getBoolean("self-nametag", true)
                : aboveName.getBoolean("enabled", true);
    }

    private static boolean hideDefaultNametag(ConfigurationSection tablist, ConfigurationSection aboveName) {
        return aboveName == null
                ? tablist.getBoolean("self-nametag", true)
                : aboveName.getBoolean("hide-default-nametag", true);
    }

    private static double aboveNameYOffset(ConfigurationSection aboveName) {
        if (aboveName == null) {
            return 0.45D;
        }
        return aboveName.getDouble("height", aboveName.getDouble("y-offset", 0.45D));
    }

    private static double aboveNameLineSpacing(ConfigurationSection aboveName) {
        if (aboveName == null) {
            return 0.28D;
        }
        return Math.max(0.05D, aboveName.getDouble("line-spacing", 0.28D));
    }

    private static org.bukkit.Color aboveNameBackground(ConfigurationSection aboveName) {
        if (aboveName == null) {
            return DEFAULT_ABOVE_NAME_BACKGROUND;
        }

        if (!aboveName.getBoolean("background-enabled", true)) {
            return TRANSPARENT_BACKGROUND;
        }

        String raw = aboveName.getString("background-color");
        if (raw == null || raw.isBlank()) {
            return DEFAULT_ABOVE_NAME_BACKGROUND;
        }

        return parseBackground(raw, clampAlpha(aboveName.getInt("background-alpha", 110)));
    }

    private static org.bukkit.Color parseBackground(String raw, int alpha) {
        String value = raw.trim();
        if (value.startsWith("<#") && value.endsWith(">")) {
            value = value.substring(2, value.length() - 1);
        }
        if (value.startsWith("#")) {
            value = value.substring(1);
        } else if (value.startsWith("0x") || value.startsWith("0X")) {
            value = value.substring(2);
        }

        try {
            if (value.length() == 6) {
                int rgb = Integer.parseInt(value, 16);
                return org.bukkit.Color.fromARGB(alpha, (rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF);
            }
            if (value.length() == 8) {
                long argb = Long.parseUnsignedLong(value, 16);
                return org.bukkit.Color.fromARGB(
                        (int) ((argb >> 24) & 0xFF),
                        (int) ((argb >> 16) & 0xFF),
                        (int) ((argb >> 8) & 0xFF),
                        (int) (argb & 0xFF)
                );
            }
        } catch (NumberFormatException ignored) {
            return DEFAULT_ABOVE_NAME_BACKGROUND;
        }

        return DEFAULT_ABOVE_NAME_BACKGROUND;
    }

    private static int clampAlpha(int alpha) {
        return Math.max(0, Math.min(255, alpha));
    }
}
