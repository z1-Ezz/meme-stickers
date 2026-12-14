package es.z.memestickers;

import java.util.Locale;

/**
 * Lógica pura de la caché de pines: formato de tamaño legible y
 * decisión de borrado automático (periódico o por límite de tamaño).
 * Sin dependencias Android, para poder testearla en host.
 */
public final class CachePolicy {

    public static final long KB = 1024L;
    public static final long MB = 1024L * KB;
    public static final long GB = 1024L * MB;
    public static final long DAY_MS = 24L * 60L * 60L * 1000L;

    /** Opciones de borrado periódico, en días (0 = nunca). */
    public static final int[] PERIOD_DAYS = {0, 7, 30, 90};
    /** Opciones de límite de tamaño, en MB (0 = nunca). */
    public static final int[] LIMIT_MB = {0, 100, 500, 1024, 2048};

    private CachePolicy() {
        // Solo lógica estática.
    }

    /** Tamaño legible: B, KB, MB o GB, con coma decimal española. */
    public static String formatBytes(long bytes) {
        if (bytes < 0) bytes = 0;
        if (bytes < KB) return bytes + I18n.t(" B");
        if (bytes < MB) return trim(bytes / (double) KB) + I18n.t(" KB");
        if (bytes < GB) return trim(bytes / (double) MB) + I18n.t(" MB");
        return trim(bytes / (double) GB) + I18n.t(" GB");
    }

    private static String trim(double value) {
        String s = String.format(Locale.US, I18n.t("%.1f"), value);
        if (s.endsWith(I18n.t(".0"))) s = s.substring(0, s.length() - 2);
        return I18n.isEnglish() ? s : s.replace('.', ',');
    }

    /** Etiqueta de una opción de periodo. */
    public static String periodLabel(int days) {
        if (days <= 0) return I18n.t("Nunca");
        return days + I18n.t(" días");
    }

    /** Etiqueta de una opción de límite (MB; 1024 = 1 GB). */
    public static String limitLabel(int limitMb) {
        if (limitMb <= 0) return I18n.t("Nunca");
        if (limitMb >= 1024) return trim(limitMb / 1024.0) + I18n.t(" GB");
        return limitMb + I18n.t(" MB");
    }

    /**
     * ¿Toca borrar la caché? Sí si el periodo venció desde el último
     * borrado o si el tamaño llegó al límite. Sin último borrado
     * registrado (0) el periodo no dispara: se empieza a contar
     * desde que se activa la opción.
     */
    public static boolean shouldClear(long nowMs, long lastClearMs,
                                      int periodDays, long sizeBytes,
                                      int limitMb) {
        if (limitMb > 0 && sizeBytes >= limitMb * MB) return true;
        if (periodDays > 0 && lastClearMs > 0
                && nowMs - lastClearMs >= periodDays * DAY_MS) return true;
        return false;
    }

    /** Resumen corto para la barra lateral, p. ej. «auto cada 30 días». */
    public static String autoSummary(int periodDays, int limitMb) {
        StringBuilder sb = new StringBuilder();
        if (periodDays > 0) sb.append(I18n.t("cada ")).append(periodDays).append(I18n.t(" días"));
        if (limitMb > 0) {
            if (sb.length() > 0) sb.append(I18n.t(" o "));
            sb.append(I18n.t("al llegar a ")).append(limitLabel(limitMb));
        }
        return sb.length() == 0 ? I18n.t("") : I18n.t("auto ") + sb.toString();
    }
}
