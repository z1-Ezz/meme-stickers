package es.z.memestickers;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.media.MediaMetadataRetriever;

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
        public ImportException(String message) { super(message); }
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
        if (LinkParser.directKind(url) == LinkParser.KIND_X_STATUS) {
            if (progress != null) progress.onProgress(I18n.t("Resolviendo el enlace de X…"));
            mediaUrl = resolveX(LinkParser.statusId(url));
        }
        if (progress != null) progress.onProgress(I18n.t("Descargando el GIF…"));
        byte[] data = download(mediaUrl);
        int kind = LinkParser.sniffKind(data);
        if (kind == LinkParser.KIND_UNKNOWN) {
            // Quizá una página con og:video o un acortador que aterriza en HTML.
            String nested = scrapePageForVideo(data);
            if (nested != null) {
                data = download(nested);
                kind = LinkParser.sniffKind(data);
            }
        }
        if (kind == LinkParser.KIND_UNKNOWN) {
            throw new ImportException(
                    I18n.t("Ese enlace no apunta a un GIF ni a un vídeo que pueda convertir. ")
                            + I18n.t("Prueba con un post de X con GIF/vídeo o un enlace directo .gif/.mp4."));
        }
        if (progress != null) progress.onProgress(I18n.t("Convirtiendo a sticker animado…"));
        return convertAndStore(url, data, kind);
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
        return convertAndStore(sourceKey, data, kind);
    }

    // ---------- Resolución de Twitter/X (sin cuenta ni claves) ----------

    private String resolveX(String statusId) throws ImportException {
        boolean sawTweetWithoutVideo = false;
        // 1) Endpoint syndication del widget oficial de X.
        try {
            String json = new String(download(
                    I18n.t("https://cdn.syndication.twimg.com/tweet-result?id=") + statusId
                            + I18n.t("&lang=en&token=") + LinkParser.syndicationToken(statusId)),
                    StandardCharsets.UTF_8);
            LinkParser.Variant v = LinkParser.chooseVariant(
                    LinkParser.parseSyndicationVariants(json));
            if (v != null) return v.url;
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
            if (v != null) return v.url;
        } catch (ImportException ignored) {
            // Siguiente vía.
        }
        // 3) Raspado de la página del estado buscando video.twimg.com.
        try {
            String html = new String(download(
                    I18n.t("https://x.com/i/status/") + statusId), StandardCharsets.UTF_8);
            LinkParser.Variant v = LinkParser.chooseVariant(
                    LinkParser.scrapeVideoVariants(html));
            if (v != null) return v.url;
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
            if (m.find()) return m.group(1).replace(I18n.t("&amp;"), I18n.t("&"));
        } catch (Exception ignored) { }
        return null;
    }

    // ---------- Descarga ----------

    private byte[] download(String url) throws ImportException {
        String current = url;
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
    }

    private Result convertAndStore(String sourceUrl, byte[] data, int kind)
            throws ImportException {
        FrameSource source = null;
        try {
            source = kind == LinkParser.KIND_GIF
                    ? new GifSource(data)
                    : new VideoSource(data);
            long srcDuration = source.durationMs();
            if (srcDuration <= 0) {
                throw new ImportException(I18n.t("No he podido leer la duración de ese GIF/vídeo."));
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
        source.stream(fps, box, capMs, new FrameConsumer() {
            @Override public boolean accept(Bitmap canvas512, int durationMs) {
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

        VideoSource(byte[] data) throws Exception {
            tempFile = File.createTempFile(I18n.t("gif-import"), I18n.t(".bin"), ctx.getCacheDir());
            FileOutputStream out = new FileOutputStream(tempFile);
            out.write(data);
            out.close();
            retriever = new MediaMetadataRetriever();
            retriever.setDataSource(tempFile.getAbsolutePath());
            String dur = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_DURATION);
            duration = dur == null ? 0 : Long.parseLong(dur);
            String rot = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION);
            rotation = rot == null ? 0 : Integer.parseInt(rot);
        }

        @Override public long durationMs() { return duration; }

        @Override public int nativeFps() {
            try {
                String fps = retriever.extractMetadata(
                        MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE);
                if (fps != null) {
                    int parsed = (int) Math.round(Double.parseDouble(fps));
                    if (parsed > 0) return parsed;
                }
            } catch (Exception ignored) { }
            return 15;
        }

        @Override
        public void stream(int fps, int box, long capMs, FrameConsumer consumer) {
            long stepMs = Math.max(40, Math.round(1000.0 / fps));
            for (long t = 0; t < capMs; t += stepMs) {
                Bitmap frame = retriever.getFrameAtTime(t * 1000,
                        MediaMetadataRetriever.OPTION_CLOSEST);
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
                boolean keepGoing = consumer.accept(toCanvas(frame, box),
                        (int) Math.max(20, next - t));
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
        }
    }

}
