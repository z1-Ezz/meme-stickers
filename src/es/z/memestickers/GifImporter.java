package es.z.memestickers;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMetadataRetriever;
import android.media.MediaMuxer;
import java.nio.ByteBuffer;
import android.os.Build;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Importación del modo GIF: resuelve el enlace (directo .gif/.mp4/.webm
 * o estado de Twitter/X sin cuenta ni claves), descarga el media y lo
 * convierte una sola vez a sticker animado de WhatsApp (WebP animado
 * 512×512, ≤500 KB, ≤10 s) que queda guardado en la biblioteca local.
 *
 * Codificación: cada frame se codifica como WebP estático con
 * Bitmap.compress y WebpMuxer los envuelve en ANMF. Sin librerías
 * nativas. Escalera adaptativa de fps/calidad/tamaño hasta cumplir el
 * límite de WhatsApp.
 */
public class GifImporter {

    public interface Progress {
        void onProgress(String message);
    }

    /** Error con mensaje listo para enseñar en español. */
    public static class ImportException extends Exception {
        public String diagnostic;
        public ImportException(String message) { super(message); }
        public ImportException(String message, String diagnostic) {
            super(message); this.diagnostic = diagnostic;
        }
    }

    public static class Result {
        public GifIndex.Item item;
        public boolean trimmedTo10s;
        public boolean alreadyExisted;
    }

    private static final int MAX_DOWNLOAD_BYTES = 40 * 1024 * 1024;
    private static final int MAX_STICKER_BYTES = 500_000;
    private static final long MAX_DURATION_MS = 10_000;
    private static final String USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/131.0 Mobile Safari/537.36";

    private final Context ctx;
    private final GifLibrary library;

    public GifImporter(Context ctx, GifLibrary library) {
        this.ctx = ctx;
        this.library = library;
    }

    /** Importa desde texto pegado/compartido. Llamar fuera del hilo UI. */
    public Result importFromText(String text, Progress progress) throws ImportException {
        String url = LinkParser.extractFirstUrl(text);
        if (url == null) {
            throw new ImportException(
                    I18n.t("No he encontrado ningún enlace. Pega un enlace de Twitter/X, ")
                            + I18n.t("un .gif o un .mp4."));
        }
        GifIndex.Item existing = library.findBySource(url);
        if (existing != null) {
            Result result = new Result();
            result.item = existing;
            result.alreadyExisted = true;
            return result;
        }
        String mediaUrl = url;
        long durationHintMs = 0;
        if (LinkParser.directKind(url) == LinkParser.KIND_X_STATUS) {
            if (progress != null) progress.onProgress(I18n.t("Resolviendo el enlace de X…"));
            LinkParser.Variant resolved = resolveX(LinkParser.statusId(url));
            mediaUrl = resolved.url;
            durationHintMs = resolved.durationMs;
        }
        if (progress != null) progress.onProgress(I18n.t("Descargando el GIF…"));
        byte[] data = download(mediaUrl);
        int kind = LinkParser.sniffKind(data);
        if (kind == LinkParser.KIND_UNKNOWN) {
            // Quizá una página con og:video o un acortador que aterriza en HTML.
            String nested = scrapePageForVideo(data);
            if (nested != null) {
                data = download(LinkParser.normalizeUrl(nested));
                kind = LinkParser.sniffKind(data);
            }
        }
        if (kind == LinkParser.KIND_UNKNOWN) {
            throw new ImportException(
                    I18n.t("Ese enlace no apunta a un GIF ni a un vídeo que pueda convertir. ")
                            + I18n.t("Prueba con un post de X con GIF/vídeo o un enlace directo .gif/.mp4."));
        }
        if (progress != null) progress.onProgress(I18n.t("Convirtiendo a sticker animado…"));
        return convertAndStore(url, data, kind, durationHintMs);
    }

