package es.z.memestickers;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

/**
 * Registro persistente de stickers ya exportados a WhatsApp.
 *
 * Vive en su propio archivo de preferencias («exportados»), separado
 * de la caché de pines: borrar la caché (a mano o automático) NO
 * borra este historial, y sobrevive a refrescos y cambios de tablero.
 * Empieza a contar desde la v1.3.1; desde la v1.3.2 los exportados
 * anteriores se reconstruyen por huella visual (ExportedReconstructor)
 * y acaban también en este registro.
 */
public class ExportedStore {
    private final SharedPreferences prefs;
    private final Set<String> ids = new HashSet<>();
    private int version = 0;
    /** Sube al marcar: invalida cachés de gris en la rejilla. */
    public synchronized int version() { return version; }

    public ExportedStore(Context ctx) {
        prefs = ctx.getSharedPreferences(I18n.t("exportados"), Context.MODE_PRIVATE);
        Set<String> saved = prefs.getStringSet(I18n.t("ids"), null);
        if (saved != null) ids.addAll(saved);
    }

    public synchronized boolean isExportedPin(Pin pin) {
        return ExportedIds.isExported(ids, ExportedIds.pinKeys(pin));
    }

    public synchronized boolean isExportedGif(GifIndex.Item item) {
        return ExportedIds.isExported(ids, ExportedIds.gifKeys(item));
    }

    /** Copia del registro para filtrar la rejilla (exportadas ocultas). */
    public synchronized Set<String> snapshotIds() {
        return new HashSet<>(ids);
    }

    /** Marca como exportados todos los pines de una carpeta lanzada. */
    /** Devuelve cuántos pines eran nuevos en el registro. */
    public synchronized int markPins(Collection<Pin> pins) {
        int newly = 0;
        for (Pin pin : pins) {
            boolean was = ExportedIds.isExported(ids, ExportedIds.pinKeys(pin));
            for (String key : ExportedIds.pinKeys(pin)) ids.add(key);
            if (!was) newly++;
        }
        if (newly > 0) { version++; save(); }
        return newly;
    }

    /** Marca como exportados todos los GIF de una carpeta lanzada. */
    /** Devuelve cuántos GIF eran nuevos en el registro. */
    public synchronized int markGifs(Collection<GifIndex.Item> items) {
        int newly = 0;
        for (GifIndex.Item item : items) {
            boolean was = ExportedIds.isExported(ids, ExportedIds.gifKeys(item));
            for (String key : ExportedIds.gifKeys(item)) ids.add(key);
            if (!was) newly++;
        }
        if (newly > 0) { version++; save(); }
        return newly;
    }

    private void save() {
        // Copia nueva: SharedPreferences no debe quedarse con el set vivo.
        prefs.edit().putStringSet(I18n.t("ids"), new HashSet<>(ids)).apply();
    }
}
