package es.z.memestickers;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.UriMatcher;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;

import java.io.File;
import java.io.FileNotFoundException;
import java.util.List;

/**
 * Proveedor oficial de paquetes de stickers para WhatsApp.
 * Rutas: metadata, metadata/<id>, stickers/<id>, stickers_asset/<id>/<archivo>.
 */
public class StickerContentProvider extends ContentProvider {
    public static final String AUTHORITY = "es.z.memestickers.stickercontentprovider";

    private static final int METADATA = 1;
    private static final int METADATA_ID = 2;
    private static final int STICKERS = 3;
    private static final int ASSET = 4;

    private static final String[] METADATA_COLUMNS = {
            I18n.t("sticker_pack_identifier"),
            I18n.t("sticker_pack_name"),
            I18n.t("sticker_pack_publisher"),
            I18n.t("sticker_pack_icon"),
            I18n.t("android_play_store_link"),
            I18n.t("ios_app_download_link"),
            I18n.t("sticker_pack_publisher_email"),
            I18n.t("sticker_pack_publisher_website"),
            I18n.t("sticker_pack_privacy_policy_website"),
            I18n.t("sticker_pack_license_agreement_website"),
            I18n.t("image_data_version"),
            I18n.t("whatsapp_will_not_cache_stickers"),
            I18n.t("animated_sticker_pack"),
    };

    private static final String[] STICKER_COLUMNS = {
            I18n.t("sticker_file_name"),
            I18n.t("sticker_emoji"),
            I18n.t("sticker_accessibility_label"),
    };

    private final UriMatcher matcher = new UriMatcher(UriMatcher.NO_MATCH);
    private PackStore store;

    @Override
    public boolean onCreate() {
        matcher.addURI(AUTHORITY, I18n.t("metadata"), METADATA);
        matcher.addURI(AUTHORITY, I18n.t("metadata/*"), METADATA_ID);
        matcher.addURI(AUTHORITY, I18n.t("stickers/*"), STICKERS);
        matcher.addURI(AUTHORITY, I18n.t("stickers_asset/*/*"), ASSET);
        if (getContext() != null) store = new PackStore(getContext());
        return true;
    }

    private PackStore store() {
        if (store == null && getContext() != null) store = new PackStore(getContext());
        return store;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection,
                        String[] selectionArgs, String sortOrder) {
        PackStore s = store();
        if (s == null) return null;
        switch (matcher.match(uri)) {
            case METADATA: {
                MatrixCursor cursor = new MatrixCursor(METADATA_COLUMNS);
                for (PackStore.Pack p : s.listPacks()) addMetadataRow(cursor, p);
                return cursor;
            }
            case METADATA_ID: {
                MatrixCursor cursor = new MatrixCursor(METADATA_COLUMNS);
                PackStore.Pack p = s.readPack(uri.getLastPathSegment());
                if (p != null) addMetadataRow(cursor, p);
                return cursor;
            }
            case STICKERS: {
                MatrixCursor cursor = new MatrixCursor(STICKER_COLUMNS);
                PackStore.Pack p = s.readPack(uri.getLastPathSegment());
                if (p != null) {
                    for (int i = 0; i < p.files.size(); i++) {
                        String emoji = i < p.emojis.size() ? p.emojis.get(i) : I18n.t("😂");
                        cursor.addRow(new Object[]{p.files.get(i), emoji, p.name});
                    }
                }
                return cursor;
            }
            default:
                throw new IllegalArgumentException(I18n.t("URI no válida: ") + uri);
        }
    }

    private void addMetadataRow(MatrixCursor cursor, PackStore.Pack p) {
        cursor.addRow(new Object[]{
                p.id,
                p.name,
                Config.PUBLISHER,
                PackStore.TRAY_FILE,
                I18n.t(""), // android_play_store_link
                I18n.t(""), // ios_app_download_link
                I18n.t(""), // publisher_email
                I18n.t(""), // publisher_website
                I18n.t(""), // privacy_policy_website
                I18n.t(""), // license_agreement_website
                I18n.t("1"), // image_data_version
                0,   // whatsapp_will_not_cache_stickers
                p.animated ? 1 : 0,   // animated_sticker_pack
        });
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (matcher.match(uri) != ASSET) {
            throw new IllegalArgumentException(I18n.t("URI no válida: ") + uri);
        }
        List<String> seg = uri.getPathSegments();
        // stickers_asset/<pack_id>/<archivo>
        if (seg.size() != 3) throw new FileNotFoundException(I18n.t("Ruta incompleta"));
        String packId = PackStore.sanitizeId(seg.get(1));
        String fileName = new File(seg.get(2)).getName(); // sin traversal
        PackStore s = store();
        if (s == null) throw new FileNotFoundException(I18n.t("Sin contexto"));
        File f = new File(s.packDir(packId), fileName);
        if (!f.exists()) throw new FileNotFoundException(fileName);
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public String getType(Uri uri) {
        switch (matcher.match(uri)) {
            case METADATA:
            case METADATA_ID:
                return I18n.t("vnd.android.cursor.dir/vnd.") + AUTHORITY + I18n.t(".metadata");
            case STICKERS:
                return I18n.t("vnd.android.cursor.dir/vnd.") + AUTHORITY + I18n.t(".stickers");
            case ASSET:
                String name = uri.getLastPathSegment();
                if (name != null && name.endsWith(I18n.t(".png"))) return I18n.t("image/png");
                return I18n.t("image/webp");
            default:
                return null;
        }
    }

    @Override public Uri insert(Uri uri, ContentValues values) { return null; }
    @Override public int delete(Uri uri, String s, String[] a) { return 0; }
    @Override public int update(Uri uri, ContentValues v, String s, String[] a) { return 0; }
}
