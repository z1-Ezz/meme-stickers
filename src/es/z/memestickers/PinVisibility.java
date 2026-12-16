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
 * Sin filtro por fecha (v1.9.0): se ve todo lo del origen elegido.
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
        /** Exportadas que no se ven en el feed normal. */
        public int hiddenExported = 0;
        /** Exportadas totales (se vean o no). */
        public int exportedInFilter = 0;
        /** No exportadas totales. */
        public int nonExportedInFilter = 0;
    }

    public static Result filter(List<Pin> all, Set<String> exportedIds,
                                boolean onlyExported) {
        return filter(all, exportedIds, onlyExported, null);
    }

    /** Como filter, excluyendo además claves eliminadas del feed. */
    public static Result filter(List<Pin> all, Set<String> exportedIds,
                                boolean onlyExported, Set<String> hiddenKeys) {
        Result r = new Result();
        if (all == null) return r;
        for (Pin p : all) {
            if (p == null) continue;
            if (hiddenKeys != null && hiddenKeys.contains(p.key())) continue;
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
