package es.z.memestickers;

/**
 * Muestreo y conversión de color de vídeo en Java puro (testeable en host).
 *
 * Los GIF de X son MP4 H.264 con B-frames, edit-list y DTS inicial negativo:
 * pedir fotogramas sueltos por tiempo (seek) puede devolver null en Android,
 * así que la vía robusta es decodificar en orden de presentación y quedarse
 * con el fotograma más cercano a cada instante de muestreo. Esta clase
 * decide qué fotogramas se quedan y convierte YUV a ARGB.
 */
public final class VideoSampling {

    private VideoSampling() { }

    /** Paso de muestreo en ms para unos fps dados (mínimo 40 ms). */
    public static long stepMs(int fps) {
        return Math.max(40, Math.round(1000.0 / Math.max(1, fps)));
    }

    /**
     * PTS normalizado a ms desde el primer fotograma presentado. X puede
     * entregar el primer PTS desplazado por la edit-list/composición
     * (p. ej. 130 ms) o incluso negativo; el sticker empieza en 0.
     */
    public static long normalizedPtsMs(long ptsUs, long firstPtsUs) {
        return Math.max(0, Math.round((ptsUs - firstPtsUs) / 1000.0));
    }

    /** Nº de muestras que caben en capMs con ese paso. */
    public static int sampleCount(long capMs, long stepMs) {
        if (capMs <= 0 || stepMs <= 0) return 0;
        return (int) Math.ceil(capMs / (double) stepMs);
    }

    /**
     * Estado de muestreo secuencial: se emite el primer fotograma que cae
     * a media muestra o más allá del instante buscado (el más cercano),
     * y se saltan los instantes ya pasados si el vídeo va a menos fps.
     */
    public static final class Sampler {
        private final long stepMs;
        private final long capMs;
        private long nextSampleMs = 0;
        private int emitted = 0;

        public Sampler(int fps, long capMs) {
            this.stepMs = VideoSampling.stepMs(fps);
            this.capMs = capMs;
        }

        public long stepMs() { return stepMs; }
        public int emitted() { return emitted; }
        public boolean done() { return nextSampleMs >= capMs; }

        /**
         * ¿Toca emitir este fotograma (pts ya normalizado)? Si sí,
         * devuelve su duración en ms; si no, -1.
         */
        public int accept(long ptsMs) {
            if (done() || ptsMs >= capMs + stepMs / 2) return -1;
            if (ptsMs + stepMs / 2 < nextSampleMs) return -1;
            long sample = nextSampleMs;
            // Avanza al siguiente instante estrictamente posterior al
            // centro de este fotograma, saltando huecos sin duplicar.
            long after = ptsMs + stepMs / 2;
            nextSampleMs = Math.max(sample + stepMs,
                    (after / stepMs + 1) * stepMs);
            emitted++;
            long next = Math.min(sample + stepMs, capMs);
            return (int) Math.max(20, next - sample);
        }
    }

    /** Dimensiones destino encajadas en box×box conservando aspecto. */
    public static int[] fitDimensions(int srcW, int srcH, int box, int rotation) {
        int w = Math.max(1, srcW);
        int h = Math.max(1, srcH);
        if (rotation == 90 || rotation == 270) {
            int t = w; w = h; h = t;
        }
        double scale = Math.min(box / (double) w, box / (double) h);
        if (scale > 1) scale = 1;
        return new int[]{Math.max(1, (int) Math.round(w * scale)),
                Math.max(1, (int) Math.round(h * scale))};
    }

    /**
     * Coordenada origen (empaquetada x<<16|y) para un píxel destino ya
     * rotado. rotation es la rotación de visualización del vídeo.
     */
    public static int mapDstToSrc(int dx, int dy, int dstW, int dstH,
                                  int srcW, int srcH, int rotation) {
        // Primero deshace el escalado en el espacio ya rotado…
        int rotW = (rotation == 90 || rotation == 270) ? srcH : srcW;
        int rotH = (rotation == 90 || rotation == 270) ? srcW : srcH;
        int rx = Math.min(rotW - 1, (int) ((dx + 0.5) * rotW / dstW));
        int ry = Math.min(rotH - 1, (int) ((dy + 0.5) * rotH / dstH));
        int sx, sy;
        switch (rotation) {
            case 90:  sx = ry;             sy = srcH - 1 - rx; break;
            case 180: sx = srcW - 1 - rx;  sy = srcH - 1 - ry; break;
            case 270: sx = srcW - 1 - ry;  sy = rx;            break;
            default:  sx = rx;             sy = ry;            break;
        }
        sx = Math.max(0, Math.min(srcW - 1, sx));
        sy = Math.max(0, Math.min(srcH - 1, sy));
        return (sx << 16) | sy;
    }

    /**
     * YUV (8 bits) a ARGB. standard: 1=BT709, 2/4=BT601, 6=BT2020
     * (valores de MediaFormat); range: 1=completo, 2=limitado.
     * Sin datos, BT601 limitado, lo habitual en MP4 de X.
     */
    public static int yuvToArgb(int y, int u, int v, int standard, int range) {
        double kr, kb;
        if (standard == 1) { kr = 0.2126; kb = 0.0722; }        // BT709
        else if (standard == 6) { kr = 0.2627; kb = 0.0593; }   // BT2020
        else { kr = 0.299; kb = 0.114; }                        // BT601
        double yy, uu, vv;
        if (range == 1) {
            yy = y;
            uu = u - 128;
            vv = v - 128;
        } else {
            yy = (y - 16) * 255.0 / 219.0;
            uu = (u - 128) * 255.0 / 224.0;
            vv = (v - 128) * 255.0 / 224.0;
        }
        double kg = 1 - kr - kb;
        double r = yy + vv * 2 * (1 - kr);
        double b = yy + uu * 2 * (1 - kb);
        double g = yy - uu * 2 * kb * (1 - kb) / kg
                - vv * 2 * kr * (1 - kr) / kg;
        return 0xFF000000 | (clamp255(r) << 16) | (clamp255(g) << 8) | clamp255(b);
    }

    private static int clamp255(double v) {
        int i = (int) Math.round(v);
        return i < 0 ? 0 : Math.min(255, i);
    }
}
