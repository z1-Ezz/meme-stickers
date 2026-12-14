package es.z.memestickers;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Carpetas locales elegidas con el selector del sistema (SAF,
 * ACTION_OPEN_DOCUMENT_TREE): permiso persistente solo sobre cada
 * carpeta elegida, sin permisos peligrosos de almacenamiento.
 * Escanea imágenes (a la rejilla de stickers) y GIF/vídeos cortos
 * (a la biblioteca GIF), con límites razonables de profundidad y
 * número de archivos. URIs que ya no existen no rompen nada.
 */
public class LocalFolderStore {
    private static final int MAX_DEPTH = 6;
    private static final int MAX_FILES = 2000;
    private static final int MAX_DIRS = 300;

    /** Un GIF/vídeo local pendiente de importar a la biblioteca GIF. */
    public static class LocalMedia {
        public String uri = "";
        public String name = "";
        public long size = 0;
        public long lastModified = 0;
        public int kind = LocalFiles.KIND_OTHER;

        public String sourceKey() {
            return LocalFiles.gifSourceKey(uri, name, size);
        }
    }

    public static class FolderScan {
        public String treeUri = "";
        public String name = "";
        public final List<Pin> images = new ArrayList<>();
        public final List<LocalMedia> animated = new ArrayList<>();
        public boolean readable = true;
    }

    private final Context ctx;
    private final SharedPreferences prefs;

    public LocalFolderStore(Context ctx) {
        this.ctx = ctx.getApplicationContext();
        this.prefs = ctx.getSharedPreferences("estado", Context.MODE_PRIVATE);
    }

    public List<String> folderUris() {
        Set<String> set = prefs.getStringSet("local_folders", null);
        return set == null ? new ArrayList<String>() : new ArrayList<>(set);
    }

    public boolean hasFolders() {
        return !folderUris().isEmpty();
    }

    /** Guarda la carpeta y toma el permiso persistente de lectura. */
    public void addFolder(Uri treeUri) {
        try {
            ctx.getContentResolver().takePersistableUriPermission(treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Exception ignored) { }
        Set<String> set = new LinkedHashSet<>(folderUris());
        set.add(treeUri.toString());
        prefs.edit().putStringSet("local_folders", set).apply();
    }

    /** Quita la carpeta y libera su permiso persistente. */
    public void removeFolder(String treeUri) {
        try {
            ctx.getContentResolver().releasePersistableUriPermission(
                    Uri.parse(treeUri), Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Exception ignored) { }
        Set<String> set = new LinkedHashSet<>(folderUris());
        set.remove(treeUri);
        prefs.edit().putStringSet("local_folders", set)
                .remove(countKey(treeUri)).apply();
    }

    private String countKey(String treeUri) {
        return "local_count:" + treeUri.hashCode();
    }

    public void saveCounts(FolderScan scan) {
        prefs.edit().putString(countKey(scan.treeUri),
                scan.name + "\n" + scan.images.size() + "\n" + scan.animated.size())
                .apply();
    }

    /** «nombre · N imágenes · M GIF» guardado del último escaneo. */
    public String countsLabel(String treeUri) {
        String raw = prefs.getString(countKey(treeUri), "");
        if (raw == null || raw.isEmpty()) return "sin escanear todavía";
        String[] parts = raw.split("\n");
        if (parts.length < 3) return "sin escanear todavía";
        return parts[1] + " imágenes · " + parts[2] + " GIF/vídeos";
    }

    public String folderName(String treeUri) {
        String raw = prefs.getString(countKey(treeUri), "");
        if (raw != null && raw.contains("\n")) return raw.split("\n")[0];
        return queryName(Uri.parse(treeUri));
    }

    private String queryName(Uri treeUri) {
        Cursor cursor = null;
        try {
            String docId = DocumentsContract.getTreeDocumentId(treeUri);
            Uri docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId);
            cursor = ctx.getContentResolver().query(docUri,
                    new String[]{DocumentsContract.Document.COLUMN_DISPLAY_NAME},
                    null, null, null);
            if (cursor != null && cursor.moveToFirst()) {
                String name = cursor.getString(0);
                if (name != null && !name.isEmpty()) return name;
            }
        } catch (Exception ignored) { }
        finally {
            if (cursor != null) cursor.close();
        }
        return "Carpeta local";
    }

    /** Escanea una carpeta (llamar fuera del hilo UI). */
    public FolderScan scan(String treeUriString) {
        FolderScan scan = new FolderScan();
        scan.treeUri = treeUriString;
        try {
            Uri treeUri = Uri.parse(treeUriString);
            scan.name = queryName(treeUri);
            String rootId = DocumentsContract.getTreeDocumentId(treeUri);
            int[] budget = {MAX_FILES, MAX_DIRS};
            scanDir(treeUri, rootId, 0, scan, budget);
        } catch (Exception e) {
            scan.readable = false;
        }
        saveCounts(scan);
        return scan;
    }

    private void scanDir(Uri treeUri, String parentId, int depth,
                         FolderScan scan, int[] budget) {
        if (depth > MAX_DEPTH || budget[0] <= 0 || budget[1] <= 0) return;
        budget[1]--;
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(
                treeUri, parentId);
        Cursor cursor = null;
        try {
            cursor = ctx.getContentResolver().query(children, new String[]{
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE,
                    DocumentsContract.Document.COLUMN_LAST_MODIFIED,
                    DocumentsContract.Document.COLUMN_SIZE,
            }, null, null, null);
            if (cursor == null) {
                scan.readable = false;
                return;
            }
            List<String> subDirs = new ArrayList<>();
            while (cursor.moveToNext() && budget[0] > 0) {
                String docId = cursor.getString(0);
                String name = cursor.getString(1);
                String mime = cursor.getString(2);
                long modified = cursor.isNull(3) ? 0 : cursor.getLong(3);
                long size = cursor.isNull(4) ? 0 : cursor.getLong(4);
                if (docId == null) continue;
                if (DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)) {
                    subDirs.add(docId);
                    continue;
                }
                int kind = LocalFiles.classify(name, mime);
                if (kind == LocalFiles.KIND_OTHER) continue;
                budget[0]--;
                Uri docUri = DocumentsContract.buildDocumentUriUsingTree(
                        treeUri, docId);
                if (kind == LocalFiles.KIND_IMAGE) {
                    Pin pin = new Pin();
                    pin.id = "local:" + docUri.toString();
                    pin.localUri = docUri.toString();
                    pin.createdAt = modified;
                    scan.images.add(pin);
                } else {
                    LocalMedia media = new LocalMedia();
                    media.uri = docUri.toString();
                    media.name = name == null ? "" : name;
                    media.size = size;
                    media.lastModified = modified;
                    media.kind = kind;
                    scan.animated.add(media);
                }
            }
            for (String sub : subDirs) {
                scanDir(treeUri, sub, depth + 1, scan, budget);
            }
        } catch (Exception e) {
            scan.readable = false;
        } finally {
            if (cursor != null) cursor.close();
        }
    }
}
