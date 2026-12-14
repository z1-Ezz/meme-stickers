package es.z.memestickers;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lógica pura de actualización vía GitHub Releases (sin Google Play):
 * comparar versiones «vX.Y.Z» y leer la respuesta pública de
 * api.github.com/repos/.../releases/latest (tag, página y APK).
 * Sin dependencias de Android: se prueba en JVM con PureTests.
 */
public final class UpdateCheck {

    /** Datos de la última release publicada en GitHub. */
    public static final class Release {
        public String tag = I18n.t("");        // p. ej. "v1.5.4"
        public String version = I18n.t("");    // p. ej. "1.5.4"
        public String pageUrl = I18n.t("");    // html_url de la release
        public String apkUrl = I18n.t("");     // browser_download_url del .apk
    }

    private static final Pattern VERSION =
            Pattern.compile("v?(\\d+)\\.(\\d+)\\.(\\d+)");
    private static final Pattern TAG =
            Pattern.compile("\"tag_name\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern HTML_URL =
            Pattern.compile("\"html_url\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern DOWNLOAD =
            Pattern.compile("\"browser_download_url\"\\s*:\\s*\"([^\"]+)\"");

    private UpdateCheck() {
    }

    /** [mayor, menor, parche] de «v1.5.3»/«1.5.3», o null si no encaja. */
    public static int[] parseVersion(String raw) {
        if (raw == null) return null;
        Matcher m = VERSION.matcher(raw.trim());
        if (!m.matches()) return null;
        try {
            return new int[]{Integer.parseInt(m.group(1)),
                    Integer.parseInt(m.group(2)),
                    Integer.parseInt(m.group(3))};
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Negativo si a<b, 0 si iguales, positivo si a>b. Inválida = menor. */
    public static int compare(String a, String b) {
        int[] va = parseVersion(a);
        int[] vb = parseVersion(b);
        if (va == null && vb == null) return 0;
        if (va == null) return -1;
        if (vb == null) return 1;
        for (int i = 0; i < 3; i++) {
            if (va[i] != vb[i]) return va[i] < vb[i] ? -1 : 1;
        }
        return 0;
    }

    /** true si la release es más nueva que la versión instalada. */
    public static boolean isNewer(String installed, String latestTag) {
        return parseVersion(latestTag) != null
                && compare(latestTag, installed) > 0;
    }

    /**
     * Lee el JSON de releases/latest. Devuelve null si no hay tag
     * válido. El APK es el primer asset .apk; si no hay, apkUrl vacío
     * y se enlaza la página de la release.
     */
    public static Release parseRelease(String json) {
        if (json == null || json.isEmpty()) return null;
        Matcher tag = TAG.matcher(json);
        if (!tag.find() || parseVersion(tag.group(1)) == null) return null;
        Release r = new Release();
        r.tag = tag.group(1).trim();
        r.version = r.tag.startsWith(I18n.t("v")) || r.tag.startsWith(I18n.t("V"))
                ? r.tag.substring(1) : r.tag;
        Matcher html = HTML_URL.matcher(json);
        if (html.find()) r.pageUrl = html.group(1);
        Matcher dl = DOWNLOAD.matcher(json);
        while (dl.find()) {
            String url = dl.group(1);
            if (url.toLowerCase().endsWith(I18n.t(".apk"))) {
                r.apkUrl = url;
                break;
            }
        }
        return r;
    }

    /** URL a abrir para descargar: APK directo si existe, si no la release. */
    public static String downloadUrl(Release r, String fallback) {
        if (r != null && !r.apkUrl.isEmpty()) return r.apkUrl;
        if (r != null && !r.pageUrl.isEmpty()) return r.pageUrl;
        return fallback;
    }
}
