package es.z.memestickers;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Qué pines se ven en el feed (Java puro, testeable en host).
 *
 * Regla de Z (v1.6.4): el globito «Exportadas» es un filtro
 * exclusivo. Sin pulsar, el feed normal no contiene ninguna
 * exportada; pulsado, contiene únicamente las exportadas en gris,
 * sin ninguna en color mezclada. El conteo visible es exacto:
 * si hay 5 exportadas que pasan el filtro de día, se ven 5.
 *
 * El filtrado por día y el de exportadas se aplican juntos.
 *
 * Solo stickers (pines e imágenes locales): en modo GIF no hay
 * globito, los GIF exportados siguen en gris y la pulsación larga
 * sigue borrando, como hasta ahora.
 */
public final class PinVisibility {

    private PinVisibility() { }

    /**
     * Texto del globito según estado: ◎ hueco = feed normal sin
     * exportadas, ◉ relleno = solo exportadas en gris.
     */
    public static String label(boolean onlyExported) {
        return (onlyExported ? I18n.t("◉") : I18n.t("◎")) + I18n.t(" Exportadas");
    }

    /** Resultado del filtrado: visibles + cuántas exportadas se ocultan. */
    public static final class Result {
        public final List<Pin> visible = new ArrayList<>();
        /** Exportadas que pasan el filtro de día pero no se ven. */
        public int hiddenExported = 0;
        /** Exportadas que pasan el filtro de día (se vean o no). */
        public int exportedInFilter = 0;
        /** No exportadas que pasan el filtro de día. */
        public int nonExportedInFilter = 0;
    }

    /**
     * @param all            pines ya deduplicados y ordenados
     * @param exportedIds    registro de exportados (claves ExportedIds)
     * @param onlyExported   true si el filtro exclusivo está activo
     * @param filter         0 todo, 1 hoy, 2 ayer, 3 últimos 7 días
     * @param todayStart     inicio de hoy (epoch ms)
     */
    public static Result filter(List<Pin> all, Set<String> exportedIds,
                                boolean onlyExported, int filter,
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
                if (!onlyExported) {
                    r.hiddenExported++;
                    continue;
                }
            } else {
                r.nonExportedInFilter++;
                if (onlyExported) continue;
            }
            r.visible.add(p);
        }
        return r;
    }
}
