package es.z.memestickers;

/** Duración MP4/MOV en Java puro: mvhd/mdhd y suma de muestras stts. */
public final class MediaDuration {
    private MediaDuration() {}

    public static long mp4DurationMs(byte[] d) {
        if (d == null || d.length < 16) return 0;
        long[] best = {0};
        scan(d, 0, d.length, 0, best);
        return best[0];
    }

    private static void scan(byte[] d, int start, int end, int depth, long[] best) {
        if (depth > 8) return;
        int p = start;
        while (p + 8 <= end && p + 8 <= d.length) {
            long size = u32(d, p);
            String type = type(d, p + 4);
            int header = 8;
            if (size == 1 && p + 16 <= end) { size = u64(d, p + 8); header = 16; }
            else if (size == 0) size = end - p;
            if (size < header || size > Integer.MAX_VALUE) return;
            int boxEnd = (int) Math.min(end, p + size);
            if (boxEnd <= p + header && !"mdat".equals(type)) return;
            int body = p + header;
            if ("moov".equals(type) || "trak".equals(type) || "mdia".equals(type)
                    || "minf".equals(type) || "stbl".equals(type) || "edts".equals(type)) {
                scan(d, body, boxEnd, depth + 1, best);
            } else if ("mvhd".equals(type) || "mdhd".equals(type)) {
                long ms = headerDuration(d, body, boxEnd);
                if (ms > best[0]) best[0] = ms;
            } else if ("stts".equals(type)) {
                // Se resuelve en una segunda pasada con el timescale mdhd.
                long units = sttsUnits(d, body, boxEnd);
                long scale = siblingMdhdTimescale(d, start, end);
                if (units > 0 && scale > 0) {
                    long ms = Math.round(units * 1000.0 / scale);
                    if (ms > best[0]) best[0] = ms;
                }
            }
            if (size <= 0) return;
            p += (int) size;
        }
    }

    private static long siblingMdhdTimescale(byte[] d, int start, int end) {
        // mdhd vive en mdia, stts en mdia/minf/stbl: busca hacia atrás en
        // todo el archivo el último mdhd anterior a este stts no es trivial
        // sin árbol; se escanea el rango padre buscando mdhd anidado simple.
        return findMdhdTimescale(d, 0, d.length, 0);
    }

    private static long findMdhdTimescale(byte[] d, int start, int end, int depth) {
        if (depth > 8) return 0;
        int p = start;
        long found = 0;
        while (p + 8 <= end && p + 8 <= d.length) {
            long size = u32(d, p); int header = 8;
            if (size == 1 && p + 16 <= end) { size = u64(d, p + 8); header = 16; }
            else if (size == 0) size = end - p;
            if (size < header || size > Integer.MAX_VALUE) break;
            int boxEnd = (int) Math.min(end, p + size);
            String type = type(d, p + 4);
            if ("mdhd".equals(type)) {
                long ts = timescale(d, p + header, boxEnd);
                if (ts > found) found = ts;
            } else if ("moov".equals(type) || "trak".equals(type) || "mdia".equals(type)) {
                long ts = findMdhdTimescale(d, p + header, boxEnd, depth + 1);
                if (ts > found) found = ts;
            }
            p += (int) size;
        }
        return found;
    }

    private static long timescale(byte[] d, int body, int end) {
        if (body + 4 > end) return 0;
        int version = d[body] & 0xFF;
        int off = body + 4 + (version == 1 ? 16 : 8);
        return off + 4 <= end ? u32(d, off) : 0;
    }

    private static long headerDuration(byte[] d, int body, int end) {
        if (body + 4 > end) return 0;
        int version = d[body] & 0xFF;
        int off = body + 4 + (version == 1 ? 16 : 8);
        if (off + 4 > end) return 0;
        long scale = u32(d, off);
        long units;
        if (version == 1) {
            if (off + 12 > end) return 0;
            units = u64(d, off + 4);
        } else {
            if (off + 8 > end) return 0;
            units = u32(d, off + 4);
        }
        if (scale <= 0 || units <= 0 || units == 0xFFFFFFFFL) return 0;
        return Math.round(units * 1000.0 / scale);
    }

    private static long sttsUnits(byte[] d, int body, int end) {
        if (body + 8 > end) return 0;
        long count = u32(d, body + 4);
        long total = 0;
        int p = body + 8;
        for (long i = 0; i < count && p + 8 <= end; i++, p += 8) {
            total += u32(d, p) * u32(d, p + 4);
            if (total < 0) return 0;
        }
        return total;
    }

    private static String type(byte[] d, int p) {
        return new String(d, p, 4, java.nio.charset.StandardCharsets.US_ASCII);
    }
    private static long u32(byte[] d, int p) {
        return ((long) (d[p] & 0xFF) << 24) | ((d[p + 1] & 0xFF) << 16)
                | ((d[p + 2] & 0xFF) << 8) | (d[p + 3] & 0xFF);
    }
    private static long u64(byte[] d, int p) {
        return (u32(d, p) << 32) | u32(d, p + 4);
    }
}
