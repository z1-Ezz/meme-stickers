package es.z.memestickers;

/**
 * Huella visual perceptual para reconstruir exportados anteriores.
 *
 * Lógica pura (sin Android): recibe píxeles ARGB y produce una huella
 * robusta a escala, recompresión y márgenes transparentes (los stickers
 * de una carpeta van encajados en un lienzo 512×512 transparente).
 *
 * La huella combina:
 *  - dHash 64 bits (gradientes horizontales de luminancia),
 *  - pHash 64 bits (DCT de baja frecuencia),
 *  - relación de aspecto del contenido (sin márgenes transparentes),
 *  - color medio por cuadrantes (distingue memes parecidos en gris).
 *
 * El umbral de coincidencia es conservador a propósito: preferimos no
 * marcar un exportado anterior que marcar uno que no lo era.
 */
public final class VisualHash {

    private VisualHash() { }

    /** Umbrales conservadores de coincidencia. */
    public static final int MAX_DHASH_DIST = 6;
    public static final int MAX_PHASH_DIST = 8;
    public static final int MAX_QUADRANT_DIFF = 20; // MAE 0..255 por canal
    public static final double MAX_ASPECT_LOG_DIFF = 0.08; // ~8 %

    public static final class Fingerprint {
        public long dHash;
        public long pHash;
        /** Ancho/alto del contenido ×1000. */
        public int aspectPermille;
        /** RGB medio de los 4 cuadrantes (12 valores 0..255). */
        public final int[] quadrants = new int[12];

        public String encode() {
            StringBuilder sb = new StringBuilder();
            sb.append(Long.toHexString(dHash)).append('.');
            sb.append(Long.toHexString(pHash)).append('.');
            sb.append(aspectPermille).append('.');
            for (int q : quadrants) {
                String h = Integer.toHexString(q & 0xFF);
                if (h.length() < 2) h = I18n.t("0") + h;
                sb.append(h);
            }
            return sb.toString();
        }

        public static Fingerprint decode(String s) {
            try {
                if (s == null) return null;
                String[] parts = s.split(I18n.t("\\."));
                if (parts.length != 4 || parts[3].length() != 24) return null;
                Fingerprint f = new Fingerprint();
                f.dHash = Long.parseUnsignedLong(parts[0], 16);
                f.pHash = Long.parseUnsignedLong(parts[1], 16);
                f.aspectPermille = Integer.parseInt(parts[2]);
                for (int i = 0; i < 12; i++) {
                    f.quadrants[i] = Integer.parseInt(
                            parts[3].substring(i * 2, i * 2 + 2), 16);
                }
                return f;
            } catch (Exception e) {
                return null;
            }
        }
    }

