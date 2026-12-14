package es.z.memestickers;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Identificadores estables de stickers ya exportados a WhatsApp.
 * Lógica pura (sin Android) para testearla en host.
 *
 * Cada sticker genera varias claves y basta que coincida una:
 * pines por id de Pinterest y por URL de imagen normalizada (la misma
 * imagen en otro tablero o con otro tamaño de pinimg también cuenta),
 * imágenes locales por su URI SAF y GIF por id de biblioteca y por
 * URL de origen normalizada.
 */
public final class ExportedIds {

    private ExportedIds() { }

    /** Claves de un pin (o imagen local) de la rejilla estática. */
    public static List<String> pinKeys(Pin pin) {
        Set<String> keys = new LinkedHashSet<>();
        if (pin == null) return new ArrayList<>(keys);
        if (pin.isLocal()) {
            String uri = normalizeUri(pin.localUri);
            if (!uri.isEmpty()) keys.add("local:" + uri);
            return new ArrayList<>(keys);
        }
        if (pin.id != null && !pin.id.trim().isEmpty()) {
            keys.add("pin:" + pin.id.trim());
        }
        String img = normalizeImageUrl(
                pin.fullUrl != null && !pin.fullUrl.isEmpty()
                        ? pin.fullUrl : pin.thumbUrl);
        if (!img.isEmpty()) keys.add("img:" + img);
        return new ArrayList<>(keys);
    }

    /** Claves de un GIF de la biblioteca. */
    public static List<String> gifKeys(GifIndex.Item item) {
        Set<String> keys = new LinkedHashSet<>();
        if (item == null) return new ArrayList<>(keys);
        if (item.id != null && !item.id.trim().isEmpty()) {
            keys.add("gif:" + item.id.trim());
        }
        String src = normalizeUri(item.sourceUrl);
        if (!src.isEmpty()) keys.add("gifsrc:" + src);
        return new ArrayList<>(keys);
    }

    /** ¿Alguna clave del sticker está en el registro de exportados? */
    public static boolean isExported(Set<String> registry, List<String> keys) {
        if (registry == null || keys == null) return false;
        for (String k : keys) if (registry.contains(k)) return true;
        return false;
    }

    /**
     * URL de imagen normalizada: sin query ni fragmento, host en
     * minúsculas y, en i.pinimg.com, sin el segmento de tamaño
     * (236x, 474x, 736x, originals…), para que la misma imagen
     * coincida venga del tamaño que venga.
     */
    public static String normalizeImageUrl(String url) {
        String u = normalizeUri(url);
        int schemeEnd = u.indexOf("://");
        if (schemeEnd < 0) return u;
        int pathStart = u.indexOf('/', schemeEnd + 3);
        if (pathStart < 0) return u;
        String host = u.substring(schemeEnd + 3, pathStart);
        String path = u.substring(pathStart);
        if (host.endsWith("pinimg.com")) {
            // /<tamaño>/aa/bb/cc/hash.jpg -> /aa/bb/cc/hash.jpg
            int second = path.indexOf('/', 1);
            if (second > 1) {
                String size = path.substring(1, second);
                if (isSizeSegment(size)) {
                    path = path.substring(second);
                }
            }
        }
        return u.substring(0, pathStart) + path;
    }

    /** Segmento de tamaño pinimg: 236x, 474x, 736x, originals… */
    private static boolean isSizeSegment(String size) {
        if ("originals".equals(size)) return true;
        int x = size.indexOf('x');
        if (x <= 0) return false;
        for (int i = 0; i < size.length(); i++) {
            if (i == x) continue;
            char c = size.charAt(i);
            if (c < '0' || c > '9') return false;
        }
        return true;
    }

    /**
     * URI/URL normalizada básica: recorta espacios, quita fragmento
     * y query en http(s), baja esquema y host a minúsculas y quita
     * la barra final. Las URI SAF (content://) conservan su ruta tal
     * cual, que es su identidad estable.
     */
    public static String normalizeUri(String uri) {
        if (uri == null) return "";
        String u = uri.trim();
        if (u.isEmpty()) return "";
        int hash = u.indexOf('#');
        if (hash >= 0) u = u.substring(0, hash);
        String lower = u.toLowerCase(Locale.US);
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            int q = u.indexOf('?');
            if (q >= 0) u = u.substring(0, q);
            int schemeEnd = u.indexOf("://");
            int pathStart = u.indexOf('/', schemeEnd + 3);
            if (pathStart < 0) {
                u = u.toLowerCase(Locale.US);
            } else {
                u = u.substring(0, pathStart).toLowerCase(Locale.US)
                        + u.substring(pathStart);
            }
        }
        while (u.length() > 1 && u.endsWith("/")) {
            u = u.substring(0, u.length() - 1);
        }
        return u;
    }
}
