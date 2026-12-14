package es.z.memestickers;

import android.webkit.CookieManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Acceso al tablero de Pinterest seleccionado en la app (Config.java
 * solo aporta el por defecto). Arranque por RSS (25 recientes) y
 * paginación con el recurso interno BoardFeedResource, el mismo que
 * usa la web de Pinterest. Es una vía no oficial: Pinterest puede
 * cambiarla o cortarla sin sesión.
 */
public class PinterestClient {
    private BoardRef board = BoardRef.defaultBoard();

    public PinterestClient() { }

    public PinterestClient(BoardRef board) { setBoard(board); }

    public void setBoard(BoardRef board) {
        if (board != null) this.board = board;
    }

    public BoardRef getBoard() { return board; }
    private static final String UA =
            "Mozilla/5.0 (Linux; Android 15; Pixel 8 Pro) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/138.0.0.0 Mobile Safari/537.36";

    /** Hosts equivalentes de Pinterest para reintentar si uno corta (403/429). */
    private static final String[] HOSTS = {"www.pinterest.com", "es.pinterest.com"};

    public static class HttpError extends Exception {
        public final int code;
        public HttpError(int code) { super("HTTP " + code); this.code = code; }
    }

    public static class Page {
        public List<Pin> pins = new ArrayList<>();
        public String nextBookmark = "";
        public boolean end = false;
    }

    public static class BoardInfo {
        public String boardId = "";
        public int pinCount = 0;
    }

    // ---------- Sesión ----------

    /**
     * ¿Hay sesión autenticada de verdad en esta cadena de cookies?
     * «_auth» guarda el id del usuario conectado (vacío/0 sin sesión) y
     * «__Secure-s_a» es otra cookie de autenticación. «_pinterest_sess»
     * NO sirve como prueba: Pinterest la deja puesta también sin sesión.
     */
    static boolean hasAuthSession(String cookies) {
        if (cookies == null || cookies.isEmpty()) return false;
        for (String part : cookies.split(";")) {
            String t = part.trim();
            int eq = t.indexOf('=');
            if (eq <= 0) continue;
            String name = t.substring(0, eq);
            String value = t.substring(eq + 1).trim().replace("\"", "");
            if (value.isEmpty() || "0".equals(value) || "false".equalsIgnoreCase(value)) continue;
            if ("_auth".equals(name) || "__Secure-s_a".equals(name)) return true;
        }
        return false;
    }

    /** Dominios donde Pinterest puede dejar las cookies de sesión. */
    private static final String[] COOKIE_HOSTS = {
            "www.pinterest.com", "es.pinterest.com",
            "pinterest.com", "api.pinterest.com"};

    /** Cookies de sesión si hay login real; null si no (no enviar anónimas). */
    private static String sessionCookies() {
        try {
            CookieManager cm = CookieManager.getInstance();
            for (String host : COOKIE_HOSTS) {
                String cookies = cm.getCookie("https://" + host + "/");
                if (hasAuthSession(cookies)) return cookies;
            }
        } catch (Exception ignored) { }
        return null;
    }

    public static final int SESSION_OK = 1;
    public static final int SESSION_NO = 0;
    public static final int SESSION_CUT = 2; // cookies ok, Pinterest corta
    public static final int SESSION_RETRY = -1;

    /**
     * Verifica de verdad la sesión tras el login en el WebView: exige
     * cookies de autenticación y hace una petición ligera autenticada a
     * la home. 200 sin página de login = sesión válida. 401 = no hay
     * sesión. 403/429 con cookies de auth = sesión presente pero
     * Pinterest corta por anti-bot (la lista de tableros lo confirmará).
     * Llamar fuera del hilo principal.
     */
    public int verifySession() {
        if (sessionCookies() == null) return SESSION_NO;
        try {
            String body = httpGetOnce(Config.PINTEREST_BASE_URL, false);
            if (body != null && (body.contains("\"is_auth\":false")
                    || body.contains("\"is_authenticated\":false"))) {
                return SESSION_NO;
            }
            return SESSION_OK;
        } catch (HttpError e) {
            if (e.code == 401) return SESSION_NO;
            if (e.code == 403 || e.code == 429) return SESSION_CUT;
            return SESSION_RETRY;
        } catch (Exception e) {
            return SESSION_RETRY;
        }
    }