    /**
     * Huella de una imagen ARGB, o null si no hay contenido visible
     * (todo transparente o demasiado pequeña).
     */
    public static Fingerprint of(int[] argb, int width, int height) {
        if (argb == null || width < 8 || height < 8
                || argb.length < width * height) return null;

        // Caja del contenido visible: fuera márgenes transparentes.
        int minX = width, minY = height, maxX = -1, maxY = -1;
        for (int y = 0; y < height; y++) {
            int row = y * width;
            for (int x = 0; x < width; x++) {
                int a = (argb[row + x] >>> 24) & 0xFF;
                if (a > 16) {
                    if (x < minX) minX = x;
                    if (x > maxX) maxX = x;
                    if (y < minY) minY = y;
                    if (y > maxY) maxY = y;
                }
            }
        }
        if (maxX < 0) return null;
        int cw = maxX - minX + 1;
        int ch = maxY - minY + 1;
        if (cw < 8 || ch < 8) return null;

        Fingerprint f = new Fingerprint();
        f.aspectPermille = (int) Math.round(1000.0 * cw / ch);

        // Luminancia compuesta sobre blanco (el transparente del sticker
        // equivale al fondo claro de la miniatura) a 32×32 para pHash,
        // y a 9×8 para dHash, con promedio por área.
        double[][] gray32 = resizeGray(argb, width, minX, minY, cw, ch, 32, 32);
        double[][] grayD = resizeGray(argb, width, minX, minY, cw, ch, 9, 8);

        long d = 0;
        int bit = 0;
        for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 8; x++) {
                // Zona muerta: en zonas planas el ruido de recompresión
                // voltearía el bit; solo cuentan gradientes claros.
                if (grayD[y][x] - grayD[y][x + 1] > 3.0) d |= (1L << bit);
                bit++;
            }
        }
        f.dHash = d;
        f.pHash = pHash(gray32);

        // Color medio por cuadrantes del contenido.
        long[][] sums = new long[4][3];
        long[] counts = new long[4];
        for (int y = minY; y <= maxY; y++) {
            int qy = (y - minY) * 2 / ch;
            if (qy > 1) qy = 1;
            int row = y * width;
            for (int x = minX; x <= maxX; x++) {
                int qx = (x - minX) * 2 / cw;
                if (qx > 1) qx = 1;
                int q = qy * 2 + qx;
                int px = argb[row + x];
                int a = (px >>> 24) & 0xFF;
                // Componer sobre blanco según alfa.
                sums[q][0] += composite((px >> 16) & 0xFF, a);
                sums[q][1] += composite((px >> 8) & 0xFF, a);
                sums[q][2] += composite(px & 0xFF, a);
                counts[q]++;
            }
        }
        for (int q = 0; q < 4; q++) {
            for (int c = 0; c < 3; c++) {
                f.quadrants[q * 3 + c] = counts[q] == 0 ? 255
                        : (int) Math.round((double) sums[q][c] / counts[q]);
            }
        }
        return f;
    }

    private static int composite(int channel, int alpha) {
        return (channel * alpha + 255 * (255 - alpha)) / 255;
    }

    /** Redimensiona la caja de contenido a luminancia outW×outH (promedio). */
    private static double[][] resizeGray(int[] argb, int width,
                                         int minX, int minY, int cw, int ch,
                                         int outW, int outH) {
        double[][] out = new double[outH][outW];
        for (int oy = 0; oy < outH; oy++) {
            int y0 = minY + oy * ch / outH;
            int y1 = minY + Math.max(oy * ch / outH + 1, (oy + 1) * ch / outH);
            if (y1 > minY + ch) y1 = minY + ch;
            for (int ox = 0; ox < outW; ox++) {
                int x0 = minX + ox * cw / outW;
                int x1 = minX + Math.max(ox * cw / outW + 1, (ox + 1) * cw / outW);
                if (x1 > minX + cw) x1 = minX + cw;
                double sum = 0;
                int n = 0;
                for (int y = y0; y < y1; y++) {
                    int row = y * width;
                    for (int x = x0; x < x1; x++) {
                        int px = argb[row + x];
                        int a = (px >>> 24) & 0xFF;
                        int r = composite((px >> 16) & 0xFF, a);
                        int g = composite((px >> 8) & 0xFF, a);
                        int b = composite(px & 0xFF, a);
                        sum += 0.299 * r + 0.587 * g + 0.114 * b;
                        n++;
                    }
                }
                out[oy][ox] = n == 0 ? 255 : sum / n;
            }
        }
        return out;
    }

    /** pHash clásico: DCT-II 32×32, bloque 8×8 de baja frecuencia. */
    private static long pHash(double[][] input) {
        // Suavizado previo: estabiliza la huella frente a cambios de
        // escala (miniatura 236 frente a sticker 480) y recompresión.
        double[][] gray = blur(blur(input));
        int n = 32;
        double[][] dct = new double[8][8];
        for (int v = 0; v < 8; v++) {
            for (int u = 0; u < 8; u++) {
                double sum = 0;
                for (int y = 0; y < n; y++) {
                    double cy = Math.cos((2 * y + 1) * v * Math.PI / (2.0 * n));
                    for (int x = 0; x < n; x++) {
                        double cx = Math.cos((2 * x + 1) * u * Math.PI / (2.0 * n));
                        sum += gray[y][x] * cx * cy;
                    }
                }
                dct[v][u] = sum;
            }
        }
        // Mediana sin el término DC (brillo medio).
        double[] vals = new double[63];
        int i = 0;
        for (int v = 0; v < 8; v++) {
            for (int u = 0; u < 8; u++) {
                if (v == 0 && u == 0) continue;
                vals[i++] = dct[v][u];
            }
        }
        java.util.Arrays.sort(vals);
        double median = vals[vals.length / 2];
        long hash = 0;
        int bit = 0;
        for (int v = 0; v < 8; v++) {
            for (int u = 0; u < 8; u++) {
                if (dct[v][u] > median) hash |= (1L << bit);
                bit++;
            }
        }
        return hash;
    }

    private static double[][] blur(double[][] in) {
        int h = in.length;
        int w = in[0].length;
        double[][] out = new double[h][w];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                double sum = 0;
                int n = 0;
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        int yy = y + dy;
                        int xx = x + dx;
                        if (yy < 0 || yy >= h || xx < 0 || xx >= w) continue;
                        sum += in[yy][xx];
                        n++;
                    }
                }
                out[y][x] = sum / n;
            }
        }
        return out;
    }

    public static int hamming(long a, long b) {
        return Long.bitCount(a ^ b);
    }

    /** Diferencia media absoluta de color por cuadrantes (0..255). */
    public static int quadrantDiff(Fingerprint a, Fingerprint b) {
        int sum = 0;
        for (int i = 0; i < 12; i++) {
            sum += Math.abs(a.quadrants[i] - b.quadrants[i]);
        }
        return sum / 12;
    }

    /** Diferencia logarítmica de aspecto (0 = misma proporción). */
    public static double aspectLogDiff(Fingerprint a, Fingerprint b) {
        if (a.aspectPermille <= 0 || b.aspectPermille <= 0) return 99;
        return Math.abs(Math.log((double) a.aspectPermille / b.aspectPermille));
    }

    /**
     * ¿Son la misma imagen con umbral conservador? Exige que coincidan
     * a la vez aspecto, dHash, pHash y color por cuadrantes.
     */
    public static boolean matches(Fingerprint a, Fingerprint b) {
        if (a == null || b == null) return false;
        return aspectLogDiff(a, b) <= MAX_ASPECT_LOG_DIFF
                && hamming(a.dHash, b.dHash) <= MAX_DHASH_DIST
                && hamming(a.pHash, b.pHash) <= MAX_PHASH_DIST
                && quadrantDiff(a, b) <= MAX_QUADRANT_DIFF;
    }

    /** Puntuación de distancia para elegir la mejor coincidencia (menor mejor). */
    public static int score(Fingerprint a, Fingerprint b) {
        return hamming(a.dHash, b.dHash) * 2
                + hamming(a.pHash, b.pHash) * 2
                + quadrantDiff(a, b);
    }
}
