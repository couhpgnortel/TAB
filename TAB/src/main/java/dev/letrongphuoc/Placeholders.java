package dev.letrongphuoc;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import me.clip.placeholderapi.PlaceholderAPI;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;

final class Placeholders {
    private static final Pattern PLACEHOLDER = Pattern.compile("%[^%]+%");
    private static final Pattern DECIMAL_ZERO = Pattern.compile("-?\\d+\\.0");

    private Placeholders() {
    }

    static String apply(Player player, String text, boolean placeholderApi) {
        if (!placeholderApi || text.indexOf('%') == -1) {
            return text;
        }

        String aliased = aliases(text);
        String parsed = PlaceholderAPI.setPlaceholders(player, aliased);
        return parsed.contains(".0") ? trimResolvedDecimals(player, aliased) : parsed;
    }

    private static String aliases(String text) {
        return text
                .replace("%player%", "%player_name%")
                .replace("%online%", "%server_online%")
                .replace("%ping%", "%player_ping%")
                .replace("%tps%", "%server_tps_1%")
                .replace("%health%", "%player_health_rounded%")
                .replace("%maxhealth%", "%player_max_health_rounded%");
    }

    private static String trimResolvedDecimals(Player player, String text) {
        Matcher matcher = PLACEHOLDER.matcher(text);
        Map<String, String> cache = new HashMap<>();
        StringBuilder out = new StringBuilder(text.length());

        while (matcher.find()) {
            String placeholder = matcher.group();
            String value = cache.computeIfAbsent(placeholder, key -> trimDecimalZero(PlaceholderAPI.setPlaceholders(player, key)));
            matcher.appendReplacement(out, Matcher.quoteReplacement(value));
        }
        matcher.appendTail(out);
        return out.toString();
    }

    private static String trimDecimalZero(String value) {
        String plain = ChatColor.stripColor(value);
        if (plain == null || !DECIMAL_ZERO.matcher(plain.trim()).matches()) {
            return value;
        }

        int index = value.lastIndexOf(".0");
        return index < 0 ? value : value.substring(0, index) + value.substring(index + 2);
    }
}
