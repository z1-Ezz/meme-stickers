package es.z.memestickers;

/**
 * Apariencia (v1.6.0): los tonos son siempre pastel; lo único que se
 * elige es el fondo —blanco, negro o el que diga el sistema Android—.
 * También valida las columnas de la rejilla (stickers por pantalla).
 * Lógica pura, sin Android, para poder testearla en el host.
 */
public final class Appearance {

    public static final String FONDO_BLANCO = "blanco";
    public static final String FONDO_NEGRO = "negro";
    public static final String FONDO_SISTEMA = "sistema";

    /** Fondo por defecto: el blanco de siempre, no cambia a nadie. */
    public static final String FONDO_DEFAULT = FONDO_BLANCO;

    /** Columnas por defecto: las 2 de siempre (pines grandes). */
    public static final int COLUMNS_DEFAULT = 2;
    public static final int COLUMNS_MIN = 2;
    public static final int COLUMNS_MAX = 4;

    /** Normaliza el fondo guardado; cualquier cosa rara, el defecto. */
    public static String normalizeFondo(String raw) {
        if (raw == null) return FONDO_DEFAULT;
        String f = raw.trim().toLowerCase(java.util.Locale.ROOT);
        if (FONDO_BLANCO.equals(f) || FONDO_NEGRO.equals(f)
                || FONDO_SISTEMA.equals(f)) return f;
        return FONDO_DEFAULT;
    }

    /**
     * ¿Fondo negro? Negro siempre; blanco nunca; sistema sigue el
     * modo noche de Android (uiMode) en cada momento.
     */
    public static boolean isDark(String fondo, boolean systemNight) {
        String f = normalizeFondo(fondo);
        if (FONDO_NEGRO.equals(f)) return true;
        if (FONDO_SISTEMA.equals(f)) return systemNight;
        return false;
    }

    /** Columnas válidas de la rejilla: 2, 3 o 4. */
    public static int normalizeColumns(int columns) {
        if (columns < COLUMNS_MIN) return COLUMNS_MIN;
        if (columns > COLUMNS_MAX) return COLUMNS_MAX;
        return columns;
    }

    private Appearance() {
        // Solo lógica pura; no se instancia.
    }
}
