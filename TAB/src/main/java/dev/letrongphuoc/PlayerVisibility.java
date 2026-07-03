package dev.letrongphuoc;

import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.metadata.MetadataValue;

final class PlayerVisibility {
    private static final List<String> VANISH_METADATA = List.of(
            "vanished",
            "vanish",
            "VanishNoPacket",
            "SuperVanish",
            "PremiumVanish"
    );

    private PlayerVisibility() {
    }

    static boolean canSeeName(Player viewer, Player target) {
        return !hasVanishMetadata(target) && viewer.canSee(target);
    }

    static boolean isVanished(Player player) {
        return hasVanishMetadata(player) || hiddenFromAnyViewer(player);
    }

    static boolean hasVanishFlag(Player player) {
        return hasVanishMetadata(player);
    }

    private static boolean hasVanishMetadata(Player player) {
        for (String key : VANISH_METADATA) {
            if (truthyMetadata(player, key)) {
                return true;
            }
        }
        return player.getScoreboardTags().contains("vanished");
    }

    private static boolean truthyMetadata(Player player, String key) {
        if (!player.hasMetadata(key)) {
            return false;
        }

        for (MetadataValue value : player.getMetadata(key)) {
            if (value.asBoolean() || "true".equalsIgnoreCase(value.asString())) {
                return true;
            }
        }
        return false;
    }

    private static boolean hiddenFromAnyViewer(Player player) {
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (!viewer.getUniqueId().equals(player.getUniqueId()) && !viewer.canSee(player)) {
                return true;
            }
        }
        return false;
    }
}
