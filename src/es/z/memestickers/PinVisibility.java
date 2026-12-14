package es.z.memestickers;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Qué pines se ven en el feed (Java puro, testeable en host).
 *
 * Regla de Z (v1.6.3): lo exportado desaparece automáticamente del
 * feed y la rejilla se recoloca sin huecos; el globito
 * «◉ Exportadas» lo vuelve a mostrar en gris y, al tocarlo otra
 * vez, lo oculta. Por defecto, ocultas.
 *
 * El filtrado por día y el de exportadas se aplican juntos: un pin
 * solo se ve si pasa el filtro de día y (no está exportado o las
 * exportadas se están mostrando). Los contadores distinguen visibles
 * de exportadas ocultas para no contar como visible lo que no se ve.
 *
 * Solo stickers (pines e imágenes locales): en modo GIF no hay
 * globito, los GIF exportados siguen en gris y la pulsación larga
 * sigue borrando, como hasta ahora.
 */
public final class PinVisibility {

    private PinVisibility() { }

    /**
     * Texto del globito según estado: ◎ hueco = exportadas ocultas,
     * ◉ relleno = visibles en gris. Así se sabe de un vistazo.
     */
    public static String label(boolean showExported) {
        return (showExported ? "◉" : "◎") + " Exportadas";
    }

    /** Resultado del filtrado: visibles + cuántas exportadas se ocultan. */
    public static final class Result {
        public final List<Pin> visible = new ArrayList<>();
        /** Exportadas que pasan el filtro de día pero están ocultas. */
        public int hiddenExported = 0;
        /** Exportadas que pasan el filtro de día (se vean o no). */
        public int exportedInFilter = 0;
    }

    /**
     * @param all            pines ya deduplicados y ordenados
     * @param exportedIds    registro de exportados (claves ExportedIds)
     * @param showExported   true si el globito está mostrando exportadas
     * @param filter         0 todo, 1 hoy, 2 ayer, 3 últimos 7 días
     * @param todayStart     inicio de hoy (epoch ms)
     */
    public static Result filter(List<Pin> all, Set<String> exportedIds,
                                boolean showExported, int filter,
                                long todayStart) {
        Result r = new Result();
        if (all == null) return r;
        long yesterdayStart = todayStart - 86400000L;
        long weekStart = todayStart - 6L * 86400000L;
        for (Pin p : all) {
            if (p == null) continue;
            boolean inDay;
            switch (filter) {
                case 1: inDay = p.createdAt >= todayStart; break;
                case 2: inDay = p.createdAt >= yesterdayStart
                        && p.createdAt < todayStart; break;
                case 3: inDay = p.createdAt >= weekStart; break;
                default: inDay = true;
            }
            if (!inDay) continue;
            boolean exported = ExportedIds.isExported(
                    exportedIds, ExportedIds.pinKeys(p));
            if (exported) {
                r.exportedInFilter++;
                if (!showExported) {
                    r.hiddenExported++;
                    continue;
                }
            }
            r.visible.add(p);
        }
        return r;
    }
}
