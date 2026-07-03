package dev.letrongphuoc;

import java.util.List;
import org.bukkit.configuration.ConfigurationSection;

record BoardConfig(
        boolean enabled,
        long updateInterval,
        boolean hideNumbers,
        boolean placeholderApi,
        String title,
        List<String> lines
) {
    static BoardConfig load(tab plugin) {
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("scoreboard");
        if (section == null) {
            throw new IllegalStateException("Missing scoreboard config section.");
        }

        return new BoardConfig(
                section.getBoolean("enabled", true),
                Math.max(1L, section.getLong("update-interval", 20L)),
                section.getBoolean("hide-numbers", true),
                plugin.getServer().getPluginManager().isPluginEnabled("PlaceholderAPI"),
                section.getString("title", "&b&lTAB"),
                limited(section.getStringList("lines"))
        );
    }

    int lineCount() {
        return lines.size();
    }

    private static List<String> limited(List<String> lines) {
        int size = Math.min(lines.size(), 15);
        return List.copyOf(lines.subList(0, size));
    }
}
