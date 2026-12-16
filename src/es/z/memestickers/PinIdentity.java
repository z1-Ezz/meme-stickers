package es.z.memestickers;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Identidad estable de un pin/sticker para deduplicar en TODAS las
 * entradas (caché, RSS, paginación, refresco, carpetas locales, UI).
 * Java puro, testeable en host.
 *
 * Un mismo sticker puede llegar con distinto id de pin (repin de la
 * misma imagen), sin id (RSS sin enlace), con la URL de pinimg en otro
 * tamaño o con query, o como archivo local. Por eso la identidad es un
 * conjunto de claves y basta que coincida UNA para considerarlo el
 * mismo: id real de Pinterest, URL de imagen normalizada (sin tamaño
 * pinimg ni query) y URI SAF local normalizada. No se usa huella
 * visual: dos memes distintos pero parecidos nunca se fusionan.
 */
public final class PinIdentity {

    private PinIdentity() { }

    /** Todas las claves de identidad del pin (vacío si no tiene ninguna). */
    public static List<String> keys(Pin pin) {
        Set<String> keys = new LinkedHashSet<>();
        if (pin == null) return new ArrayList<>(keys);
        if (pin.isLocal()) {
            String uri = normalizeUri(pin.localUri);
            if (!uri.isEmpty()) keys.add(I18n.t("local:") + uri);
        }
        String id = realPinId(pin.id);
        if (!id.isEmpty()) keys.add(I18n.t("pin:") + id);
        String full = normalizeImageUrl(pin.fullUrl);
        if (!full.isEmpty()) keys.add(I18n.t("img:") + full);
        String thumb = normalizeImageUrl(pin.thumbUrl);
        if (!thumb.isEmpty()) keys.add(I18n.t("img:") + thumb);
        return new ArrayList<>(keys);
    }

    /** ¿Mismo pin por cualquier clave de identidad? */
    public static boolean same(Pin a, Pin b) {
        if (a == null || b == null) return false;
        java.util.Set<String> ka = new java.util.HashSet<>(keys(a));
        for (String k : keys(b)) if (ka.contains(k)) return true;
        return false;
    }

    /**
     * Clave principal estable para selección/UI. La imagen normalizada
     * manda sobre el id: si un pin llega primero sin id (RSS) y luego
     * con id (paginación), su clave no cambia y la selección no se
     * queda huérfana. Locales por URI; sin imagen, por id.
     */
    public static String primaryKey(Pin pin) {
        if (pin == null) return I18n.t("");
        if (pin.isLocal()) {
            String uri = normalizeUri(pin.localUri);
            if (!uri.isEmpty()) return I18n.t("local:") + uri;
        }
        String img = normalizeImageUrl(
                pin.fullUrl != null && !pin.fullUrl.isEmpty()
                        ? pin.fullUrl : pin.thumbUrl);
        if (!img.isEmpty()) return I18n.t("img:") + img;
        String id = realPinId(pin.id);
        if (!id.isEmpty()) return I18n.t("pin:") + id;
        return pin.id == null ? I18n.t("") : pin.id.trim();
    }

    /**
     * Id real de Pinterest: numérico y sin prefijo local. Los ids
     * sintéticos antiguos (hash de la URL) también son numéricos, pero
     * ya no se generan; si uno viejo coincide con la misma imagen, la
     * clave img: fusiona igualmente.
     */
    public static String realPinId(String id) {
        if (id == null) return I18n.t("");
        String t = id.trim();
        return t.matches(I18n.t("\\d+")) ? t : I18n.t("");
    }

    /** URL de imagen normalizada: sin query/fragmento, host minúscula,
     *  y en pinimg sin segmento de tamaño (236x/474x/736x/originals). */
    public static String normalizeImageUrl(String url) {
        String u = normalizeUri(url);
        int schemeEnd = u.indexOf(I18n.t("://"));
        if (schemeEnd < 0) return u;
        int pathStart = u.indexOf('/', schemeEnd + 3);
        if (pathStart < 0) return u;
        String host = u.substring(schemeEnd + 3, pathStart);
        String path = u.substring(pathStart);
        if (host.endsWith(I18n.t("pinimg.com"))) {
            int second = path.indexOf('/', 1);
            if (second > 1 && isSizeSegment(path.substring(1, second))) {
                path = path.substring(second);
            }
        }
        return u.substring(0, pathStart) + path;
    }

    private static boolean isSizeSegment(String size) {
        if (I18n.t("originals").equals(size)) return true;
        int x = size.indexOf('x');
        if (x <= 0) return false;
        for (int i = 0; i < size.length(); i++) {
            if (i == x) continue;
            char c = size.charAt(i);
            if (c < '0' || c > '9') return false;
        }
        return true;
    }

    /** URI normalizada: espacios, fragmento y query http(s) fuera,
     *  esquema/host en minúsculas, sin barra final. Las URI SAF
     *  (content://) conservan su ruta, que es su identidad. */
    public static String normalizeUri(String uri) {
        if (uri == null) return I18n.t("");
        String u = uri.trim();
        if (u.isEmpty()) return I18n.t("");
        int hash = u.indexOf('#');
        if (hash >= 0) u = u.substring(0, hash);
        String lower = u.toLowerCase(Locale.US);
        if (lower.startsWith(I18n.t("http://")) || lower.startsWith(I18n.t("https://"))) {
            int q = u.indexOf('?');
            if (q >= 0) u = u.substring(0, q);
            int schemeEnd = u.indexOf(I18n.t("://"));
            int pathStart = u.indexOf('/', schemeEnd + 3);
            if (pathStart < 0) {
                u = u.toLowerCase(Locale.US);
            } else {
                u = u.substring(0, pathStart).toLowerCase(Locale.US)
                        + u.substring(pathStart);
            }
            // http y https de la misma imagen son el mismo sticker.
            if (u.startsWith(I18n.t("http://"))) u = I18n.t("https://") + u.substring(7);
        }
        while (u.length() > 1 && u.endsWith(I18n.t("/"))) {
            u = u.substring(0, u.length() - 1);
        }
        return u;
    }
}
