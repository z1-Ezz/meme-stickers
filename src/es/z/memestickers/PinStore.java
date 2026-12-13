package es.z.memestickers;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Caché local de pines (JSON en files/) y estado de paginación. */
public class PinStore {
    private final File file;
    private final SharedPreferences prefs;

    public PinStore(Context ctx) {
        this.file = new File(ctx.getFilesDir(), "pins.json");
        this.prefs = ctx.getSharedPreferences("estado", Context.MODE_PRIVATE);
    }

    public synchronized List<Pin> load() {
        List<Pin> out = new ArrayList<>();
        try {
            if (!file.exists()) return out;
            byte[] buf = new byte[(int) file.length()];
            FileInputStream in = new FileInputStream(file);
            int off = 0, n;
            while (off < buf.length && (n = in.read(buf, off, buf.length - off)) > 0) off += n;
            in.close();
            JSONArray arr = new JSONArray(new String(buf, StandardCharsets.UTF_8));
            for (int i = 0; i < arr.length(); i++) {
                Pin p = Pin.fromJson(arr.getJSONObject(i));
                if (!p.fullUrl.isEmpty() || !p.thumbUrl.isEmpty()) out.add(p);
            }
        } catch (Exception ignored) { }
        sort(out);
        return out;
    }

    public synchronized void save(List<Pin> pins) {
        try {
            JSONArray arr = new JSONArray();
            for (Pin p : pins) arr.put(p.toJson());
            File tmp = new File(file.getParentFile(), "pins.json.tmp");
            FileOutputStream out = new FileOutputStream(tmp);
            out.write(arr.toString().getBytes(StandardCharsets.UTF_8));
            out.close();
            //noinspection ResultOfMethodCallIgnored
            tmp.renameTo(file);
        } catch (Exception ignored) { }
    }

    /** Fusiona pines nuevos sin duplicar; devuelve cuántos son realmente nuevos. */
    public static int merge(List<Pin> base, List<Pin> nuevos) {
        Map<String, Pin> byKey = new HashMap<>();
        for (Pin p : base) byKey.put(p.key(), p);
        int added = 0;
        for (Pin p : nuevos) {
            Pin old = byKey.get(p.key());
            if (old == null) {
                base.add(p);
                byKey.put(p.key(), p);
                added++;
            } else {
                if (old.createdAt == 0 && p.createdAt != 0) old.createdAt = p.createdAt;
                if (old.fullUrl.isEmpty()) old.fullUrl = p.fullUrl;
                if (old.thumbUrl.isEmpty()) old.thumbUrl = p.thumbUrl;
            }
        }
        sort(base);
        return added;
    }

    public static void sort(List<Pin> pins) {
        Collections.sort(pins, new Comparator<Pin>() {
            @Override public int compare(Pin a, Pin b) {
                if (a.createdAt == 0 && b.createdAt == 0) return 0;
                if (a.createdAt == 0) return 1;  // sin fecha, al final
                if (b.createdAt == 0) return -1;
                return Long.compare(b.createdAt, a.createdAt);
            }
        });
    }

    public String getBoardId() { return prefs.getString("board_id", ""); }
    public void setBoardId(String id) { prefs.edit().putString("board_id", id).apply(); }

    public int getTotal() { return prefs.getInt("total", 914); }
    public void setTotal(int t) { if (t > 0) prefs.edit().putInt("total", t).apply(); }

    public String getBookmark() { return prefs.getString("bookmark", ""); }
    public void setBookmark(String b) { prefs.edit().putString("bookmark", b == null ? "" : b).apply(); }

    public boolean isReachedEnd() { return prefs.getBoolean("fin", false); }
    public void setReachedEnd(boolean v) { prefs.edit().putBoolean("fin", v).apply(); }
}
