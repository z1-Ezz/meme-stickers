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
 * Acceso al tablero público de Pinterest definido en Config.
 * Arranque por RSS (25 recientes) y paginación con el recurso interno
 * BoardFeedResource, el mismo que usa la web de Pinterest. Es una vía no
 * oficial: Pinterest puede cambiarla o cortarla sin sesión.
 */
public class PinterestClient {
    // Derivados de Config: cambia el tablero allí, no aquí.
    public static final String BOARD_URL = Config.BOARD_PATH;
    public static final String BOARD_PAGE = Config.BOARD_PAGE;
    private static final String RSS_URL = Config.RSS_URL;
    private static final String UA =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8 Pro) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36";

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

    // ---------- HTTP ----------

    private static String httpGet(String url, boolean json) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(25000);
        c.setInstanceFollowRedirects(true);
        c.setRequestProperty("User-Agent", UA);
        c.setRequestProperty("Accept-Language", "es-ES,es;q=0.9");
        c.setRequestProperty("Referer", BOARD_PAGE);
        if (json) {
            c.setRequestProperty("Accept", "application/json, text/javascript, */*; q=0.01");
            c.setRequestProperty("X-Requested-With", "XMLHttpRequest");
            c.setRequestProperty("x-pinterest-pws-handler", "www/[username]/[slug].js");
            c.setRequestProperty("x-pinterest-source-url", BOARD_URL);
            c.setRequestProperty("x-pinterest-appstate", "active");
        } else {
            c.setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8");
        }
        try {
            String cookies = CookieManager.getInstance().getCookie(Config.PINTEREST_BASE_URL);
            if (cookies != null && !cookies.isEmpty()) {
                c.setRequestProperty("Cookie", cookies);
                for (String part : cookies.split(";")) {
                    String t = part.trim();
                    if (t.startsWith("csrftoken=")) {
                        c.setRequestProperty("x-csrftoken", t.substring("csrftoken=".length()));
                    }
                }
            }
        } catch (Exception ignored) { }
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

    private static String resourceUrl(String resource, JSONObject options) throws Exception {
        JSONObject data = new JSONObject();
        data.put("options", options);
        data.put("context", new JSONObject());
        return Config.PINTEREST_BASE_URL + "resource/" + resource + "/get/?source_url="
                + URLEncoder.encode(BOARD_URL, "UTF-8")
                + "&data=" + URLEncoder.encode(data.toString(), "UTF-8")
                + "&_=" + System.currentTimeMillis();
    }

    // ---------- RSS (25 recientes) ----------

    public List<Pin> fetchRss() throws Exception {
        String xml = httpGet(RSS_URL, false);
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
        try {
            JSONObject options = new JSONObject();
            options.put("username", Config.PINTEREST_USERNAME);
            options.put("slug", Config.BOARD_SLUG);
            options.put("field_set_key", "detailed");
            String body = httpGet(resourceUrl("BoardResource", options), true);
            JSONObject root = new JSONObject(body);
            JSONObject board = findBoardObject(root);
            if (board != null) {
                info.boardId = board.optString("id", "");
                info.pinCount = board.optInt("pin_count", 0);
            }
        } catch (Exception e) {
            if (e instanceof HttpError && (((HttpError) e).code == 401 || ((HttpError) e).code == 403)) throw e;
            // sigue con el fallback HTML
        }
        if (info.boardId.isEmpty()) {
            String html = httpGet(BOARD_PAGE, false);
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
        options.put("board_url", BOARD_URL);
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
