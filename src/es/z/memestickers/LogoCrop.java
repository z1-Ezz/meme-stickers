package es.z.memestickers;

/**
 * Recorte inteligente para el acceso directo con logo personalizado.
 * Lógica pura (probable en host): encuentra el punto focal del
 * sticker —centro de masa de lo no transparente, ponderado por
 * saturación y contraste local— y calcula el cuadrado de recorte
 * centrado en él, para que el sujeto se vea entero en el círculo.
 */
public final class LogoCrop {

    private LogoCrop() { }

    /**
     * Punto focal normalizado (0..1, 0..1) de una imagen ARGB.
     * Lo transparente no cuenta; lo saturado y con detalle pesa más
     * que fondos planos. Sin contenido visible devuelve el centro.
     */
    public static float[] focalPoint(int[] argb, int w, int h) {
        if (argb == null || w <= 0 || h <= 0 || argb.length < w * h) {
            return new float[]{0.5f, 0.5f};
        }
        double sum = 0, sx = 0, sy = 0;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int p = argb[y * w + x];
                int a = (p >>> 24) & 0xFF;
                if (a < 24) continue;
                int r = (p >> 16) & 0xFF;
                int g = (p >> 8) & 0xFF;
                int b = p & 0xFF;
                int max = Math.max(r, Math.max(g, b));
                int min = Math.min(r, Math.min(g, b));
                double saturation = max == 0 ? 0 : (max - min) / (double) max;
                // Contraste con el vecino derecho: detalle = sujeto.
                double contrast = 0;
                if (x + 1 < w) {
                    int q = argb[y * w + x + 1];
                    if (((q >>> 24) & 0xFF) >= 24) {
                        contrast = (Math.abs(r - ((q >> 16) & 0xFF))
                                + Math.abs(g - ((q >> 8) & 0xFF))
                                + Math.abs(b - (q & 0xFF))) / 765.0;
                    }
                }
                // Peso base por opacidad + extra por color y detalle.
                // El blanco/negro puros de fondo pesan poco.
                double lum = (0.299 * r + 0.587 * g + 0.114 * b) / 255.0;
                double midTone = 1.0 - Math.abs(lum - 0.5) * 1.2;
                double weight = (a / 255.0)
                        * (0.25 + saturation * 1.6 + contrast * 2.2
                                + Math.max(0, midTone) * 0.35);
                // Suave preferencia por el centro para no irse a bordes.
                double dx = (x + 0.5) / w - 0.5;
                double dy = (y + 0.5) / h - 0.5;
                weight *= 1.0 - Math.min(0.45, (dx * dx + dy * dy) * 0.9);
                sum += weight;
                sx += weight * (x + 0.5) / w;
                sy += weight * (y + 0.5) / h;
            }
        }
        if (sum <= 0) return new float[]{0.5f, 0.5f};
        return new float[]{(float) (sx / sum), (float) (sy / sum)};
    }

    /**
     * Cuadrado de recorte {left, top, side} centrado en el focal,
     * dentro de la imagen. Si el contenido no transparente ocupa
     * menos que el lado corto, se ajusta a su caja con margen para
     * que el sticker se vea grande y entero.
     */
    public static int[] squareCrop(int[] argb, int w, int h) {
        int side = Math.min(w, h);
        if (argb == null || argb.length < w * h || side <= 0) {
            return new int[]{0, 0, Math.max(0, side)};
        }
        // Caja del contenido visible.
        int minX = w, minY = h, maxX = -1, maxY = -1;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (((argb[y * w + x] >>> 24) & 0xFF) >= 24) {
                    if (x < minX) minX = x;
                    if (x > maxX) maxX = x;
                    if (y < minY) minY = y;
                    if (y > maxY) maxY = y;
                }
            }
        }
        float[] focal = focalPoint(argb, w, h);
        if (maxX >= 0) {
            int boxW = maxX - minX + 1;
            int boxH = maxY - minY + 1;
            int boxSide = Math.max(boxW, boxH);
            // Sticker con aire transparente: recorte a su caja +8%.
            if (boxSide < side * 0.92) {
                side = Math.min(side, (int) Math.ceil(boxSide * 1.08));
                float cx = (minX + maxX + 1) / (2f * w);
                float cy = (minY + maxY + 1) / (2f * h);
                // Mezcla caja y focal: manda la caja, afina el focal.
                focal[0] = cx * 0.7f + focal[0] * 0.3f;
                focal[1] = cy * 0.7f + focal[1] * 0.3f;
            }
        }
        int left = Math.round(focal[0] * w - side / 2f);
        int top = Math.round(focal[1] * h - side / 2f);
        left = Math.max(0, Math.min(w - side, left));
        top = Math.max(0, Math.min(h - side, top));
        return new int[]{left, top, side};
    }
}
