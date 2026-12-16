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
        return findChunk(webp, I18n.t("ALPH")) != null;
    }

    /**
     * Extrae los chunks de imagen (ALPH + VP8/VP8L) de un WebP estático,
     * listos para ir dentro de un ANMF. Devuelve null si no es válido.
     */
    public static byte[] extractFrameChunks(byte[] webp) {
        if (webp == null || webp.length < 20) return null;
        if (!isFourcc(webp, 0, I18n.t("RIFF")) || !isFourcc(webp, 8, I18n.t("WEBP"))) return null;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        boolean hasImage = false;
        int off = 12;
        while (off + 8 <= webp.length) {
            long size = u32(webp, off + 4);
            if (off + 8 + size > webp.length) return null;
            if (isFourcc(webp, off, I18n.t("ALPH")) || isFourcc(webp, off, I18n.t("VP8 "))
                    || isFourcc(webp, off, I18n.t("VP8L"))) {
                int total = 8 + (int) size + ((size & 1) == 1 ? 1 : 0);
                out.write(webp, off, Math.min(total, webp.length - off));
                if (!isFourcc(webp, off, I18n.t("ALPH"))) hasImage = true;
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
            throw new IllegalArgumentException(I18n.t("frames/duraciones no cuadran"));
        }
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        writeFourcc(body, I18n.t("WEBP"));

        // VP8X: flags (alpha 0x10, animación 0x02), reservado, lienzo-1.
        ByteArrayOutputStream vp8x = new ByteArrayOutputStream();
        vp8x.write((alpha ? 0x10 : 0) | 0x02);
        vp8x.write(0); vp8x.write(0); vp8x.write(0);
        write24(vp8x, width - 1);
        write24(vp8x, height - 1);
        writeChunk(body, I18n.t("VP8X"), vp8x.toByteArray());

        // ANIM: color de fondo BGRA (transparente) + repeticiones (0 = infinito).
        writeChunk(body, I18n.t("ANIM"), new byte[]{0, 0, 0, 0, 0, 0});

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
            writeChunk(body, I18n.t("ANMF"), anmf.toByteArray());
        }

        byte[] bodyBytes = body.toByteArray();
        ByteArrayOutputStream riff = new ByteArrayOutputStream();
        writeFourcc(riff, I18n.t("RIFF"));
        write32(riff, bodyBytes.length);
        riff.write(bodyBytes, 0, bodyBytes.length);
        return riff.toByteArray();
    }

    /** Validación WhatsApp animado: VP8X con flag animación, ANIM,
     * al menos 2 ANMF, lienzo 512x512 y <=500 KB. Nunca estático. */
    public static boolean isAnimatedWebp(byte[] webp){
        if(webp==null||webp.length<30||webp.length>500*1024)return false;
        if(!isFourcc(webp,0,"RIFF")||!isFourcc(webp,8,"WEBP"))return false;
        boolean vp8x=false,anim=false;int frames=0,w=0,h=0,off=12;
        while(off+8<=webp.length){long size=u32(webp,off+4);
            if(off+8+size>webp.length)return false;
            if(isFourcc(webp,off,"VP8X")&&size>=10){vp8x=(webp[off+8]&0x02)!=0;
                w=1+(webp[off+12]&255)+((webp[off+13]&255)<<8)+((webp[off+14]&255)<<16);
                h=1+(webp[off+15]&255)+((webp[off+16]&255)<<8)+((webp[off+17]&255)<<16);}
            if(isFourcc(webp,off,"ANIM"))anim=true;
            if(isFourcc(webp,off,"ANMF"))frames++;
            off+=8+size+(size&1);}
        return vp8x&&anim&&frames>=2&&w==512&&h==512;
    }
    public static int frameCount(byte[] webp){int n=0,off=12;
        if(webp==null)return 0;
        while(off+8<=webp.length){long size=u32(webp,off+4);
            if(off+8+size>webp.length)break;
            if(isFourcc(webp,off,"ANMF"))n++;off+=8+size+(size&1);}return n;}


    private static byte[] findChunk(byte[] webp, String fourcc) {
        if (webp == null || webp.length < 20) return null;
        if (!isFourcc(webp, 0, I18n.t("RIFF")) || !isFourcc(webp, 8, I18n.t("WEBP"))) return null;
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
