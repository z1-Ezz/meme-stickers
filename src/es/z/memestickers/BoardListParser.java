package es.z.memestickers;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Extrae la lista de tableros de una respuesta interna de Pinterest o
 * del HTML del perfil, con parseo defensivo por expresiones regulares:
 * la forma exacta del JSON cambia sin aviso, así que se busca el patrón
 * estable «"url":"/usuario/tablero/"» y se recogen nombre, pin_count,
 * id y portada de la ventana de texto cercana. Java puro, testeable.
 */
public final class BoardListParser {

    private static final Pattern URL_PATTERN = Pattern.compile(
            "\"url\"\\s*:\\s*\"\\\\?/([A-Za-z0-9_.-]+)\\\\?/([A-Za-z0-9_.-]+)\\\\?/\"");
    private static final Pattern NAME_PATTERN = Pattern.compile(
            "\"name\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");
    private static final Pattern PIN_COUNT_PATTERN = Pattern.compile(
            "\"pin_count\"\\s*:\\s*(\\d+)");
    private static final Pattern ID_PATTERN = Pattern.compile(
            "\"id\"\\s*:\\s*\"(\\d{6,})\"");
    private static final Pattern COVER_PATTERN = Pattern.compile(
            "\"(?:image_cover_url|image_cover_hd_url|cover_url)\"\\s*:\\s*\""
                    + "((?:[^\"\\\\]|\\\\.)*pinimg[^\"\\\\]*)\"");
    private static final Pattern ANY_PINIMG = Pattern.compile(
            "https?:\\\\?/\\\\?/i\\.pinimg\\.com[^\"'\\s<>]+");
    private static final int WINDOW = 1600;

    private BoardListParser() { }

    /**
     * Tableros encontrados en el texto. Si se pasa un usuario, se
     * descartan tableros de otros usuarios (colaborativos o ruido).
     */
    public static List<BoardRef> parse(String text, String onlyUsername) {
        Map<String, BoardRef> byKey = new LinkedHashMap<>();
        if (text == null || text.isEmpty()) return new ArrayList<>();
        Matcher m = URL_PATTERN.matcher(text);
        while (m.find()) {
            String username = m.group(1);
            String slug = m.group(2);
            if (BoardRef.isReserved(username) || BoardRef.isReserved(slug)) continue;
            if (onlyUsername != null && !onlyUsername.isEmpty()
                    && !onlyUsername.equalsIgnoreCase(username)) {
                continue;
            }
            int from = Math.max(0, m.start() - WINDOW);
            int to = Math.min(text.length(), m.end() + WINDOW);
            String window = text.substring(from, to);
            int anchor = m.start() - from;

            BoardRef board = new BoardRef(username, slug, slug);
            String name = closestString(window, NAME_PATTERN, anchor);
            if (!name.isEmpty()) board.name = unescapeJson(name);
            board.pinCount = closestInt(window, PIN_COUNT_PATTERN, anchor);
            board.boardId = closestString(window, ID_PATTERN, anchor);
            String cover = closestString(window, COVER_PATTERN, anchor);
            if (cover.isEmpty()) cover = closestString(window, ANY_PINIMG, anchor);
            board.thumbUrl = unescapeJson(cover);

            BoardRef old = byKey.get(board.key());
            if (old == null) {
                byKey.put(board.key(), board);
            } else {
                // Quedarse con la versión más completa del mismo tablero.
                if (old.pinCount == 0) old.pinCount = board.pinCount;
                if (old.boardId.isEmpty()) old.boardId = board.boardId;
                if (old.thumbUrl.isEmpty()) old.thumbUrl = board.thumbUrl;
                if (old.name.equals(old.slug) && !board.name.equals(board.slug)) {
                    old.name = board.name;
                }
            }
        }
        return new ArrayList<>(byKey.values());
    }

    /** Grupo 1 de la coincidencia más cercana al ancla, o cadena vacía. */
    private static String closestString(String window, Pattern pattern, int anchor) {
        Matcher m = pattern.matcher(window);
        String best = I18n.t("");
        int bestDist = Integer.MAX_VALUE;
        while (m.find()) {
            int dist = Math.abs(m.start() - anchor);
            if (dist < bestDist) {
                bestDist = dist;
                best = m.groupCount() >= 1 && m.group(1) != null ? m.group(1) : m.group();
            }
        }
        return best == null ? I18n.t("") : best;
    }

    private static int closestInt(String window, Pattern pattern, int anchor) {
        String s = closestString(window, pattern, anchor);
        try {
            return s.isEmpty() ? 0 : Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Desescapa lo básico de JSON: barras, comillas y secuencias unicode. */
    static String unescapeJson(String s) {
        if (s == null) return I18n.t("");
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char n = s.charAt(i + 1);
                if (n == 'u' && i + 5 < s.length()) {
                    try {
                        out.append((char) Integer.parseInt(s.substring(i + 2, i + 6), 16));
                        i += 5;
                        continue;
                    } catch (NumberFormatException ignored) { }
                }
                if (n == 'n') { out.append('\n'); i++; continue; }
                if (n == 't') { out.append('\t'); i++; continue; }
                out.append(n);
                i++;
                continue;
            }
            out.append(c);
        }
        return out.toString();
    }

    private static final Pattern[] CURRENT_USER_PATTERNS = {
            Pattern.compile(I18n.t("\"(?:viewer|currentUser|current_user|me)\"\\s*:\\s*\\{[^}]{0,400}?\"username\"\\s*:\\s*\"([A-Za-z0-9_.-]+)\"")),
            Pattern.compile(I18n.t("\"profile_url\"\\s*:\\s*\"\\\\?/([A-Za-z0-9_.-]+)\\\\?/\"")),
            Pattern.compile(I18n.t("href=\"/([A-Za-z0-9_.-]+)/_saved/?\"")),
    };

    /**
     * Usuario de la sesión en el HTML/JSON de la home autenticada, o ""
     * si no aparece. Patrones de más a menos específicos; se descartan
     * segmentos reservados de Pinterest.
     */
    public static String currentUsername(String text) {
        if (text == null || text.isEmpty()) return I18n.t("");
        for (Pattern pattern : CURRENT_USER_PATTERNS) {
            Matcher m = pattern.matcher(text);
            while (m.find()) {
                String user = m.group(1);
                if (user != null && !BoardRef.isReserved(user)) return user;
            }
        }
        return I18n.t("");
    }

    /** Usuario con más tableros en la lista (el dueño, si se mezclan). */
    public static String dominantUsername(List<BoardRef> boards) {
        if (boards == null || boards.isEmpty()) return I18n.t("");
        Map<String, Integer> counts = new HashMap<>();
        String best = I18n.t("");
        int bestCount = 0;
        for (BoardRef b : boards) {
            if (b == null || b.username.isEmpty()) continue;
            int n = counts.containsKey(b.username)
                    ? counts.get(b.username) + 1 : 1;
            counts.put(b.username, n);
            if (n > bestCount) { bestCount = n; best = b.username; }
        }
        return best;
    }
}
