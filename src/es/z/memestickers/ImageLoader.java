package es.z.memestickers;

import android.content.Context;
import android.net.Uri;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Miniaturas con caché en memoria (acotada por bytes) y disco (con tope
 * y poda de las más antiguas), deduplicación de descargas en curso y
 * decodificación muestreada por dimensión máxima. Sin bloqueos de UI:
 * todo el trabajo va en un pool pequeño y el resultado se publica solo
 * si la vista sigue esperando esa misma imagen.
 */
public class ImageLoader {
    /** Tope blando de miniaturas en disco; se podan las más antiguas. */
    private static final long MAX_DISK_BYTES = 256L * 1024 * 1024;
    /** Tope de bytes por descarga de miniatura/imagen de sticker. */
    private static final int MAX_DOWNLOAD_BYTES = 24 * 1024 * 1024;
    private static final int GRID_SIZE = 512;

    private final File dir;
    private final ExecutorService pool = Executors.newFixedThreadPool(4);
    private final Handler main = new Handler(Looper.getMainLooper());
    private final LruCache<String, Bitmap> mem;
    private final Map<String, List<ImageView>> inFlight = new HashMap<>();
    private int downloadsSinceTrim = 0;

    public ImageLoader(Context ctx) {
        dir = new File(ctx.getCacheDir(), I18n.t("thumbs"));
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
        // ~1/8 de la memoria de la app, entre 8 y 32 MB.
        long maxKb = Runtime.getRuntime().maxMemory() / 1024;
        int cacheKb = (int) Math.max(8 * 1024, Math.min(32 * 1024, maxKb / 8));
        mem = new LruCache<String, Bitmap>(cacheKb) {
            @Override protected int sizeOf(String key, Bitmap b) {
                return Math.max(1, b.getByteCount() / 1024);
            }
        };
    }

    public void shutdown() {
        pool.shutdownNow();
        synchronized (inFlight) { inFlight.clear(); }
    }

    public void load(String url, ImageView view) {
        load(url, view, GRID_SIZE);
    }

    /** Miniatura a un tamaño destino (p. ej. 160 para portadas de tablero). */
    public void load(final String url, final ImageView view, final int maxSize) {
        if (url == null || url.isEmpty() || view == null) return;
        final String key = url + I18n.t("@") + maxSize;
        view.setTag(key);
        Bitmap cached = mem.get(key);
        if (cached != null) {
            view.setImageBitmap(cached);
            return;
        }
        view.setImageBitmap(null);
        synchronized (inFlight) {
            List<ImageView> waiters = inFlight.get(key);
            if (waiters != null) {
                if (!waiters.contains(view)) waiters.add(view);
                return; // ya se está descargando: no duplicar trabajo
            }
            waiters = new ArrayList<>();
            waiters.add(view);
            inFlight.put(key, waiters);
        }
        pool.execute(new Runnable() {
            @Override public void run() {
                Bitmap bmp = null;
                try {
                    bmp = loadSync(url, maxSize);
                } catch (Exception ignored) { }
                final Bitmap result = bmp;
                final List<ImageView> waiters;
                synchronized (inFlight) {
                    waiters = inFlight.remove(key);
                }
                if (result == null || waiters == null) return;
                mem.put(key, result);
                main.post(new Runnable() {
                    @Override public void run() {
                        for (ImageView v : waiters) {
                            if (key.equals(v.getTag())) v.setImageBitmap(result);
                        }
                    }
                });
            }
        });
    }

    /** ¿La miniatura de esa URL ya está en la caché de disco? */
    public boolean isDiskCached(String url) {
        if (url == null || url.isEmpty()) return false;
        File f = new File(dir, md5(url));
        return f.exists() && f.length() > 0;
    }

    /** Bytes reales que ocupan las miniaturas en disco. */
    public long diskCacheBytes() {
        long total = 0;
        File[] files = dir.listFiles();
        if (files != null) {
            for (File f : files) if (f.isFile()) total += f.length();
        }
        return total;
    }

    /** Borra miniaturas de disco y memoria (solo caché de imágenes). */
    public void clearDiskCache() {
        mem.evictAll();
        File[] files = dir.listFiles();
        if (files != null) {
            for (File f : files) {
                //noinspection ResultOfMethodCallIgnored
                if (f.isFile()) f.delete();
            }
        }
    }

    /** Poda la caché de disco si pasa el tope, de más antigua a nueva. */
    private void trimDiskCacheIfNeeded() {
        synchronized (this) {
            if (++downloadsSinceTrim < 64) return;
            downloadsSinceTrim = 0;
        }
        File[] files = dir.listFiles();
        if (files == null) return;
        long total = 0;
        for (File f : files) if (f.isFile()) total += f.length();
        if (total <= MAX_DISK_BYTES) return;
        Arrays.sort(files, new Comparator<File>() {
            @Override public int compare(File a, File b) {
                return Long.compare(a.lastModified(), b.lastModified());
            }
        });
        for (File f : files) {
            if (total <= MAX_DISK_BYTES * 3 / 4) break;
            long len = f.length();
            //noinspection ResultOfMethodCallIgnored
            if (f.isFile() && f.delete()) total -= len;
        }
    }

