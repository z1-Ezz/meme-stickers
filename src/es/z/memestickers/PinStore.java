package es.z.memestickers;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Caché local de pines por tablero (un JSON en files/ por tablero) y
 * estado de paginación también por tablero. El tablero elegido en la
 * app se guarda en preferencias; Config.java solo da el por defecto.
 * La caché antigua de un solo tablero (pins.json) se migra copiándola
 * a la del tablero por defecto, sin perderla.
 */
public class PinStore {
    private final File filesDir;
    private final SharedPreferences prefs;
    private BoardRef board;

    public PinStore(Context ctx) {
        this.filesDir = ctx.getFilesDir();
        this.prefs = ctx.getSharedPreferences("estado", Context.MODE_PRIVATE);
        this.board = loadSelectedBoard();
        migrateLegacyCache();
    }

    // ---------- Tablero seleccionado ----------

    public BoardRef getBoard() { return board; }

    public void setBoard(BoardRef newBoard) {
        board = newBoard;
        prefs.edit()
                .putString("sel_username", newBoard.username)
                .putString("sel_slug", newBoard.slug)
                .putString("sel_name", newBoard.displayName())
                .putString("sel_board_id", newBoard.boardId)
                .apply();
        if (!newBoard.boardId.isEmpty()) setBoardId(newBoard.boardId);
        if (newBoard.pinCount > 0) setTotal(newBoard.pinCount);
    }

    private BoardRef loadSelectedBoard() {
        String username = prefs.getString("sel_username", "");
        String slug = prefs.getString("sel_slug", "");
        if (username == null || username.isEmpty() || slug == null || slug.isEmpty()) {
            return BoardRef.defaultBoard();
        }
        BoardRef b = new BoardRef(username, slug,
                prefs.getString("sel_name", slug));
        b.boardId = prefs.getString("sel_board_id", "");
        return b;
    }

    private boolean isDefaultBoard() {
        return board.sameBoard(BoardRef.defaultBoard());
    }

    private File cacheFile() {
        return new File(filesDir, board.cacheFileName());
    }

    /** Copia pins.json (v1.1.x) a la caché del tablero por defecto. */
    private void migrateLegacyCache() {
        try {
            File legacy = new File(filesDir, "pins.json");
            File target = new File(filesDir,
                    BoardRef.defaultBoard().cacheFileName());
            if (!legacy.exists() || target.exists()) return;
            FileInputStream in = new FileInputStream(legacy);
            FileOutputStream out = new FileOutputStream(target);
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            in.close();
            out.close();
        } catch (Exception ignored) { }
    }

    // ---------- Pines ----------

    public synchronized List<Pin> load() {
        List<Pin> out = new ArrayList<>();
        try {
            File file = cacheFile();
            if (!file.exists()) return out;
            byte[] buf = new byte[(int) file.length()];
            FileInputStream in = new FileInputStream(file);
            int off = 0, n;
            while (off < buf.length && (n = in.read(buf, off, buf.length - off)) > 0) off += n;
            in.close();
            JSONArray arr = new JSONArray(new String(buf, StandardCharsets.UTF_8));
            for (int i = 0; i < arr.length(); i++) {
                Pin p = Pin.fromJson(arr.getJSONObject(i));
                if (!p.fullUrl.isEmpty() || !p.thumbUrl.isEmpty() || p.isLocal()) out.add(p);
            }
        } catch (Exception ignored) { }
        PinMerge.sort(out);
        return out;
    }

    public synchronized void save(List<Pin> pins) {
        try {
            JSONArray arr = new JSONArray();
            for (Pin p : pins) arr.put(p.toJson());
            File file = cacheFile();
            File tmp = new File(filesDir, file.getName() + ".tmp");
            FileOutputStream out = new FileOutputStream(tmp);
            out.write(arr.toString().getBytes(StandardCharsets.UTF_8));
            out.close();
            //noinspection ResultOfMethodCallIgnored
            tmp.renameTo(file);
        } catch (Exception ignored) { }
    }

    /** Fusiona pines nuevos sin duplicar; devuelve cuántos son nuevos. */
    public static int merge(List<Pin> base, List<Pin> nuevos) {
        return PinMerge.merge(base, nuevos);
    }

    public static void sort(List<Pin> pins) {
        PinMerge.sort(pins);
    }

    // ---------- Estado de paginación por tablero ----------

    private String key(String name) { return board.prefsPrefix() + name; }

    public String getBoardId() {
        String id = prefs.getString(key("board_id"), "");
        if ((id == null || id.isEmpty()) && isDefaultBoard()) {
            id = prefs.getString("board_id", ""); // clave antigua v1.1.x
        }
        if ((id == null || id.isEmpty()) && board.boardId != null) id = board.boardId;
        return id == null ? "" : id;
    }

    public void setBoardId(String id) {
        prefs.edit().putString(key("board_id"), id == null ? "" : id).apply();
        if (id != null && !id.isEmpty()) board.boardId = id;
    }

    public int getTotal() {
        int total = prefs.getInt(key("total"), 0);
        if (total == 0 && isDefaultBoard()) {
            total = prefs.getInt("total", 914); // clave antigua v1.1.x
        }
        if (total == 0) total = board.pinCount;
        return total;
    }

    public void setTotal(int t) {
        if (t > 0) {
            prefs.edit().putInt(key("total"), t).apply();
            board.pinCount = t;
        }
    }

    public String getBookmark() {
        String b = prefs.getString(key("bookmark"), null);
        if (b == null && isDefaultBoard()) b = prefs.getString("bookmark", "");
        return b == null ? "" : b;
    }

    public void setBookmark(String b) {
        prefs.edit().putString(key("bookmark"), b == null ? "" : b).apply();
    }

    public boolean isReachedEnd() {
        if (prefs.contains(key("fin"))) return prefs.getBoolean(key("fin"), false);
        return isDefaultBoard() && prefs.getBoolean("fin", false);
    }

    public void setReachedEnd(boolean v) {
        prefs.edit().putBoolean(key("fin"), v).apply();
    }
}
