package es.z.memestickers;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Referencia a un tablero de Pinterest elegible dentro de la app.
 * Java puro (sin Android) para poder probarlo en host. No hay tablero
 * por defecto: el elegido se guarda en preferencias y Config.java solo
 * aporta el tablero de ejemplo de la barra lateral.
 */
public class BoardRef {
    public String username = "";
    public String slug = "";
    public String name = "";
    public String boardId = "";
    public int pinCount = 0;
    public String thumbUrl = "";

    public BoardRef() { }

    public BoardRef(String username, String slug, String name) {
        this.username = clean(username);
        this.slug = clean(slug);
        this.name = name == null || name.trim().isEmpty() ? this.slug : name.trim();
    }

    /** Tablero de ejemplo («Mira este ejemplo»); nunca se precarga. */
    public static BoardRef exampleBoard() {
        return new BoardRef(Config.EXAMPLE_USERNAME, Config.EXAMPLE_SLUG,
                Config.EXAMPLE_SLUG);
    }

    /** ¿Es una referencia completa usuario+slug? */
    public boolean isValid() {
        return !username.isEmpty() && !slug.isEmpty();
    }

    /** Clave estable usuario/slug para comparar y deduplicar. */
    public String key() {
        return username.toLowerCase(Locale.US) + "/" + slug.toLowerCase(Locale.US);
    }

    public boolean sameBoard(BoardRef other) {
        return other != null && key().equals(other.key());
    }

    public String boardPath() { return "/" + username + "/" + slug + "/"; }

    public String pageUrl() {
        return Config.PINTEREST_BASE_URL + username + "/" + slug + "/";
    }

    public String rssUrl() {
        return Config.PINTEREST_BASE_URL + username + "/" + slug + ".rss";
    }

    /** Nombre de archivo de caché propio de este tablero. */
    public String cacheFileName() {
        return "pins-" + sanitize(username) + "-" + sanitize(slug) + ".json";
    }

    /** Prefijo de preferencias de paginación propio de este tablero. */
    public String prefsPrefix() {
        return "board:" + sanitize(username) + ":" + sanitize(slug) + ":";
    }

    public String displayName() {
        return name == null || name.trim().isEmpty() ? slug : name.trim();
    }

    /**
     * Interpreta la entrada manual: usuario y slug sueltos, o una URL
     * completa de tablero pegada en cualquiera de los dos campos.
     * Devuelve null si no se puede sacar usuario+slug.
     */
    public static BoardRef parseManual(String userInput, String slugInput) {
        String user = clean(userInput);
        String slug = clean(slugInput);
        BoardRef fromUrl = fromUrl(slug);
        if (fromUrl != null) return fromUrl;
        fromUrl = fromUrl(user);
        if (fromUrl != null && slug.isEmpty()) return fromUrl;
        if (fromUrl != null) user = fromUrl.username;
        slug = slug.replaceAll("^/+|/+$", "");
        int slash = slug.indexOf('/');
        if (slash >= 0) slug = slug.substring(0, slash);
        user = user.replaceAll("^@+", "").replaceAll("^/+|/+$", "");
        if (user.isEmpty() || slug.isEmpty()) return null;
        if (!user.matches("[A-Za-z0-9_.-]+") || !slug.matches("[A-Za-z0-9_.-]+")) {
            return null;
        }
        return new BoardRef(user, slug, slug);
    }

    /** Extrae usuario/slug de una URL de tablero; null si no lo es. */
    public static BoardRef fromUrl(String text) {
        if (text == null) return null;
        String t = text.trim();
        int p = t.indexOf("pinterest.");
        if (p < 0) return null;
        int slash = t.indexOf('/', p);
        if (slash < 0) return null;
        String path = t.substring(slash + 1);
        int q = path.indexOf('?');
        if (q >= 0) path = path.substring(0, q);
        int hash = path.indexOf('#');
        if (hash >= 0) path = path.substring(0, hash);
        String[] parts = path.split("/");
        if (parts.length < 2 || parts[0].isEmpty() || parts[1].isEmpty()) return null;
        if (isReserved(parts[0]) || isReserved(parts[1])) return null;
        return new BoardRef(parts[0], parts[1], parts[1]);
    }

    /**
     * Interpreta un enlace pegado: URL completa de tablero (www/es u otro
     * subdominio de Pinterest, con o sin barra final y parámetros) o
     * «usuario/tablero» a secas. Null si no se entiende.
     */
    public static BoardRef parsePasted(String text) {
        if (text == null) return null;
        String t = text.trim();
        if (t.isEmpty()) return null;
        BoardRef fromUrl = fromUrl(t);
        if (fromUrl != null) return fromUrl;
        if (t.contains("pinterest.")) return null; // URL de Pinterest no válida
        String path = t.replaceAll("^@+", "").replaceAll("^/+|/+$", "");
        int q = path.indexOf('?');
        if (q >= 0) path = path.substring(0, q);
        String[] parts = path.split("/");
        if (parts.length != 2) return null;
        return parseManual(parts[0], parts[1]);
    }

    /** Filtra tableros por texto libre (nombre, slug o usuario). */
    public static List<BoardRef> filterBoards(List<BoardRef> boards, String query) {
        List<BoardRef> out = new ArrayList<>();
        if (boards == null) return out;
        String q = query == null ? "" : query.trim().toLowerCase(Locale.US);
        for (BoardRef b : boards) {
            if (b == null) continue;
            if (q.isEmpty()
                    || b.displayName().toLowerCase(Locale.US).contains(q)
                    || b.slug.toLowerCase(Locale.US).contains(q)
                    || b.username.toLowerCase(Locale.US).contains(q)) {
                out.add(b);
            }
        }
        return out;
    }

    static boolean isReserved(String segment) {
        if (segment == null) return true;
        String s = segment.toLowerCase(Locale.US);
        return s.equals("pin") || s.equals("search") || s.equals("login")
                || s.equals("settings") || s.equals("business") || s.equals("ideas")
                || s.equals("today") || s.equals("explore") || s.equals("_saved")
                || s.equals("created") || s.equals("following") || s.equals("followers");
    }

    static String sanitize(String s) {
        if (s == null) return "";
        return s.toLowerCase(Locale.US).replaceAll("[^a-z0-9_.-]", "_");
    }

    private static String clean(String s) {
        return s == null ? "" : s.trim();
    }
}
