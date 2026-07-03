package dev.letrongphuoc;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;
import net.md_5.bungee.api.chat.hover.content.Text;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;

final class ChatService implements Listener {
    private static final String NAME_TOKEN = "{name}";
    private static final String MESSAGE_TOKEN = "{message}";
    private static final String PLAYER_NAME_TOKEN = "%player_name%";
    private static final String PLAYER_ALIAS_TOKEN = "%player%";

    private final tab plugin;
    private ChatConfig config;
    private LuckPermsGroups luckPerms;

    ChatService(tab plugin) {
        this.plugin = plugin;
    }

    void start() {
        config = ChatConfig.load(plugin);
        luckPerms = config.enabled() ? LuckPermsGroups.hook(plugin) : null;
    }

    void stop() {
        config = null;
        luckPerms = null;
    }

    void reload() {
        stop();
        start();
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    private void onChat(AsyncPlayerChatEvent event) {
        if (config == null || !config.enabled()) {
            return;
        }

        Player sender = event.getPlayer();
        String message = event.getMessage();
        Set<Player> recipients = new LinkedHashSet<>(event.getRecipients());
        event.setCancelled(true);

        Bukkit.getScheduler().runTask(plugin, () -> send(sender, recipients, message));
    }

    private void send(Player sender, Set<Player> recipients, String message) {
        if (!sender.isOnline() || config == null || !config.enabled()) {
            return;
        }

        String group = primaryGroup(sender);
        ChatConfig.ChatFormat format = config.resolve(group);
        TextComponent component = component(sender, format, message);
        for (Player recipient : recipients) {
            if (recipient.isOnline()) {
                recipient.spigot().sendMessage(component);
            }
        }
        Bukkit.getConsoleSender().sendMessage(consoleLine(sender, format, message));
    }

    private String primaryGroup(Player player) {
        return luckPerms == null ? null : luckPerms.primaryGroup(player);
    }

    private TextComponent component(Player player, ChatConfig.ChatFormat format, String message) {
        TextComponent root = new TextComponent("");
        String renderedName = format(player, format.name());
        String renderedPlayerName = format(player, PLAYER_NAME_TOKEN);
        HoverEvent hover = hover(player, format.hover());
        String rawFormat = format.format();

        int index = 0;
        String activeColors = "";
        while (index < rawFormat.length()) {
            Token token = nextToken(rawFormat, index);
            if (token == null) {
                appendLegacy(root, activeColors + format(player, rawFormat.substring(index)));
                break;
            }

            String before = activeColors + format(player, rawFormat.substring(index, token.index()));
            appendLegacy(root, before);
            activeColors = colorsAfter(before, activeColors);

            if (token.type() == TokenType.NAME) {
                String name = activeColors + renderedName;
                appendName(root, name, hover);
                activeColors = colorsAfter(name, activeColors);
            } else if (token.type().isPlayerName()) {
                String name = activeColors + renderedPlayerName;
                appendName(root, name, hover);
                activeColors = colorsAfter(name, activeColors);
            } else {
                String body = activeColors + message(message);
                appendLegacy(root, body);
                activeColors = colorsAfter(body, activeColors);
            }
            index = token.index() + token.type().token().length();
        }
        return root;
    }

    private HoverEvent hover(Player player, List<String> lines) {
        if (lines.isEmpty()) {
            return null;
        }

        List<BaseComponent> components = new ArrayList<>(lines.size() * 2);
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) {
                components.add(new TextComponent("\n"));
            }
            Collections.addAll(components, Color.legacyComponents(format(player, lines.get(i))));
        }
        return new HoverEvent(HoverEvent.Action.SHOW_TEXT, new Text(components.toArray(BaseComponent[]::new)));
    }

    private String consoleLine(Player player, ChatConfig.ChatFormat format, String message) {
        return format(player, format.format())
                .replace(NAME_TOKEN, format(player, format.name()))
                .replace(MESSAGE_TOKEN, message(message));
    }

    private String format(Player player, String text) {
        return Color.color(Placeholders.apply(player, text, config.placeholderApi()));
    }

    private String message(String message) {
        String formatted = config.messageColors()
                ? Color.color(message)
                : stripColor(message);
        return config.capitalizeFirstLetter() ? capitalizeFirstLetter(formatted) : formatted;
    }

    private static Token nextToken(String text, int start) {
        Token next = null;
        for (TokenType type : TokenType.values()) {
            int index = text.indexOf(type.token(), start);
            if (index >= 0 && (next == null || index < next.index())) {
                next = new Token(type, index);
            }
        }
        return next;
    }

    private static void appendLegacy(TextComponent root, String text) {
        if (text.isEmpty()) {
            return;
        }
        for (var component : Color.legacyComponents(text)) {
            root.addExtra(component);
        }
    }

    private static void appendName(TextComponent root, String text, HoverEvent hover) {
        for (var component : Color.legacyComponents(text)) {
            if (hover != null) {
                component.setHoverEvent(hover);
            }
            root.addExtra(component);
        }
    }

    private static String colorsAfter(String text, String fallback) {
        String colors = org.bukkit.ChatColor.getLastColors(text);
        return colors.isEmpty() ? fallback : colors;
    }

    private static String stripColor(String message) {
        String stripped = org.bukkit.ChatColor.stripColor(message);
        return stripped == null ? "" : stripped;
    }

    private static String capitalizeFirstLetter(String message) {
        for (int i = 0; i < message.length(); i++) {
            char c = message.charAt(i);
            if (c == Color.CODE && i + 1 < message.length()) {
                i++;
                continue;
            }
            if (!Character.isLetter(c)) {
                continue;
            }

            char capital = Character.toTitleCase(c);
            if (capital == c) {
                return message;
            }
            return message.substring(0, i) + capital + message.substring(i + 1);
        }
        return message;
    }

    private enum TokenType {
        NAME(NAME_TOKEN),
        MESSAGE(MESSAGE_TOKEN),
        PLAYER_NAME(PLAYER_NAME_TOKEN),
        PLAYER_ALIAS(PLAYER_ALIAS_TOKEN);

        private final String token;

        TokenType(String token) {
            this.token = token;
        }

        private String token() {
            return token;
        }

        private boolean isPlayerName() {
            return this == PLAYER_NAME || this == PLAYER_ALIAS;
        }
    }

    private record Token(TokenType type, int index) {
    }
}
