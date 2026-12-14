package es.z.memestickers;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Reconstruye los exportados anteriores a la v1.3.1 por huella visual.
 *
 * Las carpetas ya creadas siguen guardadas en files/packs/<id>/ con sus
 * WebP 512×512, pero sin el pin de origen. Esta clase, en segundo plano,
 * calcula la huella perceptual de cada sticker de esas carpetas y la
 * compara con la de los pines cargados/cacheados, las imágenes locales
 * y los GIF de la biblioteca disponibles. Las coincidencias con umbral
 * conservador (VisualHash) se marcan en ExportedStore.
 *
 * Es progresivo e idempotente: cada llamada a schedule() reintenta
 * emparejar las carpetas aún no emparejadas contra lo que haya cargado
 * en ese momento (+50, Todo, refresco, cambio de tablero, carpetas
 * locales). Las huellas se cachean en preferencias propias, así que
 * repetir no redescarga ni recalcula lo ya hecho. Por pasada se limita
 * el trabajo nuevo (miniaturas a descargar/decodificar) para no
 * bloquear ni gastar datos de golpe; lo que no entre queda pendiente
 * para la siguiente pasada, sin molestar.
 */
public class ExportedReconstructor {

    public interface Callback {
        /** Llamado en el hilo de fondo si se marcó algo nuevo. */
        void onReconstructed(int newlyMarked);
    }

    /** Miniaturas nuevas a descargar por pasada (las cacheadas no cuentan). */
    private static final int MAX_NEW_DOWNLOADS_PER_RUN = 80;
    /** Imágenes locales/GIF nuevas a decodificar por pasada. */
    private static final int MAX_NEW_LOCAL_PER_RUN = 200;
    /** Tope de stickers de carpeta a procesar por pasada. */
    private static final int MAX_PACK_STICKERS_PER_RUN = 300;

    private final Context ctx;
    private final ImageLoader imageLoader;
    private final PackStore packStore;
    private final GifLibrary gifLibrary;
    private final ExportedStore exportedStore;
    private final SharedPreferences prefs;
    private final ExecutorService exec = Executors.newSingleThreadExecutor();

    private boolean running = false;
    private List<Pin> pendingPins;
    private List<Pin> pendingLocals;
    private List<GifIndex.Item> pendingGifs;
    private Callback pendingCallback;

    public ExportedReconstructor(Context ctx, ImageLoader imageLoader,
                                 PackStore packStore, GifLibrary gifLibrary,
                                 ExportedStore exportedStore) {
        this.ctx = ctx.getApplicationContext();
        this.imageLoader = imageLoader;
        this.packStore = packStore;
        this.gifLibrary = gifLibrary;
        this.exportedStore = exportedStore;
        this.prefs = ctx.getSharedPreferences(
                I18n.t("huellas_exportados"), Context.MODE_PRIVATE);
    }

    /**
     * Programa una pasada con una foto de lo cargado ahora. Si ya hay
     * una en curso, se guarda la última foto y se repite al terminar.
     */
    public void shutdown() {
        exec.shutdownNow();
    }

    public synchronized void schedule(List<Pin> pins, List<Pin> locals,
                                      List<GifIndex.Item> gifs,
                                      Callback callback) {
        pendingPins = new ArrayList<>(pins);
        PinMerge.dedupe(pendingPins);
        pendingLocals = new ArrayList<>(locals);
        PinMerge.dedupe(pendingLocals);
        pendingGifs = new ArrayList<>(gifs);
        GifIndex.dedupe(pendingGifs);
        pendingCallback = callback;
        if (running) return;
        running = true;
        exec.execute(new Runnable() {
            @Override public void run() {
                // Debounce: coalesce las llamadas seguidas (+50/Todo
                // programa una por página) en una sola pasada.
                try { Thread.sleep(600); } catch (InterruptedException e) { return; }
                loop();
            }
        });
    }

