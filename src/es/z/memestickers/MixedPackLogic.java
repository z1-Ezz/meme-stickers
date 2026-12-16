package es.z.memestickers;

/**
 * Carpeta mixta (v1.9.4): la selección mezcla stickers estáticos y GIF
 * sin bloqueo; el contador es el total (máx. 30). WhatsApp sigue sin
 * mezclar tipos dentro de un paquete y exige 3..30 por paquete, así
 * que la exportación se planifica aquí, en lógica pura testeable:
 *
 * <ul>
 *   <li>Un solo tipo (&ge;3): un paquete, como siempre.</li>
 *   <li>Ambos tipos &ge;3: dos paquetes con el mismo nombre, primero
 *       el estático y después el animado (cola secuencial).</li>
 *   <li>Un tipo 1..2: nunca se convierte un GIF a foto fija. Su
 *       paquete se completa repitiendo cíclicamente ese mismo tipo
 *       hasta el mínimo 3 de WhatsApp, conservando el movimiento.</li>
 * </ul>
 */
public final class MixedPackLogic {
    public static final int MIN_PACK = 3;
    public static final int MAX_PACK = 30;

    // Tipos de plan ya resuelto (sin elección pendiente).
    public static final int KIND_INVALID = 0;
    public static final int KIND_STATIC_ONLY = 1;
    public static final int KIND_ANIMATED_ONLY = 2;
    /** Dos paquetes mismo nombre: estático primero, animado después. */
    public static final int KIND_TWO_PACKS = 3;
    /** Un paquete estático: pins + GIF convertidos a póster. */
    public static final int KIND_STATIC_WITH_POSTERS = 4;
    /** Estático (pins + algún póster) y animado con el resto de GIF. */
    public static final int KIND_TWO_PACKS_WITH_POSTERS = 5;
    /** Solo el tipo válido; el otro queda seleccionado. */
    public static final int KIND_VALID_ONLY = 6;
    /** Elección pendiente: un tipo 1..2 y el otro &ge;3. */
    public static final int KIND_NEEDS_CHOICE = 7;
    public static final int KIND_CANCELLED = 8;

    // Elecciones del diálogo cuando un tipo no llega a 3.
    public static final int CHOICE_CONVERT_POSTERS = 0;
    public static final int CHOICE_VALID_ONLY = 1;
    public static final int CHOICE_CANCEL = 2;

    private MixedPackLogic() { }

    /**
     * Sin bloqueo por tipo: se puede seleccionar pin o GIF siempre que
     * el total (pins + GIF) no haya llegado a 30.
     */
    public static boolean canSelect(boolean gif, int selectedPins, int selectedGifs) {
        return selectedPins + selectedGifs < MAX_PACK;
    }

    /** Plan de exportación para una selección; ver constantes KIND_*. */
    public static final class Plan {
        public final int kind;
        public final int pins;
        public final int gifs;
        /** Pins que entran en el paquete estático. */
        public final int staticPins;
        /** Siempre 0 desde v1.9.5: un GIF nunca pasa a foto fija. */
        public final int posterGifs;
        public final int repeatPins;
        public final int repeatGifs;
        /** GIF que entran animados en el paquete animado. */
        public final int animatedGifs;
        /** Pins que quedan seleccionados sin exportar. */
        public final int leftoverPins;
        /** GIF que quedan seleccionados sin exportar. */
        public final int leftoverGifs;

        Plan(int kind, int pins, int gifs, int staticPins, int posterGifs,
             int animatedGifs, int leftoverPins, int leftoverGifs) {
            this(kind,pins,gifs,staticPins,posterGifs,animatedGifs,leftoverPins,leftoverGifs,
                    pins>0&&pins<MIN_PACK?MIN_PACK-pins:0,
                    gifs>0&&gifs<MIN_PACK?MIN_PACK-gifs:0);
        }
        Plan(int kind, int pins, int gifs, int staticPins, int posterGifs,
             int animatedGifs, int leftoverPins, int leftoverGifs,
             int repeatPins, int repeatGifs) {
            this.kind = kind;
            this.pins = pins;
            this.gifs = gifs;
            this.staticPins = staticPins;
            this.posterGifs = posterGifs;
            this.animatedGifs = animatedGifs;
            this.leftoverPins = leftoverPins;
            this.leftoverGifs = leftoverGifs;
            this.repeatPins = repeatPins;
            this.repeatGifs = repeatGifs;
        }

        public int total() { return pins + gifs; }
        public boolean needsChoice() { return kind == KIND_NEEDS_CHOICE; }
        public boolean isMixed() { return pins > 0 && gifs > 0; }
        /** Stickers del paquete estático (0 si no hay paquete estático). */
        public int staticPackSize() { return staticPins + posterGifs + (staticPins>0?repeatPins:0); }
        public int animatedPackSize() { return animatedGifs + (animatedGifs>0?repeatGifs:0); }
        public int packCount() {
            return (staticPackSize() > 0 ? 1 : 0) + (animatedGifs > 0 ? 1 : 0);
        }
        /** El tipo que no llega a 3 es el animado (solo con elección). */
        public boolean smallIsAnimated() { return gifs > 0 && gifs < MIN_PACK; }
    }

    /** Plan sin resolver la elección: KIND_NEEDS_CHOICE si toca preguntar. */
    public static Plan plan(int pins, int gifs) {
        if (pins < 0 || gifs < 0 || pins + gifs < MIN_PACK
                || pins + gifs > MAX_PACK) {
            return new Plan(KIND_INVALID, Math.max(0, pins), Math.max(0, gifs),
                    0, 0, 0, Math.max(0, pins), Math.max(0, gifs));
        }
        if (gifs == 0) {
            return new Plan(KIND_STATIC_ONLY, pins, 0, pins, 0, 0, 0, 0);
        }
        if (pins == 0) {
            return new Plan(KIND_ANIMATED_ONLY, 0, gifs, 0, 0, gifs, 0, 0);
        }
        return new Plan(KIND_TWO_PACKS, pins, gifs, pins, 0, gifs, 0, 0);
    }

    /**
     * Resuelve la elección del diálogo. Si el plan no necesitaba
     * elección se devuelve tal cual (salvo cancelar, que cancela).
     */
    public static Plan resolve(Plan plan, int choice) {
        if (plan == null) return plan(0, 0);
        if (choice == CHOICE_CANCEL) {
            return new Plan(KIND_CANCELLED, plan.pins, plan.gifs,
                    0, 0, 0, plan.pins, plan.gifs);
        }
        if (!plan.needsChoice()) return plan;
        int pins = plan.pins, gifs = plan.gifs;
        if (choice == CHOICE_VALID_ONLY) {
            return pins >= MIN_PACK
                    ? new Plan(KIND_VALID_ONLY, pins, gifs, pins, 0, 0, 0, gifs)
                    : new Plan(KIND_VALID_ONLY, pins, gifs, 0, 0, gifs, pins, 0);
        }
        return plan(pins,gifs);
    }

    /**
     * Cola secuencial de WhatsApp: tras confirmar (RESULT_OK) un
     * paquete se lanza el siguiente; si se cancela/rechaza, se
     * pregunta antes de lanzar el que queda. Devuelve el índice del
     * siguiente paquete a lanzar, o -1 si no queda ninguno.
     */
    public static int nextAfterResult(int launchedIndex, int packCount,
                                      boolean resultOk) {
        if (!resultOk) return -1;
        int next = launchedIndex + 1;
        return next < packCount ? next : -1;
    }
}
