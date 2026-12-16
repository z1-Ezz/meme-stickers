package es.z.memestickers;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Carpetas/paquetes de stickers guardados en files/packs/<id>/ con
 * meta.json, tray.png y los .webp 512x512 que WhatsApp exige.
 */
public class PackStore {
    public static final String TRAY_FILE = "tray.png";

    public static class Pack {
        public String id = I18n.t("");
        public String name = I18n.t("");
        /** WhatsApp separa paquetes animados y estáticos: nunca se mezclan. */
        public boolean animated = false;
        public List<String> files = new ArrayList<>();
        public List<String> emojis = new ArrayList<>();
    }

    private final File root;

    public PackStore(Context ctx) {
        root = new File(ctx.getFilesDir(), I18n.t("packs"));
        //noinspection ResultOfMethodCallIgnored
        root.mkdirs();
    }

    public File packDir(String id) { return new File(root, sanitizeId(id)); }

    /**
     * Id único por paquete: en carpeta mixta se crean dos seguidos
     * (estático y animado, mismo nombre) y no pueden compartir carpeta
     * aunque caigan en el mismo milisegundo.
     */
    private static String newPackId() {
        return I18n.t("pack_") + Long.toString(System.currentTimeMillis(), 36)
                + I18n.t("_")
                + Integer.toString((int) (Math.random() * 1679616), 36);
    }

    public static String sanitizeId(String id) {
        return id == null ? I18n.t("") : id.replaceAll(I18n.t("[^A-Za-z0-9_]"), I18n.t("_"));
    }

    /** Crea el paquete a partir de los bitmaps ya descargados. */
    public Pack createPack(String name, List<Bitmap> bitmaps) throws Exception {
        String id = newPackId();
        File dir = packDir(id);
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
        Pack pack = new Pack();
        pack.id = id;
        pack.name = name;
        for (int i = 0; i < bitmaps.size(); i++) {
            String fileName = String.format(Locale.US, I18n.t("%02d.webp"), i + 1);
            byte[] webp = makeStickerWebp(bitmaps.get(i));
            write(new File(dir, fileName), webp);
            pack.files.add(fileName);
            pack.emojis.add(I18n.t("😂"));
        }
        write(new File(dir, TRAY_FILE), makeTrayPng(bitmaps.get(0)));
        JSONObject meta = new JSONObject();
        meta.put(I18n.t("id"), pack.id);
        meta.put(I18n.t("name"), pack.name);
        meta.put(I18n.t("publisher"), Config.PUBLISHER);
        meta.put(I18n.t("animated"), pack.animated);
        meta.put(I18n.t("files"), new JSONArray(pack.files));
        meta.put(I18n.t("emojis"), new JSONArray(pack.emojis));
        write(new File(dir, I18n.t("meta.json")), meta.toString().getBytes(StandardCharsets.UTF_8));
        return pack;
    }

    /**
     * Crea un paquete animado copiando los WebP animados ya convertidos
     * de la biblioteca GIF (512x512, <=500 KB, <=10 s). Tray estático.
     */
    public Pack createAnimatedPack(String name, List<File> animatedWebps,
                                   Bitmap traySource) throws Exception {
        String id = newPackId();
        File dir = packDir(id);
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
        Pack pack = new Pack();
        pack.id = id;
        pack.name = name;
        pack.animated = true;
        for (int i = 0; i < animatedWebps.size(); i++) {
            byte[] bytes = java.nio.file.Files.readAllBytes(animatedWebps.get(i).toPath());
            if (!WebpMuxer.isAnimatedWebp(bytes)) throw new Exception("webp no animado");
            String fileName = String.format(Locale.US, I18n.t("%02d.webp"), i + 1);
            write(new File(dir, fileName), bytes);
            pack.files.add(fileName);
            pack.emojis.add(I18n.t("😂"));
        }
        write(new File(dir, TRAY_FILE), makeTrayPng(traySource));
        JSONObject meta = new JSONObject();
        meta.put(I18n.t("id"), pack.id);
        meta.put(I18n.t("name"), pack.name);
        meta.put(I18n.t("publisher"), Config.PUBLISHER);
        meta.put(I18n.t("animated"), true);
        meta.put(I18n.t("files"), new JSONArray(pack.files));
        meta.put(I18n.t("emojis"), new JSONArray(pack.emojis));
        write(new File(dir, I18n.t("meta.json")), meta.toString().getBytes(StandardCharsets.UTF_8));
        return pack;
    }