    /**
     * Importa un GIF/vídeo ya leído en memoria (carpeta local SAF).
     * Deduplica por la clave de origen; llamar fuera del hilo UI.
     */
    public Result importFromBytes(String sourceKey, byte[] data, int kindHint,
                                  Progress progress) throws ImportException {
        GifIndex.Item existing = library.findBySource(sourceKey);
        if (existing != null) {
            Result result = new Result();
            result.item = existing;
            result.alreadyExisted = true;
            return result;
        }
        if (data == null || data.length == 0) {
            throw new ImportException(I18n.t("Ese archivo local está vacío o ya no existe."));
        }
        if (data.length > MAX_DOWNLOAD_BYTES) {
            throw new ImportException(
                    I18n.t("Ese archivo es demasiado grande para convertirlo (más de 40 MB)."));
        }
        int kind = LinkParser.sniffKind(data);
        if (kind == LinkParser.KIND_UNKNOWN) kind = kindHint;
        if (kind != LinkParser.KIND_GIF && kind != LinkParser.KIND_VIDEO) {
            throw new ImportException(
                    I18n.t("Ese archivo local no es un GIF ni un vídeo que pueda convertir."));
        }
        if (progress != null) progress.onProgress(I18n.t("Convirtiendo a sticker animado…"));
        return convertAndStore(sourceKey, data, kind, 0);
    }

    // ---------- Resolución de Twitter/X (sin cuenta ni claves) ----------

    private LinkParser.Variant resolveX(String statusId) throws ImportException {
        boolean sawTweetWithoutVideo = false;
        // 1) Endpoint syndication del widget oficial de X.
        try {
            String json = new String(download(
                    I18n.t("https://cdn.syndication.twimg.com/tweet-result?id=") + statusId
                            + I18n.t("&lang=en&token=") + LinkParser.syndicationToken(statusId)),
                    StandardCharsets.UTF_8);
            LinkParser.Variant v = LinkParser.chooseVariant(
                    LinkParser.parseSyndicationVariants(json));
            if (v != null) return v;
            if (json.contains(I18n.t("\"id_str\""))) sawTweetWithoutVideo = true;
        } catch (ImportException ignored) {
            // Siguiente vía.
        }
        // 2) api.fxtwitter.com como fallback público.
        try {
            String json = new String(download(
                    I18n.t("https://api.fxtwitter.com/status/") + statusId),
                    StandardCharsets.UTF_8);
            LinkParser.Variant v = LinkParser.chooseVariant(
                    LinkParser.parseFxTwitterVariants(json));
            if (v != null) return v;
        } catch (ImportException ignored) {
            // Siguiente vía.
        }
        // 3) Raspado de la página del estado buscando video.twimg.com.
        try {
            String html = new String(download(
                    I18n.t("https://x.com/i/status/") + statusId), StandardCharsets.UTF_8);
            LinkParser.Variant v = LinkParser.chooseVariant(
                    LinkParser.scrapeVideoVariants(html));
            if (v != null) return v;
        } catch (ImportException ignored) {
            // Sin más vías.
        }
        if (sawTweetWithoutVideo) {
            throw new ImportException(
                    I18n.t("Ese post de X no tiene GIF ni vídeo (o es privado). ")
                            + I18n.t("Prueba con un post que lleve un GIF."));
        }
        throw new ImportException(
                I18n.t("No he podido resolver el enlace de X. Puede que el post sea privado, ")
                        + I18n.t("haya desaparecido o X haya cambiado la vía pública. ")
                        + I18n.t("Prueba a pegar el enlace directo del GIF/vídeo."));
    }

    private String scrapePageForVideo(byte[] data) {
        try {
            String html = new String(data, 0, Math.min(data.length, 512 * 1024),
                    StandardCharsets.UTF_8);
            LinkParser.Variant v = LinkParser.chooseVariant(
                    LinkParser.scrapeVideoVariants(html));
            if (v != null) return v.url;
            Matcher m = Pattern.compile(
                    I18n.t("property=\"og:video(?::url)?\"\\s+content=\"([^\"]+)\""))
                    .matcher(html);
            if (m.find()) return LinkParser.normalizeUrl(
                        m.group(1).replace(I18n.t("&amp;"), I18n.t("&")));
        } catch (Exception ignored) { }
        return null;
    }

