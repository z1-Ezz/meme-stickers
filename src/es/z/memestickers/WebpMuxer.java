package es.z.memestickers;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Muxer WebP animado en Java puro.
 *
 * Android sabe codificar WebP estático (Bitmap.compress) pero no animado.
 * Cada frame se codifica como WebP estático y aquí se extraen sus chunks
 * de imagen (ALPH si hay transparencia + VP8/VP8L) para envolverlos en
 * chunks ANMF dentro de un contenedor animado VP8X + ANIM, que es el
 * formato que WhatsApp exige para stickers animados. Sin librerías
 * nativas ni dependencias de terceros.
 */
public final class WebpMuxer {

    private WebpMuxer() { }

    /** ¿Tiene este WebP estático chunk ALPH (transparencia)? */
    public static boolean hasAlpha(byte[] webp) {
        return findChunk(webp, "ALPH") != null;
    }

    /**
     * Extrae los chunks de imagen (ALPH + VP8/VP8L) de un WebP estático,
     * listos para ir dentro de un ANMF. Devuelve null si no es válido.
     */
    public static byte[] extractFrameChunks(byte[] webp) {
        if (webp == null || webp.length < 20) return null;
        if (!isFourcc(webp, 0, "RIFF") || !isFourcc(webp, 8, "WEBP")) return null;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        boolean hasImage = false;
        int off = 12;
        while (off + 8 <= webp.length) {
            long size = u32(webp, off + 4);
            if (off + 8 + size > webp.length) return null;
            if (isFourcc(webp, off, "ALPH") || isFourcc(webp, off, "VP8 ")
                    || isFourcc(webp, off, "VP8L")) {
                int total = 8 + (int) size + ((size & 1) == 1 ? 1 : 0);
                out.write(webp, off, Math.min(total, webp.length - off));
                if (!isFourcc(webp, off, "ALPH")) hasImage = true;
            }
            off += 8 + size + (size & 1);
        }
        return hasImage ? out.toByteArray() : null;
    }

    /**
     * Construye el WebP animado: frames a lienzo completo (sin recorte),
     * sin mezcla (cada frame sustituye al anterior) y bucle infinito.
     */
    public static byte[] muxAnimated(List<byte[]> frameChunks, List<Integer> durationsMs,
                                     int width, int height, boolean alpha) {
        if (frameChunks == null || frameChunks.isEmpty()
                || frameChunks.size() != durationsMs.size()) {
            throw new IllegalArgumentException("frames/duraciones no cuadran");
        }
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        writeFourcc(body, "WEBP");

        // VP8X: flags (alpha 0x10, animación 0x02), reservado, lienzo-1.
        ByteArrayOutputStream vp8x = new ByteArrayOutputStream();
        vp8x.write((alpha ? 0x10 : 0) | 0x02);
        vp8x.write(0); vp8x.write(0); vp8x.write(0);
        write24(vp8x, width - 1);
        write24(vp8x, height - 1);
        writeChunk(body, "VP8X", vp8x.toByteArray());

        // ANIM: color de fondo BGRA (transparente) + repeticiones (0 = infinito).
        writeChunk(body, "ANIM", new byte[]{0, 0, 0, 0, 0, 0});

        for (int i = 0; i < frameChunks.size(); i++) {
            ByteArrayOutputStream anmf = new ByteArrayOutputStream();
            write24(anmf, 0);              // x / 2
            write24(anmf, 0);              // y / 2
            write24(anmf, width - 1);
            write24(anmf, height - 1);
            write24(anmf, Math.max(10, durationsMs.get(i)));
            anmf.write(0x01);              // sin mezcla (sustituye), sin disposal
            byte[] chunks = frameChunks.get(i);
            anmf.write(chunks, 0, chunks.length);
            writeChunk(body, "ANMF", anmf.toByteArray());
        }

        byte[] bodyBytes = body.toByteArray();
        ByteArrayOutputStream riff = new ByteArrayOutputStream();
        writeFourcc(riff, "RIFF");
        write32(riff, bodyBytes.length);
        riff.write(bodyBytes, 0, bodyBytes.length);
        return riff.toByteArray();
    }

    /** Lista de fourcc de primer nivel, para tests y diagnóstico. */
    public static List<String> chunkNames(byte[] webp) {
        List<String> out = new ArrayList<>();
        if (webp == null || webp.length < 12) return out;
        int off = 12;
        while (off + 8 <= webp.length) {
            out.add(new String(webp, off, 4, java.nio.charset.StandardCharsets.US_ASCII));
            long size = u32(webp, off + 4);
            off += 8 + size + (size & 1);
        }
        return out;
    }

    private static byte[] findChunk(byte[] webp, String fourcc) {
        if (webp == null || webp.length < 20) return null;
        if (!isFourcc(webp, 0, "RIFF") || !isFourcc(webp, 8, "WEBP")) return null;
        int off = 12;
        while (off + 8 <= webp.length) {
            long size = u32(webp, off + 4);
            if (isFourcc(webp, off, fourcc)) {
                int total = (int) Math.min(8 + size, webp.length - off);
                byte[] chunk = new byte[total];
                System.arraycopy(webp, off, chunk, 0, total);
                return chunk;
            }
            off += 8 + size + (size & 1);
        }
        return null;
    }

    private static boolean isFourcc(byte[] data, int off, String fourcc) {
        if (off + 4 > data.length) return false;
        for (int i = 0; i < 4; i++) {
            if (data[off + i] != (byte) fourcc.charAt(i)) return false;
        }
        return true;
    }

    private static long u32(byte[] data, int off) {
        return (data[off] & 0xFFL) | ((data[off + 1] & 0xFFL) << 8)
                | ((data[off + 2] & 0xFFL) << 16) | ((data[off + 3] & 0xFFL) << 24);
    }

    private static void writeFourcc(ByteArrayOutputStream out, String fourcc) {
        for (int i = 0; i < 4; i++) out.write((byte) fourcc.charAt(i));
    }

    private static void write24(ByteArrayOutputStream out, int v) {
        out.write(v & 0xFF);
        out.write((v >> 8) & 0xFF);
        out.write((v >> 16) & 0xFF);
    }

    private static void write32(ByteArrayOutputStream out, int v) {
        write24(out, v);
        out.write((v >> 24) & 0xFF);
    }

    private static void writeChunk(ByteArrayOutputStream out, String fourcc, byte[] payload) {
        writeFourcc(out, fourcc);
        write32(out, payload.length);
        out.write(payload, 0, payload.length);
        if ((payload.length & 1) == 1) out.write(0);
    }
}
