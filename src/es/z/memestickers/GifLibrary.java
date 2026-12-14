package es.z.memestickers;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Biblioteca GIF local en files/gifs/: un WebP animado ya convertido a
 * sticker por GIF importado, su póster PNG e index.json. Sobrevive a
 * reinicios; la conversión se hace una sola vez, al importar.
 */
public class GifLibrary {
    private final File root;
    private final File indexFile;
    private List<GifIndex.Item> indexCache; // null = aún sin leer

    public GifLibrary(Context ctx) {
        root = new File(ctx.getFilesDir(), I18n.t("gifs"));
        //noinspection ResultOfMethodCallIgnored
        root.mkdirs();
        indexFile = new File(root, I18n.t("index.json"));
    }

    public File webpFile(GifIndex.Item item) { return new File(root, item.webpFile()); }

    public File posterFile(GifIndex.Item item) { return new File(root, item.posterFile()); }

    /** GIF guardados, del más reciente al más antiguo. */
    public synchronized List<GifIndex.Item> list() {
        List<GifIndex.Item> items = new ArrayList<>();
        for (GifIndex.Item it : readIndex()) {
            if (webpFile(it).exists()) items.add(it);
        }
        GifIndex.dedupe(items);
        Collections.sort(items, new Comparator<GifIndex.Item>() {
            @Override public int compare(GifIndex.Item a, GifIndex.Item b) {
                return Long.compare(b.createdAt, a.createdAt);
            }
        });
        return items;
    }

    /** GIF ya importado desde esa URL, o null. */
    public synchronized GifIndex.Item findBySource(String sourceUrl) {
        if (sourceUrl == null || sourceUrl.isEmpty()) return null;
        String wanted = ExportedIds.normalizeUri(sourceUrl);
        for (GifIndex.Item it : readIndex()) {
            if (wanted.equals(ExportedIds.normalizeUri(it.sourceUrl))
                    && webpFile(it).exists()) return it;
        }
        return null;
    }

    public synchronized GifIndex.Item add(String sourceUrl, long durationMs,
                                          byte[] animatedWebp, byte[] posterPng)
            throws Exception {
        GifIndex.Item existing = findBySource(sourceUrl);
        if (existing != null) return existing; // cero duplicados
        GifIndex.Item item = new GifIndex.Item();
        item.id = I18n.t("gif_") + Long.toString(System.currentTimeMillis(), 36)
                + I18n.t("_") + Integer.toString((int) (Math.random() * 46656), 36);
        item.sourceUrl = sourceUrl == null ? I18n.t("") : sourceUrl;
        item.durationMs = durationMs;
        item.createdAt = System.currentTimeMillis();
        item.sizeBytes = animatedWebp.length;
        write(webpFile(item), animatedWebp);
        if (posterPng != null) write(posterFile(item), posterPng);
        List<GifIndex.Item> items = readIndex();
        items.add(item);
        GifIndex.dedupe(items);
        writeIndex(items);
        return item;
    }

    public synchronized void delete(GifIndex.Item item) {
        //noinspection ResultOfMethodCallIgnored
        webpFile(item).delete();
        //noinspection ResultOfMethodCallIgnored
        posterFile(item).delete();
        List<GifIndex.Item> items = readIndex();
        List<GifIndex.Item> kept = new ArrayList<>();
        for (GifIndex.Item it : items) {
            if (!it.id.equals(item.id)) kept.add(it);
        }
        try {
            writeIndex(kept);
        } catch (Exception ignored) { }
    }

    private List<GifIndex.Item> readIndex() {
        if (indexCache != null) return new ArrayList<>(indexCache);
        try {
            if (!indexFile.exists()) {
                indexCache = new ArrayList<>();
                return new ArrayList<>();
            }
            FileInputStream in = new FileInputStream(indexFile);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            in.close();
            indexCache = GifIndex.decode(
                    new String(out.toByteArray(), StandardCharsets.UTF_8));
            return new ArrayList<>(indexCache);
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    private void writeIndex(List<GifIndex.Item> items) throws Exception {
        // Escritura atómica: un corte a mitad no deja el índice corrupto.
        File tmp = new File(root, I18n.t("index.json.tmp"));
        write(tmp, GifIndex.encode(items).getBytes(StandardCharsets.UTF_8));
        if (!tmp.renameTo(indexFile)) {
            write(indexFile, GifIndex.encode(items).getBytes(StandardCharsets.UTF_8));
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
        }
        indexCache = new ArrayList<>(items);
    }

    private static void write(File f, byte[] data) throws Exception {
        FileOutputStream out = new FileOutputStream(f);
        out.write(data);
        out.close();
    }
}