    // ---------- Descarga ----------

    private byte[] download(String url) throws ImportException {
        String current = LinkParser.normalizeUrl(url);
        for (int hop = 0; hop < 6; hop++) {
            HttpURLConnection c = null;
            try {
                c = (HttpURLConnection) new URL(current).openConnection();
                c.setInstanceFollowRedirects(false);
                c.setConnectTimeout(15000);
                c.setReadTimeout(30000);
                c.setRequestProperty(I18n.t("User-Agent"), USER_AGENT);
                c.setRequestProperty(I18n.t("Accept"), I18n.t("*/*"));
                int code = c.getResponseCode();
                if (code >= 300 && code < 400) {
                    String location = c.getHeaderField(I18n.t("Location"));
                    c.disconnect();
                    if (location == null) break;
                    current = new URL(new URL(current), location).toString();
                    continue;
                }
                if (code < 200 || code >= 300) {
                    c.disconnect();
                    throw new ImportException(
                            I18n.t("El enlace ha devuelto un error ") + code
                                    + I18n.t(". Revisa que sea público y vuelve a intentarlo."));
                }
                InputStream in = c.getInputStream();
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[32768];
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                    if (out.size() > MAX_DOWNLOAD_BYTES) {
                        in.close();
                        c.disconnect();
                        throw new ImportException(
                                I18n.t("Ese archivo es demasiado grande para convertirlo (más de 40 MB)."));
                    }
                }
                in.close();
                c.disconnect();
                return out.toByteArray();
            } catch (ImportException e) {
                throw e;
            } catch (Exception e) {
                if (c != null) c.disconnect();
                throw new ImportException(
                        I18n.t("No he podido descargar el enlace. Revisa tu conexión e inténtalo otra vez."));
            }
        }
        throw new ImportException(I18n.t("El enlace redirige demasiadas veces."));
    }

    // ---------- Conversión ----------

    private interface FrameConsumer {
        /** Devuelve false para abortar (p. ej. ya supera el tamaño). */
        boolean accept(Bitmap canvas512, int durationMs);
    }

    private interface FrameSource {
        long durationMs();
        int nativeFps();
        void stream(int fps, int box, long capMs, FrameConsumer consumer) throws Exception;
        void close();
        default String diagnostic() { return null; }
    }

    private Result convertAndStore(String sourceUrl, byte[] data, int kind,
                                   long durationHintMs)
            throws ImportException {
        FrameSource source = null;
        try {
            source = kind == LinkParser.KIND_GIF
                    ? new GifSource(data)
                    : new VideoSource(data, durationHintMs);
            long srcDuration = source.durationMs();
            if (srcDuration <= 0) {
                throw new ImportException(I18n.t("No he podido leer la duración de ese GIF/vídeo ni sacar sus fotogramas. ")
                        + I18n.t("Descárgalo y añádelo con ➕ como archivo, o prueba otro enlace."));
            }
            long capMs = Math.min(srcDuration, MAX_DURATION_MS);
            int[][] ladder = srcDuration <= 3000
                    ? new int[][]{{15, 72, 480}, {12, 62, 480}, {10, 52, 480},
                            {8, 42, 440}, {6, 36, 440}, {5, 30, 400},
                            {4, 26, 400}, {4, 20, 352}, {3, 18, 320}}
                    : new int[][]{{12, 70, 480}, {10, 60, 480}, {8, 50, 480},
                            {8, 40, 440}, {6, 36, 440}, {5, 30, 400},
                            {4, 26, 400}, {4, 20, 352}, {3, 18, 320}};
            Bitmap[] poster = new Bitmap[1];
            for (int[] step : ladder) {
                int fps = Math.min(step[0], Math.max(2, source.nativeFps()));
                byte[] webp = encodeAttempt(source, fps, step[1], step[2], capMs, poster);
                if (webp != null && webp.length <= MAX_STICKER_BYTES) {
                    Result result = new Result();
                    result.trimmedTo10s = srcDuration > MAX_DURATION_MS;
                    result.item = library.add(sourceUrl, capMs, webp,
                            poster[0] != null ? makePosterPng(poster[0]) : null);
                    return result;
                }
            }
            throw new ImportException(
                    I18n.t("No he conseguido que ese GIF quepa en los 500 KB que WhatsApp ")
                            + I18n.t("permite por sticker animado. Prueba con uno más corto o simple."));
        } catch (ImportException e) {
            throw e;
        } catch (Exception e) {
            throw new ImportException(
                    I18n.t("No he podido convertir ese GIF/vídeo. Puede que el formato no sea ")
                            + I18n.t("compatible o el archivo esté dañado."));
        } finally {
            if (source != null) source.close();
        }
    }

    /** Un intento de la escalera; null si se pasa de tamaño a mitad. */
    private byte[] encodeAttempt(FrameSource source, int fps, final int quality,
                                 int box, long capMs, final Bitmap[] poster)
            throws Exception {
        final List<byte[]> chunks = new ArrayList<>();
        final List<Integer> durations = new ArrayList<>();
        final long[] totalBytes = {0};
        final boolean[] alpha = {false};
        final int[] framesSeen = {0};
        source.stream(fps, box, capMs, new FrameConsumer() {
            @Override public boolean accept(Bitmap canvas512, int durationMs) {
                framesSeen[0]++;
                if (poster[0] == null) {
                    poster[0] = Bitmap.createScaledBitmap(canvas512, 256, 256, true);
                }
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                canvas512.compress(Bitmap.CompressFormat.WEBP, quality, out);
                byte[] frame = out.toByteArray();
                byte[] frameChunks = WebpMuxer.extractFrameChunks(frame);
                if (frameChunks == null) return false;
                if (WebpMuxer.hasAlpha(frame)) alpha[0] = true;
                chunks.add(frameChunks);
                durations.add(Math.max(20, durationMs));
                totalBytes[0] += frameChunks.length + 24;
                return totalBytes[0] <= MAX_STICKER_BYTES;
            }
        });
        if (chunks.isEmpty()) {
            if (framesSeen[0] > 0) {
                throw new ImportException(
                        I18n.t("He sacado fotogramas pero no he podido codificarlos como sticker animado. ")
                                + I18n.t("Prueba con otro enlace o añádelo con ➕ como archivo."));
            }
            throw new ImportException(I18n.t("No he podido sacar fotogramas de ese vídeo. ")
                    + I18n.t("Descárgalo y añádelo con ➕ como archivo, o prueba otro enlace."),
                    source.diagnostic());
        }
        if (chunks.size() < 2) {
            throw new ImportException(
                    I18n.t("Eso no se mueve: parece una imagen fija, no un GIF. ")
                            + I18n.t("Para imágenes usa el modo stickers."));
        }
        if (totalBytes[0] > MAX_STICKER_BYTES) return null;
        return WebpMuxer.muxAnimated(chunks, durations, 512, 512, alpha[0]);
    }

    private byte[] makePosterPng(Bitmap poster) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        poster.compress(Bitmap.CompressFormat.PNG, 100, out);
        return out.toByteArray();
    }

    /** Lienzo 512×512 transparente con la imagen encajada en la caja. */
    private static Bitmap toCanvas(Bitmap src, int box) {
        Bitmap canvas = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888);
        PackStore.drawFit(new Canvas(canvas), src, 512, box);
        return canvas;
    }

    // ---------- Fuente GIF ----------

    private static class GifSource implements FrameSource {
        private final byte[] data;
        private final GifDecoder.Info info;

        GifSource(byte[] data) throws Exception {
            this.data = data;
            this.info = GifDecoder.probe(data);
            if (info.width > 2048 || info.height > 2048
                    || (long) info.width * info.height > 4_000_000L) {
                throw new ImportException(
                        I18n.t("Ese GIF es demasiado grande para convertirlo en el móvil."));
            }
        }

        @Override public long durationMs() { return info.durationMs; }

        @Override public int nativeFps() {
            if (info.durationMs <= 0) return 12;
            return (int) Math.ceil(info.frameCount * 1000.0 / info.durationMs);
        }

        @Override
        public void stream(final int fps, final int box, final long capMs,
                           final FrameConsumer consumer) throws Exception {
            final long stepMs = Math.max(40, Math.round(1000.0 / fps));
            final long[] frameStart = {0};
            final long[] nextSample = {0};
            final boolean[] aborted = {false};
            GifDecoder.decode(data, new GifDecoder.FrameSink() {
                @Override
                public void onFrame(int[] argb, int w, int h, int delayMs) {
                    if (aborted[0]) return;
                    long start = frameStart[0];
                    long end = start + delayMs;
                    frameStart[0] = end;
                    while (nextSample[0] < end && nextSample[0] < capMs) {
                        Bitmap src = Bitmap.createBitmap(argb, w, h,
                                Bitmap.Config.ARGB_8888);
                        long sample = nextSample[0];
                        long next = Math.min(sample + stepMs, capMs);
                        boolean keepGoing = consumer.accept(toCanvas(src, box),
                                (int) Math.max(20, next - sample));
                        src.recycle();
                        nextSample[0] = sample + stepMs;
                        if (!keepGoing) {
                            aborted[0] = true;
                            return;
                        }
                    }
                }
            });
        }

        @Override public void close() { }
    }

    // ---------- Fuente vídeo (mp4/webm, incluye GIF de X) ----------

    private class VideoSource implements FrameSource {
        private final File tempFile;
        private final MediaMetadataRetriever retriever;
        private final long duration;
        private final int rotation;
        private final int nativeFps;
        private final StringBuilder diag = new StringBuilder();
        private VideoFrameDecoder.Mode preferredMode;
        private File remuxedFile;
        private final byte[] rawData;

        VideoSource(byte[] data, long durationHintMs) throws Exception {
            // Extensión real, no .bin: con .bin Android a veces no lee
            // metadatos (duración) de MP4 de X aunque el vídeo sea válido.
            boolean webm = data.length > 4 && (data[0] & 0xFF) == 0x1A
                    && (data[1] & 0xFF) == 0x45;
            rawData = data;
            tempFile = File.createTempFile("gif-import", webm ? ".webm" : ".mp4",
                    ctx.getCacheDir());
            FileOutputStream out = new FileOutputStream(tempFile);
            out.write(data);
            out.close();
            retriever = new MediaMetadataRetriever();
            long found = 0;
            int rotFound = 0;
            try {
                retriever.setDataSource(tempFile.getAbsolutePath());
                found = parseLong(retriever.extractMetadata(
                        MediaMetadataRetriever.METADATA_KEY_DURATION));
                rotFound = (int) parseLong(retriever.extractMetadata(
                        MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION));
            } catch (Exception ignored) { }
            // X declara durationMs=0 en GIF; el MP4 sí trae mvhd/mdhd/stts.
            if (found <= 0) found = MediaDuration.mp4DurationMs(data);
            if (found <= 0) found = extractorDurationMs(tempFile);
            if (found <= 0) found = durationHintMs;
            duration = found;
            rotation = rotFound;
            nativeFps = probeNativeFps(tempFile, duration);
            diag.append("bytes=").append(data.length).append(" duration=").append(duration)
                    .append(" fps=").append(nativeFps).append(" rot=").append(rotation)
                    .append(" sdk=").append(Build.VERSION.SDK_INT).append("\n");
        }

        private int probeNativeFps(File file, long durationMs) {
            MediaExtractor ex = new MediaExtractor();
            try {
                ex.setDataSource(file.getAbsolutePath());
                for (int i = 0; i < ex.getTrackCount(); i++) {
                    MediaFormat f = ex.getTrackFormat(i);
                    String mime = f.getString(MediaFormat.KEY_MIME);
                    if (mime == null || !mime.startsWith("video/")) continue;
                    try {
                        if (f.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                            int fps = f.getInteger(MediaFormat.KEY_FRAME_RATE);
                            if (fps > 0) return fps;
                        }
                    } catch (Exception ignored) { }
                    break;
                }
            } catch (Exception ignored) {
            } finally {
                ex.release();
            }
            try {
                String count = retriever.extractMetadata(
                        MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT);
                if (count != null && durationMs > 0) {
                    long frames = Long.parseLong(count.trim());
                    if (frames > 0) {
                        return Math.max(1, (int) Math.round(
                                frames * 1000.0 / durationMs));
                    }
                }
                String fps = retriever.extractMetadata(
                        MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE);
                if (fps != null) {
                    int parsed = (int) Math.round(Double.parseDouble(fps));
                    if (parsed > 0) return parsed;
                }
            } catch (Exception ignored) { }
            return 15;
        }

        private long parseLong(String v) {
            try { return v == null ? 0 : Long.parseLong(v.trim()); }
            catch (Exception e) { return 0; }
        }

        /** Última muestra de vídeo + intervalo medio, vía MediaExtractor. */
        private long extractorDurationMs(File file) {
            MediaExtractor ex = new MediaExtractor();
            try {
                ex.setDataSource(file.getAbsolutePath());
                int track = -1;
                for (int i = 0; i < ex.getTrackCount(); i++) {
                    String mime = ex.getTrackFormat(i).getString(MediaFormat.KEY_MIME);
                    if (mime != null && mime.startsWith("video/")) { track = i; break; }
                }
                if (track < 0) return 0;
                try {
                    long d = ex.getTrackFormat(track).getLong(MediaFormat.KEY_DURATION);
                    if (d > 0) return d / 1000;
                } catch (Exception ignored) { }
                ex.selectTrack(track);
                long first = -1, last = -1, prev = -1, gap = 0;
                int samples = 0;
                while (samples < 100000) {
                    long t = ex.getSampleTime();
                    if (t < 0) break;
                    if (first < 0) first = t;
                    if (prev >= 0 && t > prev) gap = t - prev;
                    prev = t; last = t; samples++;
                    if (!ex.advance()) break;
                }
                if (last < 0) return 0;
                long spanUs = (last - Math.max(0, first)) + Math.max(gap, 40000);
                return Math.max(1, spanUs / 1000);
            } catch (Exception e) {
                return 0;
            } finally {
                ex.release();
            }
        }

        @Override public long durationMs() { return duration; }

        @Override public int nativeFps() { return nativeFps; }

        @Override
        public void stream(int fps, int box, long capMs,
                           final FrameConsumer consumer) {
            if (preferredMode != null) {
                if (tryDecode(tempFile, preferredMode, fps, box, capMs, consumer)) return;
                preferredMode = null;
            }
            VideoFrameDecoder.Mode[] modes = {VideoFrameDecoder.Mode.SOFTWARE,
                    VideoFrameDecoder.Mode.SURFACE, VideoFrameDecoder.Mode.BYTEBUFFER};
            // Primero sin MediaExtractor: en Pixel SDK37 el extractor no
            // ve pista de vídeo en el GIF de X; parseamos muestras MP4.
            for (VideoFrameDecoder.Mode mode : modes)
                if (tryDecodeRaw(mode, fps, box, capMs, consumer)) return;
            for (VideoFrameDecoder.Mode mode : modes)
                if (tryDecode(tempFile, mode, fps, box, capMs, consumer)) return;
            // Remux sin edit-list, PTS normalizados, y reintento completo.
            File remux = remux();
            if (remux != null) {
                for (VideoFrameDecoder.Mode mode : modes)
                    if (tryDecode(remux, mode, fps, box, capMs, consumer)) return;
            }
            if (streamViaRetrieverBatch(fps, box, capMs, consumer)) return;
            streamViaRetriever(fps, box, capMs, consumer);
        }
        private File remux() {
            if (remuxedFile != null) return remuxedFile;
            MediaExtractor ex = new MediaExtractor(); MediaMuxer mux = null;
            try {
                ex.setDataSource(tempFile.getAbsolutePath());
                int track=-1; MediaFormat fmt=null;
                for(int i=0;i<ex.getTrackCount();i++){MediaFormat f=ex.getTrackFormat(i);
                    String m=f.getString(MediaFormat.KEY_MIME);
                    if((m!=null&&m.startsWith("video/"))||f.containsKey(MediaFormat.KEY_WIDTH)||f.containsKey("csd-0")){track=i;fmt=f;if(m!=null&&m.startsWith("video/"))break;}}
                if(track<0) return null;
                ex.selectTrack(track);
                remuxedFile = File.createTempFile("gif-remux",".mp4",ctx.getCacheDir());
                mux = new MediaMuxer(remuxedFile.getAbsolutePath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
                int outTrack = mux.addTrack(fmt); mux.start();
                ByteBuffer buf = ByteBuffer.allocate(1024*1024);
                android.media.MediaCodec.BufferInfo info = new android.media.MediaCodec.BufferInfo();
                long first=-1; int n=0;
                while(true){int size=ex.readSampleData(buf,0); if(size<0)break;
                    long pts=ex.getSampleTime(); if(first<0)first=Math.max(0,pts);
                    info.offset=0; info.size=size; info.presentationTimeUs=Math.max(0,pts-first);
                    info.flags=(ex.getSampleFlags()&MediaExtractor.SAMPLE_FLAG_SYNC)!=0?1:0;
                    mux.writeSampleData(outTrack,buf,info); n++; if(!ex.advance())break;}
                diag.append("remux samples=").append(n).append("\n");
                return n>1?remuxedFile:null;
            } catch(Exception e){ diag.append("remux fallo ").append(e).append("\n"); return null; }
            finally{ ex.release(); if(mux!=null)try{mux.stop();mux.release();}catch(Exception ignored){} }
        }
        private boolean streamViaRetrieverBatch(int fps,int box,long capMs,FrameConsumer consumer){
            if(Build.VERSION.SDK_INT<31) return false;
            try{
                String c=retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT);
                int count=c==null?0:Integer.parseInt(c.trim()); if(count<2||duration<=0)return false;
                int want=(int)Math.min(count,Math.max(2,capMs/VideoSampling.stepMs(fps)));
                int[] idx=new int[want]; for(int i=0;i<want;i++)idx[i]=(int)Math.round(i*(count-1)/(double)Math.max(1,want-1));
                java.util.List<Bitmap> frames=retriever.getFramesAtIndex(0, Math.min(count, want*2));
                diag.append("getFramesAtIndex=").append(frames==null?0:frames.size()).append("/").append(want).append("\n");
                if(frames==null||frames.size()<2)return false;
                long step=VideoSampling.stepMs(fps); int sent=0;
                for(Bitmap frame:frames){ if(frame==null)continue;
                    Bitmap canvas=toCanvas(frame,box); boolean keep=consumer.accept(canvas,(int)step);
                    canvas.recycle(); frame.recycle(); sent++; if(!keep)break; }
                return sent>=2;
            }catch(Exception e){diag.append("getFramesAtIndex fallo ").append(e).append("\n");return false;}
        }
        @Override public String diagnostic() { return diag.toString(); }
        private boolean tryDecodeRaw(VideoFrameDecoder.Mode mode,
                int fps, int box, long capMs, final FrameConsumer consumer) {
            return tryDecode(null, mode, fps, box, capMs, consumer);
        }
        private boolean tryDecode(File file, VideoFrameDecoder.Mode mode,
                int fps, int box, long capMs, final FrameConsumer consumer) {
            // Vía principal: decodificación secuencial MediaCodec, sin
            // seeks. getFrameAtTime(OPTION_CLOSEST) devolvía null en
            // todos los instantes del MP4 de un GIF de X (H.264 con
            // B-frames, edit-list y DTS negativo) en el Pixel.
            // Se retiene el primer fotograma hasta que llega el segundo:
            // si la vía secuencial da <2, el respaldo no duplica nada.
            final Bitmap[] pending = new Bitmap[1];
            final int[] pendingDuration = new int[1];
            final boolean[] flushed = new boolean[1];
            try {
                VideoFrameDecoder.Sink sink = 
                        new VideoFrameDecoder.Sink() {
                            @Override
                            public boolean accept(Bitmap frame, int durationMs) {
                                Bitmap canvas = toCanvas(frame, box);
                                if (!flushed[0]) {
                                    if (pending[0] == null) {
                                        pending[0] = canvas;
                                        pendingDuration[0] = durationMs;
                                        return true;
                                    }
                                    flushed[0] = true;
                                    boolean keep = consumer.accept(
                                            pending[0], pendingDuration[0]);
                                    pending[0].recycle();
                                    pending[0] = null;
                                    if (!keep) {
                                        canvas.recycle();
                                        return false;
                                    }
                                }
                                boolean keep = consumer.accept(canvas, durationMs);
                                canvas.recycle();
                                return keep;
                            }
                        };
                VideoFrameDecoder.Result decoded = file == null
                        ? VideoFrameDecoder.decodeRaw(rawData, fps, box, capMs, rotation, sink, mode, diag)
                        : VideoFrameDecoder.decode(file, fps, box, capMs, rotation, sink, mode, diag);
                diag.append(file==null?"RAW ":"").append(mode).append(" emitted=").append(decoded.emitted).append("\n");
                if (decoded.emitted >= 2 || decoded.aborted) { preferredMode = mode; return true; }
            } catch (Exception e) {
                diag.append(file==null?"RAW ":"").append(mode).append(" fallo ").append(e).append("\n");
                if (flushed[0]) return true;
            } finally {
                if (pending[0] != null) {
                    pending[0].recycle();
                    pending[0] = null;
                }
            }
            return false;
        }


        /** Respaldo: fotogramas sueltos por tiempo/índice. */
        private void streamViaRetriever(int fps, int box, long capMs,
                                        FrameConsumer consumer) {
            long stepMs = VideoSampling.stepMs(fps);
            int frameCount = 0;
            try {
                String count = retriever.extractMetadata(
                        MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT);
                if (count != null) frameCount = Integer.parseInt(count.trim());
            } catch (Exception ignored) { }
            int[] options = {
                    MediaMetadataRetriever.OPTION_CLOSEST,
                    MediaMetadataRetriever.OPTION_PREVIOUS_SYNC,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    MediaMetadataRetriever.OPTION_NEXT_SYNC};
            for (long t = 0; t < capMs; t += stepMs) {
                Bitmap frame = null;
                for (int option : options) {
                    try {
                        frame = retriever.getFrameAtTime(t * 1000, option);
                    } catch (Exception ignored) { }
                    if (frame != null) break;
                }
                if (frame == null && Build.VERSION.SDK_INT >= 31
                        && frameCount > 0 && duration > 0) {
                    try {
                        int index = (int) Math.min(frameCount - 1,
                                Math.round(t * (frameCount - 1)
                                        / (double) duration));
                        frame = retriever.getFrameAtIndex(index);
                    } catch (Exception ignored) { }
                }
                if (frame == null) continue;
                if (rotation == 90 || rotation == 180 || rotation == 270) {
                    android.graphics.Matrix m = new android.graphics.Matrix();
                    m.postRotate(rotation);
                    Bitmap rotated = Bitmap.createBitmap(frame, 0, 0,
                            frame.getWidth(), frame.getHeight(), m, true);
                    frame.recycle();
                    frame = rotated;
                }
                long next = Math.min(t + stepMs, capMs);
                Bitmap canvas = toCanvas(frame, box);
                boolean keepGoing = consumer.accept(canvas,
                        (int) Math.max(20, next - t));
                canvas.recycle();
                frame.recycle();
                if (!keepGoing) return;
            }
        }

        @Override public void close() {
            try {
                retriever.release();
            } catch (Exception ignored) { }
            //noinspection ResultOfMethodCallIgnored
            tempFile.delete();
            if (remuxedFile != null) remuxedFile.delete();
        }
    }

}
