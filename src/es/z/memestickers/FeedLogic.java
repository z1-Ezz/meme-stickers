package es.z.memestickers;

import java.util.ArrayList;
import java.util.List;

/** Origen del feed v1.9.0: Tablero / Importados / Todo mezclado. */
public final class FeedLogic {
    public static final int SOURCE_BOARD = 0;
    public static final int SOURCE_IMPORTED = 1;
    public static final int SOURCE_ALL = 2;

    private FeedLogic() { }

    public static int normalizeSource(int source) {
        return source == SOURCE_BOARD || source == SOURCE_IMPORTED
                ? source : SOURCE_ALL;
    }
    public static boolean includesBoard(int source) {
        return normalizeSource(source) != SOURCE_IMPORTED;
    }
    public static boolean includesImported(int source) {
        return normalizeSource(source) != SOURCE_BOARD;
    }
    /**
     * Carpeta mixta (v1.9.4): sin bloqueo por tipo. Se puede mezclar
     * pins y GIF; solo manda el total (máx. 30). WhatsApp separa los
     * paquetes al exportar, no la selección (ver MixedPackLogic).
     */
    public static boolean canSelect(boolean gif, int selectedPins, int selectedGifs) {
        return MixedPackLogic.canSelect(gif, selectedPins, selectedGifs);
    }
    /** Fusión lineal por fecha descendente; sin fecha al final. */
    public static List<Object> merge(List<Pin> pins, List<GifIndex.Item> gifs) {
        List<Object> out = new ArrayList<>(
                (pins == null ? 0 : pins.size()) + (gifs == null ? 0 : gifs.size()));
        int i = 0, j = 0;
        int pn = pins == null ? 0 : pins.size();
        int gn = gifs == null ? 0 : gifs.size();
        while (i < pn && j < gn) {
            long pc = pins.get(i).createdAt, gc = gifs.get(j).createdAt;
            if (gc == 0 || (pc != 0 && pc >= gc)) out.add(pins.get(i++));
            else out.add(gifs.get(j++));
        }
        while (i < pn) out.add(pins.get(i++));
        while (j < gn) out.add(gifs.get(j++));
        return out;
    }
}
