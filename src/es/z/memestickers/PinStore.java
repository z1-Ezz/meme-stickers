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
 * Caché local de pines por tablero (un JSON en files/ por tablero),
 * estado de paginación por tablero y tablero elegido.
 *
 * No hay tablero por defecto: en una instalación nueva {@link #getBoard()}
 * devuelve null y la app muestra la bienvenida para pegar un enlace o
 * iniciar sesión. Al actualizar desde versiones anteriores se conserva
 * todo lo guardado: si ya había tablero elegido se usa ese, y si la app
 * venía del antiguo tablero precargado (caché o claves de paginación
 * antiguas sin selección guardada), ese tablero queda guardado como
 * elegido para no perder ni la caché ni el punto de paginación. Nada se
 * borra en la migración: sesión, packs, GIF, carpetas locales,
 * exportados y ajustes viven en sus propios almacenes y no se tocan.
 */
public class PinStore {
    private final File filesDir;
    private final SharedPreferences prefs;
    private BoardRef board; // null = primera vez, aún sin tablero

    public PinStore(Context ctx) {
        this.filesDir = ctx.getFilesDir();
        this.prefs = ctx.getSharedPreferences("estado", Context.MODE_PRIVATE);
        this.board = loadSelectedBoard();
        if (board == null && hasLegacyBoardData()) {
            // Actualización desde el antiguo tablero precargado: se
            // guarda como elegido (con su caché) en vez de perderlo.
            board = BoardRef.exampleBoard();
            persistSelection(board);
        }
        migrateLegacyCache();
    }

    // ---------- Tablero seleccionado ----------

    /** Tablero en uso, o null si aún no se ha elegido ninguno. */
    public BoardRef getBoard() { return board; }

    public boolean hasBoard() { return board != null && board.isValid(); }

    public void setBoard(BoardRef newBoard) {
        if (newBoard == null || !newBoard.isValid()) return;
        board = newBoard;
        persistSelection(newBoard);
        if (!newBoard.boardId.isEmpty()) setBoardId(newBoard.boardId);
        if (newBoard.pinCount > 0) setTotal(newBoard.pinCount);
    }

    private void persistSelection(BoardRef b) {
        prefs.edit()
                .putString("sel_username", b.username)
                .putString("sel_slug", b.slug)
                .putString("sel_name", b.displayName())
                .putString("sel_board_id", b.boardId)
                .apply();
    }

    private BoardRef loadSelectedBoard() {
        String username = prefs.getString("sel_username", "");
        String slug = prefs.getString("sel_slug", "");
        if (username == null || username.isEmpty()
                || slug == null || slug.isEmpty()) {
            return null;
        }
        BoardRef b = new BoardRef(username, slug,
                prefs.getString("sel_name", slug));
        b.boardId = prefs.getString("sel_board_id", "");
        if (b.boardId == null) b.boardId = "";
        return b;
    }

    /**
     * ¿Hay datos del antiguo tablero precargado (antes de que existiera
     * selección guardada)? Caché de pines o claves de paginación v1.1.x.
     * Solo entonces se restaura ese tablero al actualizar; en una
     * instalación nueva no hay nada de esto y se pide elegir.
     */
    private boolean hasLegacyBoardData() {
        if (prefs.contains("board_id") || prefs.contains("bookmark")
                || prefs.contains("total") || prefs.contains("fin")) {
            return true;
        }
        File[] files = filesDir.listFiles();
        if (files == null) return false;
        for (File f : files) {
            String n = f.getName();
            if (f.isFile() && f.length() > 0
                    && (n.equals("pins.json")
                    || (n.startsWith("pins-") && n.endsWith(".json")))) {
                return true;
            }
        }
        return false;
    }

    /** ¿El tablero en uso es el que traía precargado la app antigua? */
    private boolean isLegacyBoard() {
        return board != null && board.sameBoard(BoardRef.exampleBoard());
    }

    private File cacheFile() {
        return board == null ? null : new File(filesDir, board.cacheFileName());
    }

    /**
     * Copia pins.json (v1.1.x) a la caché de su tablero si aún no existe.
     * La copia, no la mueve: el original queda intacto.
     */
    private void migrateLegacyCache() {
        if (!isLegacyBoard()) return;
        try {
            File legacy = new File(filesDir, "pins.json");
            File target = cacheFile();
            if (!legacy.exists() || target == null || target.exists()) return;
            FileInputStream in = new FileInputStream(legacy);
            FileOutputStream out = new FileOutputStream(target);
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            in.close();
            out.close();
        } catch (Exception ignored) { }
    }

    // ---------- Cuenta de Pinterest (para listar tus tableros) ----------

    /** Usuario de la sesión, si ya se descubrió; "" si aún no. */
    public String getAccountUsername() {
        String u = prefs.getString("account_username", "");
        return u == null ? "" : u;
    }

    public void clearAccountUsername() {
        prefs.edit().remove("account_username").apply();
    }

    public void setAccountUsername(String username) {
        if (username == null || username.trim().isEmpty()) return;
        prefs.edit().putString("account_username", username.trim()).apply();
    }

    // ---------- Pines ----------

    public synchronized List<Pin> load() {
        List<Pin> out = new ArrayList<>();
        File file = cacheFile();
        if (file == null) return out;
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
                if (!p.fullUrl.isEmpty() || !p.thumbUrl.isEmpty() || p.isLocal()) out.add(p);
            }
        } catch (Exception ignored) { }
        // Cero duplicados antes de entrar: si la caché traía pines
        // repetidos (versiones/fuentes anteriores), se limpian y la
        // caché queda reescrita ya sin duplicados.
        int removed = PinMerge.dedupe(out);
        PinMerge.sort(out);
        if (removed > 0) save(out);
        return out;
    }

    public synchronized void save(List<Pin> pins) {
        PinMerge.dedupe(pins); // la caché nunca guarda duplicados
        File file = cacheFile();
        if (file == null) return;
        try {
            JSONArray arr = new JSONArray();
            for (Pin p : pins) arr.put(p.toJson());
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

    private String key(String name) {
        return board == null ? "" : board.prefsPrefix() + name;
    }

    public String getBoardId() {
        if (board == null) return "";
        String id = prefs.getString(key("board_id"), "");
        if ((id == null || id.isEmpty()) && isLegacyBoard()) {
            id = prefs.getString("board_id", ""); // clave antigua v1.1.x
        }
        if ((id == null || id.isEmpty()) && board.boardId != null) id = board.boardId;
        return id == null ? "" : id;
    }

    public void setBoardId(String id) {
        if (board == null) return;
        prefs.edit().putString(key("board_id"), id == null ? "" : id).apply();
        if (id != null && !id.isEmpty()) board.boardId = id;
    }

    public int getTotal() {
        if (board == null) return 0;
        int total = prefs.getInt(key("total"), 0);
        if (total == 0 && isLegacyBoard()) {
            total = prefs.getInt("total", 0); // clave antigua v1.1.x
        }
        if (total == 0) total = board.pinCount;
        return total;
    }

    public void setTotal(int t) {
        if (board != null && t > 0) {
            prefs.edit().putInt(key("total"), t).apply();
            board.pinCount = t;
        }
    }

    public String getBookmark() {
        if (board == null) return "";
        String b = prefs.getString(key("bookmark"), null);
        if (b == null && isLegacyBoard()) b = prefs.getString("bookmark", "");
        return b == null ? "" : b;
    }

    public void setBookmark(String b) {
        if (board == null) return;
        prefs.edit().putString(key("bookmark"), b == null ? "" : b).apply();
    }

    public boolean isReachedEnd() {
        if (board == null) return false;
        if (prefs.contains(key("fin"))) return prefs.getBoolean(key("fin"), false);
        return isLegacyBoard() && prefs.getBoolean("fin", false);
    }

    /**
     * Al borrar la caché de todos los tableros, resetea también su
     * paginación (bookmark/fin) para que ninguno quede «completo» sin
     * pines. Conserva board_id y totales, que siguen siendo válidos.
     */
    public void clearPaginationForAllBoards() {
        SharedPreferences.Editor ed = prefs.edit();
        for (String key : prefs.getAll().keySet()) {
            if (key.startsWith("board:")
                    && (key.endsWith(":bookmark") || key.endsWith(":fin"))) {
                ed.remove(key);
            }
        }
        ed.remove("bookmark").remove("fin").apply();
    }

    public void setReachedEnd(boolean v) {
        if (board == null) return;
        prefs.edit().putBoolean(key("fin"), v).apply();
    }
}
