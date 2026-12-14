package es.z.memestickers;

import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Fusión y ordenación de pines, en Java puro para probarlo en host.
 * Lo usan la caché por tablero y el refresco (pull-to-refresh).
 */
public final class PinMerge {

    private PinMerge() { }

    /** Fusiona pines nuevos sin duplicar; devuelve cuántos son nuevos. */
    public static int merge(List<Pin> base, List<Pin> nuevos) {
        Map<String, Pin> byKey = new HashMap<>();
        for (Pin p : base) byKey.put(p.key(), p);
        int added = 0;
        for (Pin p : nuevos) {
            Pin old = byKey.get(p.key());
            if (old == null) {
                base.add(p);
                byKey.put(p.key(), p);
                added++;
            } else {
                if (old.createdAt == 0 && p.createdAt != 0) old.createdAt = p.createdAt;
                if (old.fullUrl.isEmpty()) old.fullUrl = p.fullUrl;
                if (old.thumbUrl.isEmpty()) old.thumbUrl = p.thumbUrl;
                if (old.localUri.isEmpty()) old.localUri = p.localUri;
            }
        }
        sort(base);
        return added;
    }

    public static void sort(List<Pin> pins) {
        Collections.sort(pins, new Comparator<Pin>() {
            @Override public int compare(Pin a, Pin b) {
                if (a.createdAt == 0 && b.createdAt == 0) return 0;
                if (a.createdAt == 0) return 1;  // sin fecha, al final
                if (b.createdAt == 0) return -1;
                return Long.compare(b.createdAt, a.createdAt);
            }
        });
    }
}