    private void loop() {
        while (true) {
            List<Pin> pins;
            List<Pin> locals;
            List<GifIndex.Item> gifs;
            Callback callback;
            synchronized (this) {
                pins = pendingPins;
                locals = pendingLocals;
                gifs = pendingGifs;
                callback = pendingCallback;
                pendingPins = null;
                pendingLocals = null;
                pendingGifs = null;
                pendingCallback = null;
                if (pins == null) {
                    running = false;
                    return;
                }
            }
            int marked = 0;
            try {
                marked = runOnce(pins, locals, gifs);
            } catch (Exception ignored) {
                // La reconstrucción es un extra: nunca debe romper la app.
            }
            if (marked > 0 && callback != null) {
                try {
                    callback.onReconstructed(marked);
                } catch (Exception ignored) { }
            }
        }
    }

    // ---------- Una pasada ----------

    private static class PackSticker {
        String key;          // packId/archivo|tamaño|mtime
        File file;
        boolean animated;
        VisualHash.Fingerprint hash;
    }

    private static class Candidate {
        Pin pin;             // o null si es GIF
        GifIndex.Item gif;   // o null si es pin/local
        VisualHash.Fingerprint hash;
    }

    private int runOnce(List<Pin> pins, List<Pin> locals,
                        List<GifIndex.Item> gifs) {
        Map<String, String> hashCache = loadHashCache();
        List<PackSticker> unmatched = unmatchedPackStickers(hashCache);
        if (unmatched.isEmpty()) return 0;

        boolean needStatic = false;
        boolean needAnimated = false;
        for (PackSticker ps : unmatched) {
            if (ps.animated) needAnimated = true; else needStatic = true;
        }

        List<Candidate> staticCandidates = needStatic
                ? staticCandidates(pins, locals, hashCache)
                : Collections.<Candidate>emptyList();
        List<Candidate> gifCandidates = needAnimated
                ? gifCandidates(gifs, hashCache)
                : Collections.<Candidate>emptyList();
        saveHashCache(hashCache);
        if (staticCandidates.isEmpty() && gifCandidates.isEmpty()) return 0;

        Set<String> matchedKeys = loadStringSet(I18n.t("matched_packs"));
        int newlyMarked = 0;
        boolean matchedChanged = false;

        for (PackSticker ps : unmatched) {
            List<Candidate> pool = ps.animated ? gifCandidates : staticCandidates;
            List<Candidate> hits = new ArrayList<>();
            for (Candidate c : pool) {
                if (VisualHash.matches(ps.hash, c.hash)) hits.add(c);
            }
            if (hits.isEmpty()) continue; // queda pendiente, sin molestar
            // Marca todas las copias visualmente idénticas que pasen el
            // umbral conservador (mismo meme en varios pines = usado).
            List<Pin> hitPins = new ArrayList<>();
            List<GifIndex.Item> hitGifs = new ArrayList<>();
            for (Candidate c : hits) {
                if (c.pin != null) hitPins.add(c.pin);
                else if (c.gif != null) hitGifs.add(c.gif);
            }
            newlyMarked += exportedStore.markPins(hitPins);
            newlyMarked += exportedStore.markGifs(hitGifs);
            matchedKeys.add(ps.key);
            matchedChanged = true;
        }
        if (matchedChanged) saveStringSet(I18n.t("matched_packs"), matchedKeys);
        return newlyMarked;
    }