    /** ¿Hay sesión de Pinterest conectada en el WebView de la app? */
    public static boolean isLoggedIn() {
        return sessionCookies() != null;
    }

    /** Cierra la sesión de Pinterest borrando sus cookies del WebView. */
    public static void logout() {
        try {
            CookieManager cm = CookieManager.getInstance();
            for (String host : COOKIE_HOSTS) {
                String cookies = cm.getCookie("https://" + host + "/");
                if (cookies == null) continue;
                for (String part : cookies.split(";")) {
                    String name = part.trim().split("=", 2)[0];
                    if (!name.isEmpty()) {
                        cm.setCookie("https://" + host + "/",
                                name + "=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/");
                    }
                }
            }
            cm.flush();
        } catch (Exception ignored) { }
    }

    // ---------- HTTP ----------

    /**
     * GET con reintentos acotados ante corte (403/429): pausa breve y
     * host alternativo (www <-> es) con las mismas cabeceras completas,
     * y un último intento en el host original. Máximo 3 intentos.
     */
    private String httpGet(String url, boolean json) throws Exception {
        String alt = swapHost(url);
        String[] attempts = alt.equals(url)
                ? new String[]{url}
                : new String[]{url, alt, url};
        HttpError last = null;
        for (int i = 0; i < attempts.length; i++) {
            if (i > 0) Thread.sleep(i == 1 ? 1200 : 2500);
            try {
                return httpGetOnce(attempts[i], json);
            } catch (HttpError e) {
                last = e;
                if (e.code != 403 && e.code != 429) throw e;
            }
        }
        throw last;
    }

    /** Cambia www.pinterest.com por es.pinterest.com y viceversa. */
    static String swapHost(String url) {
        if (url == null) return "";
        if (url.contains("//" + HOSTS[0] + "/")) {
            return url.replace("//" + HOSTS[0] + "/", "//" + HOSTS[1] + "/");
        }
        if (url.contains("//" + HOSTS[1] + "/")) {
            return url.replace("//" + HOSTS[1] + "/", "//" + HOSTS[0] + "/");
        }
        return url;
    }

