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
 * Acceso al tablero de Pinterest seleccionado en la app; sin tablero
 * elegido no se pide nada. Arranque por RSS (25 recientes) y
 * paginación con el recurso interno BoardFeedResource, el mismo que
 * usa la web de Pinterest. Es una vía no oficial: Pinterest puede
 * cambiarla o cortarla sin sesión.
 */
public class PinterestClient {
    private BoardRef board; // null hasta que el usuario elige tablero

    public PinterestClient() { }

    public PinterestClient(BoardRef board) { setBoard(board); }

    public void setBoard(BoardRef board) {
        this.board = board != null && board.isValid() ? board : null;
    }

    private BoardRef requireBoard() {
        if (board == null) throw new IllegalStateException(I18n.t("sin-tablero"));
        return board;
    }

    public BoardRef getBoard() { return board; }
    public static final String WEB_UA =
            "Mozilla/5.0 (Linux; Android 15; Pixel 8 Pro) AppleWebKit/537.36 " +
            I18n.t("(KHTML, like Gecko) Chrome/138.0.0.0 Mobile Safari/537.36");

    /** Hosts equivalentes de Pinterest para reintentar si uno corta (403/429). */
    private static final String[] HOSTS = {"www.pinterest.com", "es.pinterest.com"};

    public static class HttpError extends Exception {
        public final int code;
        public HttpError(int code) { super(I18n.t("HTTP ") + code); this.code = code; }
    }

    /** Fallo de la lista de tableros, ya clasificado para la UI. */
    public static class BoardsException extends Exception {
        public final String kind;
        public final int httpCode;
        public final String diagnostic;
        public BoardsException(String kind, int httpCode, String diagnostic) {
            super(kind + I18n.t(" HTTP ") + httpCode);
            this.kind = kind;
            this.httpCode = httpCode;
            this.diagnostic = diagnostic;
        }
    }

    public static class Page {
        public List<Pin> pins = new ArrayList<>();
        public String nextBookmark = I18n.t("");
        public boolean end = false;
    }

    public static class BoardInfo {
        public String boardId = I18n.t("");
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
        for (String part : cookies.split(I18n.t(";"))) {
            String t = part.trim();
            int eq = t.indexOf('=');
            if (eq <= 0) continue;
            String name = t.substring(0, eq);
            String value = t.substring(eq + 1).trim().replace(I18n.t("\""), I18n.t(""));
            if (value.isEmpty() || I18n.t("0").equals(value) || I18n.t("false").equalsIgnoreCase(value)) continue;
            if (I18n.t("_auth").equals(name) || I18n.t("__Secure-s_a").equals(name)) return true;
        }
        return false;
    }

    /** Dominios donde Pinterest puede dejar las cookies de sesión. */
    private static final String[] COOKIE_HOSTS = {
            I18n.t("www.pinterest.com"), I18n.t("es.pinterest.com"),
            I18n.t("pinterest.com"), I18n.t("api.pinterest.com")};

