package es.z.memestickers;

import java.io.IOException;
import java.util.Arrays;

/**
 * Decodificador GIF89a en Java puro (LZW, entrelazado, transparencia y
 * métodos de disposal), con salida en streaming frame a frame ya
 * compuestos sobre el lienzo completo. Sin dependencias: testeable en
 * host y suficiente para los GIF que se pegan como enlace.
 */
public final class GifDecoder {

    public interface FrameSink {
        /** argb se reutiliza entre llamadas: copiar si hay que retenerlo. */
        void onFrame(int[] argb, int width, int height, int delayMs);
    }

    public static final class Info {
        public int width;
        public int height;
        public int frameCount;
        public long durationMs;
    }

    private GifDecoder() { }

    public static boolean isGif(byte[] data) {
        return data != null && data.length > 6
                && data[0] == 'G' && data[1] == 'I' && data[2] == 'F';
    }

    /** Dimensiones, nº de frames y duración sin decodificar píxeles. */
    public static Info probe(byte[] data) throws IOException {
        Reader r = new Reader(data);
        Info info = new Info();
        readHeader(r, info);
        int delayMs = 100;
        while (true) {
            int block = r.u8();
            if (block == 0x3B || block < 0) break;          // fin
            if (block == 0x21) {                            // extensión
                int label = r.u8();
                if (label == 0xF9) {                        // control gráfico
                    int size = r.u8();
                    r.skip(1);                              // packed
                    delayMs = delayToMs(r.u16le());
                    r.skip(size - 3);
                    r.skip(1);                              // terminador
                } else {
                    r.skipSubBlocks();
                }
            } else if (block == 0x2C) {                     // imagen
                r.skip(8);
                int packed = r.u8();
                if ((packed & 0x80) != 0) r.skip(3 * (1 << ((packed & 0x07) + 1)));
                r.skip(1);                                  // tamaño mínimo LZW
                r.skipSubBlocks();
                info.frameCount++;
                info.durationMs += delayMs;
                delayMs = 100;
            } else {
                throw new IOException("Bloque GIF no válido: " + block);
            }
        }
        if (info.frameCount == 0) throw new IOException("GIF sin frames");
        return info;
    }

    /** Decodifica y entrega cada frame compuesto sobre el lienzo. */
    public static void decode(byte[] data, FrameSink sink) throws IOException {
        Reader r = new Reader(data);
        Info info = new Info();
        int[] gct = readHeader(r, info);
        int w = info.width;
        int h = info.height;
        if (w <= 0 || h <= 0 || (long) w * h > 4096L * 4096L) {
            throw new IOException("GIF demasiado grande");
        }
        int[] canvas = new int[w * h];
        int[] previous = null;
        int delayMs = 100;
        int disposal = 0;
        int transIndex = -1;
        while (true) {
            int block = r.u8();
            if (block == 0x3B || block < 0) break;
            if (block == 0x21) {
                int label = r.u8();
                if (label == 0xF9) {
                    int size = r.u8();
                    int packed = r.u8();
                    disposal = (packed >> 2) & 0x07;
                    delayMs = delayToMs(r.u16le());
                    int ti = r.u8();
                    transIndex = (packed & 0x01) != 0 ? ti : -1;
                    r.skip(size - 4);
                    r.skip(1);
                } else {
                    r.skipSubBlocks();
                }
            } else if (block == 0x2C) {
                int left = r.u16le();
                int top = r.u16le();
                int iw = r.u16le();
                int ih = r.u16le();
                int packed = r.u8();
                int[] palette = gct;
                if ((packed & 0x80) != 0) {
                    palette = r.readPalette(1 << ((packed & 0x07) + 1));
                }
                boolean interlaced = (packed & 0x40) != 0;
                if (palette == null) throw new IOException("GIF sin paleta");
                if (disposal == 3) previous = canvas.clone();
                byte[] indices = lzwDecode(r, iw * ih);
                drawFrame(canvas, w, h, indices, iw, ih, left, top,
                        palette, transIndex, interlaced);
                sink.onFrame(canvas, w, h, delayMs);
                if (disposal == 2) {
                    for (int y = top; y < Math.min(top + ih, h); y++) {
                        Arrays.fill(canvas, y * w + left,
                                y * w + Math.min(left + iw, w), 0);
                    }
                } else if (disposal == 3 && previous != null) {
                    System.arraycopy(previous, 0, canvas, 0, canvas.length);
                }
                delayMs = 100;
                disposal = 0;
                transIndex = -1;
            } else {
                throw new IOException("Bloque GIF no válido: " + block);
            }
        }
    }

    private static int delayToMs(int hundredths) {
        // 0/1 centésimas es el clásico «sin delay»: los navegadores usan 100 ms.
        return hundredths <= 1 ? 100 : hundredths * 10;
    }