    /** Miniatura de una imagen local (URI SAF) con caché en memoria. */
    public void loadUri(final Context ctx, final String uriString,
                        final ImageView view) {
        if (uriString == null || uriString.isEmpty() || view == null) return;
        final String key = I18n.t("local:") + uriString;
        view.setTag(key);
        Bitmap cached = mem.get(key);
        if (cached != null) {
            view.setImageBitmap(cached);
            return;
        }
        view.setImageBitmap(null);
        synchronized (inFlight) {
            List<ImageView> waiters = inFlight.get(key);
            if (waiters != null) {
                if (!waiters.contains(view)) waiters.add(view);
                return;
            }
            waiters = new ArrayList<>();
            waiters.add(view);
            inFlight.put(key, waiters);
        }
        pool.execute(new Runnable() {
            @Override public void run() {
                final Bitmap bmp = decodeUri(ctx, uriString, GRID_SIZE);
                final List<ImageView> waiters;
                synchronized (inFlight) {
                    waiters = inFlight.remove(key);
                }
                if (bmp == null || waiters == null) return;
                mem.put(key, bmp);
                main.post(new Runnable() {
                    @Override public void run() {
                        for (ImageView v : waiters) {
                            if (key.equals(v.getTag())) v.setImageBitmap(bmp);
                        }
                    }
                });
            }
        });
    }

    /** Muestreo por dimensión máxima (también en panorámicas/verticales). */
    static int sampleSize(int width, int height, int maxSize) {
        int sample = 1;
        int max = Math.max(width, height);
        while (max / (sample * 2) >= maxSize) sample *= 2;
        return sample;
    }

    /** Decodifica una imagen local con muestreo; null si ya no existe. */
    public static Bitmap decodeUri(Context ctx, String uriString, int maxSize) {
        InputStream in = null;
        try {
            Uri uri = Uri.parse(uriString);
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            in = ctx.getContentResolver().openInputStream(uri);
            if (in == null) return null;
            BitmapFactory.decodeStream(in, null, bounds);
            in.close();
            in = null;
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, maxSize);
            in = ctx.getContentResolver().openInputStream(uri);
            if (in == null) return null;
            Bitmap bmp = BitmapFactory.decodeStream(in, null, opts);
            in.close();
            return bmp;
        } catch (Exception e) {
            if (in != null) {
                try { in.close(); } catch (Exception ignored) { }
            }
            return null;
        }
    }

    /** Descarga (o lee de caché de disco) y decodifica con muestreo. */
    public Bitmap loadSync(String url, int maxSize) {
        try {
            File f = new File(dir, md5(url));
            byte[] data = null;
            if (f.exists() && f.length() > 0) {
                data = readAll(new FileInputStream(f), MAX_DOWNLOAD_BYTES);
            }
            if (data == null) {
                data = download(url);
                if (data == null) return null;
                writeAtomically(f, data);
                trimDiskCacheIfNeeded();
            }
            Bitmap bmp = decodeSampled(data, maxSize);
            if (bmp == null) {
                // Miniatura corrupta: fuera, para no reintentarla siempre.
                //noinspection ResultOfMethodCallIgnored
                f.delete();
            }
            return bmp;
        } catch (Exception e) {
            return null;
        }
    }

    static Bitmap decodeSampled(byte[] data, int maxSize) {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(data, 0, data.length, bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, maxSize);
        return BitmapFactory.decodeByteArray(data, 0, data.length, opts);
    }

    /**
     * Imagen grande para crear el sticker, decodificada con tope de
     * tamaño y de bytes (nunca el original entero en memoria).
     */
    public static Bitmap downloadBitmap(String url) {
        return downloadBitmap(url, 1024);
    }

    public static Bitmap downloadBitmap(String url, int maxSize) {
        try {
            byte[] data = download(url);
            return data == null ? null : decodeSampled(data, maxSize);
        } catch (Exception e) {
            return null;
        }
    }

    private static void writeAtomically(File target, byte[] data) {
        try {
            File tmp = new File(target.getParentFile(),
                    target.getName() + I18n.t(".") + Thread.currentThread().getId() + I18n.t(".tmp"));
            FileOutputStream out = new FileOutputStream(tmp);
            out.write(data);
            out.close();
            if (!tmp.renameTo(target)) {
                //noinspection ResultOfMethodCallIgnored
                tmp.delete();
            }
        } catch (Exception ignored) { }
    }

    private static byte[] download(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        c.setRequestProperty(I18n.t("User-Agent"), PinterestClient.WEB_UA);
        c.setRequestProperty(I18n.t("Referer"), Config.PINTEREST_BASE_URL);
        int code = c.getResponseCode();
        if (code < 200 || code >= 300) {
            c.disconnect();
            return null;
        }
        byte[] data = readAll(c.getInputStream(), MAX_DOWNLOAD_BYTES);
        c.disconnect();
        return data;
    }

    private static byte[] readAll(InputStream in, int maxBytes) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        int n;
        while ((n = in.read(buf)) > 0) {
            out.write(buf, 0, n);
            if (out.size() > maxBytes) {
                in.close();
                return null;
            }
        }
        in.close();
        return out.toByteArray();
    }

    private static String md5(String s) {
        try {
            MessageDigest md = MessageDigest.getInstance(I18n.t("MD5"));
            byte[] d = md.digest(s.getBytes(I18n.t("UTF-8")));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format(I18n.t("%02x"), b));
            return sb.toString();
        } catch (Exception e) {
            return String.valueOf(Math.abs(s.hashCode()));
        }
    }
}
