package es.z.memestickers;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Extrae board_id y pin_count de JSON/HTML de Pinterest. Java puro. */
public final class BoardInfoParser {
    public static class Info {
        public String boardId = I18n.t("");
        public int pinCount = 0;
    }

    private BoardInfoParser() { }

    public static Info parse(String body, String username, String slug) {
        Info info = new Info();
        if (body == null || body.isEmpty()) return info;
        String s = body.replace(I18n.t("\\/"), I18n.t("/")).replace(I18n.t("\\u002F"), I18n.t("/"));
        String path = I18n.t("/") + username + I18n.t("/") + slug + I18n.t("/");
        // Ventanas alrededor de la URL del tablero: el objeto tablero
        // suele llevar id y pin_count cerca de su url.
        int from = 0;
        while (true) {
            int at = s.indexOf(path, from);
            if (at < 0) break;
            String window = s.substring(Math.max(0, at - 3000),
                    Math.min(s.length(), at + 3000));
            if (info.boardId.isEmpty()) info.boardId = idIn(window);
            if (info.pinCount == 0) info.pinCount = pinCountIn(window);
            if (!info.boardId.isEmpty() && info.pinCount > 0) return info;
            from = at + path.length();
        }
        if (info.boardId.isEmpty()) info.boardId = idIn(s);
        if (info.pinCount == 0) info.pinCount = pinCountIn(s);
        return info;
    }

    private static String idIn(String s) {
        String[] patterns = {
            I18n.t("\"board_id\"\\s*:\\s*\"?(\\d{6,})\"?"),
            I18n.t("\"boardId\"\\s*:\\s*\"?(\\d{6,})\"?"),
            I18n.t("\"board\"\\s*:\\s*\\{[^}]{0,600}?\"id\"\\s*:\\s*\"?(\\d{6,})\"?"),
            I18n.t("\"id\"\\s*:\\s*\"(\\d{12,})\"[^}]{0,800}?\"pin_count\"\\s*:"),
            I18n.t("\"pin_count\"\\s*:\\s*\\d+[^}]{0,800}?\"id\"\\s*:\\s*\"(\\d{12,})\""),
            I18n.t("\"type\"\\s*:\\s*\"board\"[^}]{0,800}?\"id\"\\s*:\\s*\"(\\d{12,})\""),
            I18n.t("\"id\"\\s*:\\s*\"(\\d{12,})\"[^}]{0,800}?\"type\"\\s*:\\s*\"board\"")
        };
        for (String p : patterns) {
            Matcher m = Pattern.compile(p).matcher(s);
            if (m.find()) return m.group(1);
        }
        return I18n.t("");
    }

    private static int pinCountIn(String s) {
        Matcher m = Pattern.compile(I18n.t("\"pin_count\"\\s*:\\s*(\\d+)")).matcher(s);
        if (!m.find()) return 0;
        try { return Integer.parseInt(m.group(1)); } catch (Exception e) { return 0; }
    }
}
