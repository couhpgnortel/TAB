package dev.letrongphuoc;

import java.util.ArrayList;
import java.util.List;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.ChatColor;

final class Color {
    static final char CODE = ChatColor.COLOR_CHAR;

    private static final String LEGACY_CODES = "0123456789abcdefklmnor";

    private Color() {
    }

    static String color(String text) {
        StringBuilder out = null;
        int last = 0;

        for (int i = 0; i < text.length(); ) {
            int token = tokenLength(text, i);
            if (token == 0) {
                i++;
                continue;
            }

            if (text.charAt(i) == CODE) {
                i += token;
                continue;
            }

            if (out == null) {
                out = new StringBuilder(text.length() + 16);
            }
            out.append(text, last, i);

            if (isHexToken(text, i)) {
                appendHex(out, text, hexStart(text, i));
            } else {
                out.append(CODE).append(Character.toLowerCase(text.charAt(i + 1)));
            }

            i += token;
            last = i;
        }

        return out == null ? text : out.append(text, last, text.length()).toString();
    }

    static BaseComponent[] legacyComponents(String text) {
        List<BaseComponent> components = new ArrayList<>();
        StringBuilder out = new StringBuilder(text.length());
        LegacyStyle style = new LegacyStyle();

        for (int i = 0; i < text.length(); ) {
            int token = legacyToken(text, i);
            if (token == 0) {
                out.append(text.charAt(i++));
                continue;
            }

            flush(components, out, style);
            applyLegacy(style, text, i, token);
            i += token;
        }

        flush(components, out, style);
        return components.toArray(BaseComponent[]::new);
    }

    private static int tokenLength(String text, int index) {
        char c = text.charAt(index);

        if (c == '&') {
            if (index + 7 < text.length() && text.charAt(index + 1) == '#' && hasHex(text, index + 2)) {
                return 8;
            }
            return legacyLength(text, index);
        }

        if (c == CODE) {
            if (hasSectionHex(text, index)) {
                return 14;
            }
            return legacyLength(text, index);
        }

        if (c == '<') {
            return index + 8 < text.length()
                    && text.charAt(index + 1) == '#'
                    && hasHex(text, index + 2)
                    && text.charAt(index + 8) == '>' ? 9 : 0;
        }

        return c == '#'
                && (index == 0 || (text.charAt(index - 1) != '&' && text.charAt(index - 1) != '<'))
                && index + 6 < text.length()
                && hasHex(text, index + 1) ? 7 : 0;
    }

    private static int legacyLength(String text, int index) {
        return index + 1 < text.length() && LEGACY_CODES.indexOf(Character.toLowerCase(text.charAt(index + 1))) >= 0 ? 2 : 0;
    }

    private static boolean isHexToken(String text, int index) {
        char c = text.charAt(index);
        return c == '#'
                || c == '<'
                || (c == '&' && index + 1 < text.length() && text.charAt(index + 1) == '#')
                || (c == CODE && index + 1 < text.length() && Character.toLowerCase(text.charAt(index + 1)) == 'x');
    }

    private static int hexStart(String text, int index) {
        return text.charAt(index) == '#' ? index + 1 : index + 2;
    }

    private static boolean hasHex(String text, int start) {
        if (start + 5 >= text.length()) {
            return false;
        }
        for (int i = start; i < start + 6; i++) {
            if (Character.digit(text.charAt(i), 16) == -1) {
                return false;
            }
        }
        return true;
    }

    private static boolean hasSectionHex(String text, int index) {
        if (index + 13 >= text.length() || Character.toLowerCase(text.charAt(index + 1)) != 'x') {
            return false;
        }
        for (int i = index + 2; i < index + 14; i += 2) {
            if (text.charAt(i) != CODE || Character.digit(text.charAt(i + 1), 16) == -1) {
                return false;
            }
        }
        return true;
    }

    private static void appendHex(StringBuilder out, String text, int start) {
        out.append(CODE).append('x');
        for (int i = 0; i < 6; i++) {
            out.append(CODE).append(text.charAt(start + i));
        }
    }

    private static int legacyToken(String text, int index) {
        if (index + 1 >= text.length() || text.charAt(index) != CODE) {
            return 0;
        }

        char code = Character.toLowerCase(text.charAt(index + 1));
        if (code == 'x' && hasSectionHex(text, index)) {
            return 14;
        }
        return LEGACY_CODES.indexOf(code) >= 0 ? 2 : 0;
    }

    private static void applyLegacy(LegacyStyle style, String text, int index, int token) {
        char code = Character.toLowerCase(text.charAt(index + 1));
        if (token == 14) {
            style.color = net.md_5.bungee.api.ChatColor.of(sectionHex(text, index));
            style.clearFormats();
            return;
        }

        if ("0123456789abcdef".indexOf(code) >= 0) {
            style.color = net.md_5.bungee.api.ChatColor.getByChar(code);
            style.clearFormats();
            return;
        }

        switch (code) {
            case 'k' -> style.obfuscated = true;
            case 'l' -> style.bold = true;
            case 'm' -> style.strikethrough = true;
            case 'n' -> style.underlined = true;
            case 'o' -> style.italic = true;
            case 'r' -> style.reset();
            default -> {
            }
        }
    }

    private static String sectionHex(String text, int index) {
        StringBuilder hex = new StringBuilder("#");
        for (int i = index + 3; i < index + 14; i += 2) {
            hex.append(text.charAt(i));
        }
        return hex.toString();
    }

    private static void flush(List<BaseComponent> components, StringBuilder out, LegacyStyle style) {
        if (out.isEmpty()) {
            return;
        }

        TextComponent component = new TextComponent(out.toString());
        component.setColor(style.color);
        component.setBold(style.bold);
        component.setItalic(style.italic);
        component.setUnderlined(style.underlined);
        component.setStrikethrough(style.strikethrough);
        component.setObfuscated(style.obfuscated);
        components.add(component);
        out.setLength(0);
    }

    private static final class LegacyStyle {
        private net.md_5.bungee.api.ChatColor color;
        private boolean bold;
        private boolean italic;
        private boolean underlined;
        private boolean strikethrough;
        private boolean obfuscated;

        private void reset() {
            color = null;
            clearFormats();
        }

        private void clearFormats() {
            bold = false;
            italic = false;
            underlined = false;
            strikethrough = false;
            obfuscated = false;
        }
    }
}
