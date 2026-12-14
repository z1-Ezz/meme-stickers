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
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Miniaturas con caché en memoria y disco. */
public class ImageLoader {
    private final File dir;
    private final ExecutorService pool = Executors.newFixedThreadPool(4);
    private final Handler main = new Handler(Looper.getMainLooper());
    private final LruCache<String, Bitmap> mem = new LruCache<String, Bitmap>(32 * 1024) {
        @Override protected int sizeOf(String key, Bitmap b) {
            return b.getByteCount() / 1024;
        }
    };

    public ImageLoader(Context ctx) {
        dir = new File(ctx.getCacheDir(), "thumbs");
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
    }

    public void load(final String url, final ImageView view) {
        if (url == null || url.isEmpty()) return;
        view.setTag(url);
        Bitmap cached = mem.get(url);
        if (cached != null) {
            view.setImageBitmap(cached);
            return;
        }
        view.setImageBitmap(null);
        pool.execute(new Runnable() {
            @Override public void run() {
                final Bitmap bmp = loadSync(url, 512);
                if (bmp == null) return;
                mem.put(url, bmp);
                main.post(new Runnable() {
                    @Override public void run() {
                        if (url.equals(view.getTag())) view.setImageBitmap(bmp);
                    }
                });
            }
        });
    }

    /** Miniatura de una imagen local (URI SAF) con caché en memoria. */
    public void loadUri(final Context ctx, final String uriString, final ImageView view) {
        if (uriString == null || uriString.isEmpty()) return;
        final String key = "local:" + uriString;
        view.setTag(key);
        Bitmap cached = mem.get(key);
        if (cached != null) {
            view.setImageBitmap(cached);
            return;
        }
        view.setImageBitmap(null);
        pool.execute(new Runnable() {
            @Override public void run() {
                final Bitmap bmp = decodeUri(ctx, uriString, 512);
                if (bmp == null) return;
                mem.put(key, bmp);
                main.post(new Runnable() {
                    @Override public void run() {
                        if (key.equals(view.getTag())) view.setImageBitmap(bmp);
                    }
                });
            }
        });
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
            int sample = 1;
            while (bounds.outWidth / (sample * 2) >= maxSize
                    && bounds.outHeight / (sample * 2) >= maxSize) sample *= 2;
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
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
                data = readAll(new FileInputStream(f));
            }
            if (data == null) {
                data = download(url);
                if (data == null) return null;
                try {
                    FileOutputStream out = new FileOutputStream(f);
                    out.write(data);
                    out.close();
                } catch (Exception ignored) { }
            }
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, bounds);
            int sample = 1;
            while (bounds.outWidth / (sample * 2) >= maxSize
                    && bounds.outHeight / (sample * 2) >= maxSize) sample *= 2;
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            return BitmapFactory.decodeByteArray(data, 0, data.length, opts);
        } catch (Exception e) {
            return null;
        }
    }

    /** Descarga directa sin caché, para la imagen grande del sticker. */
    public static Bitmap downloadBitmap(String url) {
        try {
            byte[] data = download(url);
            if (data == null) return null;
            return BitmapFactory.decodeByteArray(data, 0, data.length);
        } catch (Exception e) {
            return null;
        }
    }

    private static byte[] download(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        c.setRequestProperty("User-Agent",
                "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/131.0 Mobile Safari/537.36");
        c.setRequestProperty("Referer", Config.PINTEREST_BASE_URL);
        int code = c.getResponseCode();
        if (code < 200 || code >= 300) {
            c.disconnect();
            return null;
        }
        byte[] data = readAll(c.getInputStream());
        c.disconnect();
        return data;
    }

    private static byte[] readAll(InputStream in) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close();
        return out.toByteArray();
    }

    private static String md5(String s) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] d = md.digest(s.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return String.valueOf(Math.abs(s.hashCode()));
        }
    }
}