    /** Stickers de carpetas existentes aún no emparejados, con su huella. */
    private List<PackSticker> unmatchedPackStickers(Map<String, String> hashCache) {
        List<PackSticker> out = new ArrayList<>();
        Set<String> matched = loadStringSet(I18n.t("matched_packs"));
        for (PackStore.Pack pack : packStore.listPacks()) {
            for (String fileName : pack.files) {
                if (out.size() >= MAX_PACK_STICKERS_PER_RUN) break;
                File f = new File(packStore.packDir(pack.id), fileName);
                if (!f.isFile() || f.length() == 0) continue;
                String key = pack.id + I18n.t("/") + fileName + I18n.t("|")
                        + f.length() + I18n.t("|") + f.lastModified();
                if (matched.contains(key)) continue;
                VisualHash.Fingerprint hash =
                        VisualHash.Fingerprint.decode(hashCache.get(I18n.t("pack:") + key));
                if (hash == null) {
                    // WebP estático o primer frame del animado.
                    Bitmap bmp = decodeFileSampled(f, 256);
                    if (bmp == null) continue;
                    hash = fingerprintOf(bmp);
                    bmp.recycle();
                    if (hash == null) continue;
                    hashCache.put(I18n.t("pack:") + key, hash.encode());
                }
                PackSticker ps = new PackSticker();
                ps.key = key;
                ps.file = f;
                ps.animated = pack.animated;
                ps.hash = hash;
                out.add(ps);
            }
        }
        return out;
    }

    /** Candidatos estáticos: pines cargados + imágenes locales. */
    private List<Candidate> staticCandidates(List<Pin> pins, List<Pin> locals,
                                             Map<String, String> hashCache) {
        List<Candidate> out = new ArrayList<>();
        int downloads = 0;
        int localDecodes = 0;

        // Primero los que ya tienen miniatura en disco (sin descargar),
        // luego el resto hasta el límite de descargas de esta pasada.
        // Precalcular «en disco» una vez, no dentro del comparador.
        final Map<String, Boolean> diskCached = new HashMap<>();
        for (Pin pin : pins) {
            String url = thumbOf(pin);
            if (!diskCached.containsKey(url)) {
                diskCached.put(url, imageLoader.isDiskCached(url));
            }
        }
        List<Pin> ordered = new ArrayList<>(pins);
        Collections.sort(ordered, (a, b) -> Boolean.compare(
                !Boolean.TRUE.equals(diskCached.get(thumbOf(a))),
                !Boolean.TRUE.equals(diskCached.get(thumbOf(b)))));

        for (Pin pin : ordered) {
            if (exportedStore.isExportedPin(pin)) continue;
            String url = thumbOf(pin);
            if (url.isEmpty()) continue;
            String cacheKey = I18n.t("pin:") + ExportedIds.normalizeImageUrl(url);
            VisualHash.Fingerprint hash =
                    VisualHash.Fingerprint.decode(hashCache.get(cacheKey));
            if (hash == null) {
                boolean cached = Boolean.TRUE.equals(diskCached.get(url));
                if (!cached && downloads >= MAX_NEW_DOWNLOADS_PER_RUN) continue;
                Bitmap bmp = imageLoader.loadSync(url, 256);
                if (!cached) downloads++;
                if (bmp == null) continue;
                hash = fingerprintOf(bmp);
                if (hash == null) continue;
                hashCache.put(cacheKey, hash.encode());
            }
            Candidate c = new Candidate();
            c.pin = pin;
            c.hash = hash;
            out.add(c);
        }

        for (Pin pin : locals) {
            if (exportedStore.isExportedPin(pin)) continue;
            String cacheKey = I18n.t("local:") + pin.localUri;
            VisualHash.Fingerprint hash =
                    VisualHash.Fingerprint.decode(hashCache.get(cacheKey));
            if (hash == null) {
                if (localDecodes >= MAX_NEW_LOCAL_PER_RUN) continue;
                localDecodes++;
                Bitmap bmp = ImageLoader.decodeUri(ctx, pin.localUri, 256);
                if (bmp == null) continue;
                hash = fingerprintOf(bmp);
                bmp.recycle();
                if (hash == null) continue;
                hashCache.put(cacheKey, hash.encode());
            }
            Candidate c = new Candidate();
            c.pin = pin;
            c.hash = hash;
            out.add(c);
        }

        return out;
    }

