package dev.letrongphuoc;

import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

record ChatConfig(
        boolean enabled,
        boolean placeholderApi,
        boolean messageColors,
        boolean capitalizeFirstLetter,
        Map<String, ChatFormat> groups
) {
    private static final ChatFormat DEFAULT = new ChatFormat(
            "{name} &8> &f{message}",
            "%player_name%",
            List.of(
                    "&8&m--------------------",
                    "&fName: <#33BBFF>%player_name%",
                    "&fGroup: &7%luckperms_primary_group_name%",
                    "&fHealth: &c%health%&7/&c%player_max_health%",
                    "&fPing: &a%ping%ms",
                    "&8&m--------------------"
            )
    );

    static ChatConfig load(tab plugin) {
        File file = new File(plugin.getDataFolder(), "chat.yml");
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);

        Map<String, ChatFormat> groups = new HashMap<>();
        ConfigurationSection groupSection = yaml.getConfigurationSection("groups");
        if (groupSection != null) {
            for (String group : groupSection.getKeys(false)) {
                groups.put(group.toLowerCase(Locale.ROOT), read(groupSection.getConfigurationSection(group)));
            }
        }

        return new ChatConfig(
                yaml.getBoolean("enabled", true),
                plugin.getServer().getPluginManager().isPluginEnabled("PlaceholderAPI"),
                yaml.getBoolean("message-colors", false),
                yaml.getBoolean("capitalize-first-letter", false),
                Map.copyOf(groups)
        );
    }

    ChatFormat resolve(String group) {
        if (group != null) {
            ChatFormat format = groups.get(group.toLowerCase(Locale.ROOT));
            if (format != null) {
                return format;
            }
        }
        return groups.getOrDefault("default", DEFAULT);
    }

    private static ChatFormat read(ConfigurationSection section) {
        if (section == null) {
            return DEFAULT;
        }

        return new ChatFormat(
                normalize(section.getString("format", DEFAULT.format())),
                section.getString("name", DEFAULT.name()),
                hover(section)
        );
    }

    private static String normalize(String format) {
        String normalized = format.replace("%message%", "{message}");
        if (!hasNameToken(normalized)) {
            normalized = "{name} " + normalized;
        }
        if (!normalized.contains("{message}")) {
            normalized = normalized + " {message}";
        }
        return normalized;
    }

    private static boolean hasNameToken(String format) {
        return format.contains("{name}")
                || format.contains("%player_name%")
                || format.contains("%player%");
    }

    private static List<String> hover(ConfigurationSection section) {
        if (section.isList("hover")) {
            return List.copyOf(section.getStringList("hover"));
        }

        String value = section.getString("hover");
        if (value == null) {
            return DEFAULT.hover();
        }
        return value.isBlank() ? List.of() : List.of(value);
    }

    record ChatFormat(String format, String name, List<String> hover) {
    }
}