    /** Cookies de sesión si hay login real; null si no (no enviar anónimas). */
    private static String sessionCookies() {
        try {
            CookieManager cm = CookieManager.getInstance();
            for (String host : COOKIE_HOSTS) {
                String cookies = cm.getCookie(I18n.t("https://") + host + I18n.t("/"));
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
        if (sessionCookies() == null) {
            lastVerifyDetail = I18n.t("sin cookies de autenticación");
            return SESSION_NO;
        }
        try {
            String body = httpGetOnce(Config.PINTEREST_BASE_URL, false);
            if (body != null && (body.contains(I18n.t("\"is_auth\":false"))
                    || body.contains(I18n.t("\"is_authenticated\":false")))) {
                lastVerifyDetail = I18n.t("cookies presentes pero Pinterest dice no autenticado");
                return SESSION_NO;
            }
            lastVerifyDetail = I18n.t("sesión verificada (HTTP 200 autenticado)");
            return SESSION_OK;
        } catch (HttpError e) {
            lastVerifyDetail = I18n.t("verificación HTTP ") + e.code;
            if (e.code == 401) return SESSION_NO;
            if (e.code == 403 || e.code == 429) return SESSION_CUT;
            return SESSION_RETRY;
        } catch (Exception e) {
            lastVerifyDetail = I18n.t("verificación sin respuesta (red)");
            return SESSION_RETRY;
        }
    }

    /** ¿Hay sesión de Pinterest conectada en el WebView de la app? */
    public static boolean isLoggedIn() {
        return sessionCookies() != null;
    }

    /** Diagnóstico sin datos sensibles: ¿hay cookie de auth en algún dominio? */
    public static boolean hasAuthCookies() { return sessionCookies() != null; }

    private volatile String lastVerifyDetail = I18n.t("sin verificar");

    public String lastVerifyDetail() { return lastVerifyDetail; }

    /** Cierra la sesión de Pinterest borrando sus cookies del WebView. */
    public static void logout() {
        try {
            CookieManager cm = CookieManager.getInstance();
            for (String host : COOKIE_HOSTS) {
                String cookies = cm.getCookie(I18n.t("https://") + host + I18n.t("/"));
                if (cookies == null) continue;
                for (String part : cookies.split(I18n.t(";"))) {
                    String name = part.trim().split(I18n.t("="), 2)[0];
                    if (!name.isEmpty()) {
                        cm.setCookie(I18n.t("https://") + host + I18n.t("/"),
                                name + I18n.t("=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/"));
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
        return httpGet(url, json, null, null);
    }

    /** GET con contexto PWS propio (fuente y handler de la página). */
    private String httpGet(String url, boolean json, String sourceUrl,
                           String handler) throws Exception {
        String alt = swapHost(url);
        String[] attempts = alt.equals(url)
                ? new String[]{url}
                : new String[]{url, alt, url};
        HttpError last = null;
        for (int i = 0; i < attempts.length; i++) {
            if (i > 0) Thread.sleep(i == 1 ? 1200 : 2500);
            try {
                return httpGetOnce(attempts[i], json, sourceUrl, handler);
            } catch (HttpError e) {
                last = e;
                if (e.code != 403 && e.code != 429) throw e;
            }
        }
        throw last;
    }

    /** Cambia www.pinterest.com por es.pinterest.com y viceversa. */
    static String swapHost(String url) {
        if (url == null) return I18n.t("");
        if (url.contains(I18n.t("//") + HOSTS[0] + I18n.t("/"))) {
            return url.replace(I18n.t("//") + HOSTS[0] + I18n.t("/"), I18n.t("//") + HOSTS[1] + I18n.t("/"));
        }
        if (url.contains(I18n.t("//") + HOSTS[1] + I18n.t("/"))) {
            return url.replace(I18n.t("//") + HOSTS[1] + I18n.t("/"), I18n.t("//") + HOSTS[0] + I18n.t("/"));
        }
        return url;
    }

    private String httpGetOnce(String url, boolean json) throws Exception {
        return httpGetOnce(url, json, null, null);
    }

    private String httpGetOnce(String url, boolean json, String sourceUrl,
                               String handler) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(25000);
        c.setInstanceFollowRedirects(true);
        c.setRequestProperty(I18n.t("User-Agent"), WEB_UA);
        c.setRequestProperty(I18n.t("Accept-Language"), I18n.t("es-ES,es;q=0.9"));
        c.setRequestProperty(I18n.t("Referer"), sourceUrl != null
                ? Config.PINTEREST_BASE_URL.replaceAll(I18n.t("/$"), I18n.t("")) + sourceUrl
                : board != null ? board.pageUrl()
                : Config.PINTEREST_BASE_URL);
        if (json) {
            c.setRequestProperty(I18n.t("Accept"), I18n.t("application/json, text/javascript, */*; q=0.01"));
            c.setRequestProperty(I18n.t("X-Requested-With"), I18n.t("XMLHttpRequest"));
            c.setRequestProperty(I18n.t("x-pinterest-pws-handler"),
                    handler != null ? handler : I18n.t("www/[username]/[slug].js"));
            c.setRequestProperty(I18n.t("x-pinterest-source-url"),
                    sourceUrl != null ? sourceUrl
                            : board != null ? board.boardPath() : I18n.t("/"));
            c.setRequestProperty(I18n.t("x-pinterest-appstate"), I18n.t("active"));
        } else {
            c.setRequestProperty(I18n.t("Accept"), I18n.t("text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8"));
        }
        // Solo se mandan cookies si hay sesión autenticada de verdad:
        // las anónimas que deja el WebView pueden provocar rechazo.
        String cookies = sessionCookies();
        if (cookies != null) {
            c.setRequestProperty(I18n.t("Cookie"), cookies);
            for (String part : cookies.split(I18n.t(";"))) {
                String t = part.trim();
                if (t.startsWith(I18n.t("csrftoken="))) {
                    c.setRequestProperty(I18n.t("x-csrftoken"), t.substring(I18n.t("csrftoken=").length()));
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
        return resourceUrl(resource, options, requireBoard().boardPath());
    }

    private String resourceUrl(String resource, JSONObject options, String sourceUrl)
            throws Exception {
        JSONObject data = new JSONObject();
        data.put(I18n.t("options"), options);
        data.put(I18n.t("context"), new JSONObject());
        return Config.PINTEREST_BASE_URL + I18n.t("resource/") + resource + I18n.t("/get/?source_url=")
                + URLEncoder.encode(sourceUrl, I18n.t("UTF-8"))
                + I18n.t("&data=") + URLEncoder.encode(data.toString(), I18n.t("UTF-8"))
                + I18n.t("&_=") + System.currentTimeMillis();
    }

    // ---------- RSS (25 recientes) ----------

    public List<Pin> fetchRss() throws Exception {
        String xml = httpGet(requireBoard().rssUrl(), false);
        return parseRss(xml);
    }

    static List<Pin> parseRss(String xml) {
        List<Pin> out = new ArrayList<>();
        if (xml == null) return out;
        Matcher items = Pattern.compile(I18n.t("<item>(.*?)</item>"), Pattern.DOTALL).matcher(xml);
        Pattern linkP = Pattern.compile(I18n.t("<link>(.*?)</link>"), Pattern.DOTALL);
        Pattern dateP = Pattern.compile(I18n.t("<pubDate>(.*?)</pubDate>"), Pattern.DOTALL);
        Pattern imgP = Pattern.compile(I18n.t("https?://i\\.pinimg\\.com/[^\"'\\s<>]+"));
        Pattern pinIdP = Pattern.compile(I18n.t("/pin/(\\d+)"));
        while (items.find()) {
            String item = items.group(1);
            Matcher im = imgP.matcher(unescape(item));
            if (!im.find()) continue;
            String img = im.group();
            Pin p = new Pin();
            Matcher lm = linkP.matcher(item);
            String link = lm.find() ? unescape(lm.group(1).trim()) : I18n.t("");
            Matcher idm = pinIdP.matcher(link);
            p.id = idm.find() ? idm.group(1) : I18n.t(""); // sin id: identidad por imagen
            p.thumbUrl = resizePinimg(img, I18n.t("474x"));
            p.fullUrl = resizePinimg(img, I18n.t("736x"));
            Matcher dm = dateP.matcher(item);
            if (dm.find()) p.createdAt = parseDate(unescape(dm.group(1).trim()));
            out.add(p);
        }
        PinMerge.dedupe(out);
        return out;
    }

    private static String unescape(String s) {
        return s.replace(I18n.t("&amp;"), I18n.t("&")).replace(I18n.t("&quot;"), I18n.t("\""))
                .replace(I18n.t("&#39;"), I18n.t("'")).replace(I18n.t("&lt;"), I18n.t("<")).replace(I18n.t("&gt;"), I18n.t(">"));
    }

    /** Cambia el segmento de tamaño de una URL pinimg (236x, 474x, 736x, originals…). */
    static String resizePinimg(String url, String size) {
        if (url == null) return I18n.t("");
        return url.replaceFirst(I18n.t("i\\.pinimg\\.com/[^/]+/"), I18n.t("i.pinimg.com/") + size + I18n.t("/"));
    }

    // ---------- Tablero y paginación ----------

    public BoardInfo resolveBoard() throws Exception {
        requireBoard();
        BoardInfo info = new BoardInfo();
        // 0) Id ya conocido del tablero elegido (p. ej. venido de la
        // lista de tableros). Sin respaldos de ningún tablero concreto.
        if (board.boardId != null && board.boardId.matches(I18n.t("\\d+"))) {
            info.boardId = board.boardId;
        }
        HttpError lastError = null;
        // 1) BoardResource con dos field_set; parseo JSON y regex.
        for (String fieldSet : new String[]{I18n.t("detailed"), I18n.t("grid_item")}) {
            if (!info.boardId.isEmpty() && info.pinCount > 0) break;
            try {
                JSONObject options = new JSONObject();
                options.put(I18n.t("username"), board.username);
                options.put(I18n.t("slug"), board.slug);
                options.put(I18n.t("field_set_key"), fieldSet);
                String body = httpGet(resourceUrl(I18n.t("BoardResource"), options), true);
                JSONObject found = findBoardObject(new JSONObject(body));
                if (found != null) {
                    if (info.boardId.isEmpty()) info.boardId = found.optString(I18n.t("id"), I18n.t(""));
                    if (info.pinCount == 0) info.pinCount = found.optInt(I18n.t("pin_count"), 0);
                }
                BoardInfoParser.Info parsed = BoardInfoParser.parse(
                        body, board.username, board.slug);
                if (info.boardId.isEmpty()) info.boardId = parsed.boardId;
                if (info.pinCount == 0) info.pinCount = parsed.pinCount;
            } catch (HttpError e) {
                lastError = e;
            } catch (Exception ignored) { }
        }
        // 2) HTML del tablero en www y en es (JSON incrustado
        // __PWS_DATA__ y variantes): aunque responda 200 con muro de
        // login sin id, se prueba el otro host.
        if (info.boardId.isEmpty() || info.pinCount == 0) {
            String[] pages = {board.pageUrl(),
                    I18n.t("https://es.pinterest.com") + board.boardPath()};
            for (String page : pages) {
                if (!info.boardId.isEmpty() && info.pinCount > 0) break;
                try {
                    String html = httpGet(page, false);
                    BoardInfoParser.Info parsed = BoardInfoParser.parse(
                            html, board.username, board.slug);
                    if (info.boardId.isEmpty()) info.boardId = parsed.boardId;
                    if (info.pinCount == 0) info.pinCount = parsed.pinCount;
                } catch (HttpError e) {
                    lastError = e;
                } catch (Exception ignored) { }
            }
        }
        if (info.boardId.isEmpty() && lastError != null) throw lastError;
        return info;
    }


    /** Busca recursivamente un objeto que parezca el tablero (id + pin_count). */
    private JSONObject findBoardObject(Object node) {
        if (node instanceof JSONObject) {
            JSONObject o = (JSONObject) node;
            if (o.has(I18n.t("pin_count")) && o.has(I18n.t("id"))
                    && o.optString(I18n.t("id"), I18n.t("")).matches(I18n.t("\\d+"))) {
                String url = o.optString(I18n.t("url"), I18n.t(""));
                String name = o.optString(I18n.t("name"), I18n.t(""));
                // El tablero puede traer images de portada: no excluirlo.
                // Exigir que parezca ESTE tablero si trae url/nombre.
                boolean urlOk = url.isEmpty() || url.contains(board.boardPath());
                boolean nameOk = name.isEmpty()
                        || name.equalsIgnoreCase(board.slug)
                        || name.equalsIgnoreCase(board.displayName());
                if (urlOk && nameOk) return o;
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
        requireBoard();
        JSONObject options = new JSONObject();
        options.put(I18n.t("board_id"), boardId);
        options.put(I18n.t("board_url"), board.boardPath());
        options.put(I18n.t("field_set_key"), I18n.t("react_grid_pin"));
        options.put(I18n.t("filter_section_pins"), true);
        options.put(I18n.t("sort"), I18n.t("default"));
        options.put(I18n.t("layout"), I18n.t("default"));
        options.put(I18n.t("page_size"), 50);
        options.put(I18n.t("redux_normalize_feed"), true);
        if (bookmark != null && !bookmark.isEmpty()) {
            JSONArray bm = new JSONArray();
            bm.put(bookmark);
            options.put(I18n.t("bookmarks"), bm);
        }
        String body = httpGet(resourceUrl(I18n.t("BoardFeedResource"), options), true);
        return parsePage(body);
    }

    static Page parsePage(String body) throws Exception {
        Page page = new Page();
        JSONObject root = new JSONObject(body);
        JSONObject rr = root.optJSONObject(I18n.t("resource_response"));
        Object data = rr != null ? rr.opt(I18n.t("data")) : null;
        Set<String> seen = new HashSet<>();
        collectPins(data != null ? data : root, page.pins, seen);
        if (page.pins.isEmpty() && data != null) collectPins(root, page.pins, seen);
        PinMerge.dedupe(page.pins);

        String bm = I18n.t("");
        if (rr != null) {
            bm = bookmarkOf(rr.opt(I18n.t("bookmark")));
            if (bm.isEmpty()) bm = bookmarkOf(rr.opt(I18n.t("bookmarks")));
        }
        if (bm.isEmpty()) {
            JSONObject res = root.optJSONObject(I18n.t("resource"));
            JSONObject opts = res != null ? res.optJSONObject(I18n.t("options")) : null;
            if (opts != null) bm = bookmarkOf(opts.opt(I18n.t("bookmarks")));
        }
        page.nextBookmark = bm;
        page.end = bm.isEmpty() || I18n.t("-end-").equals(bm);
        return page;
    }

    private static String bookmarkOf(Object v) {
        if (v instanceof String) return (String) v;
        if (v instanceof JSONArray && ((JSONArray) v).length() > 0) {
            return ((JSONArray) v).optString(0, I18n.t(""));
        }
        return I18n.t("");
    }

    /** Recorre el JSON y extrae objetos pin con imagen pinimg, en cualquier forma. */
    private static void collectPins(Object node, List<Pin> out, Set<String> seen) {
        if (node instanceof JSONObject) {
            JSONObject o = (JSONObject) node;
            Pin p = asPin(o);
            if (p != null) {
                boolean dup = false;
                for (String k : PinIdentity.keys(p)) {
                    if (seen.contains(k)) { dup = true; break; }
                }
                if (!dup) {
                    seen.addAll(PinIdentity.keys(p));
                    out.add(p);
                }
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
        String full = I18n.t(""), thumb = I18n.t("");
        JSONObject images = o.optJSONObject(I18n.t("images"));
        if (images != null) {
            full = imageUrl(images, I18n.t("orig"), I18n.t("736x"), I18n.t("474x"), I18n.t("236x"));
            thumb = imageUrl(images, I18n.t("474x"), I18n.t("236x"), I18n.t("736x"), I18n.t("orig"));
        }
        if (full.isEmpty()) {
            String u = o.optString(I18n.t("image_url"), I18n.t(""));
            if (u.contains(I18n.t("pinimg.com"))) { full = resizePinimg(u, I18n.t("736x")); thumb = resizePinimg(u, I18n.t("474x")); }
        }
        if (full.isEmpty() || !full.contains(I18n.t("pinimg.com"))) return null;
        String type = o.optString(I18n.t("type"), I18n.t(""));
        String id = o.optString(I18n.t("id"), I18n.t(""));
        // Evitar objetos que no sean pines (tableros, historias, avatares…):
        // si trae tipo y no es pin, fuera; sin tipo, exigir id numérico.
        if (!type.isEmpty() && !I18n.t("pin").equals(type)) return null;
        if (type.isEmpty() && !id.matches(I18n.t("\\d+"))) return null;
        Pin p = new Pin();
        p.id = id; // sin id: identidad por imagen normalizada
        p.fullUrl = full;
        p.thumbUrl = thumb.isEmpty() ? resizePinimg(full, I18n.t("474x")) : thumb;
        Object created = o.opt(I18n.t("created_at"));
        if (created == null) created = o.opt(I18n.t("createdAt"));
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
                String u = im.optString(I18n.t("url"), I18n.t(""));
                if (!u.isEmpty()) return u;
            }
        }
        return I18n.t("");
    }

    // ---------- Lista de tableros de la cuenta ----------

    /**
     * Descubre el usuario de la sesión (la app ya no trae ninguna cuenta
     * precargada): lee la home autenticada y busca el usuario actual en
     * el JSON incrustado. "" si no se puede saber.
     */
    private String discoverUsername(List<String> attempts, int[] codes,
                                    boolean[] flags) {
        try {
            String body = httpGet(Config.PINTEREST_BASE_URL, false);
            String user = BoardListParser.currentUsername(body);
            attempts.add(I18n.t("home: HTTP 200, usuario ")
                    + (user.isEmpty() ? I18n.t("no encontrado") : I18n.t("encontrado")));
            if (!user.isEmpty()) return user;
        } catch (Exception e) {
            noteFailure(attempts, codes, flags, I18n.t("home"), e);
        }
        try {
            String body = httpGet(Config.PINTEREST_BASE_URL + I18n.t("_saved/"), false);
            String user = BoardListParser.currentUsername(body);
            attempts.add(I18n.t("_saved: HTTP 200, usuario ")
                    + (user.isEmpty() ? I18n.t("no encontrado") : I18n.t("encontrado")));
            return user;
        } catch (Exception e) {
            noteFailure(attempts, codes, flags, I18n.t("_saved"), e);
            return I18n.t("");
        }
    }

    /** Anota un fallo sin datos sensibles y actualiza la clasificación. */
    private static void noteFailure(List<String> attempts, int[] codes,
                                    boolean[] flags, String what, Exception e) {
        if (e instanceof HttpError) {
            int code = ((HttpError) e).code;
            attempts.add(what + I18n.t(": HTTP ") + code);
            if (code == 401 || code == 403) codes[0] = code;
            else if (code == 429) codes[1] = code;
            else codes[2] = code;
        } else {
            attempts.add(what + I18n.t(": sin respuesta (red)"));
            flags[0] = true;
        }
    }

    /** Usuario de la sesión descubierta en la última lista de tableros. */
    private volatile String discoveredUsername = I18n.t("");
    private volatile String boardsUsername = I18n.t("");
    private volatile String boardsResource = I18n.t("");

    public String discoveredUsername() { return discoveredUsername; }

    /** Usuario cuyos tableros se listaron (descubierto o del tablero). */
    public String boardsUsername() { return boardsUsername; }

    /**
     * Tableros de la cuenta. Orden de usuario: guardado, descubierto en
     * la sesión y, si no hay ninguno (actualización desde el tablero
     * precargado, donde account_username nunca se guardó), el dueño del
     * tablero en uso. Prueba _saved, los recursos internos conocidos y
     * el HTML del perfil/guardados; si todo falla lanza BoardsException
     * clasificado (sesión, límite, red, parseo o HTTP) con diagnóstico
     * copiable sin cookies.
     */
    public List<BoardRef> fetchBoards(String username, String fallbackUsername)
            throws Exception {
        List<String> attempts = new ArrayList<>();
        int[] codes = new int[3]; // sesión, límite, otro HTTP
        boolean[] flags = new boolean[2]; // red, parseo vacío
        String account = username == null ? I18n.t("") : username.trim();
        String discovered = account.isEmpty()
                ? discoverUsername(attempts, codes, flags) : I18n.t("");
        String user = BoardListLogic.resolveUsername(
                account, discovered, fallbackUsername);
        String source = BoardListLogic.usernameSource(
                account, discovered, fallbackUsername);
        discoveredUsername = discovered;
        boardsUsername = user;

        if (user.isEmpty()) {
            try {
                String html = httpGet(Config.PINTEREST_BASE_URL + I18n.t("_saved/"), false);
                List<BoardRef> boards = BoardListParser.parse(html, I18n.t(""));
                attempts.add(I18n.t("_saved lista: HTTP 200, ") + boards.size()
                        + I18n.t(" tableros"));
                if (!boards.isEmpty()) {
                    discoveredUsername = BoardListParser.dominantUsername(boards);
                    boardsUsername = discoveredUsername;
                    return boards;
                }
                flags[1] = true;
            } catch (Exception e) {
                noteFailure(attempts, codes, flags, I18n.t("_saved lista"), e);
            }
            throw boardsError(codes, flags, source, attempts);
        }

        String[] resources = boardsResource.isEmpty()
                ? new String[]{I18n.t("BoardsResource"), I18n.t("UserBoardsResource"),
                        I18n.t("ProfileBoardsResource"), I18n.t("BoardsFeedResource")}
                : new String[]{boardsResource, I18n.t("BoardsResource"),
                        I18n.t("UserBoardsResource"), I18n.t("ProfileBoardsResource"),
                        I18n.t("BoardsFeedResource")};
        for (String resource : resources) {
            try {
                JSONObject options = new JSONObject();
                options.put(I18n.t("username"), user);
                options.put(I18n.t("field_set_key"), I18n.t("grid_item"));
                options.put(I18n.t("page_size"), 100);
                options.put(I18n.t("sort"), I18n.t("last_pinned_to"));
                String body = httpGet(resourceUrl(resource, options,
                        I18n.t("/") + user + I18n.t("/")), true,
                        I18n.t("/") + user + I18n.t("/"), I18n.t("www/[username].js"));
                List<BoardRef> boards = BoardListParser.parse(body, user);
                attempts.add(resource + I18n.t(": HTTP 200, ") + boards.size()
                        + I18n.t(" tableros"));
                if (!boards.isEmpty()) {
                    boardsResource = resource;
                    return boards;
                }
                flags[1] = true;
            } catch (Exception e) {
                noteFailure(attempts, codes, flags, resource, e);
            }
        }
        // HTML del perfil y de guardados: también sirve sin sesión si el
        // usuario viene del tablero en uso (tableros públicos).
        for (String path : new String[]{user + I18n.t("/"), user + I18n.t("/_saved/")}) {
            try {
                String html = httpGet(Config.PINTEREST_BASE_URL + path, false);
                List<BoardRef> boards = BoardListParser.parse(html, user);
                attempts.add(I18n.t("perfil ") + path + I18n.t(": HTTP 200, ")
                        + boards.size() + I18n.t(" tableros"));
                if (!boards.isEmpty()) return boards;
                flags[1] = true;
            } catch (Exception e) {
                noteFailure(attempts, codes, flags, I18n.t("perfil ") + path, e);
            }
        }
        throw boardsError(codes, flags, source, attempts);
    }

    private BoardsException boardsError(int[] codes, boolean[] flags,
                                        String source, List<String> attempts) {
        String kind = BoardListLogic.classify(
                codes[0], codes[1], flags[0], flags[1], codes[2]);
        int http = codes[0] > 0 ? codes[0]
                : codes[1] > 0 ? codes[1] : codes[2];
        return new BoardsException(kind, http, BoardListLogic.diagnostic(
                kind, http, source, !discoveredUsername.isEmpty(), attempts));
    }

    // ---------- Fechas ----------

    private static final String[] DATE_PATTERNS = {
            I18n.t("EEE, dd MMM yyyy HH:mm:ss Z"),
            I18n.t("EEE, dd MMM yyyy HH:mm:ss zzz"),
            I18n.t("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'"),
            I18n.t("yyyy-MM-dd'T'HH:mm:ss'Z'"),
            I18n.t("yyyy-MM-dd'T'HH:mm:ssXXX"),
            I18n.t("yyyy-MM-dd'T'HH:mm:ss"),
            I18n.t("yyyy-MM-dd HH:mm:ss"),
            I18n.t("yyyy-MM-dd"),
    };

    static long parseDate(String s) {
        if (s == null) return 0L;
        s = s.trim();
        if (s.isEmpty()) return 0L;
        if (s.matches(I18n.t("\\d+"))) {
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