    /** Candidatos animados: póster (primer frame) de la biblioteca GIF. */
    private List<Candidate> gifCandidates(List<GifIndex.Item> gifs,
                                          Map<String, String> hashCache) {
        List<Candidate> out = new ArrayList<>();
        int decodes = 0;
        for (GifIndex.Item item : gifs) {
            if (exportedStore.isExportedGif(item)) continue;
            File poster = gifLibrary.posterFile(item);
            String cacheKey = I18n.t("gif:") + item.id + I18n.t("|")
                    + (poster.isFile() ? poster.length() + I18n.t("|") + poster.lastModified()
                                       : I18n.t("sin-poster"));
            VisualHash.Fingerprint hash =
                    VisualHash.Fingerprint.decode(hashCache.get(cacheKey));
            if (hash == null) {
                if (decodes >= MAX_NEW_LOCAL_PER_RUN) continue;
                decodes++;
                Bitmap bmp = poster.isFile()
                        ? decodeFileSampled(poster, 256)
                        : decodeFileSampled(gifLibrary.webpFile(item), 256);
                if (bmp == null) continue;
                hash = fingerprintOf(bmp);
                bmp.recycle();
                if (hash == null) continue;
                hashCache.put(cacheKey, hash.encode());
            }
            Candidate c = new Candidate();
            c.gif = item;
            c.hash = hash;
            out.add(c);
        }
        return out;
    }

    private static String thumbOf(Pin pin) {
        if (pin.thumbUrl != null && !pin.thumbUrl.isEmpty()) return pin.thumbUrl;
        return pin.fullUrl == null ? I18n.t("") : pin.fullUrl;
    }

    // ---------- Bitmap -> huella ----------

    static VisualHash.Fingerprint fingerprintOf(Bitmap bmp) {
        if (bmp == null) return null;
        Bitmap scaled = bmp;
        int max = Math.max(bmp.getWidth(), bmp.getHeight());
        if (max > 192) {
            float scale = 192f / max;
            scaled = Bitmap.createScaledBitmap(bmp,
                    Math.max(8, Math.round(bmp.getWidth() * scale)),
                    Math.max(8, Math.round(bmp.getHeight() * scale)), true);
        }
        int w = scaled.getWidth();
        int h = scaled.getHeight();
        int[] pixels = new int[w * h];
        scaled.getPixels(pixels, 0, w, 0, 0, w, h);
        if (scaled != bmp) scaled.recycle();
        return VisualHash.of(pixels, w, h);
    }

    private static Bitmap decodeFileSampled(File f, int maxSize) {
        try {
            if (f == null || !f.isFile()) return null;
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getAbsolutePath(), bounds);
            int sample = ImageLoader.sampleSize(
                    bounds.outWidth, bounds.outHeight, maxSize);
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            return BitmapFactory.decodeFile(f.getAbsolutePath(), opts);
        } catch (Exception e) {
            return null;
        }
    }

    // ---------- Caché persistente de huellas ----------

    private Set<String> loadStringSet(String key) {
        Set<String> saved = prefs.getStringSet(key, null);
        return saved == null ? new HashSet<String>() : new HashSet<>(saved);
    }

    private void saveStringSet(String key, Set<String> value) {
        prefs.edit().putStringSet(key, new HashSet<>(value)).apply();
    }

    /** Entradas "clave\thuella" en un StringSet. */
    private Map<String, String> loadHashCache() {
        Map<String, String> map = new HashMap<>();
        for (String entry : loadStringSet(I18n.t("hashes"))) {
            int tab = entry.indexOf('\t');
            if (tab > 0) map.put(entry.substring(0, tab), entry.substring(tab + 1));
        }
        return map;
    }

    private void saveHashCache(Map<String, String> map) {
        Set<String> entries = new HashSet<>();
        for (Map.Entry<String, String> e : map.entrySet()) {
            entries.add(e.getKey() + I18n.t("\t") + e.getValue());
        }
        saveStringSet(I18n.t("hashes"), entries);
    }
}
