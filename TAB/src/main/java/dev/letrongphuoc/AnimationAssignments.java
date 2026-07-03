package dev.letrongphuoc;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

final class AnimationAssignments {
    private static final String FILE_NAME = "animation-data.yml";

    private final tab plugin;
    private final File file;
    private final Map<UUID, String> assignments = new HashMap<>();
    private final Map<UUID, Set<String>> disabled = new HashMap<>();
    private boolean dirty;

    private AnimationAssignments(tab plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), FILE_NAME);
    }

    static AnimationAssignments load(tab plugin) {
        AnimationAssignments data = new AnimationAssignments(plugin);
        data.load();
        return data;
    }

    boolean set(Player player, String animation) {
        UUID playerId = player.getUniqueId();
        String key = normalize(animation);
        String previous = assignments.put(playerId, key);
        boolean changed = !key.equals(previous);

        Set<String> disabledAnimations = disabled.get(playerId);
        if (disabledAnimations != null && disabledAnimations.remove(key)) {
            changed = true;
            if (disabledAnimations.isEmpty()) {
                disabled.remove(playerId);
            }
        }
        dirty |= changed;
        return changed;
    }

    boolean unset(Player player, String animation) {
        UUID playerId = player.getUniqueId();
        String key = normalize(animation);
        boolean changed = assignments.remove(playerId, key);
        if (disabled.computeIfAbsent(playerId, ignored -> new HashSet<>()).add(key)) {
            changed = true;
        }
        dirty |= changed;
        return changed;
    }

    String get(UUID playerId) {
        return assignments.get(playerId);
    }

    boolean disabled(UUID playerId, String animation) {
        Set<String> disabledAnimations = disabled.get(playerId);
        return disabledAnimations != null && disabledAnimations.contains(animation);
    }

    boolean save() {
        if (!dirty) {
            return true;
        }

        YamlConfiguration yaml = new YamlConfiguration();
        List<UUID> playerIds = playerIds();
        for (UUID playerId : playerIds) {
            String path = "players." + playerId;
            String animation = assignments.get(playerId);
            Set<String> disabledAnimations = disabled.get(playerId);
            if (animation != null) {
                yaml.set(path + ".animation", animation);
            }
            if (disabledAnimations != null && !disabledAnimations.isEmpty()) {
                yaml.set(path + ".disabled", sorted(disabledAnimations));
            }
        }

        try {
            File parent = file.getParentFile();
            if (parent != null && !parent.exists() && !parent.mkdirs() && !parent.exists()) {
                throw new IOException("Could not create data folder: " + parent);
            }
            yaml.save(file);
            dirty = false;
            return true;
        } catch (IOException exception) {
            plugin.getLogger().warning("Could not save " + FILE_NAME + ": " + exception.getMessage());
            return false;
        }
    }

    private void load() {
        if (!file.isFile()) {
            return;
        }

        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection players = yaml.getConfigurationSection("players");
        if (players == null) {
            return;
        }

        for (String key : players.getKeys(false)) {
            UUID playerId = uuid(key);
            if (playerId == null) {
                continue;
            }

            String animation = players.getString(key + ".animation");
            if (animation != null && !animation.isBlank()) {
                assignments.put(playerId, normalize(animation));
            }

            List<String> disabledAnimations = players.getStringList(key + ".disabled");
            if (!disabledAnimations.isEmpty()) {
                Set<String> values = new HashSet<>();
                for (String disabledAnimation : disabledAnimations) {
                    if (!disabledAnimation.isBlank()) {
                        values.add(normalize(disabledAnimation));
                    }
                }
                if (!values.isEmpty()) {
                    disabled.put(playerId, values);
                }
            }
        }
    }

    private List<UUID> playerIds() {
        Set<UUID> ids = new HashSet<>(assignments.keySet());
        ids.addAll(disabled.keySet());
        ArrayList<UUID> sorted = new ArrayList<>(ids);
        sorted.sort(Comparator.comparing(UUID::toString));
        return sorted;
    }

    private static List<String> sorted(Set<String> values) {
        ArrayList<String> sorted = new ArrayList<>(values);
        sorted.sort(String::compareToIgnoreCase);
        return sorted;
    }

    private static UUID uuid(String value) {
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private static String normalize(String animation) {
        return animation.toLowerCase(Locale.ROOT);
    }
}