    private String httpGetOnce(String url, boolean json) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(25000);
        c.setInstanceFollowRedirects(true);
        c.setRequestProperty("User-Agent", UA);
        c.setRequestProperty("Accept-Language", "es-ES,es;q=0.9");
        c.setRequestProperty("Referer", board.pageUrl());
        if (json) {
            c.setRequestProperty("Accept", "application/json, text/javascript, */*; q=0.01");
            c.setRequestProperty("X-Requested-With", "XMLHttpRequest");
            c.setRequestProperty("x-pinterest-pws-handler", "www/[username]/[slug].js");
            c.setRequestProperty("x-pinterest-source-url", board.boardPath());
            c.setRequestProperty("x-pinterest-appstate", "active");
        } else {
            c.setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8");
        }
        // Solo se mandan cookies si hay sesión autenticada de verdad:
        // las anónimas que deja el WebView pueden provocar rechazo.
        String cookies = sessionCookies();
        if (cookies != null) {
            c.setRequestProperty("Cookie", cookies);
            for (String part : cookies.split(";")) {
                String t = part.trim();
                if (t.startsWith("csrftoken=")) {
                    c.setRequestProperty("x-csrftoken", t.substring("csrftoken=".length()));
                }
            }
        }
        int code = c.getResponseCode();
        if (code < 200 || code >= 300) {
            c.disconnect();
            throw new HttpError(code);
        }
        StringBuilder sb = new StringBuilder();
        InputStream in = c.getInputStream();
        BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        char[] buf = new char[8192];
        int n;
        while ((n = r.read(buf)) > 0) sb.append(buf, 0, n);
        r.close();
        c.disconnect();
        return sb.toString();
    }

    private String resourceUrl(String resource, JSONObject options) throws Exception {
        return resourceUrl(resource, options, board.boardPath());
    }

    private String resourceUrl(String resource, JSONObject options, String sourceUrl)
            throws Exception {
        JSONObject data = new JSONObject();
        data.put("options", options);
        data.put("context", new JSONObject());
        return Config.PINTEREST_BASE_URL + "resource/" + resource + "/get/?source_url="
                + URLEncoder.encode(sourceUrl, "UTF-8")
                + "&data=" + URLEncoder.encode(data.toString(), "UTF-8")
                + "&_=" + System.currentTimeMillis();
    }

    // ---------- RSS (25 recientes) ----------

    public List<Pin> fetchRss() throws Exception {
        String xml = httpGet(board.rssUrl(), false);
        return parseRss(xml);
    }

    static List<Pin> parseRss(String xml) {
        List<Pin> out = new ArrayList<>();
        if (xml == null) return out;
        Matcher items = Pattern.compile("<item>(.*?)</item>", Pattern.DOTALL).matcher(xml);
        Pattern linkP = Pattern.compile("<link>(.*?)</link>", Pattern.DOTALL);
        Pattern dateP = Pattern.compile("<pubDate>(.*?)</pubDate>", Pattern.DOTALL);
        Pattern imgP = Pattern.compile("https?://i\\.pinimg\\.com/[^\"'\\s<>]+");
        Pattern pinIdP = Pattern.compile("/pin/(\\d+)");
        while (items.find()) {
            String item = items.group(1);
            Matcher im = imgP.matcher(unescape(item));
            if (!im.find()) continue;
            String img = im.group();
            Pin p = new Pin();
            Matcher lm = linkP.matcher(item);
            String link = lm.find() ? unescape(lm.group(1).trim()) : "";
            Matcher idm = pinIdP.matcher(link);
            p.id = idm.find() ? idm.group(1) : String.valueOf(Math.abs(img.hashCode()));
            p.thumbUrl = resizePinimg(img, "474x");
            p.fullUrl = resizePinimg(img, "736x");
            Matcher dm = dateP.matcher(item);
            if (dm.find()) p.createdAt = parseDate(unescape(dm.group(1).trim()));
            out.add(p);
        }
        return out;
    }

    private static String unescape(String s) {
        return s.replace("&amp;", "&").replace("&quot;", "\"")
                .replace("&#39;", "'").replace("&lt;", "<").replace("&gt;", ">");
    }

    /** Cambia el segmento de tamaño de una URL pinimg (236x, 474x, 736x, originals…). */
    static String resizePinimg(String url, String size) {
        if (url == null) return "";
        return url.replaceFirst("i\\.pinimg\\.com/[^/]+/", "i.pinimg.com/" + size + "/");
    }

    // ---------- Tablero y paginación ----------

    public BoardInfo resolveBoard() throws Exception {
        BoardInfo info = new BoardInfo();
        HttpError resourceError = null;
        try {
            JSONObject options = new JSONObject();
            options.put("username", board.username);
            options.put("slug", board.slug);
            options.put("field_set_key", "detailed");
            String body = httpGet(resourceUrl("BoardResource", options), true);
            JSONObject root = new JSONObject(body);
            JSONObject board = findBoardObject(root);
            if (board != null) {
                info.boardId = board.optString("id", "");
                info.pinCount = board.optInt("pin_count", 0);
            }
        } catch (Exception e) {
            // Aunque el recurso corte (401/403/429), la página HTML del
            // tablero suele responder y trae board_id y pin_count en el
            // JSON incrustado: se intenta antes de rendirse.
            if (e instanceof HttpError) resourceError = (HttpError) e;
        }
        if (info.boardId.isEmpty()) {
            String html;
            try {
                html = httpGet(board.pageUrl(), false);
            } catch (Exception e) {
                if (resourceError != null) throw resourceError;
                throw e;
            }
            info.boardId = firstMatch(html, "\"board_id\"\\s*:\\s*\"?(\\d+)\"?");
            if (info.boardId.isEmpty()) {
                // objeto tablero dentro del JSON incrustado: id junto a pin_count
                Matcher m = Pattern.compile("\"id\"\\s*:\\s*\"(\\d+)\"[^}]{0,400}?\"pin_count\"\\s*:\\s*(\\d+)").matcher(html);
                if (m.find()) {
                    info.boardId = m.group(1);
                    info.pinCount = parseInt(m.group(2));
                }
            }
            if (info.pinCount == 0) {
                info.pinCount = parseInt(firstMatch(html, "\"pin_count\"\\s*:\\s*(\\d+)"));
            }
            if (info.boardId.isEmpty() && resourceError != null) throw resourceError;
        }
        return info;
    }

    private static String firstMatch(String s, String regex) {
        Matcher m = Pattern.compile(regex).matcher(s);
        return m.find() ? m.group(1) : "";
    }

    private static int parseInt(String s) {
        try { return Integer.parseInt(s); } catch (Exception e) { return 0; }
    }

    /** Busca recursivamente un objeto que parezca el tablero (id + pin_count). */
    private static JSONObject findBoardObject(Object node) {
        if (node instanceof JSONObject) {
            JSONObject o = (JSONObject) node;
            if (o.has("pin_count") && o.has("id") && o.optInt("pin_count", 0) > 0
                    && !o.has("images")) {
                return o;
            }
            Iterator<String> keys = o.keys();
            while (keys.hasNext()) {
                JSONObject found = findBoardObject(o.opt(keys.next()));
                if (found != null) return found;
            }
        } else if (node instanceof JSONArray) {
            JSONArray a = (JSONArray) node;
            for (int i = 0; i < a.length(); i++) {
                JSONObject found = findBoardObject(a.opt(i));
                if (found != null) return found;
            }
        }
        return null;
    }

    public Page fetchPage(String boardId, String bookmark) throws Exception {
        JSONObject options = new JSONObject();
        options.put("board_id", boardId);
        options.put("board_url", board.boardPath());
        options.put("field_set_key", "react_grid_pin");
        options.put("filter_section_pins", true);
        options.put("sort", "default");
        options.put("layout", "default");
        options.put("page_size", 50);
        options.put("redux_normalize_feed", true);
        if (bookmark != null && !bookmark.isEmpty()) {
            JSONArray bm = new JSONArray();
            bm.put(bookmark);
            options.put("bookmarks", bm);
        }
        String body = httpGet(resourceUrl("BoardFeedResource", options), true);
        return parsePage(body);
    }

    static Page parsePage(String body) throws Exception {
        Page page = new Page();
        JSONObject root = new JSONObject(body);
        JSONObject rr = root.optJSONObject("resource_response");
        Object data = rr != null ? rr.opt("data") : null;
        Set<String> seen = new HashSet<>();
        collectPins(data != null ? data : root, page.pins, seen);
        if (page.pins.isEmpty() && data != null) collectPins(root, page.pins, seen);

        String bm = "";
        if (rr != null) {
            bm = bookmarkOf(rr.opt("bookmark"));
            if (bm.isEmpty()) bm = bookmarkOf(rr.opt("bookmarks"));
        }
        if (bm.isEmpty()) {
            JSONObject res = root.optJSONObject("resource");
            JSONObject opts = res != null ? res.optJSONObject("options") : null;
            if (opts != null) bm = bookmarkOf(opts.opt("bookmarks"));
        }
        page.nextBookmark = bm;
        page.end = bm.isEmpty() || "-end-".equals(bm);
        return page;
    }

    private static String bookmarkOf(Object v) {
        if (v instanceof String) return (String) v;
        if (v instanceof JSONArray && ((JSONArray) v).length() > 0) {
            return ((JSONArray) v).optString(0, "");
        }
        return "";
    }

    /** Recorre el JSON y extrae objetos pin con imagen pinimg, en cualquier forma. */
    private static void collectPins(Object node, List<Pin> out, Set<String> seen) {
        if (node instanceof JSONObject) {
            JSONObject o = (JSONObject) node;
            Pin p = asPin(o);
            if (p != null) {
                if (seen.add(p.key())) out.add(p);
                return; // no bajar dentro de un pin ya recogido
            }
            Iterator<String> keys = o.keys();
            while (keys.hasNext()) collectPins(o.opt(keys.next()), out, seen);
        } else if (node instanceof JSONArray) {
            JSONArray a = (JSONArray) node;
            for (int i = 0; i < a.length(); i++) collectPins(a.opt(i), out, seen);
        }
    }

    private static Pin asPin(JSONObject o) {
        String full = "", thumb = "";
        JSONObject images = o.optJSONObject("images");
        if (images != null) {
            full = imageUrl(images, "orig", "736x", "474x", "236x");
            thumb = imageUrl(images, "474x", "236x", "736x", "orig");
        }
        if (full.isEmpty()) {
            String u = o.optString("image_url", "");
            if (u.contains("pinimg.com")) { full = resizePinimg(u, "736x"); thumb = resizePinimg(u, "474x"); }
        }
        if (full.isEmpty() || !full.contains("pinimg.com")) return null;
        String type = o.optString("type", "");
        String id = o.optString("id", "");
        // Evitar objetos que no sean pines (tableros, historias, avatares…):
        // si trae tipo y no es pin, fuera; sin tipo, exigir id numérico.
        if (!type.isEmpty() && !"pin".equals(type)) return null;
        if (type.isEmpty() && !id.matches("\\d+")) return null;
        Pin p = new Pin();
        p.id = id.isEmpty() ? String.valueOf(Math.abs(full.hashCode())) : id;
        p.fullUrl = full;
        p.thumbUrl = thumb.isEmpty() ? resizePinimg(full, "474x") : thumb;
        Object created = o.opt("created_at");
        if (created == null) created = o.opt("createdAt");
        if (created instanceof Number) {
            long v = ((Number) created).longValue();
            p.createdAt = v < 100000000000L ? v * 1000L : v;
        } else if (created instanceof String) {
            p.createdAt = parseDate((String) created);
        }
        return p;
    }

    private static String imageUrl(JSONObject images, String... sizes) {
        for (String s : sizes) {
            JSONObject im = images.optJSONObject(s);
            if (im != null) {
                String u = im.optString("url", "");
                if (!u.isEmpty()) return u;
            }
        }
        return "";
    }

    // ---------- Lista de tableros de la cuenta ----------

    /**
     * Tableros del usuario dado, con la sesión del WebView si la hay.
     * Prueba los recursos internos conocidos de lista de tableros y,
     * si ninguno responde con tableros, parsea el HTML del perfil.
     * Parseo defensivo (BoardListParser): si Pinterest cambia la forma,
     * devuelve lo que encuentre y la app ofrece el respaldo manual.
     */
    public List<BoardRef> fetchBoards(String username) throws Exception {
        String user = username == null || username.trim().isEmpty()
                ? board.username : username.trim();
        String[] resources = {"BoardsResource", "UserBoardsResource",
                "ProfileBoardsResource", "BoardsFeedResource"};
        Exception last = null;
        for (String resource : resources) {
            try {
                JSONObject options = new JSONObject();
                options.put("username", user);
                options.put("field_set_key", "grid_item");
                options.put("page_size", 100);
                options.put("sort", "last_pinned_to");
                String body = httpGet(resourceUrl(resource, options,
                        "/" + user + "/"), true);
                List<BoardRef> boards = BoardListParser.parse(body, user);
                if (!boards.isEmpty()) return boards;
            } catch (Exception e) {
                last = e;
            }
        }
        try {
            String html = httpGet(Config.PINTEREST_BASE_URL + user + "/", false);
            List<BoardRef> boards = BoardListParser.parse(html, user);
            if (!boards.isEmpty()) return boards;
        } catch (Exception e) {
            last = e;
        }
        if (last != null) throw last;
        return new ArrayList<>();
    }

    // ---------- Fechas ----------

    private static final String[] DATE_PATTERNS = {
            "EEE, dd MMM yyyy HH:mm:ss Z",
            "EEE, dd MMM yyyy HH:mm:ss zzz",
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd",
    };

    static long parseDate(String s) {
        if (s == null) return 0L;
        s = s.trim();
        if (s.isEmpty()) return 0L;
        if (s.matches("\\d+")) {
            long v = Long.parseLong(s);
            return v < 100000000000L ? v * 1000L : v;
        }
        for (String pat : DATE_PATTERNS) {
            try {
                SimpleDateFormat f = new SimpleDateFormat(pat, Locale.US);
                f.setLenient(false);
                Date d = f.parse(s);
                if (d != null) return d.getTime();
            } catch (Exception ignored) { }
        }
        return 0L;
    }
}