    private static void copyFile(File src, File dst) throws Exception {
        FileInputStream in = new FileInputStream(src);
        FileOutputStream out = new FileOutputStream(dst);
        byte[] buf = new byte[32768];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close();
        out.close();
    }

    public List<Pack> listPacks() {
        List<Pack> out = new ArrayList<>();
        File[] dirs = root.listFiles();
        if (dirs == null) return out;
        for (File d : dirs) {
            if (!d.isDirectory()) continue;
            Pack p = readPack(d.getName());
            if (p != null) out.add(p);
        }
        return out;
    }

    public Pack readPack(String id) {
        try {
            File meta = new File(packDir(id), I18n.t("meta.json"));
            if (!meta.exists()) return null;
            byte[] buf = new byte[(int) meta.length()];
            FileInputStream in = new FileInputStream(meta);
            int off = 0, n;
            while (off < buf.length && (n = in.read(buf, off, buf.length - off)) > 0) off += n;
            in.close();
            JSONObject o = new JSONObject(new String(buf, StandardCharsets.UTF_8));
            Pack p = new Pack();
            p.id = o.optString(I18n.t("id"), id);
            p.name = o.optString(I18n.t("name"), I18n.t(""));
            p.animated = o.optBoolean(I18n.t("animated"), false);
            JSONArray files = o.optJSONArray(I18n.t("files"));
            JSONArray emojis = o.optJSONArray(I18n.t("emojis"));
            if (files != null) for (int i = 0; i < files.length(); i++) p.files.add(files.optString(i));
            if (emojis != null) for (int i = 0; i < emojis.length(); i++) p.emojis.add(emojis.optString(i));
            return p.files.isEmpty() ? null : p;
        } catch (Exception e) {
            return null;
        }
    }

    private static void write(File f, byte[] data) throws Exception {
        FileOutputStream out = new FileOutputStream(f);
        out.write(data);
        out.close();
    }

    /** WebP 512x512 exacto, fondo transparente, margen 16, menos de 100 KB. */
    static byte[] makeStickerWebp(Bitmap src) {
        int[] boxes = {480, 440, 400, 352};
        for (int box : boxes) {
            Bitmap canvas = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(canvas);
            drawFit(c, src, 512, box);
            for (int q = 90; q >= 30; q -= 10) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                canvas.compress(Bitmap.CompressFormat.WEBP, q, out);
                if (out.size() < 100 * 1024) return out.toByteArray();
            }
        }
        Bitmap canvas = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888);
        drawFit(new Canvas(canvas), src, 512, 320);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        canvas.compress(Bitmap.CompressFormat.WEBP, 25, out);
        return out.toByteArray();
    }

    /** Tray 96x96 PNG, menos de 50 KB. */
    static byte[] makeTrayPng(Bitmap src) {
        for (int box : new int[]{88, 80, 72}) {
            Bitmap canvas = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888);
            drawFit(new Canvas(canvas), src, 96, box);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            canvas.compress(Bitmap.CompressFormat.PNG, 100, out);
            if (out.size() < 50 * 1024) return out.toByteArray();
        }
        Bitmap small = Bitmap.createScaledBitmap(src, 64, 64, true);
        Bitmap canvas = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888);
        drawFit(new Canvas(canvas), small, 96, 64);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        canvas.compress(Bitmap.CompressFormat.PNG, 100, out);
        return out.toByteArray();
    }

    static void drawFit(Canvas c, Bitmap src, int canvasSize, int box) {
        float scale = Math.min((float) box / src.getWidth(), (float) box / src.getHeight());
        float w = src.getWidth() * scale;
        float h = src.getHeight() * scale;
        float left = (canvasSize - w) / 2f;
        float top = (canvasSize - h) / 2f;
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        c.drawBitmap(src, null, new RectF(left, top, left + w, top + h), paint);
    }
}
