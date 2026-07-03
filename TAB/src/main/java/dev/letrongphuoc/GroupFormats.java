package dev.letrongphuoc;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

final class GroupFormats {
    private static final GroupFormat PLAIN = new GroupFormat("", "", "", "", List.of(), List.of());

    private final boolean enabled;
    private final boolean placeholderApi;
    private final GroupFormat fallback;
    private final Map<String, GroupFormat> formats;
    private final LuckPermsGroups luckPerms;

    private GroupFormats(boolean enabled, boolean placeholderApi, GroupFormat fallback, Map<String, GroupFormat> formats, LuckPermsGroups luckPerms) {
        this.enabled = enabled;
        this.placeholderApi = placeholderApi;
        this.fallback = fallback;
        this.formats = formats;
        this.luckPerms = luckPerms;
    }

    static GroupFormats load(tab plugin) {
        File file = new File(plugin.getDataFolder(), "groups.yml");
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        Map<String, GroupFormat> formats = new HashMap<>();
        ConfigurationSection groups = yaml.getConfigurationSection("groups");
        if (groups != null) {
            for (String group : groups.getKeys(false)) {
                formats.put(group.toLowerCase(Locale.ROOT), read(groups.getConfigurationSection(group), null));
            }
        }

        return new GroupFormats(
                yaml.getBoolean("enabled", true),
                plugin.getServer().getPluginManager().isPluginEnabled("PlaceholderAPI"),
                read(yaml.getConfigurationSection("fallback"), yaml.getString("fallback-name-format")),
                Map.copyOf(formats),
                LuckPermsGroups.hook(plugin)
        );
    }

    String name(Player player) {
        GroupFormat group = resolve(player);
        return format(player, group.tabPrefix() + "%player_name%" + group.tabSuffix());
    }

    Tag tag(Player player) {
        GroupFormat group = resolve(player);
        return new Tag(
                format(player, group.prefix()),
                format(player, group.suffix()),
                format(player, group.aboveName()),
                format(player, group.belowName())
        );
    }

    private GroupFormat resolve(Player player) {
        if (!enabled) {
            return PLAIN;
        }

        String group = luckPerms == null ? null : luckPerms.primaryGroup(player);
        if (group != null) {
            GroupFormat format = formats.get(group.toLowerCase(Locale.ROOT));
            if (format != null) {
                return format;
            }
        }
        return formats.getOrDefault("default", fallback);
    }

    private String format(Player player, String text) {
        return Color.color(Placeholders.apply(player, text, placeholderApi));
    }

    private List<String> format(Player player, List<String> lines) {
        if (lines.isEmpty()) {
            return List.of();
        }

        ArrayList<String> formatted = new ArrayList<>(lines.size());
        for (String line : lines) {
            formatted.add(format(player, line));
        }
        return List.copyOf(formatted);
    }

    private static GroupFormat read(ConfigurationSection section, String legacyNameFormat) {
        if (section == null) {
            return fromLegacy(legacyNameFormat, PLAIN);
        }

        String prefix = section.getString("prefix");
        String suffix = section.getString("suffix");
        if (prefix == null && suffix == null) {
            GroupFormat legacy = fromLegacy(section.getString("name-format", legacyNameFormat), null);
            if (legacy != null) {
                return new GroupFormat(
                        legacy.prefix(),
                        legacy.suffix(),
                        legacy.tabPrefix(),
                        legacy.tabSuffix(),
                        aboveName(section),
                        belowName(section)
                );
            }
        }

        prefix = prefix == null ? "" : prefix;
        suffix = suffix == null ? "" : suffix;
        return new GroupFormat(
                prefix,
                suffix,
                section.getString("tab-prefix", prefix),
                section.getString("tab-suffix", suffix),
                aboveName(section),
                belowName(section)
        );
    }

    private static GroupFormat fromLegacy(String text, GroupFormat fallback) {
        if (text == null || text.isBlank()) {
            return fallback;
        }
        NameParts parts = splitName(text);
        return parts == null
                ? new GroupFormat(text, "", text, "", List.of(), List.of())
                : new GroupFormat(parts.prefix(), parts.suffix(), parts.prefix(), parts.suffix(), List.of(), List.of());
    }

    private static List<String> aboveName(ConfigurationSection section) {
        List<String> lines = lines(section, "abovename");
        return lines.isEmpty() ? lines(section, "above-name") : lines;
    }

    private static List<String> belowName(ConfigurationSection section) {
        List<String> lines = lines(section, "belowname");
        return lines.isEmpty() ? lines(section, "below-name") : lines;
    }

    private static List<String> lines(ConfigurationSection section, String key) {
        if (section.isList(key)) {
            return List.copyOf(section.getStringList(key));
        }

        String value = section.getString(key);
        return value == null || value.isBlank() ? List.of() : List.of(value);
    }

    private static NameParts splitName(String text) {
        int index = -1;
        String token = null;
        for (String candidate : new String[]{"%player_name%", "%player%"}) {
            int next = text.indexOf(candidate);
            if (next >= 0 && (index == -1 || next < index)) {
                index = next;
                token = candidate;
            }
        }
        return token == null ? null : new NameParts(text.substring(0, index), text.substring(index + token.length()));
    }

    record Tag(String prefix, String suffix, List<String> aboveName, List<String> belowName) {
    }

    private record GroupFormat(String prefix, String suffix, String tabPrefix, String tabSuffix, List<String> aboveName, List<String> belowName) {
    }

    private record NameParts(String prefix, String suffix) {
    }
}