    private static void drawFrame(int[] canvas, int cw, int ch, byte[] indices,
                                  int iw, int ih, int left, int top,
                                  int[] palette, int transIndex, boolean interlaced) {
        int[] rowOrder = new int[ih];
        if (interlaced) {
            int[] starts = {0, 4, 2, 1};
            int[] steps = {8, 8, 4, 2};
            int row = 0;
            for (int pass = 0; pass < 4; pass++) {
                for (int y = starts[pass]; y < ih && row < ih; y += steps[pass]) {
                    rowOrder[row++] = y;
                }
            }
        } else {
            for (int y = 0; y < ih; y++) rowOrder[y] = y;
        }
        for (int srcY = 0; srcY < ih; srcY++) {
            int y = top + rowOrder[srcY];
            if (y < 0 || y >= ch) continue;
            for (int x = 0; x < iw; x++) {
                int idx = indices[srcY * iw + x] & 0xFF;
                if (idx == transIndex) continue;
                int cx = left + x;
                if (cx < 0 || cx >= cw || idx >= palette.length) continue;
                canvas[y * cw + cx] = 0xFF000000 | palette[idx];
            }
        }
    }

    /** LZW GIF: lee sub-bloques y devuelve iw*ih índices de paleta. */
    private static byte[] lzwDecode(Reader r, int expected) throws IOException {
        int minCodeSize = r.u8();
        if (minCodeSize < 2 || minCodeSize > 8) {
            throw new IOException("Tamaño LZW no válido");
        }
        byte[] compressed = r.readSubBlocks();
        byte[] out = new byte[expected];
        int outPos = 0;
        int clearCode = 1 << minCodeSize;
        int eoiCode = clearCode + 1;
        int[] prefix = new int[4096];
        byte[] suffix = new byte[4096];
        byte[] stack = new byte[4096];
        int codeSize = minCodeSize + 1;
        int nextCode = eoiCode + 1;
        int prevCode = -1;
        int firstChar = 0;
        BitReader bits = new BitReader(compressed);
        while (outPos < expected) {
            int code = bits.read(codeSize);
            if (code < 0) break;
            if (code == clearCode) {
                codeSize = minCodeSize + 1;
                nextCode = eoiCode + 1;
                prevCode = -1;
                continue;
            }
            if (code == eoiCode) break;
            int inCode = code;
            int stackPos = 0;
            if (code >= nextCode) {
                if (prevCode < 0) throw new IOException("LZW corrupto");
                stack[stackPos++] = (byte) firstChar;
                code = prevCode;
            }
            while (code > clearCode) {
                if (stackPos >= stack.length) throw new IOException("LZW corrupto");
                stack[stackPos++] = suffix[code];
                code = prefix[code];
            }
            firstChar = code & 0xFF;
            stack[stackPos++] = (byte) firstChar;
            while (stackPos > 0 && outPos < expected) {
                out[outPos++] = stack[--stackPos];
            }
            if (prevCode >= 0 && nextCode < 4096) {
                prefix[nextCode] = prevCode;
                suffix[nextCode] = (byte) firstChar;
                nextCode++;
                if (nextCode > (1 << codeSize) && codeSize < 12) codeSize++;
            }
            prevCode = inCode;
        }
        return out;
    }

    private static int[] readHeader(Reader r, Info info) throws IOException {
        byte[] sig = r.read(6);
        if (sig[0] != 'G' || sig[1] != 'I' || sig[2] != 'F') {
            throw new IOException("No es un GIF");
        }
        info.width = r.u16le();
        info.height = r.u16le();
        int packed = r.u8();
        r.skip(2); // fondo + aspecto
        if ((packed & 0x80) != 0) {
            return r.readPalette(1 << ((packed & 0x07) + 1));
        }
        return null;
    }

    private static final class BitReader {
        private final byte[] data;
        private int pos;
        private int bitBuffer;
        private int bitCount;

        BitReader(byte[] data) { this.data = data; }

        int read(int bits) {
            while (bitCount < bits) {
                if (pos >= data.length) return -1;
                bitBuffer |= (data[pos++] & 0xFF) << bitCount;
                bitCount += 8;
            }
            int value = bitBuffer & ((1 << bits) - 1);
            bitBuffer >>= bits;
            bitCount -= bits;
            return value;
        }
    }

    private static final class Reader {
        private final byte[] data;
        private int pos;

        Reader(byte[] data) {
            if (data == null) throw new IllegalArgumentException("sin datos");
            this.data = data;
        }

        int u8() throws IOException {
            if (pos >= data.length) return -1;
            return data[pos++] & 0xFF;
        }

        int u16le() throws IOException {
            int lo = u8();
            int hi = u8();
            if (lo < 0 || hi < 0) throw new IOException("GIF truncado");
            return lo | (hi << 8);
        }

        byte[] read(int n) throws IOException {
            if (pos + n > data.length) throw new IOException("GIF truncado");
            byte[] out = Arrays.copyOfRange(data, pos, pos + n);
            pos += n;
            return out;
        }

        void skip(int n) throws IOException {
            if (n < 0 || pos + n > data.length) throw new IOException("GIF truncado");
            pos += n;
        }

        int[] readPalette(int colors) throws IOException {
            int[] palette = new int[colors];
            for (int i = 0; i < colors; i++) {
                int r = u8(), g = u8(), b = u8();
                if (r < 0 || g < 0 || b < 0) throw new IOException("GIF truncado");
                palette[i] = (r << 16) | (g << 8) | b;
            }
            return palette;
        }

        byte[] readSubBlocks() throws IOException {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            while (true) {
                int size = u8();
                if (size <= 0) break;
                out.write(read(size));
            }
            return out.toByteArray();
        }

        void skipSubBlocks() throws IOException {
            while (true) {
                int size = u8();
                if (size <= 0) break;
                skip(size);
            }
        }
    }
}
