package es.z.memestickers;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Fusión, deduplicación y ordenación de pines, en Java puro.
 *
 * Regla de Z: cero pines duplicados en ningún caso. Toda lista que
 * entra en la app (caché al abrir, RSS, páginas BoardFeed, refresco,
 * +50/Todo, cambio de tablero, carpetas locales) pasa por aquí: la
 * identidad es multi-clave ({@link PinIdentity}: id real, imagen
 * normalizada o URI local; basta que coincida una) y la fusión
 * también limpia duplicados que ya vinieran dentro de la lista base,
 * no solo los nuevos. Idempotente y con orden estable.
 */
public final class PinMerge {

    private PinMerge() { }

    /**
     * Elimina duplicados de la lista en el sitio, fusionando campos
     * (id/fecha/URLs/URI que falten) en la primera aparición.
     * Devuelve cuántos duplicados se quitaron.
     */
    public static int dedupe(List<Pin> pins) {
        if (pins == null || pins.size() < 2) return 0;
        Map<String, Pin> byKey = new HashMap<>();
        List<Pin> kept = new ArrayList<>(pins.size());
        int removed = 0;
        for (Pin p : pins) {
            if (p == null) { removed++; continue; }
            Pin old = find(byKey, p);
            if (old == null) {
                kept.add(p);
                index(byKey, p);
            } else {
                absorb(old, p);
                index(byKey, old);
                removed++;
            }
        }
        if (removed > 0) {
            pins.clear();
            pins.addAll(kept);
        }
        return removed;
    }

    /** Fusiona pines nuevos sin duplicar; devuelve cuántos son nuevos. */
    public static int merge(List<Pin> base, List<Pin> nuevos) {
        dedupe(base);
        Map<String, Pin> byKey = new HashMap<>();
        for (Pin p : base) index(byKey, p);
        int added = 0;
        boolean changed = false;
        if (nuevos != null) {
            for (Pin p : nuevos) {
                if (p == null) continue;
                Pin old = find(byKey, p);
                if (old == null) {
                    base.add(p);
                    index(byKey, p);
                    added++;
                    changed = true;
                } else {
                    if (absorb(old, p)) changed = true;
                    index(byKey, old);
                }
            }
        }
        if (changed) sort(base);
        return added;
    }

    private static Pin find(Map<String, Pin> byKey, Pin p) {
        for (String k : PinIdentity.keys(p)) {
            Pin old = byKey.get(k);
            if (old != null) return old;
        }
        return null;
    }

    private static void index(Map<String, Pin> byKey, Pin p) {
        for (String k : PinIdentity.keys(p)) byKey.put(k, p);
    }

    /** Rellena huecos de old con p; true si cambió algo. */
    private static boolean absorb(Pin old, Pin p) {
        boolean changed = false;
        if (PinIdentity.realPinId(old.id).isEmpty()
                && !PinIdentity.realPinId(p.id).isEmpty()) {
            old.id = p.id; changed = true;
        }
        if (p.createdAt > old.createdAt) {
            old.createdAt = p.createdAt; changed = true;
        }
        if (isEmpty(old.fullUrl) && !isEmpty(p.fullUrl)) {
            old.fullUrl = p.fullUrl; changed = true;
        }
        if (isEmpty(old.thumbUrl) && !isEmpty(p.thumbUrl)) {
            old.thumbUrl = p.thumbUrl; changed = true;
        }
        if (isEmpty(old.localUri) && !isEmpty(p.localUri)) {
            old.localUri = p.localUri; changed = true;
        }
        return changed;
    }

    private static boolean isEmpty(String s) {
        return s == null || s.isEmpty();
    }

    /** Fecha descendente, sin fecha al final, desempate estable por clave. */
    public static void sort(List<Pin> pins) {
        Collections.sort(pins, new Comparator<Pin>() {
            @Override public int compare(Pin a, Pin b) {
                if (a.createdAt == 0 && b.createdAt == 0) {
                    return a.key().compareTo(b.key());
                }
                if (a.createdAt == 0) return 1;
                if (b.createdAt == 0) return -1;
                int byDate = Long.compare(b.createdAt, a.createdAt);
                return byDate != 0 ? byDate : a.key().compareTo(b.key());
            }
        });
    }
}
