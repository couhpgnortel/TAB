package dev.letrongphuoc;

record LineText(String prefix, String suffix) {
    private static final int LIMIT = 64;

    static LineText of(String text) {
        if (text.length() <= LIMIT) {
            return new LineText(text, "");
        }

        String prefix = cut(text);
        if (prefix.length() == text.length()) {
            return new LineText(prefix, "");
        }

        String suffix = cut(lastColors(prefix) + text.substring(prefix.length()));
        return new LineText(prefix, suffix);
    }

    private static String cut(String text) {
        StringBuilder out = new StringBuilder(LIMIT);
        for (int i = 0; i < text.length() && out.length() < LIMIT; ) {
            int token = colorTokenLength(text, i);
            if (token > 0) {
                if (out.length() + token > LIMIT) {
                    break;
                }
                out.append(text, i, i + token);
                i += token;
                continue;
            }

            out.append(text.charAt(i++));
        }
        return out.toString();
    }

    private static String lastColors(String text) {
        String color = "";
        StringBuilder formats = new StringBuilder(8);

        for (int i = 0; i < text.length(); ) {
            int token = colorTokenLength(text, i);
            if (token == 0) {
                i++;
                continue;
            }

            char code = Character.toLowerCase(text.charAt(i + 1));
            String value = text.substring(i, i + token);
            if (code == 'x' || "0123456789abcdef".indexOf(code) >= 0) {
                color = value;
                formats.setLength(0);
            } else if (code == 'r') {
                color = "";
                formats.setLength(0);
            } else if ("klmno".indexOf(code) >= 0 && formats.indexOf(value) < 0) {
                formats.append(value);
            }
            i += token;
        }

        return color + formats;
    }

    private static int colorTokenLength(String text, int index) {
        if (index + 1 >= text.length() || text.charAt(index) != Color.CODE) {
            return 0;
        }

        if (Character.toLowerCase(text.charAt(index + 1)) != 'x') {
            return 2;
        }

        int end = index + 14;
        if (end > text.length()) {
            return 2;
        }

        for (int i = index + 2; i < end; i += 2) {
            if (text.charAt(i) != Color.CODE || Character.digit(text.charAt(i + 1), 16) == -1) {
                return 2;
            }
        }
        return 14;
    }
}
