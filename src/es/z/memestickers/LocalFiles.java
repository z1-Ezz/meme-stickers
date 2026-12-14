package es.z.memestickers;

import java.util.Locale;

/**
 * Clasificación de archivos de carpetas locales por extensión y MIME.
 * Java puro para poder probarlo en host.
 */
public final class LocalFiles {
    public static final int KIND_OTHER = 0;
    public static final int KIND_IMAGE = 1;
    public static final int KIND_GIF = 2;
    public static final int KIND_VIDEO = 3;

    private LocalFiles() { }

    public static int classify(String name, String mime) {
        String ext = extension(name);
        if ("gif".equals(ext)) return KIND_GIF;
        if ("jpg".equals(ext) || "jpeg".equals(ext) || "png".equals(ext)
                || "webp".equals(ext) || "bmp".equals(ext)) {
            return KIND_IMAGE;
        }
        if ("mp4".equals(ext) || "webm".equals(ext) || "mov".equals(ext)
                || "m4v".equals(ext)) {
            return KIND_VIDEO;
        }
        if (mime != null) {
            String m = mime.toLowerCase(Locale.US).trim();
            if (m.equals("image/gif")) return KIND_GIF;
            if (m.startsWith("image/")) return KIND_IMAGE;
            if (m.startsWith("video/")) return KIND_VIDEO;
        }
        return KIND_OTHER;
    }

    public static boolean isAnimated(int kind) {
        return kind == KIND_GIF || kind == KIND_VIDEO;
    }

    public static String extension(String name) {
        if (name == null) return "";
        String n = name.trim().toLowerCase(Locale.US);
        int q = n.indexOf('?');
        if (q >= 0) n = n.substring(0, q);
        int dot = n.lastIndexOf('.');
        if (dot < 0 || dot == n.length() - 1) return "";
        String ext = n.substring(dot + 1);
        return ext.matches("[a-z0-9]{1,5}") ? ext : "";
    }

    /** Clave de deduplicación de un GIF local: URI + nombre + tamaño. */
    public static String gifSourceKey(String uri, String name, long size) {
        return "local:" + (uri == null ? "" : uri) + "|"
                + (name == null ? "" : name) + "|" + size;
    }
}
