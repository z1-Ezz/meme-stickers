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
        if (I18n.t("gif").equals(ext)) return KIND_GIF;
        if (I18n.t("jpg").equals(ext) || I18n.t("jpeg").equals(ext) || I18n.t("png").equals(ext)
                || I18n.t("webp").equals(ext) || I18n.t("bmp").equals(ext)) {
            return KIND_IMAGE;
        }
        if (I18n.t("mp4").equals(ext) || I18n.t("webm").equals(ext) || I18n.t("mov").equals(ext)
                || I18n.t("m4v").equals(ext)) {
            return KIND_VIDEO;
        }
        if (mime != null) {
            String m = mime.toLowerCase(Locale.US).trim();
            if (m.equals(I18n.t("image/gif"))) return KIND_GIF;
            if (m.startsWith(I18n.t("image/"))) return KIND_IMAGE;
            if (m.startsWith(I18n.t("video/"))) return KIND_VIDEO;
        }
        return KIND_OTHER;
    }

    public static boolean isAnimated(int kind) {
        return kind == KIND_GIF || kind == KIND_VIDEO;
    }

    public static String extension(String name) {
        if (name == null) return I18n.t("");
        String n = name.trim().toLowerCase(Locale.US);
        int q = n.indexOf('?');
        if (q >= 0) n = n.substring(0, q);
        int dot = n.lastIndexOf('.');
        if (dot < 0 || dot == n.length() - 1) return I18n.t("");
        String ext = n.substring(dot + 1);
        return ext.matches(I18n.t("[a-z0-9]{1,5}")) ? ext : I18n.t("");
    }

    /** Clave de deduplicación de un GIF local: URI + nombre + tamaño. */
    public static String gifSourceKey(String uri, String name, long size) {
        return I18n.t("local:") + (uri == null ? I18n.t("") : uri) + I18n.t("|")
                + (name == null ? I18n.t("") : name) + I18n.t("|") + size;
    }
}
