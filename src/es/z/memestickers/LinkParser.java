package es.z.memestickers;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parseo puro de enlaces para el modo GIF: extracción de URL desde texto
 * compartido, ids de estado de Twitter/X, tipos directos y selección de
 * variante de vídeo. Sin Android ni red: testeable en host.
 */
public final class LinkParser {

    public static final int KIND_UNKNOWN = 0;
    public static final int KIND_GIF = 1;
    public static final int KIND_VIDEO = 2;
    public static final int KIND_X_STATUS = 3;

    private static final Pattern URL_PATTERN =
            Pattern.compile("https?://[^\\s\"'<>]+", Pattern.CASE_INSENSITIVE);
    private static final Pattern STATUS_PATTERN = Pattern.compile(
            "(?:twitter\\.com|x\\.com)/(?:#!/)?(?:[A-Za-z0-9_]+/status(?:es)?|i/status)/(\\d+)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern DIMS_PATTERN =
            Pattern.compile("/(\\d{2,4})x(\\d{2,4})/");
    private static final Pattern TWIMG_URL = Pattern.compile(
            "https://video\\.twimg\\.com/[^\"\\\\\\s]+?\\.mp4(?:\\?[^\"\\\\\\s]*)?");
    private static final Pattern JSON_URL = Pattern.compile(
            "\"url\"\\s*:\\s*\"(https://video\\.twimg\\.com/[^\"]*?\\.mp4(?:\\?[^\"]*)?)\"");
    private static final Pattern BITRATE = Pattern.compile("\"bitrate\"\\s*:\\s*(\\d+)");

    private LinkParser() { }

    public static final class Variant {
        public String url = "";
        public long bitrate = 0;
        public int width = 0;
        public int height = 0;

        public Variant(String url, long bitrate) {
            this.url = url;
            this.bitrate = bitrate;
            Matcher m = DIMS_PATTERN.matcher(url);
            if (m.find()) {
                width = Integer.parseInt(m.group(1));
                height = Integer.parseInt(m.group(2));
            }
        }
    }

    /** Primera URL http(s) del texto (pegar/compartir suele traer texto extra). */
    public static String extractFirstUrl(String text) {
        if (text == null) return null;
        Matcher m = URL_PATTERN.matcher(text.trim());
        if (!m.find()) return null;
        String url = m.group();
        // Recorta puntuación final típica al pegar en una frase.
        while (!url.isEmpty() && ".,;:!?)]".indexOf(url.charAt(url.length() - 1)) >= 0) {
            url = url.substring(0, url.length() - 1);
        }
        return url;
    }

    /** Id numérico si la URL es un estado de Twitter/X; null si no. */
    public static String statusId(String url) {
        if (url == null) return null;
        Matcher m = STATUS_PATTERN.matcher(url);
        return m.find() ? m.group(1) : null;
    }

    /** Tipo según la extensión de la ruta (sin query). */
    public static int directKind(String url) {
        if (url == null) return KIND_UNKNOWN;
        if (statusId(url) != null) return KIND_X_STATUS;
        String path = url.toLowerCase(Locale.US);
        int q = path.indexOf('?');
        if (q >= 0) path = path.substring(0, q);
        int hash = path.indexOf('#');
        if (hash >= 0) path = path.substring(0, hash);
        if (path.endsWith(".gif")) return KIND_GIF;
        if (path.endsWith(".mp4") || path.endsWith(".webm")
                || path.endsWith(".mov") || path.endsWith(".m4v")) return KIND_VIDEO;
        return KIND_UNKNOWN;
    }

    /** Tipo según los magic bytes descargados. */
    public static int sniffKind(byte[] data) {
        if (data == null || data.length < 12) return KIND_UNKNOWN;
        if (data[0] == 'G' && data[1] == 'I' && data[2] == 'F') return KIND_GIF;
        if (data[4] == 'f' && data[5] == 't' && data[6] == 'y' && data[7] == 'p') {
            return KIND_VIDEO; // MP4/MOV
        }
        if ((data[0] & 0xFF) == 0x1A && (data[1] & 0xFF) == 0x45
                && (data[2] & 0xFF) == 0xDF && (data[3] & 0xFF) == 0xA3) {
            return KIND_VIDEO; // WebM/Matroska
        }
        return KIND_UNKNOWN;
    }

    /**
     * La variante mp4 de menor bitrate que basta para un sticker de 512:
     * entre las que llegan a 512 en algún lado, la de menor bitrate; si
     * ninguna llega, la de mayor bitrate. Sin bitrates (GIF de X), la primera.
     */
    public static Variant chooseVariant(List<Variant> variants) {
        if (variants == null || variants.isEmpty()) return null;
        Variant bestEnough = null;
        Variant bestAny = null;
        for (Variant v : variants) {
            if (v.url == null || v.url.isEmpty()) continue;
            if (bestAny == null || v.bitrate > bestAny.bitrate) bestAny = v;
            boolean enough = Math.max(v.width, v.height) >= 512;
            if (enough && (bestEnough == null
                    || (v.bitrate > 0 && (bestEnough.bitrate == 0
                    || v.bitrate < bestEnough.bitrate)))) {
                bestEnough = v;
            }
        }
        return bestEnough != null ? bestEnough : bestAny;
    }

    /**
     * Variantes desde el JSON del endpoint syndication de X
     * (mediaDetails[].video_info.variants[]). Parseo por regex sobre los
     * objetos url/bitrate para no depender de un parser JSON concreto.
     */
    public static List<Variant> parseSyndicationVariants(String json) {
        List<Variant> out = new ArrayList<>();
        if (json == null) return out;
        Matcher m = JSON_URL.matcher(json);
        while (m.find()) {
            String url = unescapeJson(m.group(1));
            long bitrate = 0;
            int from = Math.max(0, m.start() - 220);
            Matcher b = BITRATE.matcher(json.substring(from, m.start()));
            while (b.find()) bitrate = Long.parseLong(b.group(1));
            addUnique(out, new Variant(url, bitrate));
        }
        return out;
    }

    /** Variantes desde el JSON de api.fxtwitter.com (tweet.media.videos[]). */
    public static List<Variant> parseFxTwitterVariants(String json) {
        List<Variant> out = new ArrayList<>();
        if (json == null) return out;
        Matcher m = TWIMG_URL.matcher(unescapeJson(json));
        while (m.find()) addUnique(out, new Variant(m.group(), 0));
        return out;
    }

    /** URLs de vídeo twimg raspadas de una página HTML de estado. */
    public static List<Variant> scrapeVideoVariants(String html) {
        List<Variant> out = new ArrayList<>();
        if (html == null) return out;
        String clean = html.replace("\\/", "/").replace("&amp;", "&");
        Matcher m = TWIMG_URL.matcher(clean);
        while (m.find()) addUnique(out, new Variant(m.group(), 0));
        return out;
    }

    /** ¿El JSON de syndication trae media de vídeo/GIF? */
    public static boolean syndicationHasVideo(String json) {
        return json != null && (json.contains("\"animated_gif\"")
                || json.contains("\"video_info\""));
    }

    /**
     * Token del embed syndication, derivado del id como hace el widget
     * oficial de X: ((id / 1e15) * PI) en base 36 sin ceros ni punto.
     */
    public static String syndicationToken(String statusId) {
        try {
            double value = (Double.parseDouble(statusId) / 1e15) * Math.PI;
            String digits = "0123456789abcdefghijklmnopqrstuvwxyz";
            StringBuilder sb = new StringBuilder();
            long intPart = (long) value;
            double frac = value - intPart;
            if (intPart == 0) {
                sb.append('0');
            } else {
                StringBuilder rev = new StringBuilder();
                while (intPart > 0) {
                    rev.append(digits.charAt((int) (intPart % 36)));
                    intPart /= 36;
                }
                sb.append(rev.reverse());
            }
            if (frac > 0) {
                sb.append('.');
                for (int i = 0; i < 20 && frac > 0; i++) {
                    frac *= 36;
                    int d = (int) frac;
                    sb.append(digits.charAt(d));
                    frac -= d;
                }
            }
            String token = sb.toString().replace("0", "").replace(".", "");
            return token.isEmpty() ? "1" : token;
        } catch (Exception e) {
            return "1";
        }
    }

    private static void addUnique(List<Variant> out, Variant v) {
        for (Variant existing : out) {
            if (existing.url.equals(v.url)) {
                if (existing.bitrate == 0 && v.bitrate > 0) existing.bitrate = v.bitrate;
                return;
            }
        }
        out.add(v);
    }

    private static String unescapeJson(String s) {
        return s.replace("\\/", "/").replace("\\u0026", "&");
    }
}
