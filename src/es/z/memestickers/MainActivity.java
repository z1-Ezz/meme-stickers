package es.z.memestickers;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.ImageDecoder;
import android.graphics.drawable.AnimatedImageDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.net.Uri;
import android.os.Looper;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextWatcher;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.UnderlineSpan;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.Window;
import android.view.WindowManager;
import android.view.ViewConfiguration;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.webkit.CookieManager;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebResourceRequest;
import android.webkit.WebViewClient;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceResponse;
import android.webkit.ValueCallback;
import android.content.ClipData;
import android.content.ComponentName;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.drawable.Icon;
import android.content.ClipboardManager;
import android.content.res.ColorStateList;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.io.File;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Pantalla única, diseño pastel (fondo blanco/negro/sistema en
 * Ajustes): cabecera con el tablero en uso, filtros por día en una
 * sola línea, rejilla de 2-4 columnas y zona inferior fija (carga,
 * modo GIF, seleccionados y WhatsApp con flecha de exportación) que
 * nunca tapa la rejilla. En modo GIF hay barra para pegar enlaces y
 * carpeta animada separada.
 */
public class MainActivity extends Activity {
    // Paleta pastel siempre (v1.6.0): lo que se elige en Ajustes es
    // solo el fondo —blanco, negro o el del sistema Android— y los
    // tonos pastel se adaptan para leerse sobre negro. Por eso los
    // COL_* ya no son final: applyPalette() los repinta y la UI se
    // reconstruye. COL_CARD_TEXT es el texto sobre tarjetas pastel
    // claras (ayuda, chips, insignias), oscuro en ambos fondos.
    private static int COL_BG = 0xFFFFFFFF;
    private static int COL_SURFACE = 0xFFF7FBFD;
    private static int COL_SURFACE2 = 0xFFF2F7FB;
    private static int COL_BORDER = 0xFFDCE9F2;
    private static int COL_TEXT = 0xFF3D4A63;
    private static int COL_MUTED = 0xFF8A99B0;
    private static int COL_BLUE = 0xFFA8DCF7;
    private static int COL_BLUE_LIGHT = 0xFFD6F0FD;
    private static int COL_BLUE_TEXT = 0xFF2F6F96;
    private static int COL_PEACH = 0xFFFFE3B3;
    private static int COL_PEACH_BORDER = 0xFFFFD28A;
    private static int COL_PEACH_TEXT = 0xFFA86F14;
    private static int COL_LAV = 0xFFDDD6F7;
    private static int COL_LAV_TEXT = 0xFF5F549E;
    private static int COL_MINT = 0xFFCDEEDA;
    private static int COL_MINT_STRONG = 0xFFB9E8C9;
    private static int COL_MINT_TEXT = 0xFF1F7A44;
    private static int COL_MINT_TEXT2 = 0xFF1F7A44;
    private static int COL_PINK = 0xFFFFD6DD;
    private static int COL_PINK_TEXT = 0xFF8A2F42;
    private static final int COL_CARD_TEXT = 0xFF3D4A63;
    /** ¿Fondo negro ahora mismo? (negro elegido o sistema en noche). */
    private boolean darkBg = false;

    /** Repinta la paleta pastel según el fondo elegido. */
    private void applyPalette(boolean dark) {
        darkBg = dark;
        if (dark) {
            COL_BG = 0xFF0F1115;
            COL_SURFACE = 0xFF1B1F27;
            COL_SURFACE2 = 0xFF232936;
            COL_BORDER = 0xFF39435A;
            COL_TEXT = 0xFFF2F5FA;
            COL_MUTED = 0xFFA9B6CC;
            COL_BLUE = 0xFFA8DCF7;
            COL_BLUE_LIGHT = 0xFF2A4A63;
            COL_BLUE_TEXT = 0xFFCDEFFF;
            COL_PEACH = 0xFF6B5226;
            COL_PEACH_BORDER = 0xFFFFD28A;
            COL_PEACH_TEXT = 0xFFFFE3B3;
            COL_LAV = 0xFFDDD6F7;
            COL_LAV_TEXT = 0xFF5F549E;
            COL_MINT = 0xFFCDEEDA;
            COL_MINT_STRONG = 0xFFB9E8C9;
            COL_MINT_TEXT = 0xFF1F7A44;
            COL_MINT_TEXT2 = 0xFF1F7A44;
            COL_PINK = 0xFF6E3542;
            COL_PINK_TEXT = 0xFFFFD6DD;
        } else {
            COL_BG = 0xFFFFFFFF;
            COL_SURFACE = 0xFFF7FBFD;
            COL_SURFACE2 = 0xFFF2F7FB;
            COL_BORDER = 0xFFDCE9F2;
            COL_TEXT = 0xFF3D4A63;
            COL_MUTED = 0xFF8A99B0;
            COL_BLUE = 0xFFA8DCF7;
            COL_BLUE_LIGHT = 0xFFD6F0FD;
            COL_BLUE_TEXT = 0xFF2F6F96;
            COL_PEACH = 0xFFFFE3B3;
            COL_PEACH_BORDER = 0xFFFFD28A;
            COL_PEACH_TEXT = 0xFFA86F14;
            COL_LAV = 0xFFDDD6F7;
            COL_LAV_TEXT = 0xFF5F549E;
            COL_MINT = 0xFFCDEEDA;
            COL_MINT_STRONG = 0xFFB9E8C9;
            COL_MINT_TEXT = 0xFF1F7A44;
            COL_MINT_TEXT2 = 0xFF1F7A44;
            COL_PINK = 0xFFFFD6DD;
            COL_PINK_TEXT = 0xFF8A2F42;
        }
    }

    private String fondoPref() {
        return Appearance.normalizeFondo(
                getSharedPreferences(I18n.t("estado"), MODE_PRIVATE)
                        .getString(I18n.t("fondo"), Appearance.FONDO_DEFAULT));
    }

    private boolean systemNight() {
        int mode = getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK;
        return mode == Configuration.UI_MODE_NIGHT_YES;
    }

    /** Columnas de la rejilla elegidas en Ajustes (2 por defecto). */
    private int gridColumns() {
        return Appearance.normalizeColumns(
                getSharedPreferences(I18n.t("estado"), MODE_PRIVATE)
                        .getInt(I18n.t("grid_columns"), Appearance.COLUMNS_DEFAULT));
    }

    /** Preferencia de idioma guardada: auto/es/en. */
    private String languagePref() {
        return I18n.normalizePreference(
                getSharedPreferences("estado", MODE_PRIVATE)
                        .getString("language", I18n.PREF_AUTO));
    }

    private String deviceLanguage() {
        Locale locale = getResources().getConfiguration().getLocales().get(0);
        return locale != null ? locale.getLanguage() : Locale.getDefault().getLanguage();
    }

    private void configureLanguage() {
        I18n.configure(languagePref(), deviceLanguage());
    }

    /** Nombres por defecto en el idioma actual; no toca nombres escritos. */
    private void refreshDefaultPackNames() {
        String slug = store != null && store.hasBoard() ? store.getBoard().slug : null;
        if (nameStickers.equals(Config.DEFAULT_PACK_NAME)
                || nameStickers.equals("Stickers by " + Config.PUBLISHER)
                || (slug != null && (nameStickers.equals(slug + " de " + Config.PUBLISHER)
                        || nameStickers.equals(slug + " by " + Config.PUBLISHER)))) {
            nameStickers = (slug != null ? slug : "Stickers")
                    + I18n.t(" de ") + Config.PUBLISHER;
        }
        if (nameGif.equals(Config.DEFAULT_GIF_PACK_NAME)
                || nameGif.equals("GIF by " + Config.PUBLISHER)) {
            nameGif = "GIF" + I18n.t(" de ") + Config.PUBLISHER;
        }
    }

    /** Barras del sistema a juego con el fondo. */
    private void applyWindowChrome() {
        try {
            getWindow().setStatusBarColor(COL_BG);
            getWindow().setNavigationBarColor(COL_BG);
            View decor = getWindow().getDecorView();
            int flags = decor.getSystemUiVisibility();
            if (darkBg) {
                flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            } else {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            }
            decor.setSystemUiVisibility(flags);
        } catch (Exception ignored) { }
    }

    /**
     * Reconstruye la UI con la paleta/columnas actuales sin perder
     * selección, modo, filtro ni textos escritos.
     */
    private void rebuildUi() {
        if (nameInput != null) {
            if (isAnimatedOnlySelection()) nameGif = nameInput.getText().toString();
            else nameStickers = nameInput.getText().toString();
        }
        boolean sheetOpen = sheetOverlay != null
                && sheetOverlay.getVisibility() == View.VISIBLE;
        boolean drawerOpen = drawerOverlay != null
                && drawerOverlay.getVisibility() == View.VISIBLE;
        boolean helpOpen = helpOverlay != null
                && helpOverlay.getVisibility() == View.VISIBLE;
        int gridPos = grid != null ? grid.getFirstVisiblePosition() : 0;
        refreshDefaultPackNames();
        chipBtns.clear();
        helpBuilt = false;
        applyPalette(Appearance.isDark(fondoPref(), systemNight()));
        setContentView(buildUi());
        applyWindowChrome();
        nameInput.setText(isAnimatedOnlySelection() ? nameGif : nameStickers);
        if (followNoticeVisible) showFollowNotice();
        if (sheetOpen) sheetOverlay.setVisibility(View.VISIBLE);
        if (drawerOpen) drawerOverlay.setVisibility(View.VISIBLE);
        updateAll();
        if (grid != null && gridPos > 0) grid.setSelection(gridPos);
        if (helpOpen) openHelp();
    }

    private static final int VERSION_CODE = 33;
    private static final String REPORT_URL =
            "https://github.com/z1-Ezz/meme-stickers/issues/new";

    private static final int REQ_WHATSAPP = 200;
    private static final int REQ_FOLDER = 201;
    private static final int REQ_ADD_FILE = 202;
    private static final int MAX_PACK = 30;
    private static final int MIN_PACK = 3;

    private PinStore store;
    private PinterestClient client;
    private ImageLoader imageLoader;
    private PackStore packStore;
    private GifLibrary gifLibrary;
    private GifImporter gifImporter;
    private LocalFolderStore localFolderStore;
    private ExportedStore exportedStore;
    private ExportedReconstructor exportedReconstructor;
    private boolean reconstructionToastShown = false;
    private final ExecutorService net = Executors.newSingleThreadExecutor();
    /** Trabajo pesado local (importar, crear carpetas, escanear). */
    private final ExecutorService work = Executors.newSingleThreadExecutor();
    /** Sube al cambiar de tablero/borrar caché: invalida cargas en curso. */
    private volatile int boardGeneration = 0;
    /**
     * Cola secuencial de WhatsApp (v1.9.4 carpeta mixta): paquetes ya
     * creados esperando confirmación, en orden (estático primero,
     * animado después, mismo nombre). El que está ahora mismo en
     * WhatsApp es currentWhatsApp; al volver con RESULT_OK se marca
     * exportado, se deselecciona solo lo suyo y se lanza el siguiente.
     * Si se cancela, la selección queda intacta para reintentar.
     */
    private static final class PendingWhatsApp {
        final PackStore.Pack pack;
        final List<Pin> pins;
        final List<GifIndex.Item> gifs;
        final int index;
        final int total;
        PendingWhatsApp(PackStore.Pack pack, List<Pin> pins,
                        List<GifIndex.Item> gifs, int index, int total) {
            this.pack = pack; this.pins = pins; this.gifs = gifs;
            this.index = index; this.total = total;
        }
    }
    private final java.util.ArrayDeque<PendingWhatsApp> pendingWhatsAppQueue =
            new java.util.ArrayDeque<>();
    private PendingWhatsApp currentWhatsApp;
    /** Aviso parcial de exportación para mostrar al acabar la cola. */
    private String pendingExportNote;
    private final Handler main = new Handler(Looper.getMainLooper());

    private final List<Pin> pins = new ArrayList<>();
    private final List<Pin> localPins = new ArrayList<>();
    private final List<Pin> addedPins = new ArrayList<>();
    private final List<Pin> filtered = new ArrayList<>();
    private final Set<String> selected = new LinkedHashSet<>();
    /**
     * Selección manual para marcar exportados (v1.6.2), separada de la
     * selección para crear carpeta: sin límite de 30 y sin tocarla.
     * Guarda el Pin por clave para marcar aunque cambie el filtro.
     */
    private final Map<String, Pin> manualExported = new LinkedHashMap<>();
    private boolean manualExportedMode = false;
    /**
     * Filtro exclusivo de exportadas (v1.6.4). Sin pulsar: feed
     * normal sin ninguna exportada. Pulsado: únicamente exportadas
     * en gris, ninguna en color mezclada. Persistente.
     */
    private boolean onlyExported = false;
    private int hiddenExportedCount = 0;
    private int source = FeedLogic.SOURCE_ALL;
    private final List<Object> feed = new ArrayList<>();
    private final java.util.Set<String> hiddenFeedKeys = new java.util.HashSet<>();
    private final java.util.Map<String,Integer> orderByKey = new java.util.HashMap<>();
    private final List<Object> viewerItems = new ArrayList<>();
    private int viewerIndex = 0;
    private final java.util.Map<String,Boolean> exportedCache = new java.util.HashMap<>();
    private int exportedCacheVersion = -1;
    private boolean isExportedCached(String key, boolean gif, Object item) {
        int v = exportedStore.version();
        if (v != exportedCacheVersion) { exportedCache.clear(); exportedCacheVersion = v; }
        Boolean cached = exportedCache.get(key);
        if (cached != null) return cached;
        boolean value = gif ? exportedStore.isExportedGif((GifIndex.Item) item)
                : exportedStore.isExportedPin((Pin) item);
        exportedCache.put(key, value);
        return value;
    }
    private final List<GifIndex.Item> gifs = new ArrayList<>();
    private final Set<String> selectedGifs = new LinkedHashSet<>();
    private String nameStickers = Config.DEFAULT_PACK_NAME;
    private String nameGif = Config.DEFAULT_GIF_PACK_NAME;
    private boolean importing = false;
    private final android.util.LruCache<String, Drawable> gifDrawableCache =
            new android.util.LruCache<>(24);
    /** GIF con decodificación en curso: no encolar duplicados al hacer scroll. */
    private final java.util.Set<String> gifDecoding =
            java.util.Collections.synchronizedSet(new java.util.HashSet<String>());
    private long dayStartCache = -1L;
    private SimpleDateFormat dateFormat() {
        return new SimpleDateFormat(I18n.t("d MMM yyyy"), I18n.locale());
    }

    private GridView grid;
    private FeedAdapter adapter;
    private LinearLayout chipsRow;
    private LinearLayout pasteColumn;
    private EditText linkInput;
    private Button addLinkBtn;
    private TextView gifRowLabel;
    private Button exportedBtn;
    private TextView boardTitle;
    private TextView selectedText;
    private Button viewBtn;
    private FrameLayout viewerOverlay;
    private ImageView viewerImage;
    private TextView viewerTitle;
    private LinearLayout followNotice;
    private TextView followNoticeText;
    private Button followLoginBtn;
    private boolean followNoticeVisible = false;
    private LinearLayout manualExportedRow;
    private LinearLayout selectionActionsRow;
    private Button markExportedBtn;
    private TextView counterText;
    private TextView emptyText;
    private ProgressBar progress;
    private Button moreBtn;
    private Button allBtn;
    private final List<Button> chipBtns = new ArrayList<>();
    private FabView fab;
    private FrameLayout sheetOverlay;
    private LinearLayout sheet;
    private TextView sheetTitle;
    private TextView sheetNote;
    private TextView sheetInfo;
    private EditText nameInput;
    private Button createBtn;
    private TextView refreshIndicator;
    private FrameLayout drawerOverlay;
    private LinearLayout drawerPanel;
    private FrameLayout helpOverlay;
    private volatile boolean refreshing = false;
    /** Última release conocida en GitHub (null si ninguna comprobada). */
    private UpdateCheck.Release knownRelease;
    private volatile boolean checkingUpdate = false;
    private float pullDownX, pullDownY;
    private boolean pullArmed = false, pulling = false;

    private volatile boolean loading = false;
    private volatile boolean loadingAll = false;
    private volatile boolean cancelAll = false;
    private int pendingAfterLogin = 0; // 1 = +50, 2 = todo, 3 = tus tableros, 4 = refrescar

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        configureLanguage();
        store = new PinStore(this);
        client = new PinterestClient(store.getBoard());
        imageLoader = new ImageLoader(this);
        packStore = new PackStore(this);
        gifLibrary = new GifLibrary(this);
        gifImporter = new GifImporter(this, gifLibrary);
        localFolderStore = new LocalFolderStore(this);
        exportedStore = new ExportedStore(this);
        onlyExported = getSharedPreferences(I18n.t("estado"), MODE_PRIVATE)
                .getBoolean(I18n.t("only_exported"), false);
        exportedReconstructor = new ExportedReconstructor(
                this, imageLoader, packStore, gifLibrary, exportedStore);
        source = FeedLogic.normalizeSource(getSharedPreferences("estado", MODE_PRIVATE)
                .getInt("feed_source", FeedLogic.SOURCE_ALL));
        java.util.Set<String> hidden = getSharedPreferences("estado", MODE_PRIVATE)
                .getStringSet("hidden_feed", null);
        if (hidden != null) hiddenFeedKeys.addAll(hidden);
        pins.addAll(store.load());
        loadAddedPins();
        gifs.addAll(gifLibrary.list());
        if (store.hasBoard()) {
            nameStickers = store.getBoard().slug + I18n.t(" de ") + Config.PUBLISHER;
        }
        refreshDefaultPackNames();
        setContentView(buildUi());
        nameInput.setText(nameStickers);
        updateAll();
        if (localFolderStore.hasFolders()) scanLocalFolders(false);
        scheduleExportedReconstruction();
        boolean shared = handleShareIntent(getIntent());
        // Borrado automático de caché si toca (periodo o tamaño).
        maybeAutoClearCache();
        boolean firstRun = maybeShowWelcomeOrNews(shared);
        loadKnownRelease();
        maybeCheckUpdateOnOpen(shared || firstRun);
        if (!store.hasBoard()) {
            if (!shared && !firstRun) showWelcome();
        } else if (pins.isEmpty()) {
            fetchRss(true);
        } else {
            fetchRss(false); // refresco silencioso de los recientes
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleShareIntent(intent);
    }

    /** Fondo «sistema» e idioma automático siguen al dispositivo. */
    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        String before = I18n.effective();
        configureLanguage();
        boolean dark = Appearance.isDark(fondoPref(), systemNight());
        if (dark != darkBg || !before.equals(I18n.effective())) {
            applyPalette(dark);
            rebuildUi();
        }
    }

    @Override
    protected void onDestroy() {
        boardGeneration++;
        net.shutdownNow();
        work.shutdownNow();
        if (imageLoader != null) imageLoader.shutdown();
        if (exportedReconstructor != null) exportedReconstructor.shutdown();
        gifDrawableCache.evictAll();
        super.onDestroy();
    }

    /** Compartido a la app: archivo directo (EXTRA_STREAM/ClipData) o enlace. */
    private boolean handleShareIntent(Intent intent) {
        if (intent == null || (!Intent.ACTION_SEND.equals(intent.getAction())
                && !Intent.ACTION_SEND_MULTIPLE.equals(intent.getAction()))) return false;
        java.util.LinkedHashSet<Uri> streams = new java.util.LinkedHashSet<>();
        try {
            Object one = intent.getParcelableExtra(Intent.EXTRA_STREAM);
            if (one instanceof Uri) streams.add((Uri) one);
            java.util.ArrayList<Uri> many =
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM);
            if (many != null) streams.addAll(many);
            if (intent.getClipData() != null) {
                for (int i = 0; i < intent.getClipData().getItemCount(); i++) {
                    Uri u = intent.getClipData().getItemAt(i).getUri();
                    if (u != null) streams.add(u);
                }
            }
        } catch (Exception ignored) { }
        if (!streams.isEmpty()) {
            for (Uri u : streams) handleAddedFile(u);
            return true;
        }
        String[] texts = {intent.getStringExtra(Intent.EXTRA_TEXT),
                intent.getStringExtra(Intent.EXTRA_HTML_TEXT),
                intent.getStringExtra(Intent.EXTRA_SUBJECT)};
        for (String text : texts) {
            if (text != null && LinkParser.extractFirstUrl(text) != null) {
                importAnyLink(text); return true;
            }
        }
        return false;
    }

    // ---------- UI ----------

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    private GradientDrawable rounded(int color, float radiusDp, int strokeColor, int strokeDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp((int) radiusDp));
        if (strokeDp > 0) d.setStroke(dp(strokeDp), strokeColor);
        return d;
    }


    // ---------- Ventanas redondas Android moderno (v2.0 Veido) ----------

    /** AlertDialog con tema moderno; al mostrarse se adapta a la paleta. */
    private class ModernAlertBuilder extends AlertDialog.Builder {
        ModernAlertBuilder() {
            super(MainActivity.this, R.style.ModernAlertDialogTheme);
        }
        @Override public AlertDialog show() {
            AlertDialog dialog = super.show();
            styleAlertDialog(dialog);
            return dialog;
        }
        @Override public AlertDialog create() {
            final AlertDialog dialog = super.create();
            dialog.setOnShowListener(new DialogInterface.OnShowListener() {
                @Override public void onShow(DialogInterface d) {
                    styleAlertDialog(dialog);
                }
            });
            return dialog;
        }
    }

    private AlertDialog.Builder modernAlert() {
        return new ModernAlertBuilder();
    }

    /**
     * Diálogo propio envuelto en tarjeta de esquinas grandes sobre
     * fondo atenuado. Las pantallas con contenido flexible (login,
     * tableros) conservan altura completa dentro de la tarjeta.
     */
    private class ModernDialog extends Dialog {
        ModernDialog() {
            super(MainActivity.this, R.style.ModernDialogTheme);
        }
        @Override public void setContentView(View view) {
            FrameLayout wrap = new FrameLayout(MainActivity.this);
            wrap.setPadding(dp(DialogStyle.HORIZONTAL_MARGIN_DP),
                    dp(DialogStyle.VERTICAL_MARGIN_DP),
                    dp(DialogStyle.HORIZONTAL_MARGIN_DP),
                    dp(DialogStyle.VERTICAL_MARGIN_DP));
            view.setBackground(rounded(COL_BG, DialogStyle.RADIUS_DP,
                    COL_BORDER, 1));
            view.setClipToOutline(true);
            view.setOutlineProvider(new ViewOutlineProvider() {
                @Override public void getOutline(View v, Outline outline) {
                    outline.setRoundRect(0, 0, v.getWidth(), v.getHeight(),
                            dp(DialogStyle.RADIUS_DP));
                }
            });
            view.setElevation(dp(8));
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    needsFullHeight(view)
                            ? ViewGroup.LayoutParams.MATCH_PARENT
                            : ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.gravity = Gravity.CENTER;
            wrap.addView(view, lp);
            super.setContentView(wrap, new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
        }
        @Override public void show() {
            super.show();
            styleDialogWindow(this);
        }
    }

    private boolean needsFullHeight(View view) {
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View child = group.getChildAt(i);
                ViewGroup.LayoutParams lp = child.getLayoutParams();
                if (lp instanceof LinearLayout.LayoutParams
                        && ((LinearLayout.LayoutParams) lp).weight > 0
                        && lp.height == 0) return true;
                if (needsFullHeight(child)) return true;
            }
        }
        return false;
    }

    private void styleDialogWindow(Dialog dialog) {
        Window window = dialog.getWindow();
        if (window == null) return;
        window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(
                Color.TRANSPARENT));
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        WindowManager.LayoutParams attrs = window.getAttributes();
        attrs.dimAmount = DialogStyle.DIM_AMOUNT;
        attrs.width = ViewGroup.LayoutParams.MATCH_PARENT;
        attrs.height = ViewGroup.LayoutParams.MATCH_PARENT;
        attrs.gravity = Gravity.CENTER;
        window.setAttributes(attrs);
    }

    private void styleAlertDialog(AlertDialog dialog) {
        Window window = dialog.getWindow();
        if (window == null) return;
        window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(
                Color.TRANSPARENT));
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        int screenDp = Math.round(getResources().getDisplayMetrics().widthPixels
                / getResources().getDisplayMetrics().density);
        WindowManager.LayoutParams attrs = window.getAttributes();
        attrs.dimAmount = DialogStyle.DIM_AMOUNT;
        attrs.width = dp(DialogStyle.widthDp(screenDp));
        attrs.height = ViewGroup.LayoutParams.WRAP_CONTENT;
        attrs.gravity = Gravity.CENTER;
        window.setAttributes(attrs);

        View decor = window.getDecorView();
        decor.setBackground(rounded(COL_BG, DialogStyle.RADIUS_DP,
                COL_BORDER, 1));
        decor.setClipToOutline(true);
        decor.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline outline) {
                outline.setRoundRect(0, 0, v.getWidth(), v.getHeight(),
                        dp(DialogStyle.RADIUS_DP));
            }
        });
        decor.setElevation(dp(8));
        styleDialogViews(decor);
        styleAlertButton(dialog.getButton(DialogInterface.BUTTON_POSITIVE),
                COL_MINT, COL_MINT_TEXT);
        styleAlertButton(dialog.getButton(DialogInterface.BUTTON_NEGATIVE),
                COL_SURFACE2, COL_MUTED);
        styleAlertButton(dialog.getButton(DialogInterface.BUTTON_NEUTRAL),
                COL_BLUE_LIGHT, COL_BLUE_TEXT);
    }

    private void styleAlertButton(Button button, int bg, int fg) {
        if (button == null) return;
        button.setAllCaps(false);
        button.setTextSize(15);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setTextColor(fg);
        button.setMinHeight(dp(DialogStyle.BUTTON_MIN_HEIGHT_DP));
        button.setPadding(dp(18), dp(12), dp(18), dp(12));
        button.setBackground(rounded(bg, DialogStyle.BUTTON_RADIUS_DP, 0, 0));
        ViewGroup.LayoutParams raw = button.getLayoutParams();
        if (raw instanceof LinearLayout.LayoutParams) {
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) raw;
            lp.topMargin = dp(8);
            lp.bottomMargin = dp(8);
            lp.leftMargin = dp(6);
            lp.rightMargin = dp(6);
            button.setLayoutParams(lp);
        }
    }

    private void styleDialogViews(View view) {
        if (view instanceof EditText) {
            EditText input = (EditText) view;
            input.setTextColor(COL_TEXT);
            input.setHintTextColor(COL_MUTED);
            input.setTextSize(15);
            input.setPadding(dp(18), dp(14), dp(18), dp(14));
            input.setBackground(rounded(COL_SURFACE2,
                    DialogStyle.INPUT_RADIUS_DP, COL_BORDER, 1));
            ViewGroup.LayoutParams raw = input.getLayoutParams();
            if (raw instanceof LinearLayout.LayoutParams) {
                LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) raw;
                lp.leftMargin = dp(20);
                lp.rightMargin = dp(20);
                lp.topMargin = dp(6);
                lp.bottomMargin = dp(6);
                input.setLayoutParams(lp);
            }
        } else if (view instanceof ProgressBar) {
            ((ProgressBar) view).setIndeterminateTintList(
                    ColorStateList.valueOf(COL_BLUE_TEXT));
        } else if (view instanceof TextView && !(view instanceof Button)) {
            TextView text = (TextView) view;
            boolean title = text.getTextSize()
                    >= 18 * getResources().getDisplayMetrics().scaledDensity;
            text.setTextColor(title ? COL_TEXT : COL_MUTED);
            if (title) text.setTypeface(Typeface.DEFAULT_BOLD);
            // Opciones de lista (menú ➕): filas altas y redondas.
            if (view.getParent() instanceof android.widget.ListView) {
                text.setTextColor(COL_TEXT);
                text.setTextSize(15);
                text.setMinHeight(dp(56));
                text.setGravity(Gravity.CENTER_VERTICAL);
                text.setPadding(dp(20), dp(14), dp(20), dp(14));
                text.setBackground(rounded(COL_SURFACE2, 18, 0, 0));
            }
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++)
                styleDialogViews(group.getChildAt(i));
        }
    }

    private View buildUi() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(COL_BG);

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        root.addView(column, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Cabecera: globito ⋯ a la izquierda y tablero en uso
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(16), dp(14), dp(16), dp(10));
        TextView plusBtn = new TextView(this);
        plusBtn.setText(I18n.t("⋯"));
        plusBtn.setTextColor(COL_MUTED);
        plusBtn.setTextSize(20);
        plusBtn.setTypeface(Typeface.DEFAULT_BOLD);
        plusBtn.setGravity(Gravity.CENTER);
        plusBtn.setBackground(rounded(COL_BLUE_LIGHT, 99, 0, 0));
        plusBtn.setContentDescription(I18n.t("Abrir opciones"));
        plusBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openDrawer(); }
        });
        header.addView(plusBtn, new LinearLayout.LayoutParams(dp(36), dp(36)));
        LinearLayout headerTexts = new LinearLayout(this);
        headerTexts.setOrientation(LinearLayout.VERTICAL);
        headerTexts.setPadding(dp(12), 0, 0, 0);
        TextView headerSmall = new TextView(this);
        headerSmall.setText(I18n.t("Tu tablero"));
        headerSmall.setTextColor(COL_MUTED);
        headerSmall.setTextSize(11);
        headerTexts.addView(headerSmall);
        boardTitle = new TextView(this);
        boardTitle.setTextColor(COL_TEXT);
        boardTitle.setTextSize(20);
        boardTitle.setTypeface(Typeface.DEFAULT_BOLD);
        boardTitle.setSingleLine(true);
        headerTexts.addView(boardTitle);
        header.addView(headerTexts, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        column.addView(header);

        // Chips de filtro, siempre en la misma línea y a lo ancho
        LinearLayout chips = new LinearLayout(this);
        chipsRow = chips;
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setGravity(Gravity.CENTER);
        chips.setPadding(0, 0, 0, 0);
        LinearLayout.LayoutParams chipsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        chipsLp.leftMargin = dp(16); chipsLp.rightMargin = dp(16);
        chipsLp.bottomMargin = dp(4);
        chips.setLayoutParams(chipsLp);
        String[] labels = {I18n.t("Tablero"), I18n.t("Importados"), I18n.t("Todo")};
        for (int i = 0; i < labels.length; i++) {
            final int f = i;
            Button chip = new Button(this);
            chip.setText(labels[i]);
            chip.setAllCaps(false);
            chip.setTextSize(12);
            chip.setSingleLine(true);
            chip.setMinHeight(0);
            chip.setMinimumHeight(0);
            chip.setMinWidth(0);
            chip.setMinimumWidth(0);
            chip.setPadding(dp(14), dp(6), dp(14), dp(6));
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    source = f;
                    getSharedPreferences("estado", MODE_PRIVATE).edit()
                            .putInt("feed_source", source).apply();
                    exitManualExportedMode();
                    updateAll();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i < labels.length - 1) lp.rightMargin = dp(6);
            chips.addView(chip, lp);
            chipBtns.add(chip);
        }
        column.addView(chips);

        pasteColumn = new LinearLayout(this);
        pasteColumn.setVisibility(View.GONE);
        linkInput = new EditText(this);
        addLinkBtn = new Button(this);

        // Rejilla: columnas elegidas en Ajustes (2 por defecto)
        FrameLayout gridWrap = new FrameLayout(this);
        grid = new GridView(this);
        grid.setNumColumns(gridColumns());
        grid.setHorizontalSpacing(dp(12));
        grid.setVerticalSpacing(dp(12));
        grid.setPadding(dp(16), dp(11), dp(16), dp(16));
        grid.setClipToPadding(false);
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grid.setFastScrollEnabled(false);
        grid.setScrollingCacheEnabled(false);
        adapter = new FeedAdapter();
        grid.setAdapter(adapter);
        gridWrap.addView(grid, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        emptyText = new TextView(this);
        emptyText.setTextColor(COL_MUTED);
        emptyText.setTextSize(14);
        emptyText.setGravity(Gravity.CENTER);
        emptyText.setPadding(dp(24), dp(24), dp(24), dp(24));
        gridWrap.addView(emptyText, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER));
        refreshIndicator = new TextView(this);
        refreshIndicator.setTextColor(COL_MINT_TEXT);
        refreshIndicator.setTypeface(Typeface.DEFAULT_BOLD);
        refreshIndicator.setBackground(rounded(COL_MINT, 99, 0, 0));
        refreshIndicator.setTextSize(12);
        refreshIndicator.setGravity(Gravity.CENTER);
        refreshIndicator.setPadding(dp(8), dp(6), dp(8), dp(2));
        refreshIndicator.setVisibility(View.GONE);
        column.addView(refreshIndicator);
        column.addView(gridWrap, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // Zona inferior fija reservada: nunca tapa la rejilla
        LinearLayout bottomZone = new LinearLayout(this);
        bottomZone.setOrientation(LinearLayout.VERTICAL);
        bottomZone.setBackgroundColor(COL_BG);
        bottomZone.setPadding(dp(16), dp(6), dp(16), dp(56));
        bottomZone.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public android.view.WindowInsets onApplyWindowInsets(View v,
                    android.view.WindowInsets insets) {
                int nav = insets.getSystemWindowInsetBottom();
                v.setPadding(dp(16), dp(6), dp(16), dp(56) + nav);
                return insets;
            }
        });
        View bottomDivider = new View(this);
        bottomDivider.setBackgroundColor(COL_BORDER);
        LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        divLp.bottomMargin = dp(6);
        bottomZone.addView(bottomDivider, divLp);

        // Globitos de marcar exportados a mano (v1.6.2): fila reservada
        // en la zona inferior, visible solo en ese modo; nunca flota
        // sobre la rejilla. Menta «✓ Marcar como exportado» y, al lado,
        // círculo rosa ✕ con «Cancelar», fiel al mockup aprobado.
        manualExportedRow = new LinearLayout(this);
        manualExportedRow.setOrientation(LinearLayout.HORIZONTAL);
        manualExportedRow.setGravity(Gravity.CENTER_VERTICAL);
        manualExportedRow.setPadding(0, dp(2), 0, dp(8));
        manualExportedRow.setVisibility(View.GONE);
        markExportedBtn = new Button(this);
        markExportedBtn.setText(I18n.t("✓  Marcar como exportado"));
        markExportedBtn.setAllCaps(false);
        markExportedBtn.setSingleLine(true);
        markExportedBtn.setTextSize(13);
        markExportedBtn.setTypeface(Typeface.DEFAULT_BOLD);
        markExportedBtn.setMinHeight(0);
        markExportedBtn.setMinimumHeight(0);
        markExportedBtn.setMinWidth(0);
        markExportedBtn.setMinimumWidth(0);
        markExportedBtn.setPadding(dp(16), dp(11), dp(16), dp(11));
        markExportedBtn.setTextColor(COL_MINT_TEXT);
        markExportedBtn.setBackground(rounded(COL_MINT, 99,
                COL_MINT_STRONG, 1));
        markExportedBtn.setContentDescription(
                I18n.t("Marcar los stickers elegidos como exportados"));
        markExportedBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { markManualExported(); }
        });
        manualExportedRow.addView(markExportedBtn,
                new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView cancelX = new TextView(this);
        cancelX.setText(I18n.t("✕"));
        cancelX.setTextColor(COL_PINK_TEXT);
        cancelX.setTextSize(16);
        cancelX.setTypeface(Typeface.DEFAULT_BOLD);
        cancelX.setGravity(Gravity.CENTER);
        cancelX.setBackground(rounded(COL_PINK, 99, 0, 0));
        cancelX.setContentDescription(I18n.t("Cancelar selección"));
        cancelX.setClickable(true);
        cancelX.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { cancelManualExported(); }
        });
        LinearLayout.LayoutParams cxLp = new LinearLayout.LayoutParams(dp(42), dp(42));
        cxLp.leftMargin = dp(10);
        manualExportedRow.addView(cancelX, cxLp);
        TextView cancelText = new TextView(this);
        cancelText.setText(I18n.t("Cancelar"));
        cancelText.setTextColor(COL_TEXT);
        cancelText.setTextSize(13);
        cancelText.setPadding(dp(7), dp(10), dp(2), dp(10));
        cancelText.setClickable(true);
        cancelText.setContentDescription(I18n.t("Cancelar selección"));
        cancelText.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { cancelManualExported(); }
        });
        manualExportedRow.addView(cancelText);
        bottomZone.addView(manualExportedRow);

        // Selección normal: eliminar del feed / marcar exportado en bloque.
        selectionActionsRow = new LinearLayout(this);
        selectionActionsRow.setOrientation(LinearLayout.HORIZONTAL);
        selectionActionsRow.setPadding(0, dp(2), 0, dp(8));
        selectionActionsRow.setVisibility(View.GONE);
        Button delSel = viewerAction(I18n.t("Eliminar del feed"), COL_PEACH, COL_PEACH_TEXT, 98);
        delSel.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){bulkSelectionAction(2);}});
        selectionActionsRow.addView(delSel,new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1f));
        Button expSel = viewerAction(I18n.t("✓ Marcar como exportado"), COL_LAV, COL_LAV_TEXT, 99);
        expSel.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){bulkSelectionAction(1);}});
        LinearLayout.LayoutParams esp=new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1f);esp.leftMargin=dp(8);
        selectionActionsRow.addView(expSel,esp);
        bottomZone.addView(selectionActionsRow);
        // Fila compacta de carga
        LinearLayout loadRow = new LinearLayout(this);
        loadRow.setOrientation(LinearLayout.HORIZONTAL);
        loadRow.setGravity(Gravity.CENTER_VERTICAL);
        loadRow.setPadding(0, dp(2), 0, dp(8));
        counterText = new TextView(this);
        counterText.setTextColor(COL_MUTED);
        counterText.setTextSize(11);
        // Una línea con peso: el contador largo (visibles/ocultas)
        // se recorta con … antes de empujar +50/Todo fuera.
        counterText.setSingleLine(true);
        counterText.setEllipsize(android.text.TextUtils.TruncateAt.END);
        loadRow.addView(counterText, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 2f));
        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(914);
        try { progress.setProgressTintList(android.content.res.ColorStateList.valueOf(COL_BLUE)); }
        catch (Exception ignored) { }
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(0, dp(5), 1f);
        plp.leftMargin = dp(8);
        plp.rightMargin = dp(8);
        loadRow.addView(progress, plp);
        moreBtn = smallButton(I18n.t("+50"), false);
        moreBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { loadMore(false); }
        });
        loadRow.addView(moreBtn);
        allBtn = smallButton(I18n.t("Todo"), true);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        alp.leftMargin = dp(7);
        allBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (loadingAll) {
                    cancelAll = true;
                    allBtn.setText(I18n.t("Cancelando…"));
                    allBtn.setEnabled(false);
                } else {
                    loadMore(true);
                }
            }
        });
        loadRow.addView(allBtn, alp);
        gifRowLabel = new TextView(this);
        gifRowLabel.setText(I18n.t("carpeta animada"));
        gifRowLabel.setTextColor(COL_MUTED);
        gifRowLabel.setTextSize(11);
        gifRowLabel.setVisibility(View.GONE);
        loadRow.addView(gifRowLabel);
        bottomZone.addView(loadRow);

        // Fila de acciones: GIF a la izquierda, seleccionados en el
        // centro y WhatsApp (con flecha de exportación) a la derecha
        LinearLayout actionsRow = new LinearLayout(this);
        actionsRow.setOrientation(LinearLayout.HORIZONTAL);
        actionsRow.setGravity(Gravity.CENTER_VERTICAL);
        // Globito lavanda abajo a la izquierda (v1.6.4): filtro
        // exclusivo de exportadas, junto a ▶ GIF. En GIF se oculta.
        exportedBtn = new Button(this);
        exportedBtn.setText(PinVisibility.label(onlyExported));
        exportedBtn.setAllCaps(false);
        exportedBtn.setSingleLine(true);
        exportedBtn.setTextSize(12);
        exportedBtn.setTypeface(Typeface.DEFAULT_BOLD);
        exportedBtn.setMinHeight(0);
        exportedBtn.setMinimumHeight(0);
        exportedBtn.setMinWidth(0);
        exportedBtn.setMinimumWidth(0);
        exportedBtn.setPadding(dp(13), dp(11), dp(13), dp(11));
        exportedBtn.setTextColor(COL_LAV_TEXT);
        exportedBtn.setContentDescription(
                I18n.t("Ver solo los stickers ya exportados en gris"));
        exportedBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { toggleOnlyExported(); }
        });
        LinearLayout.LayoutParams ebLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        ebLp.rightMargin = dp(8);
        actionsRow.addView(exportedBtn, ebLp);
        Button addBtn = new Button(this);
        addBtn.setText(I18n.t("➕"));
        addBtn.setAllCaps(false); addBtn.setTextSize(16);
        addBtn.setMinHeight(0); addBtn.setMinimumHeight(0);
        addBtn.setMinWidth(0); addBtn.setMinimumWidth(0);
        addBtn.setPadding(dp(12), dp(9), dp(12), dp(9));
        addBtn.setBackground(rounded(COL_MINT, 99, COL_MINT_STRONG, 1));
        addBtn.setContentDescription(I18n.t("Añadir imagen, vídeo, GIF o enlace"));
        addBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showAddMenu(); }
        });
        LinearLayout.LayoutParams addLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        addLp.rightMargin = dp(8);
        actionsRow.addView(addBtn, addLp);
        selectedText = new TextView(this);
        selectedText.setTextColor(COL_BLUE_TEXT);
        selectedText.setTextSize(15);
        selectedText.setTypeface(Typeface.DEFAULT_BOLD);
        selectedText.setBackground(rounded(COL_BLUE_LIGHT, 99, COL_BLUE, 1));
        selectedText.setPadding(dp(10), dp(8), dp(10), dp(8));
        selectedText.setVisibility(View.GONE);
        selectedText.setSingleLine(true);
        selectedText.setEllipsize(android.text.TextUtils.TruncateAt.END);
        selectedText.setGravity(Gravity.CENTER);
        actionsRow.addView(selectedText, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        viewBtn = new Button(this);
        viewBtn.setText(I18n.t("👁 Visualizar"));
        viewBtn.setAllCaps(false); viewBtn.setSingleLine(true);
        viewBtn.setTextSize(13); viewBtn.setTypeface(Typeface.DEFAULT_BOLD);
        viewBtn.setTextColor(COL_MINT_TEXT);
        viewBtn.setMinHeight(0); viewBtn.setMinimumHeight(0);
        viewBtn.setMinWidth(0); viewBtn.setMinimumWidth(0);
        viewBtn.setPadding(dp(13), dp(11), dp(13), dp(11));
        viewBtn.setBackground(rounded(COL_MINT, 99, COL_MINT_STRONG, 1));
        viewBtn.setVisibility(View.GONE);
        viewBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openViewer(); }
        });
        LinearLayout.LayoutParams vbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vbLp.leftMargin = dp(8); vbLp.rightMargin = dp(8);
        actionsRow.addView(viewBtn, vbLp);
        fab = new FabView(this);
        fab.setVisibility(View.GONE);
        fab.setContentDescription(I18n.t("Crear carpeta para WhatsApp"));
        fab.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openSheet(); }
        });
        actionsRow.addView(fab, new LinearLayout.LayoutParams(dp(56), dp(56)));
        bottomZone.addView(actionsRow);
        column.addView(bottomZone);

        // Panel inferior (oculto por defecto)
        sheetOverlay = new FrameLayout(this);
        sheetOverlay.setVisibility(View.GONE);
        View dim = new View(this);
        // Velo ligero: la pantalla principal se sigue viendo detrás.
        dim.setBackgroundColor(0x1F3D4A63);
        dim.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { closeSheet(); }
        });
        sheetOverlay.addView(dim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        sheet = buildSheet();
        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.gravity = Gravity.BOTTOM;
        sheetOverlay.addView(sheet, slp);
        root.addView(sheetOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        drawerOverlay = buildDrawerOverlay();
        root.addView(drawerOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        // Ayuda perezosa: su contenido (decenas de vistas) se construye
        // al abrirla por primera vez, no en el arranque.
        helpOverlay = new FrameLayout(this);
        helpOverlay.setVisibility(View.GONE);
        root.addView(helpOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        followNotice = buildFollowNotice();
        FrameLayout.LayoutParams fnLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fnLp.gravity = Gravity.BOTTOM;
        fnLp.leftMargin = dp(14); fnLp.rightMargin = dp(14); fnLp.bottomMargin = dp(112);
        root.addView(followNotice, fnLp);
        viewerOverlay = buildViewer();
        root.addView(viewerOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        return root;
    }

    private Button smallButton(String text, boolean solid) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(12);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(dp(11), dp(4), dp(11), dp(4));
        b.setTextColor(COL_BLUE_TEXT);
        b.setBackground(rounded(solid ? COL_BLUE : COL_BLUE_LIGHT, 99,
                solid ? COL_BLUE : COL_BORDER, 1));
        return b;
    }

    private LinearLayout buildSheet() {
        LinearLayout s = new LinearLayout(this);
        s.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(COL_BG);
        bg.setCornerRadii(new float[]{dp(22), dp(22), dp(22), dp(22), 0, 0, 0, 0});
        s.setBackground(bg);
        s.setPadding(dp(16), dp(14), dp(16), dp(18));

        FrameLayout head = new FrameLayout(this);
        TextView title = new TextView(this);
        sheetTitle = title;
        title.setText(I18n.t("Crear nueva carpeta"));
        title.setTextColor(COL_TEXT);
        title.setTextSize(17);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        head.addView(title);
        TextView close = new TextView(this);
        close.setText(I18n.t("✕"));
        close.setTextColor(COL_MUTED);
        close.setTextSize(19);
        close.setPadding(dp(8), 0, dp(2), dp(4));
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { closeSheet(); }
        });
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.gravity = Gravity.TOP | Gravity.END;
        head.addView(close, clp);
        s.addView(head);

        sheetInfo = new TextView(this);
        sheetInfo.setTextColor(COL_MUTED);
        sheetInfo.setTextSize(13);
        sheetInfo.setPadding(0, dp(3), 0, dp(12));
        s.addView(sheetInfo);

        TextView label = new TextView(this);
        label.setText(I18n.t("NOMBRE DE LA CARPETA"));
        label.setTextColor(COL_MUTED);
        label.setTextSize(11);
        label.setTypeface(Typeface.DEFAULT_BOLD);
        label.setLetterSpacing(0.06f);
        s.addView(label);

        nameInput = new EditText(this);
        nameInput.setText(Config.DEFAULT_PACK_NAME);
        nameInput.setHint(I18n.t("Ej.: reacciones diciembre"));
        nameInput.setTextColor(COL_TEXT);
        nameInput.setHintTextColor(COL_MUTED);
        nameInput.setTextSize(15);
        nameInput.setSingleLine(true);
        nameInput.setFilters(new InputFilter[]{new InputFilter.LengthFilter(128)});
        nameInput.setBackground(rounded(COL_SURFACE2, 99, COL_BORDER, 1));
        nameInput.setPadding(dp(12), dp(11), dp(12), dp(11));
        nameInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence c, int a, int b, int d) { }
            @Override public void onTextChanged(CharSequence c, int a, int b, int d) { }
            @Override public void afterTextChanged(Editable e) {
                if (sheetOverlay != null
                        && sheetOverlay.getVisibility() == View.VISIBLE) {
                    updateSheetInfo();
                }
            }
        });
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.topMargin = dp(6);
        nlp.bottomMargin = dp(12);
        s.addView(nameInput, nlp);

        createBtn = new Button(this);
        createBtn.setText(I18n.t("Crear y añadir a WhatsApp"));
        createBtn.setAllCaps(false);
        createBtn.setTextSize(15);
        createBtn.setTypeface(Typeface.DEFAULT_BOLD);
        createBtn.setTextColor(COL_MINT_TEXT);
        createBtn.setPadding(dp(12), dp(13), dp(12), dp(13));
        createBtn.setBackground(rounded(COL_MINT, 99, 0, 0));
        createBtn.setCompoundDrawablesWithIntrinsicBounds(
                new WhatsAppIconDrawable(dp(22)), null, null, null);
        createBtn.setCompoundDrawablePadding(dp(8));
        createBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { createPack(); }
        });
        s.addView(createBtn);

        TextView note = new TextView(this);
        sheetNote = note;
        note.setText(I18n.t("Entre 3 y 30 stickers. WhatsApp te pedirá confirmar."));
        note.setTextColor(COL_MUTED);
        note.setTextSize(11);
        note.setGravity(Gravity.CENTER);
        note.setPadding(0, dp(9), 0, 0);
        s.addView(note);
        return s;
    }

    private void openSheet() {
        updateSheetInfo();
        sheetOverlay.setVisibility(View.VISIBLE);
        sheet.setTranslationY(dp(320));
        sheet.animate().translationY(0).setDuration(240).start();
    }

    private void closeSheet() {
        sheet.animate().translationY(dp(320)).setDuration(200)
                .withEndAction(new Runnable() {
                    @Override public void run() { sheetOverlay.setVisibility(View.GONE); }
                }).start();
    }

    // ---------- Botón ➕ añadir archivo/enlace ----------
    private void loadAddedPins() {
        try {
            String json = getSharedPreferences("estado", MODE_PRIVATE)
                    .getString("added_pins", "[]");
            org.json.JSONArray a = new org.json.JSONArray(json);
            for (int i = 0; i < a.length(); i++) addedPins.add(Pin.fromJson(a.getJSONObject(i)));
            PinMerge.dedupe(addedPins);
        } catch (Exception ignored) { }
    }
    private void saveAddedPins() {
        try {
            org.json.JSONArray a = new org.json.JSONArray();
            for (Pin p : addedPins) a.put(p.toJson());
            getSharedPreferences("estado", MODE_PRIVATE).edit()
                    .putString("added_pins", a.toString()).apply();
        } catch (Exception ignored) { }
    }
    private boolean addPinToFeed(Pin pin) {
        List<Pin> all = new ArrayList<>(pins); all.addAll(localPins); all.addAll(addedPins);
        for (Pin p : all) if (PinIdentity.same(p, pin)) return false;
        addedPins.add(0, pin); saveAddedPins(); return true;
    }
    private void showAddMenu() {
        String[] opts = {I18n.t("🖼  Imagen, vídeo o GIF descargado"),
                I18n.t("🔗  Pegar un enlace (X, Instagram, web…)")};
        modernAlert().setTitle(I18n.t("➕ Añadir"))
                .setItems(opts, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        if (w == 0) pickAddFile(); else showAddLinkDialog();
                    }
                }).setNegativeButton(I18n.t("Cancelar"), null).show();
    }
    private void pickAddFile() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"image/*", "video/*"});
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try { startActivityForResult(intent, REQ_ADD_FILE); }
        catch (ActivityNotFoundException e) {
            toast(I18n.t("Este dispositivo no tiene selector de archivos."));
        }
    }
    private void handleAddedFile(final Uri uri) {
        final String mime = getContentResolver().getType(uri);
        final String name = uri.getLastPathSegment();
        final int kind = AddMedia.classifyMime(mime, name);
        if (kind == LocalFiles.KIND_IMAGE) {
            work.execute(new Runnable() { @Override public void run() {
                try {
                    byte[] data = readUriBytes(uri.toString());
                    java.security.MessageDigest md =
                            java.security.MessageDigest.getInstance("SHA-256");
                    StringBuilder hex = new StringBuilder();
                    for (byte b : md.digest(data)) hex.append(String.format("%02x", b));
                    java.io.File dir = new java.io.File(getFilesDir(), "added");
                    if (!dir.exists()) dir.mkdirs();
                    String ext = mime != null && mime.contains("png") ? ".png"
                            : mime != null && mime.contains("webp") ? ".webp" : ".jpg";
                    java.io.File out = new java.io.File(dir, hex + ext);
                    if (!out.exists()) {
                        java.io.FileOutputStream fos = new java.io.FileOutputStream(out);
                        fos.write(data); fos.close();
                    }
                    final Pin pin = new Pin(); pin.id = "added-" + hex;
                    pin.localUri = Uri.fromFile(out).toString();
                    pin.createdAt = System.currentTimeMillis();
                    main.post(new Runnable() { @Override public void run() {
                        boolean added = addPinToFeed(pin);
                        source = FeedLogic.SOURCE_ALL; onlyExported = false; updateAll();
                        toast(added ? I18n.t("Imagen añadida al feed ✓")
                                : I18n.t("Esa imagen ya estaba en el feed"));
                    }});
                } catch (final Exception e) {
                    main.post(new Runnable() { @Override public void run() {
                        toast(I18n.t("No se ha podido convertir: ") + e.getMessage());
                    }});
                }
            }});
            return;
        }
        if (kind == LocalFiles.KIND_GIF || kind == LocalFiles.KIND_VIDEO) {
            toast(I18n.t("Convirtiendo a sticker animado…"));
            work.execute(new Runnable() { @Override public void run() {
                try {
                    byte[] data = readUriBytes(uri.toString());
                    GifImporter.Result r = gifImporter.importFromBytes(
                            LocalFiles.gifSourceKey(uri.toString(), name, data.length), data,
                            kind == LocalFiles.KIND_GIF ? LinkParser.KIND_GIF : LinkParser.KIND_VIDEO, null);
                    final GifImporter.Result done = r;
                    main.post(new Runnable() { @Override public void run() {
                        gifs.clear(); gifs.addAll(gifLibrary.list());
                        source = FeedLogic.SOURCE_IMPORTED; updateAll();
                        toast(done.alreadyExisted ? I18n.t("Ese GIF ya estaba en tu biblioteca")
                                : I18n.t("GIF convertido y añadido ✓"));
                    }});
                } catch (final Exception e) {
                    main.post(new Runnable() { @Override public void run() {
                        toast(I18n.t("No se ha podido convertir: ") + e.getMessage());
                    }});
                }
            }});
            return;
        }
        toast(I18n.t("Ese archivo no es imagen, vídeo ni GIF."));
    }
    private void showAddLinkDialog() {
        final EditText input = new EditText(this);
        input.setHint(I18n.t("https://… enlace de X, Instagram o foto"));
        input.setSingleLine(true);
        try {
            android.content.ClipboardManager cm =
                    (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (cm != null && cm.hasPrimaryClip()) {
                CharSequence clip = cm.getPrimaryClip().getItemAt(0).coerceToText(this);
                if (clip != null && LinkParser.extractFirstUrl(clip.toString()) != null)
                    input.setText(LinkParser.extractFirstUrl(clip.toString()));
            }
        } catch (Exception ignored) { }
        modernAlert().setTitle(I18n.t("🔗 Añadir desde enlace"))
                .setMessage(I18n.t("Reconozco foto, vídeo o GIF y lo añado al feed o a tu biblioteca GIF."))
                .setView(input)
                .setPositiveButton(I18n.t("Añadir"), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        importAnyLink(input.getText().toString());
                    }
                }).setNegativeButton(I18n.t("Cancelar"), null).show();
    }
    private void importAnyLink(final String text) {
        final String url = LinkParser.extractFirstUrl(text);
        if (url == null) { toast(I18n.t("Pega primero un enlace válido")); return; }
        if (AddMedia.isAnimatedUrl(url)) { importLink(url); return; }
        toast(I18n.t("Descargando la foto…"));
        work.execute(new Runnable() { @Override public void run() {
            String media = AddMedia.isImageUrl(url) ? url : null;
            boolean loginWall = false;
            if (media == null) {
                java.util.List<String> candidates = AddMedia.isInstagramUrl(url)
                        ? AddMedia.instagramCandidates(url)
                        : java.util.Collections.singletonList(url);
                String[] agents = {
                    "facebookexternalhit/1.1 (+http://www.facebook.com/externalhit_uatext.php)",
                    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/131.0 Mobile Safari/537.36"};
                outer:
                for (String candidate : candidates) {
                    for (String agent : agents) {
                        try {
                            java.net.HttpURLConnection c = (java.net.HttpURLConnection)
                                    new java.net.URL(candidate).openConnection();
                            c.setConnectTimeout(15000); c.setReadTimeout(20000);
                            c.setInstanceFollowRedirects(true);
                            c.setRequestProperty("User-Agent", agent);
                            c.setRequestProperty("Accept", "text/html,application/json,*/*");
                            int code = c.getResponseCode();
                            java.io.InputStream in = code >= 400
                                    ? c.getErrorStream() : c.getInputStream();
                            if (in == null) continue;
                            java.io.ByteArrayOutputStream out =
                                    new java.io.ByteArrayOutputStream();
                            byte[] buf = new byte[16384]; int n;
                            while ((n = in.read(buf)) > 0 && out.size() < 2 * 1024 * 1024)
                                out.write(buf, 0, n);
                            in.close();
                            String html = new String(out.toByteArray(), "UTF-8");
                            String finalUrl = c.getURL() == null ? "" : c.getURL().toString();
                            if (AddMedia.looksLikeLoginWall(html, finalUrl)) loginWall = true;
                            String video = AddMedia.isInstagramUrl(url)
                                    ? AddMedia.extractInstagramVideo(html)
                                    : AddMedia.ogContent(html, "video");
                            if (video != null) {
                                final String v = video;
                                main.post(new Runnable() { @Override public void run() {
                                    importLink(v);
                                }});
                                return;
                            }
                            media = AddMedia.isInstagramUrl(url)
                                    ? AddMedia.extractInstagramImage(html)
                                    : AddMedia.ogContent(html, "image");
                            if (media != null) break outer;
                        } catch (Exception ignored) { }
                    }
                }
            }
            final String found = media;
            final boolean wall = loginWall;
            final Bitmap bmp = found == null ? null : ImageLoader.downloadBitmap(found, 512);
            main.post(new Runnable() { @Override public void run() {
                if (found == null || bmp == null) {
                    boolean story = AddMedia.isInstagramStory(url);
                    String msg = story
                        ? I18n.t("Instagram no deja ver el medio de una historia desde su enlace sin iniciar sesión en Instagram, y las historias caducan a las 24 h. Vía que sí funciona: en Instagram descarga o haz captura de la historia y compártela como imagen a Zticky, o añádela aquí con ➕ como archivo.")
                        : wall
                        ? I18n.t("Ese enlace pide iniciar sesión para ver su foto. Vía que sí funciona: descarga la foto y compártela como imagen a Zticky, o añádela aquí con ➕ como archivo.")
                        : I18n.t("Ese enlace no deja ver su foto sin iniciar sesión o no apunta a una imagen. Prueba a compartir la foto directamente o pega el enlace directo de la imagen.");
                    modernAlert()
                            .setTitle(I18n.t("No he encontrado la foto"))
                            .setMessage(msg)
                            .setPositiveButton(I18n.t("➕ Añadir archivo"),
                                    new DialogInterface.OnClickListener() {
                                @Override public void onClick(DialogInterface d, int w) {
                                    pickAddFile();
                                }})
                            .setNeutralButton(I18n.t("Pegar otro enlace"),
                                    new DialogInterface.OnClickListener() {
                                @Override public void onClick(DialogInterface d, int w) {
                                    showAddLinkDialog();
                                }})
                            .setNegativeButton(I18n.t("Vale"), null).show();
                    return;
                }
                Pin pin = new Pin(); pin.thumbUrl = found; pin.fullUrl = found;
                pin.createdAt = System.currentTimeMillis();
                boolean added = addPinToFeed(pin);
                source = FeedLogic.SOURCE_ALL; onlyExported = false; updateAll();
                toast(added ? I18n.t("Foto añadida al feed ✓")
                        : I18n.t("Esa foto ya estaba en el feed"));
            }});
        }});
    }

    /** Solo GIF (sin pins): carpeta animada clásica. */
    private boolean isAnimatedOnlySelection() {
        return selected.isEmpty() && !selectedGifs.isEmpty();
    }
    /** Pins y GIF a la vez: carpeta mixta v1.9.4. */
    private boolean isMixedSelection() {
        return !selected.isEmpty() && !selectedGifs.isEmpty();
    }
    private int currentSelectedCount() { return selected.size() + selectedGifs.size(); }
    private void rebuildOrder() {
        orderByKey.clear();
        int i = 1;
        for (String k : selected) orderByKey.put("pin:" + k, i++);
        for (String k : selectedGifs) orderByKey.put("gif:" + k, i++);
    }
    private int orderOf(String key) {
        Integer n = orderByKey.get(key);
        return n == null ? 0 : n;
    }

    /** Importa un enlace en segundo plano con indicador de conversión. */
    private void importLink(final String text) {
        if (importing) return;
        if (LinkParser.extractFirstUrl(text) == null) {
            toast(I18n.t("Pega primero un enlace de Twitter/X, un .gif o un .mp4"));
            return;
        }
        importing = true;
        addLinkBtn.setEnabled(false);
        final TextView progressText = new TextView(this);
        progressText.setText(I18n.t("Convirtiendo…"));
        progressText.setTextColor(COL_MUTED);
        progressText.setTextSize(15);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(24), dp(22), dp(24), dp(22));
        TextView progressTitle = new TextView(this);
        progressTitle.setText(I18n.t("Convirtiendo GIF"));
        progressTitle.setTextColor(COL_TEXT);
        progressTitle.setTextSize(20);
        progressTitle.setTypeface(Typeface.DEFAULT_BOLD);
        progressTitle.setPadding(0, 0, 0, dp(14));
        box.addView(progressTitle);
        ProgressBar spinner = new ProgressBar(this);
        row.addView(spinner);
        LinearLayout.LayoutParams ptlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ptlp.leftMargin = dp(14);
        row.addView(progressText, ptlp);
        box.addView(row);
        final AlertDialog dialog = modernAlert()
                .setView(box).setCancelable(false).create();
        dialog.show();
        work.execute(new Runnable() {
            @Override public void run() {
                try {
                    GifImporter.Result result = gifImporter.importFromText(text,
                            new GifImporter.Progress() {
                                @Override public void onProgress(final String message) {
                                    main.post(new Runnable() {
                                        @Override public void run() {
                                            progressText.setText(message);
                                        }
                                    });
                                }
                            });
                    final GifImporter.Result done = result;
                    main.post(new Runnable() {
                        @Override public void run() {
                            importing = false;
                            addLinkBtn.setEnabled(true);
                            dialog.dismiss();
                            gifs.clear();
                            gifs.addAll(gifLibrary.list());
                            if (FeedLogic.canSelect(true, selected.size(),
                                    selectedGifs.size()))
                                selectedGifs.add(done.item.id);
                            source = FeedLogic.SOURCE_IMPORTED;
                            updateAll();
                            scheduleExportedReconstruction();
                            toast(done.alreadyExisted
                                    ? I18n.t("Ese GIF ya estaba en tu biblioteca")
                                    : done.trimmedTo10s
                                    ? I18n.t("GIF añadido (recortado a 10 s, el máximo de WhatsApp)")
                                    : I18n.t("GIF convertido y añadido ✓"));
                        }
                    });
                } catch (final GifImporter.ImportException e) {
                    main.post(new Runnable() {
                        @Override public void run() {
                            importing = false;
                            addLinkBtn.setEnabled(true);
                            dialog.dismiss();
                            AlertDialog.Builder b = modernAlert()
                                    .setTitle(I18n.t("No se ha podido importar"))
                                    .setMessage(e.getMessage())
                                    .setPositiveButton(I18n.t("Vale"), null);
                            if (e.diagnostic != null && !e.diagnostic.isEmpty()) {
                                b.setNeutralButton(I18n.t("Copiar diagnóstico"),
                                    new android.content.DialogInterface.OnClickListener() {
                                        @Override public void onClick(
                                                android.content.DialogInterface d, int w) {
                                            android.content.ClipboardManager cm =
                                                (android.content.ClipboardManager)
                                                getSystemService(CLIPBOARD_SERVICE);
                                            if (cm != null) cm.setPrimaryClip(
                                                android.content.ClipData.newPlainText(
                                                    "Zticky", e.diagnostic));
                                            toast(I18n.t("Diagnóstico copiado"));
                                        }
                                    });
                            }
                            b.show();
                        }
                    });
                }
            }
        });
    }

    private void updateSheetInfo() {
        int n = currentSelectedCount();
        int pinCount = selected.size();
        int gifCount = selectedGifs.size();
        MixedPackLogic.Plan plan = MixedPackLogic.plan(pinCount, gifCount);
        sheetTitle.setText(isMixedSelection() ? I18n.t("Crear carpeta mixta")
                : isAnimatedOnlySelection() ? I18n.t("Crear carpeta animada")
                : I18n.t("Crear nueva carpeta"));
        if (plan.kind == MixedPackLogic.KIND_TWO_PACKS) {
            sheetNote.setText(I18n.t("WhatsApp separa estáticos y animados: dos carpetas con el mismo nombre y kaomoji, primero la estática (")
                    + plan.staticPackSize() + I18n.t(") y luego la animada (")
                    + plan.animatedPackSize() + I18n.t(" GIF animados de verdad, nunca foto fija). Si un tipo tiene 1-2, se repite hasta 3 para el mínimo de WhatsApp."));
        } else if (isAnimatedOnlySelection()) {
            sheetNote.setText(I18n.t("Carpeta solo de GIF animados de verdad, nunca foto fija. WhatsApp te pedirá confirmar."));
        } else {
            sheetNote.setText(I18n.t("Entre 3 y 30 stickers. Cada carpeta lleva un kaomoji aleatorio en el nombre. WhatsApp te pedirá confirmar."));
        }
        if (n < MIN_PACK) {
            sheetInfo.setText(n + " / " + MAX_PACK + I18n.t(" · te faltan ") + (MIN_PACK - n)
                    + I18n.t(" para el mínimo de 3 de WhatsApp."));
        } else if (isMixedSelection()) {
            sheetInfo.setText(n + " / " + MAX_PACK + " · " + pinCount
                    + I18n.t(" stickers + ") + gifCount + I18n.t(" GIF")
                    + (n >= MAX_PACK ? I18n.t(" · máximo alcanzado.") : I18n.t(".")));
        } else if (n >= MAX_PACK) {
            sheetInfo.setText(n + " / " + MAX_PACK + I18n.t(" · máximo de WhatsApp alcanzado."));
        } else {
            sheetInfo.setText(n + " / " + MAX_PACK
                    + (isAnimatedOnlySelection() ? I18n.t(" GIF para tu carpeta.") : I18n.t(" stickers para tu carpeta.")));
        }
        createBtn.setText(plan.packCount() == 2
                ? I18n.t("Crear 2 carpetas y añadir a WhatsApp")
                : I18n.t("Crear y añadir a WhatsApp"));
        createBtn.setEnabled(n >= MIN_PACK);
        createBtn.setAlpha(n >= MIN_PACK ? 1f : 0.45f);
    }

    @Override
    public void onBackPressed() {
        if (viewerOverlay != null && viewerOverlay.getVisibility() == View.VISIBLE) {
            closeViewer();
        } else if (helpOverlay.getVisibility() == View.VISIBLE) {
            closeHelp();
        } else if (drawerOverlay.getVisibility() == View.VISIBLE) {
            closeDrawer();
        } else if (sheetOverlay.getVisibility() == View.VISIBLE) {
            closeSheet();
        } else if (manualExportedMode) {
            cancelManualExported();
        } else {
            super.onBackPressed();
        }
    }

    // ---------- Estado / refresco ----------

    private void updateAll() {
        rebuildOrder();
        if (exportedBtn != null) {
            exportedBtn.setText(PinVisibility.label(onlyExported));
            exportedBtn.setContentDescription(onlyExported
                    ? I18n.t("Solo exportadas en gris. Tocar para volver al feed normal")
                    : I18n.t("Feed normal sin exportadas. Tocar para ver solo exportadas"));
            exportedBtn.setBackground(rounded(COL_LAV, 99,
                    onlyExported ? COL_LAV_TEXT : 0, onlyExported ? 2 : 0));
            exportedBtn.setAlpha(onlyExported ? 1f : 0.75f);
        }
        boardTitle.setText(store.hasBoard()
                ? store.getBoard().displayName() : I18n.t("Elige tu tablero"));
        updateSelectionControls();
        updateManualExportedUi();
        int[] chipBg = {COL_PEACH, COL_LAV, COL_BLUE};
        int[] chipTx = {COL_PEACH_TEXT, COL_LAV_TEXT, COL_BLUE_TEXT};
        for (int i = 0; i < chipBtns.size(); i++) {
            Button chip = chipBtns.get(i);
            boolean on = i == source;
            chip.setTextColor(chipTx[i]);
            chip.setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            chip.setBackground(rounded(chipBg[i], 99, on ? chipTx[i] : 0, on ? 2 : 0));
        }
        // Origen: tablero, importados (locales/añadidos/GIF) o todo mezclado.
        List<Pin> sourcePins;
        if (source == FeedLogic.SOURCE_BOARD) sourcePins = pins;
        else if (source == FeedLogic.SOURCE_IMPORTED)
            sourcePins = mergeSorted(localPins, addedPins);
        else sourcePins = mergeSorted(mergeSorted(pins, localPins), addedPins);
        List<Pin> all = new ArrayList<>(sourcePins);
        PinMerge.dedupe(all); // cero duplicados también en la rejilla
        PinVisibility.Result vis = PinVisibility.filter(all,
                exportedStore.snapshotIds(), onlyExported, hiddenFeedKeys);
        filtered.clear();
        filtered.addAll(vis.visible);
        hiddenExportedCount = vis.hiddenExported;
        List<GifIndex.Item> sourceGifs = new ArrayList<>();
        if (FeedLogic.includesImported(source)) {
            for (GifIndex.Item item : gifs) {
                if (hiddenFeedKeys.contains("gif:" + item.id)) continue;
                boolean exported = exportedStore.isExportedGif(item);
                if (exported == onlyExported) sourceGifs.add(item);
                else if (exported) hiddenExportedCount++;
            }
        }
        feed.clear();
        feed.addAll(FeedLogic.merge(filtered, sourceGifs));
        adapter.notifyDataSetChanged();
        boolean boardSource = FeedLogic.includesBoard(source);
        moreBtn.setVisibility(boardSource ? View.VISIBLE : View.GONE);
        allBtn.setVisibility(boardSource ? View.VISIBLE : View.GONE);
        gifRowLabel.setVisibility(View.GONE);
        int total = Math.max(store.getTotal(), pins.size());
        counterText.setText(onlyExported
                ? feed.size() + I18n.t(" exportadas en gris")
                : feed.size() + I18n.t(" visibles")
                        + (hiddenExportedCount > 0
                                ? I18n.t(" · ") + hiddenExportedCount + I18n.t(" exportadas ocultas")
                                : I18n.t(""))
                        + (boardSource ? I18n.t(" · ") + pins.size() + I18n.t("/~") + total + I18n.t(" cargados") : I18n.t("")));
        progress.setMax(Math.max(1, total));
        progress.setProgress(Math.min(pins.size(), total));
        if (feed.isEmpty()) {
            emptyText.setVisibility(View.VISIBLE);
            emptyText.setText(source == FeedLogic.SOURCE_IMPORTED
                    ? I18n.t("Todavía no hay importados.\n\nAñade con ➕ una imagen, vídeo o GIF, o pega un enlace.")
                    : !store.hasBoard()
                    ? I18n.t("Aún no has elegido tablero.\n\nAbre ⋯ para pegar ")
                            + I18n.t("el enlace de uno o iniciar sesión en Pinterest.")
                    : loading ? I18n.t("Cargando pines…")
                    : onlyExported
                            ? I18n.t("No hay exportadas en lo cargado.\n\n")
                                    + I18n.t("Toca ◉ Exportadas para volver al feed normal.")
                    : hiddenExportedCount > 0
                            ? I18n.t("Todo lo cargado ya está exportado y oculto.\n\n")
                                    + I18n.t("Toca ◎ Exportadas para ver solo las exportadas en gris.")
                    : I18n.t("Todavía no hay pines cargados."));
        } else {
            emptyText.setVisibility(View.GONE);
        }
        moreBtn.setEnabled(!loading && store.hasBoard());
        moreBtn.setAlpha(moreBtn.isEnabled() ? 1f : 0.45f);
        if (!loadingAll) {
            allBtn.setEnabled(!loading && store.hasBoard());
            allBtn.setText(store.isReachedEnd() ? I18n.t("Completo") : I18n.t("Todo"));
            allBtn.setAlpha(allBtn.isEnabled() ? 1f : 0.45f);
        }
        if (sheetOverlay.getVisibility() == View.VISIBLE) updateSheetInfo();
    }

    /** Fusión lineal de dos listas ya ordenadas por fecha descendente. */
    private static List<Pin> mergeSorted(List<Pin> a, List<Pin> b) {
        if (b.isEmpty()) return a;
        if (a.isEmpty()) return b;
        List<Pin> out = new ArrayList<>(a.size() + b.size());
        int i = 0, j = 0;
        while (i < a.size() && j < b.size()) {
            Pin pa = a.get(i), pb = b.get(j);
            if (pb.createdAt == 0 || (pa.createdAt != 0
                    && pa.createdAt >= pb.createdAt)) {
                out.add(pa); i++;
            } else {
                out.add(pb); j++;
            }
        }
        while (i < a.size()) out.add(a.get(i++));
        while (j < b.size()) out.add(b.get(j++));
        return out;
    }

    private void updateSelectionControls() {
        int selCount = currentSelectedCount();
        selectedText.setText(selCount + " / " + MAX_PACK);
        selectedText.setVisibility(AddMedia.counterVisible(selCount)
                ? View.VISIBLE : View.GONE);
        if (viewBtn != null) viewBtn.setVisibility(selCount > 0 && !manualExportedMode
                ? View.VISIBLE : View.GONE);
        fab.setCount(selCount);
        fab.setVisibility(AddMedia.whatsappVisible(selCount, manualExportedMode)
                ? View.VISIBLE : View.GONE);
        if (selectionActionsRow != null) selectionActionsRow.setVisibility(
                selCount > 0 && !manualExportedMode ? View.VISIBLE : View.GONE);
    }
    private void updateSelectionUi() {
        updateSelectionControls();
        updateManualExportedUi();
        if (sheetOverlay.getVisibility() == View.VISIBLE) updateSheetInfo();
    }

    /** Globitos de marcar exportados: solo en ese modo y sin GIF. */
    private void updateManualExportedUi() {
        if (manualExportedRow == null) return;
        boolean show = manualExportedMode;
        manualExportedRow.setVisibility(show ? View.VISIBLE : View.GONE);
        if (markExportedBtn != null) {
            boolean any = !manualExported.isEmpty();
            markExportedBtn.setEnabled(any);
            markExportedBtn.setAlpha(any ? 1f : 0.45f);
        }
    }

    /**
     * Globito «Exportadas»: filtro exclusivo. Al cambiar, ninguna
     * selección queda sobre un pin que ya no se ve.
     */
    // ---------- Visualizar selección (v1.9.0) ----------
    private FrameLayout buildViewer() {
        FrameLayout overlay = new FrameLayout(this);
        overlay.setVisibility(View.GONE);
        overlay.setClickable(true);
        overlay.setBackgroundColor(COL_BG);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(18), dp(16), dp(14));
        viewerTitle = new TextView(this);
        viewerTitle.setTextColor(COL_TEXT);
        viewerTitle.setTextSize(18);
        viewerTitle.setTypeface(Typeface.DEFAULT_BOLD);
        col.addView(viewerTitle);
        FrameLayout stage = new FrameLayout(this);
        viewerImage = new ImageView(this);
        viewerImage.setScaleType(ImageView.ScaleType.FIT_CENTER);
        viewerImage.setAdjustViewBounds(true);
        stage.addView(viewerImage, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        TextView prev = viewerArrow("‹", I18n.t("Anterior"));
        prev.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { stepViewer(-1); }
        });
        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(dp(48), dp(48));
        plp.gravity = Gravity.CENTER_VERTICAL | Gravity.START;
        stage.addView(prev, plp);
        TextView next = viewerArrow("›", I18n.t("Siguiente"));
        next.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { stepViewer(1); }
        });
        FrameLayout.LayoutParams nlp = new FrameLayout.LayoutParams(dp(48), dp(48));
        nlp.gravity = Gravity.CENTER_VERTICAL | Gravity.END;
        stage.addView(next, nlp);
        col.addView(stage, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.addView(viewerAction(I18n.t("Deseleccionar"), COL_PINK, COL_PINK_TEXT, 0),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button exported = viewerAction(I18n.t("Ya exportado"), COL_LAV, COL_LAV_TEXT, 1);
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        elp.leftMargin = dp(8); elp.rightMargin = dp(8);
        actions.addView(exported, elp);
        actions.addView(viewerAction(I18n.t("Eliminar del feed"), COL_PEACH, COL_PEACH_TEXT, 2),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(actions);
        TextView close = new TextView(this);
        close.setText("✕");
        close.setTextColor(COL_TEXT);
        close.setTextSize(20);
        close.setTypeface(Typeface.DEFAULT_BOLD);
        close.setGravity(Gravity.CENTER);
        close.setBackground(rounded(COL_SURFACE2, 99, COL_BORDER, 1));
        close.setContentDescription(I18n.t("Cerrar visualización"));
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { closeViewer(); }
        });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(dp(52), dp(52));
        clp.gravity = Gravity.CENTER_HORIZONTAL;
        clp.topMargin = dp(12);
        col.addView(close, clp);
        overlay.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return overlay;
    }
    private TextView viewerArrow(String text, String desc) {
        TextView t = new TextView(this);
        t.setText(text); t.setTextColor(COL_BLUE_TEXT); t.setTextSize(30);
        t.setTypeface(Typeface.DEFAULT_BOLD); t.setGravity(Gravity.CENTER);
        t.setBackground(rounded(COL_BLUE_LIGHT, 99, COL_BLUE, 1));
        t.setContentDescription(desc); t.setClickable(true);
        return t;
    }
    private Button viewerAction(String text, int bg, int fg, final int action) {
        Button b = new Button(this);
        b.setText(text); b.setAllCaps(false); b.setSingleLine(true);
        b.setTextSize(12); b.setTypeface(Typeface.DEFAULT_BOLD); b.setTextColor(fg);
        b.setMinHeight(0); b.setMinimumHeight(0); b.setMinWidth(0); b.setMinimumWidth(0);
        b.setPadding(dp(6), dp(12), dp(6), dp(12));
        b.setBackground(rounded(bg, 99, 0, 0));
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { viewerAct(action); }
        });
        return b;
    }
    private void openViewer() {
        viewerItems.clear();
        for (String key : selected) {
            Pin p = findPin(key);
            if (p != null) viewerItems.add(p);
        }
        for (String id : selectedGifs) {
            for (GifIndex.Item item : gifs) if (item.id.equals(id)) viewerItems.add(item);
        }
        if (viewerItems.isEmpty()) return;
        viewerIndex = 0;
        viewerOverlay.setVisibility(View.VISIBLE);
        showViewerItem();
    }
    private Pin findPin(String key) {
        for (Pin p : pins) if (p.key().equals(key)) return p;
        for (Pin p : localPins) if (p.key().equals(key)) return p;
        for (Pin p : addedPins) if (p.key().equals(key)) return p;
        return null;
    }
    private void closeViewer() {
        viewerOverlay.setVisibility(View.GONE);
        Drawable d = viewerImage.getDrawable();
        if (d instanceof AnimatedImageDrawable) ((AnimatedImageDrawable) d).stop();
        updateAll();
    }
    private void stepViewer(int delta) {
        if (viewerItems.isEmpty()) return;
        viewerIndex = (viewerIndex + delta + viewerItems.size()) % viewerItems.size();
        showViewerItem();
    }
    private void showViewerItem() {
        if (viewerItems.isEmpty()) { closeViewer(); return; }
        viewerIndex = Math.max(0, Math.min(viewerIndex, viewerItems.size() - 1));
        viewerTitle.setText(I18n.t("Visualizar") + " · " + (viewerIndex + 1)
                + I18n.t(" de ") + viewerItems.size());
        Object item = viewerItems.get(viewerIndex);
        Drawable old = viewerImage.getDrawable();
        if (old instanceof AnimatedImageDrawable) ((AnimatedImageDrawable) old).stop();
        if (item instanceof Pin) {
            Pin pin = (Pin) item;
            viewerImage.setTag("viewer:" + pin.key());
            if (pin.isLocal()) imageLoader.loadUri(this, pin.localUri, viewerImage);
            else imageLoader.load(pin.fullUrl.isEmpty() ? pin.thumbUrl : pin.fullUrl, viewerImage);
        } else {
            final GifIndex.Item gif = (GifIndex.Item) item;
            final String tag = "viewer-gif:" + gif.id;
            viewerImage.setTag(tag);
            Drawable cached = gifDrawableCache.get(gif.id);
            if (cached != null) {
                viewerImage.setImageDrawable(cached);
                if (cached instanceof AnimatedImageDrawable)
                    ((AnimatedImageDrawable) cached).start();
                return;
            }
            work.execute(new Runnable() { @Override public void run() {
                Drawable decoded = null;
                if (Build.VERSION.SDK_INT >= 28) {
                    try {
                        decoded = ImageDecoder.decodeDrawable(
                                ImageDecoder.createSource(gifLibrary.webpFile(gif)));
                    } catch (Exception ignored) { }
                }
                final Drawable result = decoded;
                final Bitmap poster = result == null ? BitmapFactory.decodeFile(
                        gifLibrary.posterFile(gif).getAbsolutePath()) : null;
                main.post(new Runnable() { @Override public void run() {
                    if (result != null) gifDrawableCache.put(gif.id, result);
                    if (!tag.equals(viewerImage.getTag())) return;
                    if (result != null) {
                        viewerImage.setImageDrawable(result);
                        if (result instanceof AnimatedImageDrawable)
                            ((AnimatedImageDrawable) result).start();
                    } else if (poster != null) viewerImage.setImageBitmap(poster);
                }});
            }});
        }
    }
    /** 0 deseleccionar, 1 ya exportado, 2 eliminar del feed. */
    private void viewerAct(final int action) {
        if (viewerItems.isEmpty()) return;
        Object item = viewerItems.remove(viewerIndex);
        if (item instanceof Pin) {
            final Pin pin = (Pin) item;
            selected.remove(pin.key());
            if (action == 1) exportedStore.markPins(
                    java.util.Collections.singletonList(pin));
            if (action == 2) removePinFromFeed(pin);
        } else {
            final GifIndex.Item gif = (GifIndex.Item) item;
            selectedGifs.remove(gif.id);
            if (action == 1) exportedStore.markGifs(
                    java.util.Collections.singletonList(gif));
            if (action == 2) {
                gifDrawableCache.remove(gif.id);
                gifs.remove(gif);
                work.execute(new Runnable() { @Override public void run() {
                    gifLibrary.delete(gif);
                }});
            }
        }
        rebuildOrder();
        updateSelectionUi();
        if (viewerItems.isEmpty()) { closeViewer(); return; }
        if (viewerIndex >= viewerItems.size()) viewerIndex = viewerItems.size() - 1;
        showViewerItem();
        toast(action == 0 ? I18n.t("Deseleccionado")
                : action == 1 ? I18n.t("Marcado como exportado")
                : I18n.t("Eliminado del feed"));
    }
    private void removePinFromFeed(Pin pin) {
        boolean wasAdded = addedPins.remove(pin);
        if (wasAdded) saveAddedPins();
        // Tablero/local: oculto persistente, no se borra el original.
        hiddenFeedKeys.add(pin.key());
        getSharedPreferences("estado", MODE_PRIVATE).edit()
                .putStringSet("hidden_feed", new java.util.HashSet<>(hiddenFeedKeys))
                .apply();
    }

    /** 1 marcar exportado, 2 eliminar del feed: toda la selección. */
    private void bulkSelectionAction(int action){
        List<Pin> selPins=new ArrayList<>();List<GifIndex.Item> selGifs=new ArrayList<>();
        for(String k:selected){Pin pin=findPin(k);if(pin!=null)selPins.add(pin);}
        for(String id:selectedGifs)for(GifIndex.Item g:gifs)if(g.id.equals(id))selGifs.add(g);
        int n=selPins.size()+selGifs.size();if(n==0)return;
        if(action==1){exportedStore.markPins(selPins);exportedStore.markGifs(selGifs);}
        else{for(Pin pin:selPins)removePinFromFeed(pin);
            for(GifIndex.Item g:selGifs){gifDrawableCache.remove(g.id);gifs.remove(g);
                final GifIndex.Item fg=g;work.execute(new Runnable(){@Override public void run(){gifLibrary.delete(fg);}});}}
        selected.clear();selectedGifs.clear();rebuildOrder();pruneHiddenSelections();updateAll();
        toast(action==1?I18n.t("✓ ")+n+I18n.t(" marcados como exportados")
                :n+I18n.t(" eliminados del feed"));
    }
    private void toggleOnlyExported() {
        onlyExported = !onlyExported;
        getSharedPreferences(I18n.t("estado"), MODE_PRIVATE).edit()
                .putBoolean(I18n.t("only_exported"), onlyExported).apply();
        pruneHiddenSelections();
        updateAll();
        toast(onlyExported
                ? I18n.t("Solo exportadas en gris")
                : I18n.t("Feed normal sin exportadas"));
    }

    /**
     * Quita selecciones que no pertenecen a la vista actual:
     * exportadas en feed normal, no exportadas en solo exportadas.
     */
    private void pruneHiddenSelections() {
        java.util.Set<String> ids = exportedStore.snapshotIds();
        java.util.Set<String> visibleKeys = new java.util.HashSet<>();
        for (Pin pin : pins) {
            boolean exported = ExportedIds.isExported(ids, ExportedIds.pinKeys(pin));
            if (exported == onlyExported) visibleKeys.add(pin.key());
        }
        for (Pin pin : localPins) {
            boolean exported = ExportedIds.isExported(ids, ExportedIds.pinKeys(pin));
            if (exported == onlyExported) visibleKeys.add(pin.key());
        }
        for (Pin pin : addedPins) {
            boolean exported = ExportedIds.isExported(ids, ExportedIds.pinKeys(pin));
            if (exported == onlyExported) visibleKeys.add(pin.key());
        }
        java.util.Iterator<String> git = selectedGifs.iterator();
        while (git.hasNext()) {
            String id = git.next();
            for (GifIndex.Item item : gifs) {
                if (item.id.equals(id)
                        && exportedStore.isExportedGif(item) != onlyExported) git.remove();
            }
        }
        selected.retainAll(visibleKeys);
        java.util.Iterator<Map.Entry<String, Pin>> mit =
                manualExported.entrySet().iterator();
        while (mit.hasNext()) {
            Map.Entry<String, Pin> e = mit.next();
            boolean exported = ExportedIds.isExported(ids,
                    ExportedIds.pinKeys(e.getValue()));
            if (exported != onlyExported) mit.remove();
        }
    }

    /** Pulsación larga en un pin: entra en modo marcar exportados. */
    private void enterManualExportedMode(Pin pin) {
        manualExportedMode = true;
        manualExported.put(pin.key(), pin);
        refreshVisibleCells();
        updateSelectionUi();
    }

    /** Sale del modo sin marcar nada; la selección normal no se toca. */
    private void exitManualExportedMode() {
        manualExportedMode = false;
        manualExported.clear();
        updateManualExportedUi();
    }

    private void cancelManualExported() {
        exitManualExportedMode();
        refreshVisibleCells();
        updateSelectionUi();
    }

    /**
     * Marca a mano los elegidos como exportados (gris «✓ exportado»),
     * persistidos en ExportedStore igual que una carpeta confirmada
     * por WhatsApp. Limpia modo/selección manual y confirma con toast.
     */
    private void markManualExported() {
        if (manualExported.isEmpty()) return;
        int n = manualExported.size();
        exportedStore.markPins(new ArrayList<>(manualExported.values()));
        exitManualExportedMode();
        // En feed normal desaparecen; en solo exportadas se quedan en gris.
        pruneHiddenSelections();
        updateAll();
        toast(n == 1
                ? I18n.t("✓ 1 sticker marcado como exportado")
                : I18n.t("✓ ") + n + I18n.t(" stickers marcados como exportados"));
    }

    private long startOfDay(int offsetDays) {
        long now = System.currentTimeMillis();
        if (dayStartCache < 0 || now >= dayStartCache + 86400000L) {
            Calendar c = Calendar.getInstance();
            c.set(Calendar.HOUR_OF_DAY, 0);
            c.set(Calendar.MINUTE, 0);
            c.set(Calendar.SECOND, 0);
            c.set(Calendar.MILLISECOND, 0);
            dayStartCache = c.getTimeInMillis();
        }
        return dayStartCache + offsetDays * 86400000L;
    }

    private String dateLabel(long createdAt) {
        if (createdAt <= 0) return I18n.t("");
        long today = startOfDay(0);
        if (createdAt >= today) return I18n.t("hoy");
        if (createdAt >= today - 86400000L) return I18n.t("ayer");
        long days = (today - createdAt) / 86400000L;
        if (days < 30) return I18n.isEnglish() ? days + "d ago" : "hace " + days + "d";
        return dateFormat().format(new java.util.Date(createdAt));
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
    }

    /**
     * Reconstruye en segundo plano los exportados anteriores a la
     * v1.3.1 comparando por huella visual las carpetas ya creadas con
     * lo cargado ahora. Progresivo: se llama al abrir y cada vez que
     * llegan pines/locales/GIF nuevos; si marca algo, refresca la
     * rejilla y avisa una sola vez por sesión.
     */
    private void scheduleExportedReconstruction() {
        if (exportedReconstructor == null) return;
        exportedReconstructor.schedule(pins, localPins, gifs,
                new ExportedReconstructor.Callback() {
                    @Override public void onReconstructed(final int newlyMarked) {
                        main.post(new Runnable() {
                            @Override public void run() {
                                pruneHiddenSelections();
                                updateAll();
                                if (!reconstructionToastShown) {
                                    reconstructionToastShown = true;
                                    toast(I18n.t("✓ ") + newlyMarked
                                            + I18n.t(" exportados anteriores reconstruidos")
                                            + I18n.t(" por coincidencia visual"));
                                }
                            }
                        });
                    }
                });
    }

    // ---------- Carga de pines ----------

    private void fetchRss(final boolean initial) {
        if (loading || !store.hasBoard()) return;
        loading = true;
        updateAll();
        final int gen = boardGeneration;
        net.execute(new Runnable() {
            @Override public void run() {
                try {
                    List<Pin> rss = client.fetchRss();
                    if (gen != boardGeneration) return; // tablero cambiado
                    final int added = PinStore.merge(pins, rss);
                    store.save(pins);
                    main.post(new Runnable() {
                        @Override public void run() {
                            loading = false;
                            updateAll();
                            scheduleExportedReconstruction();
                            if (maybeAutoClearCache()) return;
                            if (initial && pins.isEmpty()) {
                                showError(I18n.t("Pinterest no ha devuelto pines del tablero."),
                                        new Runnable() {
                                            @Override public void run() { fetchRss(true); }
                                        });
                            } else if (added > 0 && !initial) {
                                toast(added + I18n.t(" pines nuevos"));
                            }
                        }
                    });
                } catch (final Exception e) {
                    main.post(new Runnable() {
                        @Override public void run() {
                            loading = false;
                            updateAll();
                            if (initial) {
                                showError(I18n.t("No se han podido cargar los pines. Revisa tu conexión e inténtalo otra vez."),
                                        new Runnable() {
                                            @Override public void run() { fetchRss(true); }
                                        });
                            }
                        }
                    });
                }
            }
        });
    }

    private void loadMore(final boolean all) {
        if (loading) return;
        if (!store.hasBoard()) { showWelcome(); return; }
        if (store.isReachedEnd() && pins.size() >= store.getTotal() * 0.8) {
            toast(I18n.t("Ya está todo el tablero cargado"));
            return;
        }
        if (store.isReachedEnd()) {
            // Fin marcado pero con muchos pines sin cargar: fue un corte,
            // no el final real. Reintentar paginación fresca antes de
            // pedir login; solo si este intento se corta se ofrece conectar.
            store.setReachedEnd(false);
            store.setBookmark(I18n.t(""));
        }
        loading = true;
        loadingAll = all;
        cancelAll = false;
        if (all) {
            allBtn.setText(I18n.t("Cancelar"));
            allBtn.setEnabled(true);
            allBtn.setAlpha(1f);
        } else {
            moreBtn.setText(I18n.t("…"));
        }
        updateAll();
        if (all) { // updateAll no toca el botón en modo cancelar; reponer
            allBtn.setText(I18n.t("Cancelar"));
            allBtn.setEnabled(true);
            allBtn.setAlpha(1f);
        }
        final int gen = boardGeneration;
        net.execute(new Runnable() {
            @Override public void run() {
                int addedTotal = 0;
                int pages = 0;
                boolean cutShort = false;
                try {
                    String boardId = store.getBoardId();
                    if (boardId.isEmpty()) {
                        PinterestClient.BoardInfo info = client.resolveBoard();
                        boardId = info.boardId;
                        if (!boardId.isEmpty()) store.setBoardId(boardId);
                        if (info.pinCount > 0) store.setTotal(info.pinCount);
                        if (boardId.isEmpty()) {
                            // Sin id no se puede paginar: error en llano,
                            // nunca el detalle técnico crudo.
                            throw new IllegalStateException(isLoggedIn()
                                    ? I18n.t("board-id-con-sesion") : I18n.t("board-id-sin-sesion"));
                        }
                    }
                    String bookmark = store.getBookmark();
                    int maxPages = all ? 60 : 12;
                    while (pages < maxPages && !cancelAll) {
                        if (gen != boardGeneration) return;
                        PinterestClient.Page page = client.fetchPage(boardId, bookmark);
                        if (gen != boardGeneration) return;
                        pages++;
                        int added = PinStore.merge(pins, page.pins);
                        addedTotal += added;
                        // Guardar por tandas, no serializar todo el
                        // JSON en cada página de «Todo».
                        if (pages % 4 == 0 || page.end) store.save(pins);
                        String prevBookmark = bookmark;
                        bookmark = page.nextBookmark;
                        store.setBookmark(bookmark);
                        final boolean done = page.end || page.pins.isEmpty()
                                || bookmark.equals(prevBookmark);
                        if (done) {
                            store.setReachedEnd(true);
                            cutShort = pins.size() < store.getTotal() * 0.8;
                            postUpdate();
                            break;
                        }
                        postUpdate();
                        // +50 sigue paginando hasta juntar ~50 nuevos:
                        // la primera página solapa mucho con el RSS.
                        if (!all && addedTotal >= 50) break;
                        Thread.sleep(400);
                    }
                    if (gen == boardGeneration) store.save(pins);
                    final int addedF = addedTotal;
                    final boolean cutF = cutShort;
                    final boolean cancelled = cancelAll;
                    main.post(new Runnable() {
                        @Override public void run() {
                            finishLoad();
                            scheduleExportedReconstruction();
                            if (maybeAutoClearCache()) return;
                            if (cancelled) {
                                toast(I18n.t("Carga cancelada. Quedan ") + pins.size() + I18n.t(" pines guardados."));
                            } else if (cutF && !isLoggedIn()) {
                                pendingAfterLogin = all ? 2 : 1;
                                offerLogin(I18n.t("Pinterest ha cortado la carga en ") + pins.size()
                                        + I18n.t(" de ~") + store.getTotal() + I18n.t(" pines (fin de ")
                                        + I18n.t("paginación sin sesión). Conecta tu cuenta una ")
                                        + I18n.t("vez y sigo desde ahí."));
                            } else if (cutF) {
                                pendingAfterLogin = all ? 2 : 1;
                                offerLogin(I18n.t("Pinterest ha cortado la carga en ")
                                        + pins.size() + I18n.t(" de ~") + store.getTotal()
                                        + I18n.t(" pines aun con sesión. Puede que haya ")
                                        + I18n.t("caducado o que te pida verificación. ")
                                        + I18n.t("Vuelve a entrar y sigo desde ahí; lo ")
                                        + I18n.t("ya cargado no se pierde."));
                            } else if (store.isReachedEnd()) {
                                toast(I18n.t("Tablero completo: ") + pins.size() + I18n.t(" pines"));
                            } else if (addedF > 0) {
                                toast(I18n.t("+") + addedF + I18n.t(" pines (") + pins.size() + I18n.t(" en total)"));
                            } else {
                                toast(I18n.t("No han llegado pines nuevos"));
                            }
                        }
                    });
                } catch (final Exception e) {
                    main.post(new Runnable() {
                        @Override public void run() {
                            finishLoad();
                            if (e instanceof PinterestClient.HttpError) {
                                int code = ((PinterestClient.HttpError) e).code;
                                if (code == 401 || code == 403 || code == 429) {
                                    pendingAfterLogin = all ? 2 : 1;
                                    offerLogin(I18n.t("Pinterest ha rechazado la carga (error HTTP ")
                                            + code + I18n.t(") tras reintentar. Conecta tu cuenta ")
                                            + I18n.t("una vez y lo reintento."));
                                    return;
                                }
                                showError(I18n.t("No se han podido cargar más pines (error HTTP ")
                                        + code + I18n.t("). Revisa tu conexión e inténtalo otra vez."),
                                        new Runnable() {
                                            @Override public void run() { loadMore(all); }
                                        });
                                return;
                            }
                            String detail = e.getMessage();
                            if (I18n.t("board-id-sin-sesion").equals(detail)) {
                                pendingAfterLogin = all ? 2 : 1;
                                offerLogin(I18n.t("Sin sesión, Pinterest solo deja ver ")
                                        + I18n.t("los 25 pines recientes de ")
                                        + store.getBoard().displayName()
                                        + I18n.t(". Conecta tu cuenta una vez y sigo ")
                                        + I18n.t("cargando desde ahí."));
                                return;
                            }
                            showError(I18n.t("board-id-con-sesion").equals(detail)
                                    ? I18n.t("Pinterest no ha dado los datos del tablero ")
                                      + store.getBoard().displayName()
                                      + I18n.t(" aun con sesión. Puede pedirte ")
                                      + I18n.t("verificación o haber cortado por ")
                                      + I18n.t("anti-bot; espera un poco y reintenta.")
                                    : I18n.t("No se han podido cargar más pines. ")
                                      + I18n.t("Revisa tu conexión e inténtalo otra vez."),
                                    new Runnable() {
                                        @Override public void run() { loadMore(all); }
                                    });
                        }
                    });
                }
            }
        });
    }

    private void postUpdate() {
        main.post(new Runnable() {
            @Override public void run() {
                updateAll();
                scheduleExportedReconstruction();
                if (loadingAll && !cancelAll) {
                    allBtn.setText(I18n.t("Cancelar"));
                    allBtn.setEnabled(true);
                    allBtn.setAlpha(1f);
                }
            }
        });
    }

    private void finishLoad() {
        loading = false;
        loadingAll = false;
        cancelAll = false;
        moreBtn.setText(I18n.t("+50"));
        updateAll();
    }

    private boolean isLoggedIn() {
        // Sesión real en www o es.pinterest.com (_auth con id, no solo
        // cookies anónimas); la detección vive en PinterestClient.
        return PinterestClient.isLoggedIn();
    }

    private void showError(String msg, final Runnable retry) {
        modernAlert()
                .setTitle(I18n.t("Algo ha fallado"))
                .setMessage(msg)
                .setPositiveButton(I18n.t("Reintentar"), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { retry.run(); }
                })
                .setNegativeButton(I18n.t("Cerrar"), null)
                .show();
    }

    private void offerLogin(String msg) {
        showConnectScreen(msg);
    }

    // ---------- Primera vez y muestra ----------

    private TextView dialogTitle(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(COL_TEXT);
        t.setTextSize(20);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, 0, 0, dp(8));
        return t;
    }

    private TextView dialogBody(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(COL_MUTED);
        t.setTextSize(14);
        t.setLineSpacing(dp(3), 1f);
        t.setPadding(0, 0, 0, dp(14));
        return t;
    }

    private Button dialogButton(String text, int bg, int fg) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(15);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(fg);
        b.setPadding(dp(16), dp(13), dp(16), dp(13));
        b.setBackground(rounded(bg, 99, 0, 0));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(10);
        b.setLayoutParams(lp);
        return b;
    }

    private LinearLayout dialogCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(rounded(COL_SURFACE, 16, COL_BORDER, 1));
        card.setPadding(dp(14), dp(13), dp(14), dp(4));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(12);
        card.setLayoutParams(lp);
        return card;
    }

    private TextView cardTitle(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(COL_TEXT);
        t.setTextSize(15);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, 0, 0, dp(5));
        return t;
    }

    /**
     * Bienvenida de primera vez: nada viene precargado. Pegar el enlace
     * de un tablero público (con aviso del límite sin sesión) o iniciar
     * sesión con correo para elegir entre tus tableros. También se puede
     * mirar la muestra o entrar a usar carpetas locales/GIF ya guardados.
     */
    private void showWelcome() {
        if (isFinishing()) return;
        final Dialog dialog = new ModernDialog();
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(COL_BG);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(22), dp(28), dp(22), dp(24));
        scroll.addView(layout);

        TextView logo = new TextView(this);
        logo.setText(I18n.t("Z"));
        logo.setTextColor(COL_LAV_TEXT);
        logo.setTextSize(34);
        logo.setTypeface(Typeface.DEFAULT_BOLD);
        logo.setGravity(Gravity.CENTER);
        logo.setBackground(rounded(COL_LAV, 99, COL_BORDER, 1));
        LinearLayout.LayoutParams logoLp = new LinearLayout.LayoutParams(dp(72), dp(72));
        logoLp.gravity = Gravity.CENTER_HORIZONTAL;
        logoLp.bottomMargin = dp(14);
        layout.addView(logo, logoLp);

        TextView title = dialogTitle(I18n.t("Bienvenido a Zticky"));
        title.setGravity(Gravity.CENTER);
        layout.addView(title);
        TextView sub = dialogBody(I18n.t("Elige cómo empezar. Nada viene precargado: ")
                + I18n.t("tu tablero lo pones tú."));
        sub.setGravity(Gravity.CENTER);
        layout.addView(sub);
        ImageView welcomeShot = new ImageView(this);
        welcomeShot.setImageResource(R.drawable.example_screenshot);
        welcomeShot.setScaleType(ImageView.ScaleType.FIT_CENTER);
        welcomeShot.setAdjustViewBounds(true);
        welcomeShot.setContentDescription(I18n.t("Captura de Zticky con un tablero cargado"));
        LinearLayout.LayoutParams shotLp = new LinearLayout.LayoutParams(dp(170), dp(368));
        shotLp.gravity = Gravity.CENTER_HORIZONTAL;
        shotLp.bottomMargin = dp(16);
        layout.addView(welcomeShot, shotLp);

        LinearLayout linkCard = dialogCard();
        linkCard.addView(cardTitle(I18n.t("Añadir un tablero")));
        linkCard.addView(dialogBody(I18n.t("Pega el enlace de un tablero público ")
                + I18n.t("de Pinterest.")));
        TextView warn = new TextView(this);
        warn.setText(I18n.t("Sin iniciar sesión, Pinterest limita la carga ")
                + I18n.t("a unos 25 pines."));
        warn.setTextColor(COL_PEACH_TEXT);
        warn.setTextSize(13);
        warn.setTypeface(Typeface.DEFAULT_BOLD);
        warn.setBackground(rounded(COL_PEACH, 12, COL_PEACH_BORDER, 1));
        warn.setPadding(dp(11), dp(9), dp(11), dp(9));
        LinearLayout.LayoutParams warnLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        warnLp.bottomMargin = dp(10);
        linkCard.addView(warn, warnLp);
        final EditText input = new EditText(this);
        input.setHint(I18n.t("pinterest.com/usuario/tablero"));
        input.setSingleLine(true);
        input.setTextColor(COL_TEXT);
        input.setHintTextColor(COL_MUTED);
        input.setTextSize(14);
        input.setBackground(rounded(COL_BG, 99, COL_BORDER, 1));
        input.setPadding(dp(14), dp(11), dp(14), dp(11));
        LinearLayout.LayoutParams inputLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        inputLp.bottomMargin = dp(10);
        linkCard.addView(input, inputLp);
        Button useBoard = dialogButton(I18n.t("Usar este tablero"), COL_BLUE, COL_BLUE_TEXT);
        useBoard.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                BoardRef board = BoardRef.parsePasted(input.getText().toString());
                if (board == null) {
                    toast(I18n.t("No he entendido ese enlace. Prueba con la URL ")
                            + I18n.t("completa del tablero."));
                    return;
                }
                dialog.dismiss();
                switchBoard(board);
            }
        });
        linkCard.addView(useBoard);
        layout.addView(linkCard);

        LinearLayout loginCard = dialogCard();
        loginCard.addView(cardTitle(I18n.t("Iniciar sesión en Pinterest")));
        loginCard.addView(dialogBody(I18n.t("Con tu correo y contraseña tendrás ")
                + I18n.t("acceso total a tus tableros y podrás cargar todos los pines.")));
        Button login = dialogButton(I18n.t("Iniciar sesión con correo"),
                COL_MINT, COL_MINT_TEXT);
        login.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                dialog.dismiss();
                pendingAfterLogin = 3;
                showConnectScreen(null, true);
            }
        });
        loginCard.addView(login);
        layout.addView(loginCard);

        Button example = dialogButton(I18n.t("📌  Sigue mi tablero de stickers"), COL_LAV, COL_LAV_TEXT);
        example.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                dialog.dismiss();
                followZBoard();
            }
        });
        layout.addView(example);
        Button later = dialogButton(I18n.t("Ahora no, usar mis carpetas y GIF"),
                COL_SURFACE2, COL_MUTED);
        later.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dialog.dismiss(); }
        });
        layout.addView(later);
        TextView disclaimer = new TextView(this);
        disclaimer.setText(I18n.t("Si inicias sesión tendrás acceso a todos tus pines ")
                + I18n.t("y tableros. Si solo pegas el enlace, Pinterest te dejará ")
                + I18n.t("ver 25 pines como máximo."));
        disclaimer.setTextColor(COL_MUTED);
        disclaimer.setTextSize(11);
        disclaimer.setGravity(Gravity.CENTER);
        disclaimer.setLineSpacing(dp(2), 1f);
        layout.addView(disclaimer);

        dialog.setContentView(scroll);
        dialog.show();
    }

    /**
     * Bienvenida solo primera vez y novedades una vez por versión.
     * Usuarios con datos previos no ven bienvenida; instalación nueva
     * no ve novedades tras la bienvenida.
     */
    private boolean maybeShowWelcomeOrNews(boolean shared) {
        SharedPreferences prefs = getSharedPreferences(I18n.t("estado"), MODE_PRIVATE);
        boolean welcomeSeen = prefs.getBoolean(I18n.t("welcome_seen"), false);
        int lastSeen = prefs.getInt(I18n.t("last_seen_version"), 0);
        boolean hasData = store.hasBoard() || !pins.isEmpty() || !gifs.isEmpty()
                || localFolderStore.hasFolders();
        if (!welcomeSeen && !hasData && lastSeen == 0) {
            prefs.edit().putBoolean(I18n.t("welcome_seen"), true)
                    .putInt(I18n.t("last_seen_version"), VERSION_CODE).apply();
            if (!shared) { showWelcome(); return true; }
            return false;
        }
        if (!welcomeSeen && hasData) {
            prefs.edit().putBoolean(I18n.t("welcome_seen"), true).apply();
        }
        if (lastSeen != 0 && lastSeen < VERSION_CODE && !shared) {
            prefs.edit().putInt(I18n.t("last_seen_version"), VERSION_CODE).apply();
            showWhatsNew();
        } else if (lastSeen == 0) {
            prefs.edit().putInt(I18n.t("last_seen_version"), VERSION_CODE).apply();
        }
        return false;
    }

    private void showWhatsNew() {
        if (isFinishing()) return;
        final Dialog dialog = new ModernDialog();
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(COL_BG);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(24), dp(28), dp(24), dp(24));
        scroll.addView(layout);
        layout.addView(dialogTitle(I18n.t("Novedades") + " · " + Config.versionLabel()));
        layout.addView(dialogBody(I18n.t("Esto ha cambiado en esta versión:")));
        String[] items = {
            I18n.t("Ventanas redondas estilo Android moderno en toda la app.")
        };
        for (String item : items) {
            TextView t = new TextView(this);
            t.setText(I18n.t("•  ") + item);
            t.setTextColor(COL_TEXT);
            t.setTextSize(14);
            t.setLineSpacing(dp(3), 1f);
            t.setPadding(0, 0, 0, dp(10));
            layout.addView(t);
        }
        Button github = dialogButton(I18n.t("Ver novedades en GitHub ↗"),
                COL_SURFACE2, COL_MUTED);
        github.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                openUrl(Config.GITHUB_RELEASES_URL);
            }
        });
        layout.addView(github);
        Button ok = dialogButton(I18n.t("Entendido"), COL_BLUE_LIGHT, COL_BLUE_TEXT);
        ok.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dialog.dismiss(); }
        });
        layout.addView(ok);
        dialog.setContentView(scroll);
        dialog.show();
    }

    /** «Sigue mi tablero de stickers»: conecta directo + aviso compacto. */
    private void followZBoard() {
        closeDrawer();
        exitManualExportedMode();
        source = FeedLogic.SOURCE_BOARD;
        onlyExported = false;
        getSharedPreferences(I18n.t("estado"), MODE_PRIVATE).edit()
                .putBoolean(I18n.t("only_exported"), false).apply();
        switchBoard(BoardRef.zBoard());
        showFollowNotice();
    }
    private LinearLayout buildFollowNotice() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(rounded(COL_LAV, 20, COL_BORDER, 1));
        box.setPadding(dp(14), dp(11), dp(10), dp(10));
        box.setVisibility(View.GONE);
        box.setElevation(dp(6));
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.TOP);
        followNoticeText = new TextView(this);
        followNoticeText.setTextColor(COL_CARD_TEXT);
        followNoticeText.setTextSize(13);
        followNoticeText.setLineSpacing(dp(2), 1f);
        top.addView(followNoticeText, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView close = new TextView(this);
        close.setText(I18n.t("✕"));
        close.setTextColor(COL_LAV_TEXT);
        close.setTextSize(16);
        close.setTypeface(Typeface.DEFAULT_BOLD);
        close.setGravity(Gravity.CENTER);
        close.setPadding(dp(8), 0, dp(4), dp(4));
        close.setContentDescription(I18n.t("Cerrar aviso"));
        close.setClickable(true);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { hideFollowNotice(); }
        });
        top.addView(close);
        box.addView(top);
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setPadding(0, dp(9), dp(4), 0);
        followLoginBtn = new Button(this);
        followLoginBtn.setText(I18n.t("Iniciar sesión"));
        followLoginBtn.setAllCaps(false);
        followLoginBtn.setTextSize(12);
        followLoginBtn.setTypeface(Typeface.DEFAULT_BOLD);
        followLoginBtn.setTextColor(COL_MINT_TEXT);
        followLoginBtn.setMinHeight(0); followLoginBtn.setMinimumHeight(0);
        followLoginBtn.setMinWidth(0); followLoginBtn.setMinimumWidth(0);
        followLoginBtn.setPadding(dp(13), dp(8), dp(13), dp(8));
        followLoginBtn.setBackground(rounded(COL_MINT, 99, COL_MINT_STRONG, 1));
        followLoginBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                hideFollowNotice();
                pendingAfterLogin = 5;
                showConnectScreen(null, true);
            }
        });
        LinearLayout.LayoutParams loginLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        loginLp.rightMargin = dp(8);
        actions.addView(followLoginBtn, loginLp);
        Button follow = new Button(this);
        follow.setText(I18n.t("Seguir en Pinterest ↗"));
        follow.setAllCaps(false);
        follow.setTextSize(12);
        follow.setTypeface(Typeface.DEFAULT_BOLD);
        follow.setTextColor(COL_LAV_TEXT);
        follow.setMinHeight(0); follow.setMinimumHeight(0);
        follow.setMinWidth(0); follow.setMinimumWidth(0);
        follow.setPadding(dp(13), dp(8), dp(13), dp(8));
        follow.setBackground(rounded(COL_BG, 99, COL_LAV_TEXT, 1));
        follow.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(Config.Z_BOARD_URL)));
                } catch (ActivityNotFoundException e) {
                    toast(I18n.t("No hay navegador para abrir el enlace."));
                }
            }
        });
        actions.addView(follow, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        box.addView(actions);
        return box;
    }
    private void showFollowNotice() {
        if (followNotice == null) return;
        boolean loggedIn = isLoggedIn();
        followNoticeText.setText(loggedIn
                ? I18n.t("📌 Añade mi tablero a tu perfil tocando «Seguir» en Pinterest y podrás verlo entero en la app.")
                : I18n.t("📌 Para que Pinterest te muestre más de 25 stickers, inicia sesión y añade a tu perfil mi tablero. Después podrás verlo entero en la app."));
        if (followLoginBtn != null)
            followLoginBtn.setVisibility(BoardRef.followNoticeNeedsLogin(loggedIn)
                    ? View.VISIBLE : View.GONE);
        followNoticeVisible = true;
        followNotice.setVisibility(View.VISIBLE);
    }
    private void hideFollowNotice() {
        followNoticeVisible = false;
        if (followNotice != null) followNotice.setVisibility(View.GONE);
    }

    /**
     * Pantalla «Conectar Pinterest»: un botón grande y claro, sin
     * tecnicismos. La nota opcional explica un corte o sesión caducada.
     */
    private void showConnectScreen(String note) {
        showConnectScreen(note, false);
    }

    private void showConnectScreen(String note, boolean force) {
        // Con sesión y sin aviso de corte, directo a tus tableros. Con
        // aviso (sesión caducada/corte) se muestra Conectar aunque quede
        // la cookie vieja, para poder volver a entrar.
        if (!force && isLoggedIn() && (note == null || note.trim().isEmpty())) {
            showBoards();
            return;
        }
        final Dialog dialog = new ModernDialog();
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(COL_BG);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(22), dp(26), dp(22), dp(26));
        TextView title = new TextView(this);
        title.setText(I18n.t("Conectar Pinterest"));
        title.setTextColor(COL_TEXT);
        title.setTextSize(22);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(0, 0, 0, dp(12));
        layout.addView(title);
        if (note != null && !note.trim().isEmpty()) {
            TextView noteView = new TextView(this);
            noteView.setText(note.trim());
            noteView.setTextColor(COL_TEXT);
            noteView.setTextSize(14);
            noteView.setLineSpacing(dp(3), 1f);
            noteView.setBackground(rounded(COL_PEACH, 16, COL_PEACH_BORDER, 1));
            noteView.setPadding(dp(13), dp(11), dp(13), dp(11));
            LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            nlp.bottomMargin = dp(14);
            layout.addView(noteView, nlp);
        }
        TextView body = new TextView(this);
        body.setText(I18n.t("Entra con tu cuenta para cargar todos tus pines y elegir ")
                + I18n.t("tablero. La sesión queda solo en tu móvil; la app no ve tu ")
                + I18n.t("contraseña.\n\nSolo correo y contraseña. Entrar con ")
                + I18n.t("Google no funciona dentro de la app. Si tu cuenta se ")
                + I18n.t("creó con Google, pon una contraseña de Pinterest desde ")
                + I18n.t("«¿Olvidaste tu contraseña?» o desde los ajustes de ")
                + I18n.t("Pinterest en el navegador."));
        body.setTextColor(COL_MUTED);
        body.setTextSize(15);
        body.setLineSpacing(dp(3), 1f);
        body.setPadding(0, 0, 0, dp(20));
        layout.addView(body);
        Button login = new Button(this);
        login.setText(I18n.t("Iniciar sesión con correo"));
        login.setTextColor(COL_BLUE_TEXT);
        login.setTextSize(16);
        login.setTypeface(Typeface.DEFAULT_BOLD);
        login.setAllCaps(false);
        login.setPadding(dp(16), dp(14), dp(16), dp(14));
        login.setBackground(rounded(COL_BLUE, 99, 0, 0));
        login.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                dialog.dismiss();
                openLogin();
            }
        });
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        llp.bottomMargin = dp(10);
        layout.addView(login, llp);
        Button publicBoard = new Button(this);
        publicBoard.setText(I18n.t("Usar un tablero público sin entrar"));
        publicBoard.setTextColor(COL_TEXT);
        publicBoard.setTextSize(14);
        publicBoard.setAllCaps(false);
        publicBoard.setPadding(dp(16), dp(12), dp(16), dp(12));
        publicBoard.setBackground(rounded(COL_SURFACE2, 99, COL_BORDER, 1));
        publicBoard.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                dialog.dismiss();
                manualBoardDialog(I18n.t("Pega el enlace de un tablero público, ")
                        + I18n.t("o escribe usuario/tablero:"));
            }
        });
        layout.addView(publicBoard, llp);
        TextView warn = new TextView(this);
        warn.setText(I18n.t("Si Pinterest te pide verificación o te corta, espera un ")
                + I18n.t("poco y vuelve a intentarlo."));
        warn.setTextColor(COL_MUTED);
        warn.setTextSize(13);
        warn.setLineSpacing(dp(3), 1f);
        warn.setPadding(0, dp(8), 0, dp(18));
        layout.addView(warn);
        Button close = smallButton(I18n.t("Ahora no"), false);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                pendingAfterLogin = 0;
                dialog.dismiss();
            }
        });
        layout.addView(close);
        scroll.addView(layout);
        dialog.setContentView(scroll);
        dialog.show();
    }

    private void openLogin() {
        final Dialog dialog = new ModernDialog();
        dialog.setCanceledOnTouchOutside(false);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setBackgroundColor(COL_BG);
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(16), dp(10), dp(8), dp(10));
        TextView title = new TextView(this);
        title.setText(I18n.t("Iniciar sesión en Pinterest"));
        title.setTextColor(COL_TEXT);
        title.setTextSize(16);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        bar.addView(title, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        // Solo una ✕ gris, sin botón ni fondo: cancela y vuelve atrás.
        final TextView closeX = new TextView(this);
        closeX.setText(I18n.t("✕"));
        closeX.setTextColor(COL_MUTED);
        closeX.setTextSize(22);
        closeX.setGravity(Gravity.CENTER);
        closeX.setPadding(dp(12), dp(6), dp(12), dp(6));
        closeX.setContentDescription(I18n.t("Cancelar inicio de sesión"));
        bar.addView(closeX);
        layout.addView(bar);
        final TextView loginState = new TextView(this);
        loginState.setText(I18n.t("Cargando Pinterest…"));
        loginState.setTextColor(COL_BLUE_TEXT);
        loginState.setTextSize(13);
        loginState.setBackgroundColor(COL_BLUE_LIGHT);
        loginState.setPadding(dp(16), dp(7), dp(16), dp(7));
        layout.addView(loginState);
        TextView onlyMail = new TextView(this);
        onlyMail.setText(I18n.t("Solo correo y contraseña. Entrar con Google ")
                + I18n.t("no funciona dentro de la app."));
        onlyMail.setTextColor(COL_PEACH_TEXT);
        onlyMail.setTextSize(13);
        onlyMail.setTypeface(Typeface.DEFAULT_BOLD);
        onlyMail.setBackgroundColor(COL_PEACH);
        onlyMail.setPadding(dp(16), dp(8), dp(16), dp(8));
        layout.addView(onlyMail);

        final FrameLayout webWrap = new FrameLayout(this);
        final WebView web = new WebView(this);
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        // UA de Chrome móvil real, sin la marca «wv» de WebView: con la
        // de serie Pinterest servía página en blanco en el Pixel de Z.
        settings.setUserAgentString(PinterestClient.WEB_UA);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        settings.setJavaScriptCanOpenWindowsAutomatically(true);
        settings.setSupportMultipleWindows(true);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        settings.setMediaPlaybackRequiresUserGesture(false);
        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(web, true);
        webWrap.addView(web, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        // Capa de estado sobre el WebView: verificando / no se pudo.
        final LinearLayout status = new LinearLayout(this);
        status.setOrientation(LinearLayout.VERTICAL);
        status.setGravity(Gravity.CENTER);
        status.setBackgroundColor(COL_BG);
        status.setPadding(dp(28), dp(28), dp(28), dp(28));
        status.setVisibility(View.GONE);
        final ProgressBar spinner = new ProgressBar(this);
        status.addView(spinner);
        final TextView statusTitle = new TextView(this);
        statusTitle.setTextColor(COL_TEXT);
        statusTitle.setTextSize(17);
        statusTitle.setTypeface(Typeface.DEFAULT_BOLD);
        statusTitle.setGravity(Gravity.CENTER);
        statusTitle.setPadding(0, dp(16), 0, dp(8));
        status.addView(statusTitle);
        final TextView statusBody = new TextView(this);
        statusBody.setTextColor(COL_MUTED);
        statusBody.setTextSize(14);
        statusBody.setGravity(Gravity.CENTER);
        statusBody.setLineSpacing(dp(3), 1f);
        status.addView(statusBody);
        final TextView diagView = new TextView(this);
        diagView.setTextColor(COL_MUTED);
        diagView.setTextSize(12);
        diagView.setGravity(Gravity.CENTER);
        diagView.setPadding(dp(8), dp(14), dp(8), 0);
        diagView.setVisibility(View.GONE);
        status.addView(diagView);
        final Button retryBtn = new Button(this);
        retryBtn.setText(I18n.t("Reintentar"));
        retryBtn.setAllCaps(false);
        retryBtn.setTextColor(COL_BLUE_TEXT);
        retryBtn.setTypeface(Typeface.DEFAULT_BOLD);
        retryBtn.setBackground(rounded(COL_BLUE, 99, 0, 0));
        retryBtn.setPadding(dp(22), dp(12), dp(22), dp(12));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = dp(20);
        status.addView(retryBtn, rlp);
        final Button cancelBtn = new Button(this);
        cancelBtn.setText(I18n.t("Cancelar"));
        cancelBtn.setAllCaps(false);
        cancelBtn.setTextColor(COL_MUTED);
        cancelBtn.setBackground(rounded(COL_SURFACE2, 99, COL_BORDER, 1));
        cancelBtn.setPadding(dp(22), dp(12), dp(22), dp(12));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = dp(10);
        status.addView(cancelBtn, clp);
        final Button copyDiagBtn = new Button(this);
        copyDiagBtn.setText(I18n.t("Copiar diagnóstico"));
        copyDiagBtn.setAllCaps(false);
        copyDiagBtn.setTextColor(COL_BLUE_TEXT);
        copyDiagBtn.setBackground(rounded(COL_SURFACE2, 99, COL_BORDER, 1));
        copyDiagBtn.setPadding(dp(22), dp(12), dp(22), dp(12));
        copyDiagBtn.setVisibility(View.GONE);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.topMargin = dp(10);
        status.addView(copyDiagBtn, dlp);
        webWrap.addView(status, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        layout.addView(webWrap, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        final boolean[] finished = {false};
        final boolean[] verifying = {false};
        final boolean[] visitedLogin = {false};
        final boolean[] leftLogin = {false};
        final long[] blankSince = {0L};
        final long[] openedAt = {System.currentTimeMillis()};
        final boolean[] reloadedAlt = {false};
        final boolean[] contentSeen = {false};
        final String[] lastUrl = {I18n.t("")};
        final String[] lastError = {I18n.t("")};
        final String[] verifyDetail = {I18n.t("sin verificar")};
        final boolean[] googleBlocked = {false};
        final WebView[] popupWeb = {null};

        final Runnable[] cleanupRef = new Runnable[1];
        final Runnable cancel = new Runnable() {
            @Override public void run() {
                if (finished[0]) return;
                finished[0] = true;
                if (cleanupRef[0] != null) cleanupRef[0].run();
                dialog.dismiss();
                // Volver al paso anterior, aunque quede cookie vieja.
                showConnectScreen(null, true);
            }
        };
        closeX.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { cancel.run(); }
        });
        cancelBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { cancel.run(); }
        });
        final Runnable showDiag = new Runnable() {
            @Override public void run() {
                String hostPath = lastUrl[0];
                try {
                    android.net.Uri u = android.net.Uri.parse(lastUrl[0]);
                    hostPath = u.getHost() + u.getPath();
                } catch (Exception ignored) { }
                String diag = I18n.t("Diagnóstico: página ") + hostPath
                        + I18n.t(" · cookies de sesión: ")
                        + (PinterestClient.hasAuthCookies() ? I18n.t("sí") : I18n.t("no"))
                        + I18n.t(" · verificación: ") + verifyDetail[0]
                        + (lastError[0].isEmpty() ? I18n.t("") : I18n.t(" · error: ") + lastError[0]);
                diagView.setText(diag);
                diagView.setVisibility(View.VISIBLE);
                copyDiagBtn.setVisibility(View.VISIBLE);
                copyDiagBtn.setTag(diag);
            }
        };
        copyDiagBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    ClipboardManager cb = (ClipboardManager)
                            getSystemService(Context.CLIPBOARD_SERVICE);
                    cb.setPrimaryClip(ClipData.newPlainText(
                            I18n.t("diagnostico"), String.valueOf(copyDiagBtn.getTag())));
                    toast(I18n.t("Diagnóstico copiado"));
                } catch (Exception ignored) { }
            }
        });
        final Runnable removePopup = new Runnable() {
            @Override public void run() {
                try {
                    if (popupWeb[0] != null) {
                        webWrap.removeView(popupWeb[0]);
                        popupWeb[0].stopLoading();
                        popupWeb[0].destroy();
                        popupWeb[0] = null;
                    }
                } catch (Exception ignored) {
                    popupWeb[0] = null;
                }
            }
        };
        // Limpieza completa del WebView al salir (sin borrar cookies:
        // la sesión debe sobrevivir). Idempotente.
        cleanupRef[0] = new Runnable() {
            @Override public void run() {
                try {
                    removePopup.run();
                    web.stopLoading();
                    web.onPause();
                    webWrap.removeView(web);
                    web.setWebViewClient(null);
                    web.setWebChromeClient(null);
                    web.destroy();
                } catch (Exception ignored) { }
            }
        };
        // Google bloquea OAuth en WebViews embebidos: aviso claro en la
        // app en vez de cargar accounts.google.com y romper el flujo.
        final Runnable showGoogleNotice = new Runnable() {
            @Override public void run() {
                if (finished[0]) return;
                googleBlocked[0] = true;
                removePopup.run();
                try { web.stopLoading(); } catch (Exception ignored) { }
                spinner.setVisibility(View.GONE);
                diagView.setVisibility(View.GONE);
                copyDiagBtn.setVisibility(View.GONE);
                retryBtn.setText(I18n.t("Entrar con correo"));
                retryBtn.setVisibility(View.VISIBLE);
                cancelBtn.setVisibility(View.VISIBLE);
                statusTitle.setText(I18n.t("Google no deja entrar así"));
                statusBody.setText(I18n.t("Google bloquea su inicio de sesión dentro ")
                        + I18n.t("de apps como esta, así que ese botón no puede ")
                        + I18n.t("completar la entrada. Entra con tu correo y ")
                        + I18n.t("contraseña de Pinterest. Si tu cuenta se creó con ")
                        + I18n.t("Google, pon una contraseña de Pinterest desde ")
                        + I18n.t("«¿Olvidaste tu contraseña?» en el formulario o ")
                        + I18n.t("desde los ajustes de Pinterest en el navegador, ")
                        + I18n.t("y vuelve aquí con ese correo y esa contraseña."));
                status.setVisibility(View.VISIBLE);
                loginState.setText(I18n.t("Usa correo y contraseña de Pinterest"));
            }
        };
        final Runnable showBlankError = new Runnable() {
            @Override public void run() {
                if (finished[0] || verifying[0]) return;
                spinner.setVisibility(View.GONE);
                retryBtn.setVisibility(View.VISIBLE);
                cancelBtn.setVisibility(View.VISIBLE);
                statusTitle.setText(I18n.t("Pinterest no ha cargado"));
                statusBody.setText(I18n.t("La página de inicio de sesión se ha quedado ")
                        + I18n.t("en blanco. Reinténtalo; si sigue igual, cópiame el ")
                        + I18n.t("diagnóstico de abajo y me lo mandas."));
                status.setVisibility(View.VISIBLE);
                loginState.setText(I18n.t("Pinterest no ha cargado"));
                showDiag.run();
            }
        };
        dialog.setOnCancelListener(new DialogInterface.OnCancelListener() {
            @Override public void onCancel(DialogInterface d) {
                if (!finished[0]) {
                    finished[0] = true;
                    if (cleanupRef[0] != null) cleanupRef[0].run();
                    showConnectScreen(null, true);
                }
            }
        });

        final Runnable verify = new Runnable() {
            @Override public void run() {
                if (finished[0] || verifying[0]) return;
                verifying[0] = true;
                spinner.setVisibility(View.VISIBLE);
                retryBtn.setVisibility(View.GONE);
                cancelBtn.setVisibility(View.GONE);
                loginState.setText(I18n.t("Verificando tu sesión…"));
                statusTitle.setText(I18n.t("Verificando tu sesión…"));
                statusBody.setText(I18n.t("Comprobando si Pinterest te ha dejado entrar."));
                status.setVisibility(View.VISIBLE);
                new Thread(new Runnable() {
                    @Override public void run() {
                        int result = PinterestClient.SESSION_RETRY;
                        // Hasta ~18 s: las cookies pueden tardar en
                        // asentarse tras el envío del formulario.
                        for (int i = 0; i < 15 && !finished[0]; i++) {
                            try { CookieManager.getInstance().flush(); }
                            catch (Exception ignored) { }
                            result = client.verifySession();
                            if (result == PinterestClient.SESSION_OK
                                    || result == PinterestClient.SESSION_CUT) break;
                            try { Thread.sleep(1200); }
                            catch (InterruptedException e) { break; }
                        }
                        final int resultF = result;
                        verifyDetail[0] = client.lastVerifyDetail();
                        main.post(new Runnable() {
                            @Override public void run() {
                                if (finished[0]) return;
                                verifying[0] = false;
                                if (resultF == PinterestClient.SESSION_OK
                                        || resultF == PinterestClient.SESSION_CUT) {
                                    finished[0] = true;
                                    CookieManager.getInstance().flush();
                                    if (cleanupRef[0] != null) cleanupRef[0].run();
                                    dialog.dismiss();
                                    // Popup dentro de la app para elegir
                                    // tablero de esta sesión.
                                    showBoards(true);
                                } else {
                                    spinner.setVisibility(View.GONE);
                                    retryBtn.setVisibility(View.VISIBLE);
                                    cancelBtn.setVisibility(View.VISIBLE);
                                    statusTitle.setText(
                                            I18n.t("No se ha podido verificar la sesión"));
                                    statusBody.setText(I18n.t("Pinterest no confirma que ")
                                            + I18n.t("hayas entrado. Puede pedirte ")
                                            + I18n.t("verificación, haber cortado por ")
                                            + I18n.t("anti-bot o que la sesión siga en ")
                                            + I18n.t("otro dispositivo. Reinténtalo o ")
                                            + I18n.t("cancela con la ✕."));
                                    status.setVisibility(View.VISIBLE);
                                    loginState.setText(I18n.t("No se ha podido verificar la sesión"));
                                    showDiag.run();
                                }
                            }
                        });
                    }
                }).start();
            }
        };
        retryBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                googleBlocked[0] = false;
                retryBtn.setText(I18n.t("Reintentar"));
                status.setVisibility(View.GONE);
                visitedLogin[0] = false;
                leftLogin[0] = false;
                blankSince[0] = 0L;
                reloadedAlt[0] = false;
                contentSeen[0] = false;
                openedAt[0] = System.currentTimeMillis();
                loginState.setText(I18n.t("Cargando Pinterest…"));
                web.loadUrl(Config.PINTEREST_LOGIN_URL);
            }
        });

        // Vigilancia desde que abre: cookies, salida del login, página
        // en blanco (URL o contenido) y timeout sin contenido.
        final Runnable poll = new Runnable() {
            @Override public void run() {
                if (finished[0]) return;
                if (googleBlocked[0]) {
                    main.postDelayed(this, 700);
                    return;
                }
                String url = web.getUrl();
                if (url != null && !url.isEmpty()) lastUrl[0] = url;
                boolean blankUrl = url == null || url.isEmpty()
                        || I18n.t("about:blank").equals(url);
                if (isLoggedIn()) {
                    verify.run();
                } else if (blankUrl && visitedLogin[0]) {
                    if (blankSince[0] == 0L) {
                        blankSince[0] = System.currentTimeMillis();
                    } else if (System.currentTimeMillis() - blankSince[0] > 3000) {
                        verify.run();
                    }
                } else if (!contentSeen[0]
                        && System.currentTimeMillis() - openedAt[0] > 45000
                        && status.getVisibility() != View.VISIBLE) {
                    showBlankError.run();
                } else if (contentSeen[0]) {
                    // Ya hay formulario: esperar a que entre (cookies/URL).
                } else {
                    // ¿Contenido real o blanco aunque la URL sea de login?
                    web.evaluateJavascript(
                            I18n.t("(function(){return document.readyState+'|'+")
                            + I18n.t("(document.body?document.body.innerText.trim().length:0);})()"),
                            new ValueCallback<String>() {
                                @Override public void onReceiveValue(String v) {
                                    if (finished[0] || verifying[0]) return;
                                    int len = -1;
                                    try {
                                        String t = v.replace(I18n.t("\""), I18n.t(""));
                                        len = Integer.parseInt(t.substring(t.indexOf('|') + 1));
                                    } catch (Exception ignored) { }
                                    if (len > 20) {
                                        contentSeen[0] = true;
                                        blankSince[0] = 0L;
                                        if (status.getVisibility() != View.VISIBLE) {
                                            loginState.setText(I18n.t("Esperando a que entres…"));
                                        }
                                    } else if (len >= 0) {
                                        if (blankSince[0] == 0L) {
                                            blankSince[0] = System.currentTimeMillis();
                                        } else if (System.currentTimeMillis()
                                                - blankSince[0] > 3000) {
                                            if (isLoggedIn()) {
                                                verify.run();
                                            } else if (!reloadedAlt[0]) {
                                                // Blanco en www: probar es.
                                                reloadedAlt[0] = true;
                                                blankSince[0] = 0L;
                                                openedAt[0] = System.currentTimeMillis();
                                                loginState.setText(I18n.t("Cargando Pinterest…"));
                                                web.loadUrl(Config.PINTEREST_LOGIN_URL_ES);
                                            } else if (status.getVisibility() != View.VISIBLE) {
                                                showBlankError.run();
                                            }
                                        }
                                    }
                                }
                            });
                }
                // Con contenido ya visto, vigilar despacio: solo cookies
                // y URL, sin evaluar JS a cada paso mientras se escribe.
                if (!finished[0]) {
                    main.postDelayed(this, contentSeen[0] ? 2500 : 700);
                }
            }
        };

        web.setWebChromeClient(new WebChromeClient() {
            @Override public void onProgressChanged(WebView view, int progress) {
                if (!finished[0] && !verifying[0] && !googleBlocked[0]
                        && status.getVisibility() != View.VISIBLE) {
                    loginState.setText(progress < 100
                            ? I18n.t("Cargando Pinterest… ") + progress + I18n.t("%")
                            : I18n.t("Esperando a que entres…"));
                }
            }
            @Override public boolean onCreateWindow(WebView view, boolean dialogFlag,
                    boolean userGesture, android.os.Message resultMsg) {
                // Ventana emergente con un WebView HIJO real añadido al
                // contenedor. En v1.2.2 se entregaba el WebView principal
                // (ya adjunto y en uso) como ventana hija y al tocar
                // «Continuar con Google» la app se cerraba.
                try {
                    if (resultMsg == null
                            || !(resultMsg.obj instanceof WebView.WebViewTransport)) {
                        return false;
                    }
                    removePopup.run();
                    final WebView child = new WebView(MainActivity.this);
                    WebSettings cs = child.getSettings();
                    cs.setJavaScriptEnabled(true);
                    cs.setDomStorageEnabled(true);
                    cs.setUserAgentString(PinterestClient.WEB_UA);
                    cs.setSupportMultipleWindows(false);
                    try {
                        CookieManager.getInstance()
                                .setAcceptThirdPartyCookies(child, true);
                    } catch (Exception ignored) { }
                    child.setWebViewClient(new WebViewClient() {
                        @Override
                        public boolean shouldOverrideUrlLoading(WebView v,
                                WebResourceRequest request) {
                            String u = request != null && request.getUrl() != null
                                    ? request.getUrl().toString() : null;
                            if (LoginUrlGuard.isGoogleSignIn(u)) {
                                showGoogleNotice.run();
                                return true;
                            }
                            if (!LoginUrlGuard.isHttp(u)) {
                                removePopup.run();
                                return true;
                            }
                            return false;
                        }
                        @Override
                        public void onPageStarted(WebView v, String u,
                                android.graphics.Bitmap favicon) {
                            if (LoginUrlGuard.isGoogleSignIn(u)) {
                                showGoogleNotice.run();
                            }
                        }
                    });
                    child.setWebChromeClient(new WebChromeClient() {
                        @Override public void onCloseWindow(WebView window) {
                            removePopup.run();
                        }
                    });
                    popupWeb[0] = child;
                    webWrap.addView(child, new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
                    WebView.WebViewTransport transport =
                            (WebView.WebViewTransport) resultMsg.obj;
                    transport.setWebView(child);
                    resultMsg.sendToTarget();
                    return true;
                } catch (Exception e) {
                    removePopup.run();
                    return false;
                }
            }
        });
        web.setWebViewClient(new WebViewClient() {
            private boolean isAuthPage(String url) {
                if (url == null) return false;
                return url.contains(I18n.t("/login")) || url.contains(I18n.t("/signup"))
                        || url.contains(I18n.t("/password")) || url.contains(I18n.t("/reset"))
                        || url.contains(I18n.t("/oauth")) || url.contains(I18n.t("/auth/"))
                        || url.contains(I18n.t("accounts.google."));
            }
            private boolean handle(String url) {
                try {
                if (url == null) return false;
                if (LoginUrlGuard.isGoogleSignIn(url)) {
                    showGoogleNotice.run();
                    return true;
                }
                lastUrl[0] = url;
                if (url.startsWith(I18n.t("intent://"))) {
                    int fb = url.indexOf(I18n.t("browser_fallback_url="));
                    if (fb >= 0) {
                        try {
                            String fallback = java.net.URLDecoder.decode(
                                    url.substring(fb + 21).split(I18n.t(";"))[0], I18n.t("UTF-8"));
                            if (LoginUrlGuard.isGoogleSignIn(fallback)) {
                                showGoogleNotice.run();
                                return true;
                            }
                            if (fallback.startsWith(I18n.t("http"))) {
                                web.loadUrl(fallback);
                                return true;
                            }
                        } catch (Exception ignored) { }
                    }
                    verify.run();
                    return true;
                }
                if (!url.startsWith(I18n.t("http://")) && !url.startsWith(I18n.t("https://"))) {
                    // Salto a la app de Pinterest u otro esquema: la
                    // sesión puede haber quedado puesta; verificar.
                    verify.run();
                    return true;
                }
                return false;
                } catch (Exception e) {
                    // Ninguna navegación del login debe cerrar la app.
                    return true;
                }
            }
            @Override
            public boolean shouldOverrideUrlLoading(WebView view,
                    WebResourceRequest request) {
                return handle(request.getUrl().toString());
            }
            @Override
            @SuppressWarnings("deprecation")
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return handle(url);
            }
            @Override
            public void onPageStarted(WebView view, String url,
                    android.graphics.Bitmap favicon) {
                if (LoginUrlGuard.isGoogleSignIn(url)) {
                    showGoogleNotice.run();
                    return;
                }
                if (url != null) lastUrl[0] = url;
                if (!verifying[0] && !googleBlocked[0]) {
                    loginState.setText(I18n.t("Cargando Pinterest…"));
                }
                if (url != null && url.contains(I18n.t("pinterest."))) {
                    if (isAuthPage(url)) {
                        visitedLogin[0] = true;
                    } else if (visitedLogin[0]) {
                        leftLogin[0] = true;
                    }
                }
            }
            @Override
            public void onPageFinished(WebView view, String url) {
                hideGoogleButtons(view);
                if (finished[0]) return;
                if (url != null) lastUrl[0] = url;
                if (isLoggedIn()) {
                    verify.run();
                } else if (leftLogin[0] && url != null
                        && url.contains(I18n.t("pinterest.")) && !isAuthPage(url)) {
                    verify.run();
                } else if (!verifying[0]
                        && status.getVisibility() != View.VISIBLE) {
                    loginState.setText(I18n.t("Esperando a que entres…"));
                }
            }
            @Override
            public void onReceivedError(WebView view, WebResourceRequest request,
                    WebResourceError error) {
                if (request != null && request.isForMainFrame()) {
                    lastError[0] = String.valueOf(error.getDescription());
                    loginState.setText(I18n.t("Error cargando Pinterest"));
                    if (!isLoggedIn()) showBlankError.run();
                }
            }
            @Override
            public void onReceivedHttpError(WebView view,
                    WebResourceRequest request, WebResourceResponse response) {
                if (request != null && request.isForMainFrame()
                        && response != null) {
                    lastError[0] = I18n.t("HTTP ") + response.getStatusCode();
                    loginState.setText(I18n.t("Pinterest ha respondido HTTP ")
                            + response.getStatusCode());
                }
            }
        });
        dialog.setContentView(layout);
        dialog.show();
        web.loadUrl(Config.PINTEREST_LOGIN_URL);
        main.postDelayed(poll, 700);
    }


    /**
     * Oculta el botón «Continuar con Google» de la página de login de
     * Pinterest: Google bloquea su OAuth dentro de apps, así que solo
     * correo y contraseña. Se reintenta con MutationObserver porque
     * Pinterest pinta el formulario por JS. La interceptación de
     * LoginUrlGuard sigue de red de seguridad anti-crash.
     */
    private void hideGoogleButtons(WebView web) {
        try {
            web.evaluateJavascript(
                    I18n.t("(function(){")
                    + I18n.t("function hide(){")
                    + I18n.t("var els=document.querySelectorAll('button,a,[role=button],div');")
                    + I18n.t("for(var i=0;i<els.length;i++){var e=els[i];")
                    + I18n.t("var t=(e.innerText||e.textContent||'').trim();")
                    + I18n.t("if(t.length>0&&t.length<60&&/google/i.test(t)")
                    + I18n.t("&&/(continuar|iniciar|entrar|sign|log|continue)/i.test(t)){")
                    + I18n.t("var n=e;for(var k=0;k<4&&n.parentElement;k++){")
                    + I18n.t("if(n.parentElement.children.length>1)break;n=n.parentElement;}")
                    + I18n.t("n.style.display='none';}}")
                    + I18n.t("var fr=document.querySelectorAll('iframe');")
                    + I18n.t("for(var j=0;j<fr.length;j++){")
                    + I18n.t("if(/google/i.test(fr[j].src||''))fr[j].style.display='none';}}")
                    + I18n.t("hide();")
                    + I18n.t("if(!window.__ztickyObs){window.__ztickyObs=1;")
                    + I18n.t("new MutationObserver(hide).observe(document.documentElement,")
                    + I18n.t("{childList:true,subtree:true});")
                    + I18n.t("setInterval(hide,1500);}")
                    + I18n.t("})()"),
                    null);
        } catch (Exception ignored) { }
    }

    // ---------- Caché de pines: tamaño, borrado y automático ----------

    private SharedPreferences cachePrefs() {
        return getSharedPreferences(I18n.t("estado"), MODE_PRIVATE);
    }

    private int cachePeriodDays() {
        return cachePrefs().getInt(I18n.t("cache_period_days"), 0);
    }

    private int cacheLimitMb() {
        return cachePrefs().getInt(I18n.t("cache_limit_mb"), 0);
    }

    /** Archivos de caché de pines: un JSON por tablero + el antiguo. */
    private java.util.List<File> pinCacheFiles() {
        java.util.List<File> out = new ArrayList<>();
        File[] files = getFilesDir().listFiles();
        if (files != null) {
            for (File f : files) {
                String n = f.getName();
                if (f.isFile() && (n.equals(I18n.t("pins.json"))
                        || (n.startsWith(I18n.t("pins-")) && n.endsWith(I18n.t(".json")))
                        || (n.startsWith(I18n.t("pins-")) && n.endsWith(I18n.t(".json.tmp"))))) {
                    out.add(f);
                }
            }
        }
        return out;
    }

    /** Bytes reales: JSON de pines guardados + miniaturas en disco. */
    private long cacheSizeBytes() {
        long total = imageLoader.diskCacheBytes();
        for (File f : pinCacheFiles()) total += f.length();
        return total;
    }

    /** Pines guardados en todos los tableros (conteo en los JSON). */
    private int cachedPinCount() {
        int total = 0;
        for (File f : pinCacheFiles()) {
            if (f.getName().endsWith(I18n.t(".tmp"))) continue;
            try {
                byte[] buf = new byte[(int) Math.min(f.length(), 8 * 1024 * 1024)];
                java.io.FileInputStream in = new java.io.FileInputStream(f);
                int off = 0, n;
                while (off < buf.length
                        && (n = in.read(buf, off, buf.length - off)) > 0) off += n;
                in.close();
                String text = new String(buf, 0, off, I18n.t("UTF-8"));
                int idx = 0;
                while ((idx = text.indexOf(I18n.t("\"full\""), idx)) >= 0) {
                    total++;
                    idx += 6;
                }
            } catch (Exception ignored) { }
        }
        return Math.max(total, pins.size());
    }

    /**
     * Borra solo la caché de pines e imágenes. No toca el tablero de
     * Pinterest, la sesión, las carpetas locales ni la biblioteca GIF.
     */
    private void clearPinCache() {
        boardGeneration++; // que ninguna carga en curso resucite la caché
        loading = false;
        loadingAll = false;
        refreshing = false;
        for (File f : pinCacheFiles()) {
            //noinspection ResultOfMethodCallIgnored
            f.delete();
        }
        imageLoader.clearDiskCache();
        pins.clear();
        selected.clear();
        exitManualExportedMode();
        store.clearPaginationForAllBoards();
        cachePrefs().edit()
                .putLong(I18n.t("cache_last_clear"), System.currentTimeMillis())
                .apply();
        updateAll();
    }

    private boolean autoClearChecking = false;

    /**
     * Si toca por periodo o por tamaño, borra la caché y recarga los
     * recientes. El tamaño se calcula en segundo plano (listar miles de
     * miniaturas en la UI daba tirones); si borra, recarga él mismo.
     */
    private boolean maybeAutoClearCache() {
        if (autoClearChecking) return false;
        if (cachePeriodDays() <= 0 && cacheLimitMb() <= 0) return false;
        autoClearChecking = true;
        work.execute(new Runnable() {
            @Override public void run() {
                final long size = cacheSizeBytes();
                final boolean due = CachePolicy.shouldClear(
                        System.currentTimeMillis(),
                        cachePrefs().getLong(I18n.t("cache_last_clear"), 0L),
                        cachePeriodDays(), size, cacheLimitMb());
                main.post(new Runnable() {
                    @Override public void run() {
                        autoClearChecking = false;
                        if (!due || isFinishing()) return;
                        clearPinCache();
                        toast(I18n.t("Caché borrada automáticamente (")
                                + CachePolicy.formatBytes(size) + I18n.t(")"));
                        fetchRss(true);
                    }
                });
            }
        });
        return false;
    }

    /** Pantalla de caché: tamaño, barra, automático y borrar ahora. */
    private void showCacheScreen() {
        final Dialog dialog = new ModernDialog();
        final ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(COL_BG);
        final LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(22), dp(26), dp(22), dp(26));
        scroll.addView(layout);

        final Runnable render = new Runnable() {
            @Override public void run() {
                layout.removeAllViews();
                TextView title = new TextView(MainActivity.this);
                title.setText(I18n.t("Caché de pines"));
                title.setTextColor(COL_TEXT);
                title.setTextSize(22);
                title.setTypeface(Typeface.DEFAULT_BOLD);
                title.setPadding(0, 0, 0, dp(10));
                layout.addView(title);
                final TextView big = new TextView(MainActivity.this);
                big.setText(I18n.t("…"));
                big.setTextColor(COL_TEXT);
                big.setTextSize(30);
                big.setTypeface(Typeface.DEFAULT_BOLD);
                layout.addView(big);
                final ProgressBar bar = new ProgressBar(MainActivity.this, null,
                        android.R.attr.progressBarStyleHorizontal);
                final long scale = cacheLimitMb() > 0
                        ? cacheLimitMb() * CachePolicy.MB : CachePolicy.GB;
                bar.setMax(1000);
                bar.setProgress(0);
                LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(10));
                blp.topMargin = dp(8);
                blp.bottomMargin = dp(8);
                layout.addView(bar, blp);
                final TextView body = new TextView(MainActivity.this);
                body.setText(I18n.t("Calculando pines guardados e imágenes en el ")
                        + I18n.t("móvil. Solo se borra esta caché: tu tablero de ")
                        + I18n.t("Pinterest, tu sesión, tus carpetas locales y tu ")
                        + I18n.t("biblioteca GIF no se tocan, y tampoco el ")
                        + I18n.t("historial de stickers exportados (los que ")
                        + I18n.t("salen en gris). Al refrescar, los pines se ")
                        + I18n.t("vuelven a cargar."));
                body.setTextColor(COL_MUTED);
                body.setTextSize(14);
                body.setLineSpacing(dp(3), 1f);
                body.setPadding(0, 0, 0, dp(16));
                layout.addView(body);
                work.execute(new Runnable() {
                    @Override public void run() {
                        final long size = cacheSizeBytes();
                        final int count = cachedPinCount();
                        main.post(new Runnable() {
                            @Override public void run() {
                                if (big.getParent() == null) return;
                                big.setText(CachePolicy.formatBytes(size));
                                bar.setProgress((int) Math.min(1000,
                                        size * 1000 / scale));
                                body.setText(count + I18n.t(" pines guardados e ")
                                        + I18n.t("imágenes en el móvil. Solo se borra ")
                                        + I18n.t("esta caché: tu tablero de Pinterest, ")
                                        + I18n.t("tu sesión, tus carpetas locales y tu ")
                                        + I18n.t("biblioteca GIF no se tocan, y tampoco ")
                                        + I18n.t("el historial de stickers exportados ")
                                        + I18n.t("(los que salen en gris). Al refrescar, ")
                                        + I18n.t("los pines se vuelven a cargar."));
                            }
                        });
                    }
                });

                TextView periodLabel = new TextView(MainActivity.this);
                periodLabel.setText(I18n.t("Borrar automáticamente cada"));
                periodLabel.setTextColor(COL_TEXT);
                periodLabel.setTextSize(14);
                periodLabel.setTypeface(Typeface.DEFAULT_BOLD);
                periodLabel.setPadding(0, 0, 0, dp(8));
                layout.addView(periodLabel);
                LinearLayout periodRow = new LinearLayout(MainActivity.this);
                periodRow.setOrientation(LinearLayout.HORIZONTAL);
                for (final int days : CachePolicy.PERIOD_DAYS) {
                    Button opt = cacheOption(CachePolicy.periodLabel(days),
                            cachePeriodDays() == days, COL_BLUE, COL_BLUE_TEXT);
                    opt.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            SharedPreferences.Editor ed = cachePrefs().edit()
                                    .putInt(I18n.t("cache_period_days"), days);
                            // El periodo cuenta desde que se activa.
                            if (days > 0 && cachePrefs()
                                    .getLong(I18n.t("cache_last_clear"), 0L) == 0L) {
                                ed.putLong(I18n.t("cache_last_clear"),
                                        System.currentTimeMillis());
                            }
                            ed.apply();
                            run();
                        }
                    });
                    periodRow.addView(opt);
                }
                layout.addView(periodRow);

                TextView limitLabel = new TextView(MainActivity.this);
                limitLabel.setText(I18n.t("O cuando llegue a"));
                limitLabel.setTextColor(COL_TEXT);
                limitLabel.setTextSize(14);
                limitLabel.setTypeface(Typeface.DEFAULT_BOLD);
                limitLabel.setPadding(0, dp(16), 0, dp(8));
                layout.addView(limitLabel);
                LinearLayout limitRow = new LinearLayout(MainActivity.this);
                limitRow.setOrientation(LinearLayout.HORIZONTAL);
                for (final int mb : CachePolicy.LIMIT_MB) {
                    Button opt = cacheOption(CachePolicy.limitLabel(mb),
                            cacheLimitMb() == mb, COL_PEACH, COL_PEACH_TEXT);
                    opt.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            cachePrefs().edit()
                                    .putInt(I18n.t("cache_limit_mb"), mb).apply();
                            run();
                        }
                    });
                    limitRow.addView(opt);
                }
                layout.addView(limitRow);

                Button clearNow = new Button(MainActivity.this);
                clearNow.setText(I18n.t("Borrar ahora"));
                clearNow.setAllCaps(false);
                clearNow.setTextColor(COL_PINK_TEXT);
                clearNow.setTextSize(16);
                clearNow.setTypeface(Typeface.DEFAULT_BOLD);
                clearNow.setPadding(dp(16), dp(14), dp(16), dp(14));
                clearNow.setBackground(rounded(COL_PINK, 99, 0, 0));
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                clp.topMargin = dp(22);
                clp.bottomMargin = dp(10);
                clearNow.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        modernAlert()
                                .setTitle(I18n.t("Borrar caché"))
                                .setMessage(I18n.t("Se borran los pines guardados ")
                                        + I18n.t("en el móvil y las imágenes en ")
                                        + I18n.t("caché (") + CachePolicy.formatBytes(
                                                cacheSizeBytes())
                                        + I18n.t("). Tu tablero de Pinterest no se ")
                                        + I18n.t("toca y la sesión se queda. Al ")
                                        + I18n.t("refrescar se vuelven a cargar."))
                                .setPositiveButton(I18n.t("Borrar caché"),
                                        new DialogInterface.OnClickListener() {
                                            @Override public void onClick(
                                                    DialogInterface d, int w) {
                                                clearPinCache();
                                                toast(I18n.t("Caché borrada"));
                                                run();
                                                fetchRss(true);
                                            }
                                        })
                                .setNegativeButton(I18n.t("Cancelar"), null)
                                .show();
                    }
                });
                layout.addView(clearNow, clp);
                Button close = smallButton(I18n.t("Cerrar"), false);
                close.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { dialog.dismiss(); }
                });
                layout.addView(close);
            }
        };
        render.run();
        dialog.setContentView(scroll);
        dialog.show();
    }

    /** Píldora de opción de la pantalla de caché. */
    private Button cacheOption(String text, boolean on, int bg, int fg) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(12);
        b.setTextColor(on ? fg : COL_MUTED);
        b.setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        b.setPadding(dp(10), dp(8), dp(10), dp(8));
        b.setBackground(rounded(on ? bg : COL_SURFACE2, 99,
                on ? fg : COL_BORDER, on ? 2 : 1));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = dp(6);
        b.setLayoutParams(lp);
        return b;
    }

    // ---------- Barra lateral (⋯), ayuda y refresco ----------

    private FrameLayout buildDrawerOverlay() {
        FrameLayout overlay = new FrameLayout(this);
        overlay.setVisibility(View.GONE);
        View dim = new View(this);
        dim.setBackgroundColor(0x333D4A63);
        dim.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { closeDrawer(); }
        });
        overlay.addView(dim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        GradientDrawable drawerBg = new GradientDrawable();
        drawerBg.setColor(COL_BG);
        drawerBg.setCornerRadii(new float[]{0, 0, dp(28), dp(28), dp(28), dp(28), 0, 0});
        scroll.setBackground(drawerBg);
        drawerPanel = new LinearLayout(this);
        drawerPanel.setOrientation(LinearLayout.VERTICAL);
        drawerPanel.setPadding(dp(14), dp(16), dp(14), dp(16));
        scroll.addView(drawerPanel, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        // Barra parcial, nunca toda la pantalla: 72% del ancho, máx. 280dp.
        int screenWidth = getResources().getDisplayMetrics().widthPixels;
        int drawerWidth = Math.min(dp(280), (int) (screenWidth * 0.72f));
        scroll.setElevation(dp(12));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                drawerWidth, ViewGroup.LayoutParams.MATCH_PARENT);
        lp.gravity = Gravity.START;
        overlay.addView(scroll, lp);
        return overlay;
    }

    private void openDrawer() {
        refreshDrawer();
        drawerOverlay.setVisibility(View.VISIBLE);
    }

    private void closeDrawer() {
        drawerOverlay.setVisibility(View.GONE);
    }

    /** Opción limpia de la barra: solo icono y nombre, sin subtítulos. */
    private View drawerItem(String label, boolean highlighted,
                            View.OnClickListener listener) {
        return drawerItem(label, null, COL_MUTED, highlighted, listener);
    }

    /** Igual, con símbolo a la derecha (› o ✓ verde de sesión). */
    private View drawerItem(String label, String right, int rightColor,
                            boolean highlighted, View.OnClickListener listener) {
        return drawerItem(label, right, rightColor, highlighted,
                highlighted ? COL_BLUE_LIGHT : COL_SURFACE,
                highlighted ? COL_BLUE : COL_BORDER, listener);
    }

    /** Igual, con colores propios (la muestra va en lavanda). */
    private View drawerItem(String label, String right, int rightColor,
                            boolean highlighted, int bg, int border,
                            View.OnClickListener listener) {
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.HORIZONTAL);
        item.setGravity(Gravity.CENTER_VERTICAL);
        item.setPadding(dp(10), dp(10), dp(10), dp(10));
        item.setMinimumHeight(dp(48));
        item.setBackground(rounded(highlighted ? COL_BLUE_LIGHT : bg,
                18, 0, 0));
        TextView text = new TextView(this);
        text.setText(label);
        text.setTextColor(highlighted && darkBg ? COL_CARD_TEXT : COL_TEXT);
        text.setTextSize(15);
        item.addView(text, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (right != null && !right.isEmpty()) {
            TextView symbol = new TextView(this);
            symbol.setText(right);
            symbol.setTextColor(rightColor);
            symbol.setTextSize(17);
            symbol.setTypeface(Typeface.DEFAULT_BOLD);
            item.addView(symbol);
        }
        item.setClickable(true);
        item.setOnClickListener(listener);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        item.setLayoutParams(lp);
        return item;
    }

    /** Opción pequeña para ir en pareja en una línea. */
    private View drawerMini(String label, int bg, int fg,
                            View.OnClickListener listener) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextColor(fg);
        t.setTextSize(13);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(6), dp(11), dp(6), dp(11));
        t.setBackground(rounded(bg, 99, 0, 0));
        t.setClickable(true);
        t.setOnClickListener(listener);
        return t;
    }

    /** Dos opciones pequeñas en la misma línea. */
    private View drawerPair(View a, View b) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.addView(a, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        blp.leftMargin = dp(8);
        row.addView(b, blp);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        row.setLayoutParams(lp);
        return row;
    }

    /** Globito pequeñito seleccionable de abajo (Ayuda/Compartir/Reportar/Apoyar). */
    private View drawerGlob(String icon, String label, int bg, int fg,
                            View.OnClickListener listener) {
        LinearLayout glob = new LinearLayout(this);
        glob.setOrientation(LinearLayout.VERTICAL);
        glob.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView circle = new TextView(this);
        circle.setText(icon);
        circle.setTextColor(fg);
        circle.setTextSize(16);
        circle.setGravity(Gravity.CENTER);
        circle.setBackground(rounded(bg, 99, 0, 0));
        glob.addView(circle, new LinearLayout.LayoutParams(dp(40), dp(40)));
        TextView text = new TextView(this);
        text.setText(label);
        text.setTextColor(COL_TEXT);
        text.setTextSize(10);
        text.setTypeface(Typeface.DEFAULT_BOLD);
        text.setGravity(Gravity.CENTER);
        text.setPadding(0, dp(4), 0, 0);
        glob.addView(text);
        glob.setClickable(true);
        glob.setContentDescription(label);
        glob.setOnClickListener(listener);
        return glob;
    }

    /**
     * Barra lateral simple (v1.6.0, mockup aprobado): arriba Zticky y
     * la rueda ⚙ de Ajustes (con puntito si hay actualización), solo
     * accesos rápidos, globitos Ayuda/Compartir/Reportar/Apoyar abajo y el
     * legal en cursiva pequeñita enlazado a GitHub. Sin caché ni
     * actualizar en la barra: viven en Ajustes, sin duplicados.
     */
    private void refreshDrawer() {
        if (drawerPanel == null) return;
        drawerPanel.removeAllViews();

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this);
        title.setText(Config.APP_NAME);
        title.setTextColor(COL_TEXT);
        title.setTextSize(19);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(dp(4), dp(2), dp(4), dp(6));
        top.addView(title, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        FrameLayout gearWrap = new FrameLayout(this);
        TextView gear = new TextView(this);
        gear.setText(I18n.t("⚙"));
        gear.setTextColor(COL_TEXT);
        gear.setTextSize(17);
        gear.setGravity(Gravity.CENTER);
        gear.setBackground(rounded(COL_SURFACE2, 99, COL_BORDER, 1));
        gearWrap.addView(gear, new FrameLayout.LayoutParams(dp(36), dp(36)));
        if (updateAvailable()) {
            View dot = new View(this);
            dot.setBackground(rounded(COL_PEACH_BORDER, 99, COL_BG, 2));
            FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(
                    dp(12), dp(12));
            dlp.gravity = Gravity.TOP | Gravity.END;
            gearWrap.addView(dot, dlp);
        }
        gearWrap.setClickable(true);
        gearWrap.setContentDescription(I18n.t("Ajustes"));
        gearWrap.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                closeDrawer();
                showSettings();
            }
        });
        top.addView(gearWrap);
        LinearLayout.LayoutParams topLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        topLp.bottomMargin = dp(10);
        drawerPanel.addView(top, topLp);

        drawerPanel.addView(drawerItem(I18n.t("📌  ") + (store.hasBoard()
                        ? store.getBoard().displayName() : I18n.t("Tu tablero")),
                I18n.t("›"), COL_MUTED, true, new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        closeDrawer();
                        if (store.hasBoard()) showBoards();
                        else showWelcome();
                    }
                }));
        drawerPanel.addView(drawerPair(
                drawerMini(I18n.t("🔐 Pinterest") + (isLoggedIn() ? I18n.t(" ✓") : I18n.t("")),
                        COL_SURFACE, COL_TEXT, new View.OnClickListener() {
                            @Override public void onClick(View v) {
                                accountAction();
                            }
                        }),
                drawerMini(I18n.t("📁 Carpeta local"), COL_SURFACE, COL_TEXT,
                        new View.OnClickListener() {
                            @Override public void onClick(View v) {
                                closeDrawer();
                                pickLocalFolder();
                            }
                        })));
        for (final String treeUri : localFolderStore.folderUris()) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            TextView folder = new TextView(this);
            folder.setText(I18n.t("") + localFolderStore.folderName(treeUri));
            folder.setTextColor(COL_TEXT);
            folder.setTextSize(14);
            folder.setPadding(dp(12), dp(12), dp(8), dp(12));
            folder.setBackground(rounded(COL_SURFACE, 16, COL_BORDER, 1));
            folder.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    closeDrawer();
                    scanLocalFolders(true);
                }
            });
            row.addView(folder, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView remove = new TextView(this);
            remove.setText(I18n.t("Quitar"));
            remove.setTextColor(COL_MUTED);
            remove.setTextSize(12);
            remove.setPadding(dp(10), dp(12), dp(6), dp(12));
            remove.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    confirmRemoveFolder(treeUri);
                }
            });
            row.addView(remove);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.bottomMargin = dp(8);
            drawerPanel.addView(row, rlp);
        }
        drawerPanel.addView(drawerItem(
                I18n.t("📌 Sigue mi tablero de stickers"), I18n.t("›"),
                COL_LAV_TEXT, false, COL_LAV, 0,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        closeDrawer();
                        followZBoard();
                    }
                }));
        View refreshMini = drawerMini(I18n.t("↻ Refrescar feed"),
                COL_SURFACE, COL_TEXT, new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        closeDrawer();
                        refreshBoard();
                    }
                });
        LinearLayout.LayoutParams refreshLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        refreshLp.bottomMargin = dp(8);
        drawerPanel.addView(refreshMini, refreshLp);

        // Empuja globitos y legal al fondo de la barra.
        View spacer = new View(this);
        drawerPanel.addView(spacer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout globs = new LinearLayout(this);
        globs.setOrientation(LinearLayout.HORIZONTAL);
        globs.setGravity(Gravity.CENTER);
        globs.addView(drawerGlob(I18n.t("❓"), I18n.t("Ayuda"), COL_BLUE_LIGHT, COL_BLUE_TEXT,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        closeDrawer();
                        openHelp();
                    }
                }), new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        globs.addView(drawerGlob(I18n.t("↗"), I18n.t("Compartir"), COL_MINT, COL_MINT_TEXT,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        closeDrawer();
                        showShareOptions();
                    }
                }), new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        globs.addView(drawerGlob(I18n.t("💬"), I18n.t("Reportar"), COL_PEACH, COL_PEACH_TEXT,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        closeDrawer();
                        openReport();
                    }
                }), new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        globs.addView(drawerGlob(I18n.t("☕"), I18n.t("Apoyar"), COL_PINK, COL_PINK_TEXT,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        closeDrawer();
                        openUrl(Config.KOFI_URL);
                    }
                }), new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        glp.topMargin = dp(14);
        glp.bottomMargin = dp(12);
        drawerPanel.addView(globs, glp);

        // Legal en cursiva muy pequeñita, hipervínculo al documento
        // completo en GitHub.
        TextView legal = new TextView(this);
        String legalTitle = I18n.t("Sobre Zticky · Apartado legal");
        SpannableString legalText = new SpannableString(legalTitle
                + I18n.t("\nLicencia no comercial · sin ánimo de lucro · © Z"));
        legalText.setSpan(new UnderlineSpan(), 0, legalTitle.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        legal.setText(legalText);
        legal.setTextColor(COL_MUTED);
        legal.setTextSize(9);
        legal.setTypeface(Typeface.DEFAULT, Typeface.ITALIC);
        legal.setGravity(Gravity.CENTER);
        legal.setLineSpacing(dp(2), 1f);
        legal.setPadding(dp(6), dp(4), dp(6), dp(2));
        legal.setClickable(true);
        legal.setContentDescription(I18n.t("Apartado legal de Zticky en GitHub"));
        legal.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                closeDrawer();
                openUrl(Config.LEGAL_URL);
            }
        });
        drawerPanel.addView(legal);
    }

    // ---------- Ajustes (rueda ⚙ de la barra) ----------

    private TextView settingsLabel(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(COL_MUTED);
        t.setTextSize(10);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setLetterSpacing(0.08f);
        t.setPadding(dp(4), dp(14), dp(4), dp(6));
        return t;
    }

    /** Fila de ajuste tocable: título, subtítulo y símbolo a la derecha. */
    private View settingsRow(String title, String sub, String right,
                             int rightBg, int rightFg,
                             View.OnClickListener listener) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), dp(12), dp(14), dp(12));
        row.setBackground(rounded(COL_SURFACE, 16, COL_BORDER, 1));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextColor(COL_TEXT);
        t.setTextSize(14);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        texts.addView(t);
        if (sub != null && !sub.isEmpty()) {
            TextView st = new TextView(this);
            st.setText(sub);
            st.setTextColor(COL_MUTED);
            st.setTextSize(11);
            st.setPadding(0, dp(2), 0, 0);
            texts.addView(st);
        }
        row.addView(texts, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (right != null && !right.isEmpty()) {
            TextView r = new TextView(this);
            r.setText(right);
            r.setTextColor(rightFg);
            r.setTextSize(12);
            r.setTypeface(Typeface.DEFAULT_BOLD);
            r.setGravity(Gravity.CENTER);
            if (rightBg != 0) {
                r.setBackground(rounded(rightBg, 99, 0, 0));
                r.setPadding(dp(9), dp(3), dp(9), dp(3));
            }
            row.addView(r);
        }
        row.setClickable(true);
        row.setOnClickListener(listener);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        row.setLayoutParams(lp);
        return row;
    }

    /**
     * Ajustes: fondo, idioma, stickers por pantalla,
     * modificar logo, actualizar, caché completa y legal. Nada de
     * Pinterest aquí: ya está en la barra, sin duplicados.
     */
    private void showSettings() {
        if (isFinishing()) return;
        final Dialog dialog = new ModernDialog();
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(COL_BG);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(20), dp(24), dp(20), dp(24));
        scroll.addView(layout);

        FrameLayout head = new FrameLayout(this);
        TextView title = dialogTitle(I18n.t("⚙  Ajustes"));
        head.addView(title);
        TextView closeX = new TextView(this);
        closeX.setText(I18n.t("✕"));
        closeX.setTextColor(COL_MUTED);
        closeX.setTextSize(16);
        closeX.setGravity(Gravity.CENTER);
        closeX.setBackground(rounded(COL_SURFACE2, 99, 0, 0));
        closeX.setContentDescription(I18n.t("Cerrar ajustes"));
        closeX.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dialog.dismiss(); }
        });
        FrameLayout.LayoutParams xlp = new FrameLayout.LayoutParams(dp(38), dp(38));
        xlp.gravity = Gravity.TOP | Gravity.END;
        head.addView(closeX, xlp);
        layout.addView(head);

        layout.addView(settingsLabel(I18n.t("FONDO")));
        LinearLayout fondos = new LinearLayout(this);
        fondos.setOrientation(LinearLayout.HORIZONTAL);
        String[][] fondoOpts = {
                {Appearance.FONDO_BLANCO, I18n.t("Blanco")},
                {Appearance.FONDO_NEGRO, I18n.t("Negro")},
                {Appearance.FONDO_SISTEMA, I18n.t("Sistema")}};
        for (int i = 0; i < fondoOpts.length; i++) {
            final String value = fondoOpts[i][0];
            boolean on = value.equals(fondoPref());
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setGravity(Gravity.CENTER_HORIZONTAL);
            card.setPadding(dp(6), dp(12), dp(6), dp(11));
            card.setBackground(rounded(COL_SURFACE, 16,
                    on ? COL_BLUE : COL_BORDER, on ? 2 : 1));
            // Muestra: fondo elegido con la franja pastel encima.
            FrameLayout swatch = new FrameLayout(this);
            int swBg = Appearance.FONDO_NEGRO.equals(value) ? 0xFF141414
                    : Appearance.FONDO_SISTEMA.equals(value)
                            ? (darkBg ? 0xFF141414 : 0xFFFFFFFF)
                            : 0xFFFFFFFF;
            swatch.setBackground(rounded(swBg, 10, COL_BORDER, 1));
            LinearLayout strip = new LinearLayout(this);
            strip.setOrientation(LinearLayout.HORIZONTAL);
            int[] stripCols = {COL_BLUE, COL_PINK, COL_MINT_STRONG};
            for (int c : stripCols) {
                View seg = new View(this);
                seg.setBackgroundColor(c);
                strip.addView(seg, new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
            }
            FrameLayout.LayoutParams stripLp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(7));
            stripLp.gravity = Gravity.BOTTOM;
            stripLp.leftMargin = dp(5);
            stripLp.rightMargin = dp(5);
            stripLp.bottomMargin = dp(5);
            swatch.addView(strip, stripLp);
            card.addView(swatch, new LinearLayout.LayoutParams(dp(34), dp(34)));
            TextView label = new TextView(this);
            label.setText(fondoOpts[i][1]);
            label.setTextColor(COL_TEXT);
            label.setTextSize(12);
            label.setTypeface(Typeface.DEFAULT_BOLD);
            label.setGravity(Gravity.CENTER);
            label.setPadding(0, dp(7), 0, 0);
            card.addView(label);
            card.setClickable(true);
            card.setContentDescription(I18n.t("Fondo ") + fondoOpts[i][1]);
            card.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    getSharedPreferences(I18n.t("estado"), MODE_PRIVATE).edit()
                            .putString(I18n.t("fondo"), value).apply();
                    applyPalette(Appearance.isDark(value, systemNight()));
                    dialog.dismiss();
                    rebuildUi();
                    showSettings();
                }
            });
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) clp.leftMargin = dp(8);
            fondos.addView(card, clp);
        }
        layout.addView(fondos);

        layout.addView(settingsLabel(I18n.t("🌐 Idioma / Language")));
        String[][] languageOpts = {
                {I18n.PREF_AUTO, I18n.t("Automático")},
                {I18n.PREF_ES, "Español"},
                {I18n.PREF_EN, "English"}};
        for (int i = 0; i < languageOpts.length; i++) {
            final String value = languageOpts[i][0];
            boolean on = value.equals(languagePref());
            layout.addView(settingsRow((on ? "◉  " : "◎  ") + languageOpts[i][1],
                    "", on ? "✓" : "",
                    on ? COL_LAV : 0, COL_LAV_TEXT,
                    new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            getSharedPreferences("estado", MODE_PRIVATE).edit()
                                    .putString("language", value).apply();
                            configureLanguage();
                            dialog.dismiss();
                            rebuildUi();
                            showSettings();
                        }
                    }));
        }

        layout.addView(settingsLabel(I18n.t("INTERFAZ")));
        LinearLayout colsRow = new LinearLayout(this);
        colsRow.setOrientation(LinearLayout.HORIZONTAL);
        colsRow.setGravity(Gravity.CENTER_VERTICAL);
        colsRow.setPadding(dp(14), dp(12), dp(14), dp(12));
        colsRow.setBackground(rounded(COL_SURFACE, 16, COL_BORDER, 1));
        LinearLayout colsTexts = new LinearLayout(this);
        colsTexts.setOrientation(LinearLayout.VERTICAL);
        TextView colsTitle = new TextView(this);
        colsTitle.setText(I18n.t("Stickers por pantalla"));
        colsTitle.setTextColor(COL_TEXT);
        colsTitle.setTextSize(14);
        colsTitle.setTypeface(Typeface.DEFAULT_BOLD);
        colsTexts.addView(colsTitle);
        colsRow.addView(colsTexts, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout seg = new LinearLayout(this);
        seg.setOrientation(LinearLayout.HORIZONTAL);
        seg.setBackground(rounded(COL_SURFACE2, 99, 0, 0));
        seg.setPadding(dp(3), dp(3), dp(3), dp(3));
        for (int n = Appearance.COLUMNS_MIN; n <= Appearance.COLUMNS_MAX; n++) {
            final int cols = n;
            boolean on = gridColumns() == n;
            TextView opt = new TextView(this);
            opt.setText(String.valueOf(n));
            opt.setTextColor(on ? COL_BLUE_TEXT : COL_MUTED);
            opt.setTextSize(13);
            opt.setTypeface(Typeface.DEFAULT_BOLD);
            opt.setGravity(Gravity.CENTER);
            opt.setPadding(dp(13), dp(6), dp(13), dp(6));
            if (on) opt.setBackground(rounded(COL_BLUE, 99, 0, 0));
            if (on && darkBg) opt.setTextColor(COL_CARD_TEXT);
            opt.setClickable(true);
            opt.setContentDescription(n + I18n.t(" columnas"));
            opt.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    getSharedPreferences(I18n.t("estado"), MODE_PRIVATE).edit()
                            .putInt(I18n.t("grid_columns"), cols).apply();
                    if (grid != null) {
                        grid.setNumColumns(cols);
                        updateAll();
                    }
                    dialog.dismiss();
                    showSettings();
                }
            });
            seg.addView(opt);
        }
        colsRow.addView(seg);
        LinearLayout.LayoutParams colsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        colsLp.bottomMargin = dp(8);
        layout.addView(colsRow, colsLp);

        layout.addView(settingsRow(I18n.t("🎨  Modificar logo"),
                "", I18n.t("›"), 0, COL_MUTED,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        dialog.dismiss();
                        showLogoPicker();
                    }
                }));

        layout.addView(settingsLabel(I18n.t("APP")));
        layout.addView(settingsRow(I18n.t("Versión"), Config.versionLabel(),
                I18n.t(""), 0, COL_MUTED, null));
        layout.addView(settingsRow(I18n.t("↻  Actualizar"), "",
                updateAvailable() ? I18n.t("nueva ") + knownRelease.tag : I18n.t("›"),
                updateAvailable() ? COL_PEACH_BORDER : 0,
                updateAvailable() ? 0xFF7A4D00 : COL_MUTED,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        dialog.dismiss();
                        checkUpdateManually();
                    }
                }));
        layout.addView(settingsRow(I18n.t("🗑  Caché"),
                "", I18n.t("›"), 0, COL_MUTED,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        dialog.dismiss();
                        showCacheScreen();
                    }
                }));

        layout.addView(settingsLabel(I18n.t("LEGAL")));
        layout.addView(settingsRow(I18n.t("Documento legal completo"),
                I18n.t("Licencia no comercial, en GitHub"), I18n.t("↗"), 0, COL_MUTED,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        dialog.dismiss();
                        openUrl(Config.LEGAL_URL);
                    }
                }));

        dialog.setContentView(scroll);
        dialog.show();
    }

    // ---------- Actualización vía GitHub Releases ----------

    private SharedPreferences estadoPrefs() {
        return getSharedPreferences(I18n.t("estado"), MODE_PRIVATE);
    }

    private boolean updateAvailable() {
        return knownRelease != null && UpdateCheck.isNewer(
                Config.VERSION_NAME, knownRelease.tag);
    }

    private void loadKnownRelease() {
        String tag = estadoPrefs().getString(I18n.t("update_known_tag"), I18n.t(""));
        if (tag == null || tag.isEmpty()) return;
        UpdateCheck.Release r = new UpdateCheck.Release();
        r.tag = tag;
        r.version = tag.startsWith(I18n.t("v")) ? tag.substring(1) : tag;
        r.pageUrl = estadoPrefs().getString(I18n.t("update_known_page"), I18n.t(""));
        r.apkUrl = estadoPrefs().getString(I18n.t("update_known_apk"), I18n.t(""));
        knownRelease = r;
    }

    /**
     * Comprobación al abrir: como mucho cada 24 h, silenciosa si
     * falla o no hay red. Si hay versión nueva y no la descartó hace
     * poco (7 días para esa misma versión), popup pastel.
     */
    private void maybeCheckUpdateOnOpen(boolean busy) {
        long last = estadoPrefs().getLong(I18n.t("update_last_check"), 0L);
        if (System.currentTimeMillis() - last < 24L * 3600 * 1000) {
            if (!busy && updateAvailable()) maybeShowUpdatePopup();
            return;
        }
        fetchLatestRelease(new UpdateCallback() {
            @Override public void onResult(UpdateCheck.Release r) {
                if (r != null && updateAvailable()) maybeShowUpdatePopup();
            }
        });
    }

    private void maybeShowUpdatePopup() {
        SharedPreferences prefs = estadoPrefs();
        String dismissed = prefs.getString(I18n.t("update_dismissed_tag"), I18n.t(""));
        long dismissedAt = prefs.getLong(I18n.t("update_dismissed_at"), 0L);
        if (knownRelease.tag.equals(dismissed)
                && System.currentTimeMillis() - dismissedAt
                        < 7L * 24 * 3600 * 1000) return;
        showUpdatePopup();
    }

    /** Comprobación manual desde Ajustes, con feedback siempre. */
    private void checkUpdateManually() {
        if (checkingUpdate) {
            toast(I18n.t("Buscando actualización…"));
            return;
        }
        toast(I18n.t("Buscando actualización en GitHub…"));
        fetchLatestRelease(new UpdateCallback() {
            @Override public void onResult(UpdateCheck.Release r) {
                if (r == null) {
                    toast(I18n.t("No se pudo comprobar: revisa tu conexión ")
                            + I18n.t("e inténtalo otra vez."));
                } else if (updateAvailable()) {
                    showUpdatePopup();
                } else {
                    toast(I18n.t("Estás al día: Zticky v") + Config.VERSION_NAME
                            + I18n.t(" es la última versión."));
                }
            }
        });
    }

    private interface UpdateCallback {
        void onResult(UpdateCheck.Release release);
    }

    /** GET público a releases/latest; null si falla (sin ruido). */
    private void fetchLatestRelease(final UpdateCallback cb) {
        if (checkingUpdate) return;
        checkingUpdate = true;
        net.execute(new Runnable() {
            @Override public void run() {
                UpdateCheck.Release result = null;
                HttpURLConnection conn = null;
                try {
                    conn = (HttpURLConnection) new URL(
                            Config.GITHUB_LATEST_RELEASE_API).openConnection();
                    conn.setConnectTimeout(8000);
                    conn.setReadTimeout(8000);
                    conn.setRequestProperty(I18n.t("Accept"),
                            I18n.t("application/vnd.github+json"));
                    conn.setRequestProperty(I18n.t("User-Agent"),
                            I18n.t("Zticky/") + Config.VERSION_NAME);
                    if (conn.getResponseCode() == 200) {
                        StringBuilder sb = new StringBuilder();
                        BufferedReader br = new BufferedReader(
                                new InputStreamReader(conn.getInputStream(),
                                        StandardCharsets.UTF_8));
                        String line;
                        while ((line = br.readLine()) != null) sb.append(line);
                        br.close();
                        result = UpdateCheck.parseRelease(sb.toString());
                    }
                } catch (Exception ignored) {
                    result = null;
                } finally {
                    if (conn != null) conn.disconnect();
                }
                final UpdateCheck.Release r = result;
                main.post(new Runnable() {
                    @Override public void run() {
                        checkingUpdate = false;
                        if (r != null) {
                            knownRelease = r;
                            estadoPrefs().edit()
                                    .putLong(I18n.t("update_last_check"),
                                            System.currentTimeMillis())
                                    .putString(I18n.t("update_known_tag"), r.tag)
                                    .putString(I18n.t("update_known_page"), r.pageUrl)
                                    .putString(I18n.t("update_known_apk"), r.apkUrl)
                                    .apply();
                        }
                        if (!isFinishing()) cb.onResult(r);
                    }
                });
            }
        });
    }

    /** Popup pastel «Actualización disponible» (mockup aprobado). */
    private void showUpdatePopup() {
        if (isFinishing() || knownRelease == null) return;
        final UpdateCheck.Release r = knownRelease;
        final Dialog dialog = new ModernDialog();
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(COL_BG);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(24), dp(28), dp(24), dp(24));
        scroll.addView(layout);
        TextView icon = new TextView(this);
        icon.setText(I18n.t("↻"));
        icon.setTextColor(COL_BLUE_TEXT);
        icon.setTextSize(26);
        icon.setTypeface(Typeface.DEFAULT_BOLD);
        icon.setGravity(Gravity.CENTER);
        icon.setBackground(rounded(COL_BLUE_LIGHT, 99, 0, 0));
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                dp(62), dp(62));
        ilp.gravity = Gravity.CENTER_HORIZONTAL;
        ilp.bottomMargin = dp(14);
        layout.addView(icon, ilp);
        TextView title = dialogTitle(I18n.t("Actualización disponible"));
        title.setGravity(Gravity.CENTER);
        layout.addView(title);
        TextView body = dialogBody(I18n.t("Hay una versión nueva de Zticky en ")
                + I18n.t("GitHub. Puedes descargarla e instalarla encima, ")
                + I18n.t("sin perder tus datos."));
        body.setGravity(Gravity.CENTER);
        layout.addView(body);
        LinearLayout versions = new LinearLayout(this);
        versions.setOrientation(LinearLayout.HORIZONTAL);
        versions.addView(versionBox(I18n.t("Tu versión"), I18n.t("v") + Config.VERSION_NAME),
                new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        vlp.leftMargin = dp(8);
        versions.addView(versionBox(I18n.t("Nueva"), r.tag), vlp);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        rowLp.bottomMargin = dp(14);
        layout.addView(versions, rowLp);
        Button download = dialogButton(I18n.t("Descargar de GitHub"),
                COL_BLUE, COL_BLUE_TEXT);
        download.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                dialog.dismiss();
                openUrl(UpdateCheck.downloadUrl(r,
                        Config.GITHUB_RELEASES_URL));
            }
        });
        layout.addView(download);
        Button later = dialogButton(I18n.t("Ahora no"), COL_SURFACE2, COL_TEXT);
        later.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                estadoPrefs().edit()
                        .putString(I18n.t("update_dismissed_tag"), r.tag)
                        .putLong(I18n.t("update_dismissed_at"),
                                System.currentTimeMillis())
                        .apply();
                dialog.dismiss();
            }
        });
        layout.addView(later);
        TextView note = new TextView(this);
        note.setText(I18n.t("La app comprueba GitHub de vez en cuando. ")
                + I18n.t("Nada se instala solo: tú decides."));
        note.setTextColor(COL_MUTED);
        note.setTextSize(11);
        note.setGravity(Gravity.CENTER);
        layout.addView(note);
        dialog.setContentView(scroll);
        dialog.show();
    }

    private View versionBox(String label, String value) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setPadding(dp(10), dp(10), dp(10), dp(10));
        box.setBackground(rounded(COL_SURFACE, 16, COL_BORDER, 1));
        TextView l = new TextView(this);
        l.setText(label);
        l.setTextColor(COL_MUTED);
        l.setTextSize(11);
        l.setGravity(Gravity.CENTER);
        box.addView(l);
        TextView v = new TextView(this);
        v.setText(value);
        v.setTextColor(COL_TEXT);
        v.setTextSize(15);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setGravity(Gravity.CENTER);
        box.addView(v);
        return box;
    }

    private void openUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException e) {
            toast(I18n.t("No se pudo abrir el enlace."));
        }
    }

    // ---------- Modificar logo (acceso directo fijado) ----------

    private static final String LOGO_SHORTCUT_ID = "zticky_logo";

    /** Candidato a logo: pin, imagen local o póster GIF. */
    private static class LogoCandidate {
        String key = I18n.t("");
        String thumbUrl = I18n.t("");
        String fullUrl = I18n.t("");
        String localUri = I18n.t("");
        String posterPath = I18n.t("");
    }

    private List<LogoCandidate> logoCandidates() {
        List<LogoCandidate> out = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        List<Pin> all = new ArrayList<>();
        all.addAll(pins);
        all.addAll(localPins);
        all.addAll(addedPins);
        for (Pin pin : all) {
            if (out.size() >= 60) break;
            LogoCandidate c = new LogoCandidate();
            c.key = pin.key();
            c.thumbUrl = pin.thumbUrl;
            c.fullUrl = pin.fullUrl;
            c.localUri = pin.localUri;
            if (c.key == null || c.key.isEmpty() || !seen.add(c.key)) continue;
            if (!pin.isLocal() && (c.thumbUrl == null || c.thumbUrl.isEmpty())) continue;
            out.add(c);
        }
        for (GifIndex.Item item : gifs) {
            if (out.size() >= 72) break;
            LogoCandidate c = new LogoCandidate();
            c.key = I18n.t("gif:") + item.id;
            c.posterPath = gifLibrary.posterFile(item).getAbsolutePath();
            if (seen.add(c.key)) out.add(c);
        }
        return out;
    }

    private File customLogoFile() {
        return new File(getFilesDir(), I18n.t("logo_custom.png"));
    }

    /** Bitmap redondo (círculo) a partir del recorte inteligente. */
    private Bitmap roundLogoBitmap(Bitmap src, int size) {
        int sampleW = Math.min(160, src.getWidth());
        int sampleH = Math.max(1,
                Math.round(sampleW * src.getHeight() / (float) src.getWidth()));
        Bitmap small = Bitmap.createScaledBitmap(src, sampleW, sampleH, true);
        int[] px = new int[sampleW * sampleH];
        small.getPixels(px, 0, sampleW, 0, 0, sampleW, sampleH);
        if (small != src) small.recycle();
        int[] crop = LogoCrop.squareCrop(px, sampleW, sampleH);
        float scaleX = src.getWidth() / (float) sampleW;
        float scaleY = src.getHeight() / (float) sampleH;
        int side = Math.max(1, Math.round(crop[2] * Math.min(scaleX, scaleY)));
        side = Math.min(side, Math.min(src.getWidth(), src.getHeight()));
        int left = Math.max(0, Math.min(src.getWidth() - side,
                Math.round(crop[0] * scaleX)));
        int top = Math.max(0, Math.min(src.getHeight() - side,
                Math.round(crop[1] * scaleY)));
        Bitmap square = Bitmap.createBitmap(src, left, top, side, side);
        Bitmap scaled = Bitmap.createScaledBitmap(square, size, size, true);
        if (square != scaled) square.recycle();
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(Color.WHITE);
        canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint);
        Path clip = new Path();
        clip.addCircle(size / 2f, size / 2f, size / 2f, Path.Direction.CW);
        canvas.clipPath(clip);
        canvas.drawBitmap(scaled, 0, 0, paint);
        scaled.recycle();
        return out;
    }

    /** Icono adaptativo 432 con el recorte a sangre y focal centrado. */
    private Bitmap adaptiveLogoBitmap(Bitmap src) {
        Bitmap round = roundLogoBitmap(src, 432);
        // Fondo pastel tras el círculo por si el launcher usa otra máscara.
        Bitmap out = Bitmap.createBitmap(432, 432, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        canvas.drawColor(COL_LAV);
        canvas.drawBitmap(round, 0, 0, new Paint(Paint.ANTI_ALIAS_FLAG));
        round.recycle();
        return out;
    }

    private Bitmap loadCandidateBitmap(LogoCandidate c) {
        try {
            if (c.posterPath != null && !c.posterPath.isEmpty()) {
                return BitmapFactory.decodeFile(c.posterPath);
            }
            if (c.localUri != null && !c.localUri.isEmpty()) {
                return ImageLoader.decodeUri(this, c.localUri, 1024);
            }
            String url = c.fullUrl != null && !c.fullUrl.isEmpty()
                    ? c.fullUrl : c.thumbUrl;
            return ImageLoader.downloadBitmap(url, 1024);
        } catch (Exception e) {
            return null;
        }
    }

    /** Vista de ajuste de logo: arrastrar y zoom (pellizco) en círculo. */
    private class LogoEditorView extends View {
        final Bitmap src; float scale = 1f, dx = 0f, dy = 0f;
        private float lastX, lastY; private final android.view.ScaleGestureDetector scaler;
        LogoEditorView(Context ctx, Bitmap bmp) {
            super(ctx); src = bmp;
            scaler = new android.view.ScaleGestureDetector(ctx,
                new android.view.ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    @Override public boolean onScale(android.view.ScaleGestureDetector d) {
                        scale = Math.max(0.4f, Math.min(4f, scale * d.getScaleFactor()));
                        invalidate(); return true;
                    }
                });
        }
        private float base() { return Math.max(getWidth() / (float) src.getWidth(),
                getHeight() / (float) src.getHeight()); }
        @Override public boolean onTouchEvent(MotionEvent e) {
            scaler.onTouchEvent(e);
            if (e.getPointerCount() == 1) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) { lastX = e.getX(); lastY = e.getY(); }
                else if (e.getAction() == MotionEvent.ACTION_MOVE) {
                    dx += e.getX() - lastX; dy += e.getY() - lastY;
                    lastX = e.getX(); lastY = e.getY(); invalidate();
                }
            }
            return true;
        }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float cx = getWidth() / 2f, cy = getHeight() / 2f;
            float r = Math.min(cx, cy) - dp(6);
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            canvas.save();
            Path clip = new Path(); clip.addCircle(cx, cy, r, Path.Direction.CW);
            canvas.clipPath(clip);
            canvas.drawColor(Color.WHITE);
            float s = base() * scale;
            Matrix m = new Matrix(); m.postScale(s, s);
            m.postTranslate(cx - src.getWidth() * s / 2f + dx,
                    cy - src.getHeight() * s / 2f + dy);
            canvas.drawBitmap(src, m, paint);
            canvas.restore();
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(dp(3));
            paint.setColor(COL_LAV_TEXT); canvas.drawCircle(cx, cy, r, paint);
        }
        /** Recorte cuadrado 512 tal como se ve en el círculo. */
        Bitmap cropSquare() {
            int size = 512;
            Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(out); canvas.drawColor(Color.WHITE);
            float viewScale = size / (float) Math.min(getWidth(), getHeight());
            float s = base() * scale * viewScale;
            Matrix m = new Matrix(); m.postScale(s, s);
            m.postTranslate(size / 2f - src.getWidth() * s / 2f + dx * viewScale,
                    size / 2f - src.getHeight() * s / 2f + dy * viewScale);
            canvas.drawBitmap(src, m, new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG));
            return out;
        }
    }
    private void showLogoEditor(final LogoCandidate candidate, final Bitmap bmp,
                                final Dialog parent) {
        final Dialog dialog = new ModernDialog();
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(22), dp(24), dp(22), dp(22));
        layout.setBackgroundColor(COL_BG);
        layout.addView(dialogTitle(I18n.t("🎨 Ajusta tu logo")));
        layout.addView(dialogBody(I18n.t("Arrastra la imagen y pellizca para hacer zoom hasta que quede como quieres dentro del círculo del icono.")));
        final LogoEditorView editor = new LogoEditorView(this, bmp);
        layout.addView(editor, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(320)));
        TextView label = new TextView(this); label.setText(I18n.t("Zticky"));
        label.setGravity(Gravity.CENTER); label.setTextColor(COL_TEXT);
        layout.addView(label);
        Button use = dialogButton(I18n.t("Usar como logo"), COL_LAV, COL_LAV_TEXT);
        use.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (pinLogoShortcut(candidate, editor.cropSquare(), true)) {
                    dialog.dismiss(); if (parent != null) parent.dismiss();
                }
            }
        });
        layout.addView(use);
        Button cancel = dialogButton(I18n.t("Cancelar"), COL_SURFACE2, COL_MUTED);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dialog.dismiss(); }
        });
        layout.addView(cancel);
        dialog.setContentView(layout); dialog.show();
    }

    private void showLogoPicker() {
        final Dialog dialog = new ModernDialog();
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(COL_BG);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(22), dp(26), dp(22), dp(24));
        scroll.addView(layout);
        layout.addView(dialogTitle(I18n.t("🎨 Modificar logo")));
        layout.addView(dialogBody(I18n.t("Elige un sticker de tu tablero y quedará ")
                + I18n.t("como acceso directo redondito en tu pantalla de inicio, ")
                + I18n.t("centrado en lo importante. El logo de Zticky se queda ")
                + I18n.t("en el cajón de apps: Android no deja cambiarlo por ")
                + I18n.t("una imagen cualquiera.")));

        // Logo actual: el elegido antes o el de Zticky por defecto.
        LinearLayout current = new LinearLayout(this);
        current.setOrientation(LinearLayout.HORIZONTAL);
        current.setGravity(Gravity.CENTER_VERTICAL);
        current.setBackground(rounded(COL_SURFACE, 18, COL_BORDER, 1));
        current.setPadding(dp(12), dp(10), dp(12), dp(10));
        ImageView currentIcon = new ImageView(this);
        currentIcon.setScaleType(ImageView.ScaleType.CENTER_CROP);
        File saved = customLogoFile();
        String savedKey = getSharedPreferences(I18n.t("estado"), MODE_PRIVATE)
                .getString(I18n.t("logo_key"), I18n.t(""));
        if (saved.exists() && savedKey != null && !savedKey.isEmpty()) {
            Bitmap bmp = BitmapFactory.decodeFile(saved.getAbsolutePath());
            if (bmp != null) currentIcon.setImageBitmap(bmp);
        }
        if (currentIcon.getDrawable() == null) {
            try {
                currentIcon.setImageDrawable(
                        getPackageManager().getApplicationIcon(getPackageName()));
            } catch (Exception ignored) { }
        }
        current.addView(currentIcon, new LinearLayout.LayoutParams(dp(56), dp(56)));
        TextView currentText = new TextView(this);
        currentText.setText(savedKey != null && !savedKey.isEmpty()
                ? I18n.t("Logo actual\nTu sticker elegido")
                : I18n.t("Logo actual\nEl de Zticky por defecto"));
        currentText.setTextColor(COL_TEXT);
        currentText.setTextSize(14);
        currentText.setPadding(dp(12), 0, 0, 0);
        current.addView(currentText);
        LinearLayout.LayoutParams currentLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        currentLp.bottomMargin = dp(14);
        layout.addView(current, currentLp);

        final List<LogoCandidate> candidates = logoCandidates();
        if (candidates.isEmpty()) {
            layout.addView(dialogBody(I18n.t("Todavía no hay pines cargados. ")
                    + I18n.t("Carga tu tablero primero y vuelve aquí.")));
        }

        // Previa redonda grande y pequeña.
        LinearLayout previewRow = new LinearLayout(this);
        previewRow.setOrientation(LinearLayout.HORIZONTAL);
        previewRow.setGravity(Gravity.CENTER | Gravity.BOTTOM);
        final ImageView previewBig = new ImageView(this);
        previewBig.setScaleType(ImageView.ScaleType.CENTER_CROP);
        LinearLayout bigBox = new LinearLayout(this);
        bigBox.setOrientation(LinearLayout.VERTICAL);
        bigBox.setGravity(Gravity.CENTER_HORIZONTAL);
        bigBox.addView(previewBig, new LinearLayout.LayoutParams(dp(96), dp(96)));
        TextView bigLabel = new TextView(this);
        bigLabel.setText(I18n.t("Zticky"));
        bigLabel.setTextColor(COL_TEXT);
        bigLabel.setTextSize(12);
        bigLabel.setGravity(Gravity.CENTER);
        bigBox.addView(bigLabel);
        previewRow.addView(bigBox);
        final ImageView previewSmall = new ImageView(this);
        previewSmall.setScaleType(ImageView.ScaleType.CENTER_CROP);
        LinearLayout smallBox = new LinearLayout(this);
        smallBox.setOrientation(LinearLayout.VERTICAL);
        smallBox.setGravity(Gravity.CENTER_HORIZONTAL);
        smallBox.setPadding(dp(18), 0, 0, 0);
        smallBox.addView(previewSmall, new LinearLayout.LayoutParams(dp(52), dp(52)));
        TextView smallLabel = new TextView(this);
        smallLabel.setText(I18n.t("Zticky"));
        smallLabel.setTextColor(COL_TEXT);
        smallLabel.setTextSize(11);
        smallLabel.setGravity(Gravity.CENTER);
        smallBox.addView(smallLabel);
        previewRow.addView(smallBox);
        LinearLayout.LayoutParams previewLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        previewLp.bottomMargin = dp(14);
        layout.addView(previewRow, previewLp);

        final Button use = dialogButton(I18n.t("Usar como logo"), COL_LAV, COL_LAV_TEXT);
        use.setEnabled(false);
        use.setAlpha(0.45f);
        final LogoCandidate[] chosen = new LogoCandidate[1];
        final Bitmap[] chosenBitmap = new Bitmap[1];
        final List<ImageView> cells = new ArrayList<>();

        // Rejilla de 3 en 3 con los pines cargados.
        for (int i = 0; i < candidates.size(); i += 3) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int j = i; j < Math.min(i + 3, candidates.size()); j++) {
                final LogoCandidate candidate = candidates.get(j);
                final ImageView cell = new ImageView(this);
                cell.setScaleType(ImageView.ScaleType.CENTER_CROP);
                cell.setBackground(rounded(COL_SURFACE, 16, COL_BORDER, 1));
                cell.setPadding(dp(2), dp(2), dp(2), dp(2));
                if (candidate.posterPath != null && !candidate.posterPath.isEmpty()) {
                    Bitmap poster = BitmapFactory.decodeFile(candidate.posterPath);
                    if (poster != null) cell.setImageBitmap(poster);
                } else if (candidate.localUri != null
                        && !candidate.localUri.isEmpty()) {
                    imageLoader.loadUri(this, candidate.localUri, cell);
                } else {
                    imageLoader.load(candidate.thumbUrl, cell);
                }
                cell.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        for (ImageView other : cells) {
                            other.setBackground(rounded(COL_SURFACE, 16,
                                    COL_BORDER, 1));
                        }
                        cell.setBackground(rounded(COL_PEACH, 16,
                                COL_PEACH_BORDER, 3));
                        chosen[0] = candidate;
                        use.setEnabled(false);
                        use.setAlpha(0.45f);
                        work.execute(new Runnable() {
                            @Override public void run() {
                                final Bitmap bmp = loadCandidateBitmap(candidate);
                                main.post(new Runnable() {
                                    @Override public void run() {
                                        if (chosen[0] != candidate) return;
                                        if (bmp == null) {
                                            toast(I18n.t("No se pudo cargar ese sticker."));
                                            return;
                                        }
                                        chosenBitmap[0] = bmp;
                                        Bitmap round = roundLogoBitmap(bmp, 384);
                                        previewBig.setImageBitmap(round);
                                        previewSmall.setImageBitmap(round);
                                        use.setEnabled(true);
                                        use.setAlpha(1f);
                                    }
                                });
                            }
                        });
                    }
                });
                cells.add(cell);
                LinearLayout.LayoutParams cellLp = new LinearLayout.LayoutParams(
                        0, dp(92), 1f);
                cellLp.setMargins(dp(3), dp(3), dp(3), dp(3));
                row.addView(cell, cellLp);
            }
            layout.addView(row);
        }

        use.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (chosen[0] == null || chosenBitmap[0] == null) return;
                showLogoEditor(chosen[0], chosenBitmap[0], dialog);
            }
        });
        layout.addView(use);
        Button revert = dialogButton(I18n.t("Volver al logo de Zticky"),
                COL_SURFACE2, COL_TEXT);
        revert.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                revertLogo(dialog);
            }
        });
        layout.addView(revert);
        Button cancel = dialogButton(I18n.t("Cancelar"), COL_SURFACE2, COL_MUTED);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dialog.dismiss(); }
        });
        layout.addView(cancel);
        dialog.setContentView(scroll);
        dialog.show();
    }

    private Bitmap editedRoundBitmap(Bitmap src, int size) {
        Bitmap scaled = Bitmap.createScaledBitmap(src, size, size, true);
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(Color.WHITE);
        canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint);
        Path clip = new Path();
        clip.addCircle(size / 2f, size / 2f, size / 2f, Path.Direction.CW);
        canvas.clipPath(clip);
        canvas.drawBitmap(scaled, 0, 0, paint);
        if (scaled != src) scaled.recycle();
        return out;
    }
    private Bitmap editedAdaptiveBitmap(Bitmap src) {
        Bitmap round = editedRoundBitmap(src, 432);
        Bitmap out = Bitmap.createBitmap(432, 432, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        canvas.drawColor(COL_LAV);
        canvas.drawBitmap(round, 0, 0, new Paint(Paint.ANTI_ALIAS_FLAG));
        round.recycle();
        return out;
    }
    /** Crea o actualiza el acceso directo fijado con el sticker. */
    private boolean pinLogoShortcut(LogoCandidate candidate, Bitmap src) {
        return pinLogoShortcut(candidate, src, false);
    }
    private boolean pinLogoShortcut(LogoCandidate candidate, Bitmap src, boolean edited) {
        ShortcutManager manager = getSystemService(ShortcutManager.class);
        if (manager == null || !manager.isRequestPinShortcutSupported()) {
            toast(I18n.t("Tu pantalla de inicio no deja fijar accesos directos ")
                    + I18n.t("desde la app. Prueba con otro launcher."));
            return false;
        }
        try {
            Bitmap adaptive = edited ? editedAdaptiveBitmap(src) : adaptiveLogoBitmap(src);
            Intent intent = new Intent(Intent.ACTION_MAIN);
            intent.setComponent(new ComponentName(this, MainActivity.class));
            intent.addCategory(Intent.CATEGORY_LAUNCHER);
            ShortcutInfo info = new ShortcutInfo.Builder(this, LOGO_SHORTCUT_ID)
                    .setShortLabel(I18n.t("Zticky"))
                    .setLongLabel(I18n.t("Zticky"))
                    .setIcon(Icon.createWithAdaptiveBitmap(adaptive))
                    .setIntent(intent)
                    .build();
            boolean alreadyPinned = false;
            for (ShortcutInfo pinned : manager.getPinnedShortcuts()) {
                if (LOGO_SHORTCUT_ID.equals(pinned.getId())) alreadyPinned = true;
            }
            // Dinámico también: así se puede actualizar y retirar.
            List<ShortcutInfo> dynamic = new ArrayList<>();
            dynamic.add(info);
            manager.setDynamicShortcuts(dynamic);
            if (alreadyPinned) {
                manager.updateShortcuts(dynamic);
            }
            // Guarda elección y miniatura para «logo actual».
            Bitmap round = edited ? editedRoundBitmap(src, 256) : roundLogoBitmap(src, 256);
            java.io.FileOutputStream out =
                    new java.io.FileOutputStream(customLogoFile());
            round.compress(Bitmap.CompressFormat.PNG, 100, out);
            out.close();
            getSharedPreferences(I18n.t("estado"), MODE_PRIVATE).edit()
                    .putString(I18n.t("logo_key"), candidate.key).apply();
            if (alreadyPinned) {
                toast(I18n.t("Acceso directo actualizado con tu sticker."));
                return true;
            }
            boolean requested = manager.requestPinShortcut(info, null);
            if (!requested) {
                toast(I18n.t("Tu pantalla de inicio no aceptó fijar el acceso. ")
                        + I18n.t("Inténtalo de nuevo o revisa el launcher."));
                return false;
            }
            toast(I18n.t("Confirma en tu pantalla de inicio para fijar Zticky ")
                    + I18n.t("con tu sticker."));
            return true;
        } catch (Exception e) {
            toast(I18n.t("No se pudo crear el acceso directo: ") + e.getMessage());
            return false;
        }
    }

    /** Olvida la elección; el acceso fijado se quita a mano. */
    private void revertLogo(final Dialog parent) {
        try {
            ShortcutManager manager = getSystemService(ShortcutManager.class);
            if (manager != null) {
                List<String> ids = new ArrayList<>();
                ids.add(LOGO_SHORTCUT_ID);
                manager.removeDynamicShortcuts(ids);
            }
        } catch (Exception ignored) { }
        getSharedPreferences(I18n.t("estado"), MODE_PRIVATE).edit()
                .remove(I18n.t("logo_key")).apply();
        customLogoFile().delete();
        final Dialog dialog = new ModernDialog();
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(24), dp(28), dp(24), dp(24));
        layout.setBackgroundColor(COL_BG);
        layout.addView(dialogTitle(I18n.t("Logo de Zticky")));
        layout.addView(dialogBody(I18n.t("Elección olvidada: el logo por defecto ")
                + I18n.t("sigue en el cajón de apps. Si fijaste el acceso con ")
                + I18n.t("tu sticker, Android no deja borrarlo desde la app: ")
                + I18n.t("mantenlo pulsado en tu pantalla de inicio y quítalo ")
                + I18n.t("desde ahí.")));
        Button ok = dialogButton(I18n.t("Entendido"), COL_BLUE_LIGHT, COL_BLUE_TEXT);
        ok.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                dialog.dismiss();
                parent.dismiss();
            }
        });
        layout.addView(ok);
        dialog.setContentView(layout);
        dialog.show();
    }

    /** Compartir la app: WhatsApp directo si está, u otras apps. */
    private void showShareOptions() {
        final Dialog dialog = new ModernDialog();
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(24), dp(28), dp(24), dp(24));
        layout.setBackgroundColor(COL_BG);
        layout.addView(dialogTitle(I18n.t("Compartir Zticky")));
        layout.addView(dialogBody(I18n.t("Se comparte un texto breve con el enlace ")
                + I18n.t("de descarga en GitHub. Sin datos personales.")));
        Button whatsapp = dialogButton(I18n.t("Compartir por WhatsApp"), COL_MINT, COL_MINT_TEXT);
        whatsapp.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                dialog.dismiss();
                shareApp(true);
            }
        });
        layout.addView(whatsapp);
        Button other = dialogButton(I18n.t("Otras apps"), COL_BLUE_LIGHT, COL_BLUE_TEXT);
        other.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                dialog.dismiss();
                shareApp(false);
            }
        });
        layout.addView(other);
        Button cancel = dialogButton(I18n.t("Cancelar"), COL_SURFACE2, COL_TEXT);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dialog.dismiss(); }
        });
        layout.addView(cancel);
        dialog.setContentView(layout);
        dialog.show();
    }

    private void shareApp(boolean whatsappOnly) {
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType(I18n.t("text/plain"));
        send.putExtra(Intent.EXTRA_SUBJECT, I18n.t("Zticky"));
        send.putExtra(Intent.EXTRA_TEXT, Config.shareText());
        if (whatsappOnly) {
            send.setPackage(I18n.t("com.whatsapp"));
            try {
                startActivity(send);
                return;
            } catch (ActivityNotFoundException e) {
                send.setPackage(null);
                toast(I18n.t("WhatsApp no está instalado; elige otra app."));
            }
        }
        try {
            startActivity(Intent.createChooser(send, I18n.t("Compartir Zticky")));
        } catch (ActivityNotFoundException e) {
            toast(I18n.t("No hay apps para compartir."));
        }
    }

    private void openReport() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(REPORT_URL)));
        } catch (ActivityNotFoundException e) {
            toast(I18n.t("No hay navegador para abrir GitHub."));
        }
    }

    private void accountAction() {
        closeDrawer();
        if (isLoggedIn()) {
            showAccountOptions();
        } else {
            pendingAfterLogin = 3;
            showConnectScreen(null);
        }
    }

    /** Con sesión: ver tableros o cerrar sesión, bien visible. */
    private void showAccountOptions() {
        final Dialog dialog = new ModernDialog();
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setBackgroundColor(COL_BG);
        layout.setPadding(dp(22), dp(26), dp(22), dp(24));
        layout.addView(dialogTitle(I18n.t("Pinterest")));
        String user = store.getAccountUsername();
        layout.addView(dialogBody(I18n.t("Sesión iniciada")
                + (user.isEmpty() ? I18n.t("") : I18n.t(" como ") + user)
                + I18n.t(". Puedes ver tus tableros o cerrar la sesión.")));
        Button boards = dialogButton(I18n.t("Ver mis tableros"),
                COL_BLUE, COL_BLUE_TEXT);
        boards.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                dialog.dismiss();
                showBoards();
            }
        });
        layout.addView(boards);
        Button logout = dialogButton(I18n.t("Cerrar sesión de Pinterest"),
                COL_PINK, COL_PINK_TEXT);
        logout.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                dialog.dismiss();
                confirmLogout();
            }
        });
        layout.addView(logout);
        Button cancel = dialogButton(I18n.t("Cancelar"), COL_SURFACE2, COL_MUTED);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dialog.dismiss(); }
        });
        layout.addView(cancel);
        dialog.setContentView(layout);
        dialog.show();
    }

    /** Confirmación antes de salir: qué se limpia y qué se conserva. */
    private void confirmLogout() {
        final Dialog dialog = new ModernDialog();
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setBackgroundColor(COL_BG);
        layout.setPadding(dp(22), dp(26), dp(22), dp(24));
        layout.addView(dialogTitle(I18n.t("¿Cerrar sesión?")));
        layout.addView(dialogBody(I18n.t("Se borran las cookies de Pinterest y ")
                + I18n.t("el usuario guardado en este móvil. Se conservan tu ")
                + I18n.t("tablero elegido, la caché, los exportados, las ")
                + I18n.t("carpetas locales y tu biblioteca GIF. Sin sesión ")
                + I18n.t("podrás pegar el enlace de un tablero público ")
                + I18n.t("(Pinterest limita la carga a unos 25 pines) o ")
                + I18n.t("volver a entrar con tu correo.")));
        Button logout = dialogButton(I18n.t("Sí, cerrar sesión"),
                COL_PINK, COL_PINK_TEXT);
        logout.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                dialog.dismiss();
                doLogout();
            }
        });
        layout.addView(logout);
        Button cancel = dialogButton(I18n.t("Cancelar"), COL_SURFACE2, COL_MUTED);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dialog.dismiss(); }
        });
        layout.addView(cancel);
        dialog.setContentView(layout);
        dialog.show();
    }

    private void doLogout() {
        PinterestClient.logout();
        store.clearAccountUsername();
        pendingAfterLogin = 0;
        toast(I18n.t("Sesión de Pinterest cerrada"));
        refreshDrawer();
        updateAll();
    }

    private boolean helpBuilt = false;

    private void closeHelp() {
        if (helpOverlay != null) helpOverlay.setVisibility(View.GONE);
    }

    private void openHelp() {
        closeDrawer();
        try {
            if (!helpBuilt) {
                FrameLayout built = buildHelpOverlay();
                // Causa del fallo «Ayuda no hace nada»: el overlay
                // interior se construía con setVisibility(GONE) y
                // openHelp solo hacía visible el contenedor exterior,
                // así que la ayuda quedaba invisible para siempre.
                built.setVisibility(View.VISIBLE);
                helpOverlay.removeAllViews();
                helpOverlay.addView(built, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT));
                helpBuilt = true;
            }
        } catch (Exception e) {
            helpBuilt = false;
            toast(I18n.t("No se pudo abrir la ayuda"));
            return;
        }
        helpOverlay.setVisibility(View.VISIBLE);
        helpOverlay.bringToFront();
        helpOverlay.requestLayout();
    }

    /** Tarjeta pastel de la infografía: número/icono, título y 1-2 líneas. */
    private View helpCard(String badge, String title, String body,
                          int bg, int fg) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.TOP);
        card.setBackground(rounded(bg, 22, 0, 0));
        card.setPadding(dp(14), dp(13), dp(14), dp(13));
        TextView num = new TextView(this);
        num.setText(badge);
        num.setTextColor(fg);
        num.setTextSize(15);
        num.setTypeface(Typeface.DEFAULT_BOLD);
        num.setGravity(Gravity.CENTER);
        num.setBackground(rounded(COL_BG, 99, 0, 0));
        card.addView(num, new LinearLayout.LayoutParams(dp(40), dp(40)));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(dp(12), 0, 0, 0);
        TextView head = new TextView(this);
        head.setText(title);
        head.setTextColor(COL_CARD_TEXT);
        head.setTextSize(15);
        head.setTypeface(Typeface.DEFAULT_BOLD);
        texts.addView(head);
        TextView text = new TextView(this);
        text.setText(body);
        text.setTextColor(darkBg && (bg == COL_PEACH || bg == COL_PINK)
                ? COL_TEXT : COL_CARD_TEXT);
        text.setTextSize(13);
        text.setLineSpacing(dp(2), 1f);
        text.setPadding(0, dp(3), 0, 0);
        texts.addView(text);
        card.addView(texts, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(10);
        card.setLayoutParams(lp);
        return card;
    }

    private FrameLayout buildHelpOverlay() {
        FrameLayout overlay = new FrameLayout(this);
        overlay.setVisibility(View.VISIBLE);
        overlay.setClickable(true);
        overlay.setBackgroundColor(COL_BG);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(COL_BG);
        scroll.setFillViewport(true);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(18), dp(18), dp(18), dp(28));

        FrameLayout head = new FrameLayout(this);
        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(this);
        title.setText(I18n.t("❓  Cómo funciona Zticky"));
        title.setTextColor(COL_TEXT);
        title.setTextSize(21);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        titles.addView(title);
        TextView sub = new TextView(this);
        sub.setText(I18n.t("De tu tablero de Pinterest a WhatsApp, paso a paso."));
        sub.setTextColor(COL_MUTED);
        sub.setTextSize(13);
        sub.setPadding(0, dp(3), dp(44), dp(14));
        titles.addView(sub);
        head.addView(titles);
        TextView closeX = new TextView(this);
        closeX.setText(I18n.t("✕"));
        closeX.setTextColor(COL_MUTED);
        closeX.setTextSize(17);
        closeX.setGravity(Gravity.CENTER);
        closeX.setBackground(rounded(COL_SURFACE2, 99, 0, 0));
        closeX.setContentDescription(I18n.t("Cerrar ayuda"));
        closeX.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { closeHelp(); }
        });
        FrameLayout.LayoutParams xlp = new FrameLayout.LayoutParams(dp(40), dp(40));
        xlp.gravity = Gravity.TOP | Gravity.END;
        head.addView(closeX, xlp);
        content.addView(head);

        String[][] steps = {
                {I18n.t("1"), I18n.t("📌  Elige tu tablero"),
                        I18n.t("Inicia sesión en Pinterest con correo para ver todos ")
                                + I18n.t("tus tableros y pines, o pega el enlace de un ")
                                + I18n.t("tablero público. Ojo: sin sesión, Pinterest ")
                                + I18n.t("limita la carga a unos 25 pines.")},
                {I18n.t("2"), I18n.t("🗂  Tablero, importados o todo"),
                        I18n.t("Arriba eliges Tablero, Importados o Todo mezclado, sin filtro por fecha. ")
                                + I18n.t("+50 carga de 50 en 50 y Todo el tablero entero. ")
                                + I18n.t("Tira hacia abajo desde arriba para refrescar. ")
                                + I18n.t("Ningún pin se duplica: cada sticker se ")
                                + I18n.t("comprueba al cargar y solo aparece una vez.")},
                {I18n.t("3"), I18n.t("✓  Selecciona stickers"),
                        I18n.t("Toca los que quieras: borde melocotón y tick. Los que ")
                                + I18n.t("ya exportaste no salen en el feed normal; el ")
                                + I18n.t("globito lavanda «◎ Exportadas» de abajo a ")
                                + I18n.t("la izquierda es un filtro exclusivo: pulsado ")
                                + I18n.t("solo ves las exportadas en gris, sin ninguna ")
                                + I18n.t("en color, y puedes repetirlas. ¿Alguno se ")
                                + I18n.t("exportó y no sale en gris? Mantén pulsado ")
                                + I18n.t("un sticker, elige varios y toca abajo ")
                                + I18n.t("«✓ Marcar como exportado»; la ✕ Cancelar ")
                                + I18n.t("sale sin marcar nada.")},
                {I18n.t("4"), I18n.t("💬  Crea la carpeta"),
                        I18n.t("Al elegir aparece «Visualizar» para verlos en grande y el botón WhatsApp ↗: ponle nombre (de 3 a 30 en total) ")
                                + I18n.t("y WhatsApp te pedirá confirmar la carpeta. ")
                                + I18n.t("Puedes mezclar stickers y GIF: se crean dos carpetas con el mismo nombre, primero la estática y luego la animada, y WhatsApp pide confirmar dos veces. ")
                                + I18n.t("Un GIF nunca se convierte a foto fija: si hay 1-2, se repite animado hasta el mínimo de 3. Cada carpeta lleva un kaomoji aleatorio y al seleccionar puedes eliminar del feed o marcar exportado en bloque.")},
                {I18n.t("5"), I18n.t("➕  Añadir e importar"),
                        I18n.t("Con ➕ añades imagen, vídeo o GIF descargado o pegas un enlace de X, Instagram o la web. ")
                                + I18n.t("Lo importado sale en Importados y mezclado en Todo. ")
                                + I18n.t("La selección puede mezclar estáticos y animados; WhatsApp los separa en dos carpetas con el mismo nombre al exportar.")},
                {I18n.t("6"), I18n.t("📁  Carpetas locales"),
                        I18n.t("En ⋯ elige una carpeta del móvil: sus imágenes entran ")
                                + I18n.t("como stickers «local» en Importados y sus GIF/vídeos como animados. ")
                                + I18n.t("Solo se concede permiso a esa carpeta.")},
                {I18n.t("7"), I18n.t("🗑  Caché bajo control"),
                        I18n.t("En ⚙ Ajustes ves cuánto ocupan pines e imágenes ")
                                + I18n.t("guardados. Borra ahora o programa el borrado ")
                                + I18n.t("cada 7/30/90 días o al llegar a 100 MB–2 GB. ")
                                + I18n.t("No toca tu tablero, sesión, carpetas ni ")
                                + I18n.t("exportados.")},
                {I18n.t("8"), I18n.t("📌  Sigue mi tablero de stickers"),
                        I18n.t("En ⋯ conecta directamente con el tablero de Z. ")
                                + I18n.t("Un globito avisa: para ver más de 25, inicia sesión y añade el tablero a tu perfil en Pinterest.")},
                {I18n.t("9"), I18n.t("🔐  Tu sesión de Pinterest"),
                        I18n.t("En ⋯, Pinterest lleva ✓ verde con sesión. Ahí puedes ")
                                + I18n.t("ver tus tableros o cerrar sesión (con confirmación; ")
                                + I18n.t("se conservan tablero, caché y exportados).")},
                {I18n.t("10"), I18n.t("🎨  Modificar logo"),
                        I18n.t("En ⚙ Ajustes elige un sticker, arrastra y haz zoom en el círculo, y se crea un acceso ")
                                + I18n.t("directo en ")
                                + I18n.t("tu pantalla de inicio, redondo y centrado. El ")
                                + I18n.t("logo de Zticky se queda en el cajón de apps.")},
                {I18n.t("11"), I18n.t("⚙  Ajustes, idioma y actualización"),
                        I18n.t("La rueda ⚙ de la barra abre Ajustes: fondo blanco, ")
                                + I18n.t("negro o el del sistema, ")
                                + I18n.t("idioma Automático/Español/English, stickers por pantalla, logo, caché y ")
                                + I18n.t("«↻ Actualizar». La app comprueba GitHub de ")
                                + I18n.t("vez en cuando y te avisa si hay versión ")
                                + I18n.t("nueva (puntito en la rueda); descargas e ")
                                + I18n.t("instalas encima sin perder datos, nada se ")
                                + I18n.t("instala solo y no pasa por Google Play.")},
                {I18n.t("12"), I18n.t("↗  Compartir, apoyar y legal"),
                        I18n.t("Abajo en ⋯, los globitos: Ayuda, Compartir Zticky ")
                                + I18n.t("por WhatsApp u otras redes con el enlace de ")
                                + I18n.t("descarga, Reportar un problema en GitHub y ")
                                + I18n.t("☕ Apoyar: donación voluntaria a Z en Ko-fi. ")
                                + I18n.t("La app es gratis y donar no desbloquea ")
                                + I18n.t("nada. Debajo, en pequeñito, el apartado ")
                                + I18n.t("legal completo enlazado a GitHub.")},
        };
        int[] bgs = {COL_BLUE_LIGHT, COL_PEACH, COL_LAV, COL_MINT, COL_PINK};
        int[] fgs = {COL_BLUE_TEXT, COL_PEACH_TEXT, COL_LAV_TEXT,
                COL_MINT_TEXT, COL_PINK_TEXT};
        for (int i = 0; i < steps.length; i++) {
            content.addView(helpCard(steps[i][0], steps[i][1], steps[i][2],
                    bgs[i % bgs.length], fgs[i % fgs.length]));
        }

        content.addView(helpCard(I18n.t("⚠"), I18n.t("Pinterest y Google, sin sorpresas"),
                I18n.t("Solo correo y contraseña: entrar con Google no funciona ")
                        + I18n.t("dentro de la app (Google lo bloquea en WebViews). ")
                        + I18n.t("Si tu cuenta se creó con Google, pon una contraseña ")
                        + I18n.t("de Pinterest desde «¿Olvidaste tu contraseña?». ")
                        + I18n.t("Tu contraseña no se guarda: solo las cookies de ")
                        + I18n.t("sesión en tu móvil.\n\n")
                        + I18n.t("Pinterest puede cortar la carga si huele ")
                        + I18n.t("automatización (403/429) o pedir verificación si tu ")
                        + I18n.t("sesión está en otros dispositivos: espera un rato o ")
                        + I18n.t("vuelve a iniciar sesión. Su API oficial no sirve ")
                        + I18n.t("para cuentas personales, por eso Zticky usa tu ")
                        + I18n.t("sesión. Usarla es tu decisión: sus términos prohíben ")
                        + I18n.t("el scraping y, aunque el riesgo con uso ligero es ")
                        + I18n.t("bajo, puede haber bloqueos temporales."),
                COL_PEACH, COL_PEACH_TEXT));
        content.addView(helpCard(I18n.t("♡"), I18n.t("Legal: gratis y no comercial"),
                I18n.t("No autorización de monetización: desde su primera ")
                        + I18n.t("versión, Zticky no está autorizada para ")
                        + I18n.t("monetizarse. No puede usarse con ánimo de lucro ")
                        + I18n.t("—venta, anuncios, pagos, suscripciones ni ")
                        + I18n.t("explotación comercial de la app o de versiones ")
                        + I18n.t("derivadas— y cualquier intento de monetización ")
                        + I18n.t("requiere la autorización previa y expresa de Z. ")
                        + I18n.t("Sin esa autorización, no está permitido.\n\n")
                        + I18n.t("Es y siempre será gratis, sin anuncios ni pagos ")
                                + I18n.t("dentro de la app. Si quieres, puedes hacer ")
                                + I18n.t("una donación voluntaria a Z en Ko-fi ")
                                + I18n.t("(globito ☕ Apoyar): no desbloquea nada y ")
                                + I18n.t("no es venta ni monetización de la app por ")
                                + I18n.t("terceros. ")
                        + I18n.t("Desde la v1.5.3, licencia no comercial: úsala, ")
                        + I18n.t("estúdiala, modifícala y compártela sin ánimo de ")
                        + I18n.t("lucro, con atribución a Z y bajo la misma ")
                        + I18n.t("licencia. Código en GitHub, apoyando el código ")
                        + I18n.t("abierto y la IA para democratizar la programación. ")
                        + I18n.t("Las imágenes son de sus autores, para uso ")
                        + I18n.t("personal y no comercial. Sin garantías. — Z"),
                COL_MINT, COL_MINT_TEXT));

        Button close = new Button(this);
        close.setText(I18n.t("Cerrar"));
        close.setAllCaps(false);
        close.setTextColor(COL_BLUE_TEXT);
        close.setTextSize(15);
        close.setTypeface(Typeface.DEFAULT_BOLD);
        close.setPadding(dp(18), dp(13), dp(18), dp(13));
        close.setBackground(rounded(COL_BLUE, 99, 0, 0));
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { closeHelp(); }
        });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = dp(6);
        content.addView(close, clp);
        scroll.addView(content);
        overlay.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        return overlay;
    }

    /**
     * Tirar hacia abajo para actualizar, interceptado en dispatchTouchEvent.
     * Antes el listener vivía en la GridView, pero las celdas consumen el
     * toque y el gesto nunca llegaba a la rejilla: por eso no hacía nada.
     * Aquí se observa el gesto antes que las vistas: si la rejilla está
     * arriba del todo y el dedo baja más que el touch slop, se cancela el
     * toque de la celda, la rejilla se desplaza con el dedo y al soltar
     * pasado el umbral se refresca. Toques cortos = selección normal.
     */
    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        if (grid == null) return super.dispatchTouchEvent(event);
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                pullArmed = false;
                pulling = false;
                boolean overlayOpen =
                        (drawerOverlay != null && drawerOverlay.getVisibility() == View.VISIBLE)
                        || (sheetOverlay != null && sheetOverlay.getVisibility() == View.VISIBLE)
                        || (helpOverlay != null && helpOverlay.getVisibility() == View.VISIBLE);
                if (!overlayOpen && !refreshing && !loading
                        && !grid.canScrollVertically(-1)) {
                    int[] loc = new int[2];
                    grid.getLocationOnScreen(loc);
                    float x = event.getRawX(), y = event.getRawY();
                    if (x >= loc[0] && x <= loc[0] + grid.getWidth()
                            && y >= loc[1] && y <= loc[1] + grid.getHeight()) {
                        pullArmed = true;
                        pullDownX = x;
                        pullDownY = y;
                    }
                }
                break;
            }
            case MotionEvent.ACTION_MOVE: {
                if (pulling) {
                    updatePullVisual(event.getRawY() - pullDownY);
                    return true;
                }
                if (pullArmed) {
                    float dy = event.getRawY() - pullDownY;
                    float dx = event.getRawX() - pullDownX;
                    int slop = ViewConfiguration.get(this).getScaledTouchSlop();
                    if (dy > slop && dy > Math.abs(dx)
                            && !grid.canScrollVertically(-1)) {
                        pulling = true;
                        // Cancelar el toque que tenía la celda para que no
                        // seleccione ni haga scroll al soltar.
                        MotionEvent cancel = MotionEvent.obtain(event);
                        cancel.setAction(MotionEvent.ACTION_CANCEL);
                        super.dispatchTouchEvent(cancel);
                        cancel.recycle();
                        updatePullVisual(dy);
                        return true;
                    } else if (dy < -slop || Math.abs(dx) > slop) {
                        pullArmed = false; // scroll normal o gesto lateral
                    }
                }
                break;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                if (pulling) {
                    float dy = event.getRawY() - pullDownY;
                    boolean go = event.getActionMasked() == MotionEvent.ACTION_UP
                            && dy >= dp(72);
                    pulling = false;
                    pullArmed = false;
                    resetPullVisual();
                    if (go) refreshBoard();
                    return true;
                }
                pullArmed = false;
                break;
            }
            default:
                break;
        }
        return super.dispatchTouchEvent(event);
    }

    private void updatePullVisual(float dy) {
        float offset = Math.max(0f, Math.min(dp(96), dy * 0.55f));
        grid.setTranslationY(offset);
        refreshIndicator.setText(dy >= dp(72)
                ? I18n.t("↓ Suelta para actualizar ↻")
                : I18n.t("↓ Tira para actualizar"));
        refreshIndicator.setVisibility(View.VISIBLE);
    }

    private void resetPullVisual() {
        grid.animate().translationY(0f).setDuration(180).start();
        if (!refreshing) refreshIndicator.setVisibility(View.GONE);
    }

    /** Recarga desde el tablero seleccionado y reescanea carpetas locales. */
    private void refreshBoard() {
        if (refreshing || loading) return;
        if (source == FeedLogic.SOURCE_IMPORTED) { scanLocalFolders(true); return; }
        if (!store.hasBoard()) { showWelcome(); return; }
        refreshing = true;
        refreshIndicator.setText(I18n.t("↻ Actualizando desde ")
                + store.getBoard().displayName() + I18n.t("…"));
        refreshIndicator.setVisibility(View.VISIBLE);
        final BoardRef board = store.getBoard();
        final int gen = boardGeneration;
        net.execute(new Runnable() {
            @Override public void run() {
                int added = 0;
                Exception failure = null;
                try {
                    List<Pin> rss = client.fetchRss();
                    if (gen != boardGeneration) return;
                    added += PinStore.merge(pins, rss);
                } catch (Exception e) {
                    failure = e;
                }
                if (isLoggedIn()) {
                    try {
                        String boardId = store.getBoardId();
                        if (boardId.isEmpty()) {
                            PinterestClient.BoardInfo info = client.resolveBoard();
                            boardId = info.boardId;
                            if (!boardId.isEmpty()) store.setBoardId(boardId);
                            if (info.pinCount > 0) store.setTotal(info.pinCount);
                        }
                        if (!boardId.isEmpty()) {
                            PinterestClient.Page page = client.fetchPage(boardId, I18n.t(""));
                            if (gen != boardGeneration) return;
                            added += PinStore.merge(pins, page.pins);
                            if (store.getBookmark().isEmpty() && !page.end) {
                                store.setBookmark(page.nextBookmark);
                            }
                        }
                        failure = null;
                    } catch (Exception e) {
                        if (added == 0) failure = e;
                    }
                }
                store.save(pins);
                final int addedF = added;
                final Exception failureF = failure;
                main.post(new Runnable() {
                    @Override public void run() {
                        refreshing = false;
                        refreshIndicator.setVisibility(View.GONE);
                        updateAll();
                        scheduleExportedReconstruction();
                        if (maybeAutoClearCache()) return;
                        if (failureF instanceof PinterestClient.HttpError) {
                            int code = ((PinterestClient.HttpError) failureF).code;
                            if (code == 401 || code == 403 || code == 429) {
                                pendingAfterLogin = 4;
                                offerLogin(I18n.t("Pinterest ha cortado el refresco ")
                                        + I18n.t("(error HTTP ") + code + I18n.t("). Puede que ")
                                        + I18n.t("la sesión haya caducado o que te pida ")
                                        + I18n.t("verificación. Vuelve a entrar y ")
                                        + I18n.t("refresco al momento; lo ya cargado ")
                                        + I18n.t("no se pierde."));
                            } else {
                                toast(I18n.t("Pinterest ha cortado el refresco (error HTTP ")
                                        + code + I18n.t("). Espera un rato e inténtalo ")
                                        + I18n.t("de nuevo."));
                            }
                        } else if (failureF != null && addedF == 0) {
                            toast(I18n.t("No se ha podido refrescar desde ")
                                    + board.displayName() + I18n.t(". Revisa tu conexión."));
                        } else if (addedF > 0) {
                            toast(addedF + I18n.t(" pines nuevos en ") + board.displayName());
                        } else {
                            toast(I18n.t("Sin novedades en ") + board.displayName());
                        }
                        if (localFolderStore.hasFolders()) scanLocalFolders(false);
                    }
                });
            }
        });
    }

    // ---------- Tus tableros ----------

    /** Reanuda lo que se pidió antes de conectar (carga/refresco). */
    private void resumePendingAfterLogin() {
        int pending = pendingAfterLogin;
        pendingAfterLogin = 0;
        if (!store.hasBoard() && pending != 0) {
            // Entró sin tablero previo y aún no eligió: a elegir.
            showBoards(true);
        } else if (pending == 1 || pending == 2) {
            store.setBookmark(I18n.t(""));
            store.setReachedEnd(false);
            loadMore(pending == 2);
        } else if (pending == 4) {
            refreshBoard();
        }
    }

    /**
     * Pantalla «Tus tableros»: buscador, tarjetas con portada y el actual
     * marcado. Tocar otro lo sincroniza al momento. Abajo, pegar enlace
     * y cerrar sesión. Estados: cargando, error, vacío y sin sesión.
     */
    private void showBoards() { showBoards(false); }

    private void showBoards(final boolean justLoggedIn) {
        if (!isLoggedIn()) {
            pendingAfterLogin = 3;
            showConnectScreen(null);
            return;
        }
        final Dialog dialog = new ModernDialog();
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setBackgroundColor(COL_BG);
        layout.setPadding(dp(16), dp(20), dp(16), dp(16));
        if (justLoggedIn) {
            TextView ok = new TextView(this);
            ok.setText(I18n.t("✓ Sesión iniciada"));
            ok.setTextColor(COL_MINT_TEXT);
            ok.setTextSize(13);
            ok.setTypeface(Typeface.DEFAULT_BOLD);
            ok.setBackground(rounded(COL_MINT, 99, 0, 0));
            ok.setPadding(dp(12), dp(6), dp(12), dp(6));
            LinearLayout.LayoutParams okLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            okLp.bottomMargin = dp(10);
            layout.addView(ok, okLp);
        }
        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this);
        title.setText(justLoggedIn ? I18n.t("Elige tu tablero") : I18n.t("Tus tableros"));
        title.setTextColor(COL_TEXT);
        title.setTextSize(21);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(dp(2), 0, 0, dp(12));
        titleRow.addView(title, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView closeX = new TextView(this);
        closeX.setText(I18n.t("✕"));
        closeX.setTextColor(COL_MUTED);
        closeX.setTextSize(22);
        closeX.setGravity(Gravity.CENTER);
        closeX.setPadding(dp(12), dp(6), dp(12), dp(6));
        closeX.setContentDescription(I18n.t("Cerrar"));
        titleRow.addView(closeX);
        layout.addView(titleRow);

        final EditText search = new EditText(this);
        search.setHint(I18n.t("⌕ Buscar tablero…"));
        search.setSingleLine(true);
        search.setTextColor(COL_TEXT);
        search.setHintTextColor(COL_MUTED);
        search.setPadding(dp(14), dp(10), dp(14), dp(10));
        search.setBackground(rounded(COL_SURFACE, 99, COL_BORDER, 1));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.bottomMargin = dp(12);
        layout.addView(search, slp);

        final ScrollView scroll = new ScrollView(this);
        final LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list);
        layout.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        final List<BoardRef> allBoards = new ArrayList<>();
        final boolean[] loaded = {false};
        final String[] loadError = {null};
        final String[] loadDiag = {null};

        final Runnable render = new Runnable() {
            @Override public void run() {
                list.removeAllViews();
                if (!loaded[0]) {
                    LinearLayout loadingRow = new LinearLayout(MainActivity.this);
                    loadingRow.setOrientation(LinearLayout.HORIZONTAL);
                    loadingRow.setGravity(Gravity.CENTER_VERTICAL);
                    loadingRow.setPadding(dp(6), dp(18), dp(6), dp(18));
                    loadingRow.addView(new ProgressBar(MainActivity.this));
                    TextView loadingText = new TextView(MainActivity.this);
                    loadingText.setText(I18n.t("Cargando tus tableros…"));
                    loadingText.setTextColor(COL_MUTED);
                    loadingText.setTextSize(14);
                    LinearLayout.LayoutParams ltp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT);
                    ltp.leftMargin = dp(12);
                    loadingRow.addView(loadingText, ltp);
                    list.addView(loadingRow);
                    return;
                }
                List<BoardRef> shown = BoardRef.filterBoards(
                        allBoards, search.getText().toString());
                if (shown.isEmpty()) {
                    TextView empty = new TextView(MainActivity.this);
                    empty.setText(loadError[0] != null ? loadError[0]
                            : allBoards.isEmpty()
                            ? I18n.t("Pinterest no ha devuelto ningún tablero. ")
                                    + I18n.t("Pega el enlace del tuyo abajo.")
                            : I18n.t("Ningún tablero coincide con esa búsqueda."));
                    empty.setTextColor(COL_MUTED);
                    empty.setTextSize(14);
                    empty.setLineSpacing(dp(3), 1f);
                    empty.setPadding(dp(6), dp(18), dp(6), dp(18));
                    list.addView(empty);
                    if (loadError[0] != null) {
                        Button retryBoards = new Button(MainActivity.this);
                        retryBoards.setText(I18n.t("Reintentar"));
                        retryBoards.setAllCaps(false);
                        retryBoards.setTextColor(COL_BLUE_TEXT);
                        retryBoards.setTypeface(Typeface.DEFAULT_BOLD);
                        retryBoards.setBackground(rounded(COL_BLUE_LIGHT, 99, 0, 0));
                        retryBoards.setPadding(dp(22), dp(12), dp(22), dp(12));
                        retryBoards.setOnClickListener(new View.OnClickListener() {
                            @Override public void onClick(View v) {
                                dialog.dismiss();
                                showBoards(justLoggedIn);
                            }
                        });
                        list.addView(retryBoards);
                        if (loadDiag[0] != null) {
                            Button copyDiag = new Button(MainActivity.this);
                            copyDiag.setText(I18n.t("Copiar diagnóstico"));
                            copyDiag.setAllCaps(false);
                            copyDiag.setTextColor(COL_MUTED);
                            copyDiag.setBackground(rounded(COL_SURFACE2, 99,
                                    COL_BORDER, 1));
                            copyDiag.setPadding(dp(22), dp(12), dp(22), dp(12));
                            copyDiag.setOnClickListener(new View.OnClickListener() {
                                @Override public void onClick(View v) {
                                    copyDiagnostic(loadDiag[0]);
                                }
                            });
                            LinearLayout.LayoutParams cdlp =
                                    new LinearLayout.LayoutParams(
                                            ViewGroup.LayoutParams.WRAP_CONTENT,
                                            ViewGroup.LayoutParams.WRAP_CONTENT);
                            cdlp.topMargin = dp(8);
                            list.addView(copyDiag, cdlp);
                        }
                    }
                    return;
                }
                for (final BoardRef board : shown) {
                    boolean current = board.sameBoard(store.getBoard());
                    LinearLayout row = new LinearLayout(MainActivity.this);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setPadding(dp(10), dp(9), dp(10), dp(9));
                    row.setBackground(rounded(current ? COL_BLUE_LIGHT : COL_SURFACE, 16,
                            current ? COL_BLUE : COL_BORDER, current ? 2 : 1));
                    ImageView thumb = new ImageView(MainActivity.this);
                    thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    thumb.setBackgroundColor(COL_BG);
                    row.addView(thumb, new LinearLayout.LayoutParams(dp(46), dp(46)));
                    if (!board.thumbUrl.isEmpty()) {
                        imageLoader.load(board.thumbUrl, thumb, 160);
                    }
                    LinearLayout texts = new LinearLayout(MainActivity.this);
                    texts.setOrientation(LinearLayout.VERTICAL);
                    TextView name = new TextView(MainActivity.this);
                    name.setText(board.displayName());
                    name.setTextColor(COL_TEXT);
                    name.setTextSize(15);
                    name.setTypeface(Typeface.DEFAULT_BOLD);
                    texts.addView(name);
                    TextView count = new TextView(MainActivity.this);
                    String countText = board.pinCount > 0
                            ? board.pinCount + I18n.t(" pines")
                            : board.username + I18n.t("/") + board.slug;
                    if (current) countText += I18n.t(" · en uso");
                    count.setText(countText);
                    count.setTextColor(COL_MUTED);
                    count.setTextSize(12);
                    texts.addView(count);
                    LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                    tlp.leftMargin = dp(11);
                    row.addView(texts, tlp);
                    if (current) {
                        TextView tick = new TextView(MainActivity.this);
                        tick.setText(I18n.t("✓"));
                        tick.setTextColor(COL_MINT_TEXT);
                        tick.setTextSize(18);
                        tick.setTypeface(Typeface.DEFAULT_BOLD);
                        row.addView(tick);
                    }
                    row.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            dialog.dismiss();
                            if (board.sameBoard(store.getBoard())) {
                                resumePendingAfterLogin();
                            } else {
                                pendingAfterLogin = 0;
                                switchBoard(board);
                            }
                        }
                    });
                    LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT);
                    rlp.bottomMargin = dp(8);
                    list.addView(row, rlp);
                }
            }
        };
        render.run();

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
                if (loaded[0]) render.run();
            }
            @Override public void afterTextChanged(Editable s) { }
        });

        Button paste = new Button(this);
        paste.setText(I18n.t("Pegar enlace de un tablero"));
        paste.setTextColor(COL_TEXT);
        paste.setTextSize(14);
        paste.setAllCaps(false);
        paste.setPadding(dp(16), dp(12), dp(16), dp(12));
        paste.setBackground(rounded(COL_BLUE_LIGHT, 99, 0, 0));
        paste.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                dialog.dismiss();
                manualBoardDialog(I18n.t("Pega el enlace de un tablero, ")
                        + I18n.t("o escribe usuario/tablero:"));
            }
        });
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = dp(12);
        blp.bottomMargin = dp(9);
        layout.addView(paste, blp);

        Button logout = new Button(this);
        logout.setText(I18n.t("Cerrar sesión"));
        logout.setTextColor(COL_MUTED);
        logout.setTextSize(14);
        logout.setAllCaps(false);
        logout.setPadding(dp(16), dp(12), dp(16), dp(12));
        logout.setBackground(rounded(COL_PINK, 99, 0, 0));
        logout.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                dialog.dismiss();
                confirmLogout();
            }
        });
        layout.addView(logout, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        closeX.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                dialog.dismiss();
                resumePendingAfterLogin();
            }
        });
        dialog.setOnCancelListener(new DialogInterface.OnCancelListener() {
            @Override public void onCancel(DialogInterface d) {
                resumePendingAfterLogin();
            }
        });
        dialog.setContentView(layout);
        dialog.show();

        net.execute(new Runnable() {
            @Override public void run() {
                try {
                    String fallback = store.hasBoard()
                            ? store.getBoard().username : I18n.t("");
                    final List<BoardRef> boards = client.fetchBoards(
                            store.getAccountUsername(), fallback);
                    main.post(new Runnable() {
                        @Override public void run() {
                            // Persistir la cuenta al listar bien: la
                            // descubierta, o la del tablero en uso si
                            // la lista contiene ese tablero.
                            String discovered = client.discoveredUsername();
                            if (!discovered.isEmpty()) {
                                store.setAccountUsername(discovered);
                            } else if (store.hasBoard()) {
                                for (BoardRef b : boards) {
                                    if (b.sameBoard(store.getBoard())) {
                                        store.setAccountUsername(
                                                client.boardsUsername());
                                        break;
                                    }
                                }
                            }
                            if (!dialog.isShowing()) return;
                            allBoards.clear();
                            allBoards.addAll(boards);
                            loaded[0] = true;
                            render.run();
                        }
                    });
                } catch (final Exception e) {
                    main.post(new Runnable() {
                        @Override public void run() {
                            if (!dialog.isShowing()) return;
                            String kind = e instanceof PinterestClient.BoardsException
                                    ? ((PinterestClient.BoardsException) e).kind
                                    : BoardListLogic.KIND_NETWORK;
                            String diag = e instanceof PinterestClient.BoardsException
                                    ? ((PinterestClient.BoardsException) e).diagnostic
                                    : null;
                            if (justLoggedIn
                                    && !BoardListLogic.KIND_SESSION.equals(kind)) {
                                loaded[0] = true;
                                loadError[0] = BoardListLogic.userMessage(kind);
                                loadDiag[0] = diag;
                                render.run();
                                return;
                            }
                            dialog.dismiss();
                            if (BoardListLogic.KIND_SESSION.equals(kind)
                                    || !isLoggedIn()) {
                                pendingAfterLogin = 3;
                                showConnectScreen(
                                        BoardListLogic.userMessage(
                                                BoardListLogic.KIND_SESSION));
                            } else {
                                showBoardsError(kind, diag);
                            }
                        }
                    });
                }
            }
        });
    }

    /** Copia un diagnóstico sin cookies ni datos sensibles. */
    private void copyDiagnostic(String diag) {
        if (diag == null) return;
        try {
            ClipboardManager cb = (ClipboardManager)
                    getSystemService(CLIPBOARD_SERVICE);
            cb.setPrimaryClip(android.content.ClipData.newPlainText(
                    I18n.t("diagnóstico Zticky"), diag));
            toast(I18n.t("Diagnóstico copiado"));
        } catch (Exception ignored) { }
    }

    /** Error al listar tableros, ya clasificado: reintentar, pegar o diagnóstico. */
    private void showBoardsError(final String kind, final String diag) {
        AlertDialog.Builder builder = modernAlert()
                .setTitle(I18n.t("Tus tableros"))
                .setMessage(BoardListLogic.userMessage(kind))
                .setPositiveButton(I18n.t("Reintentar"), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        showBoards();
                    }
                })
                .setNeutralButton(I18n.t("Pegar enlace"), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        manualBoardDialog(I18n.t("Pega el enlace de un tablero, ")
                                + I18n.t("o escribe usuario/tablero:"));
                    }
                });
        if (diag != null) {
            builder.setNegativeButton(I18n.t("Copiar diagnóstico"),
                    new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) {
                            copyDiagnostic(diag);
                        }
                    });
        } else {
            builder.setNegativeButton(I18n.t("Cerrar"), null);
        }
        builder.show();
    }

    /** Pegar enlace (o usuario/tablero) de un tablero, con o sin sesión. */
    private void manualBoardDialog(String message) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), dp(4));
        TextView text = new TextView(this);
        text.setText(message);
        text.setTextColor(COL_MUTED);
        text.setTextSize(13);
        box.addView(text);
        final EditText input = new EditText(this);
        input.setHint(I18n.t("https://www.pinterest.com/usuario/tablero/"));
        input.setSingleLine(true);
        box.addView(input);
        modernAlert()
                .setTitle(I18n.t("Pegar enlace de un tablero"))
                .setView(box)
                .setPositiveButton(I18n.t("Usar este tablero"),
                        new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int w) {
                                BoardRef board = BoardRef.parsePasted(
                                        input.getText().toString());
                                if (board == null) {
                                    toast(I18n.t("No he entendido ese enlace. Prueba ")
                                            + I18n.t("con la URL completa del tablero."));
                                    return;
                                }
                                switchBoard(board);
                            }
                        })
                .setNegativeButton(I18n.t("Cancelar"), null)
                .show();
    }

    private void switchBoard(BoardRef board) {
        if (board.sameBoard(store.getBoard())) {
            toast(I18n.t("Tablero: ") + board.displayName());
            refreshBoard();
            return;
        }
        boardGeneration++; // invalida cargas del tablero anterior
        loading = false;
        loadingAll = false;
        refreshing = false;
        store.setBoard(board);
        client.setBoard(board);
        pins.clear();
        pins.addAll(store.load());
        selected.clear();
        exitManualExportedMode();
        source = FeedLogic.SOURCE_BOARD;
        nameStickers = board.slug + I18n.t(" de ") + Config.PUBLISHER;
        nameInput.setText(nameStickers);
        updateAll();
        scheduleExportedReconstruction();
        toast(I18n.t("Tablero: ") + board.displayName());
        refreshBoard();
    }

    // ---------- Carpetas locales ----------

    private void pickLocalFolder() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try {
            startActivityForResult(intent, REQ_FOLDER);
        } catch (ActivityNotFoundException e) {
            toast(I18n.t("Este dispositivo no tiene selector de carpetas."));
        }
    }

    private void confirmRemoveFolder(final String treeUri) {
        modernAlert()
                .setTitle(I18n.t("Quitar carpeta"))
                .setMessage(I18n.t("«") + localFolderStore.folderName(treeUri)
                        + I18n.t("» dejará de aparecer en la rejilla. Los GIF ya ")
                        + I18n.t("importados y las carpetas de WhatsApp no se tocan."))
                .setPositiveButton(I18n.t("Quitar"), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        localFolderStore.removeFolder(treeUri);
                        refreshDrawer();
                        scanLocalFolders(false);
                    }
                })
                .setNegativeButton(I18n.t("Cancelar"), null)
                .show();
    }

    /**
     * Reescanea las carpetas locales: imágenes a la rejilla y GIF/vídeos
     * nuevos a la biblioteca GIF (deduplicados por URI+nombre+tamaño).
     */
    private void scanLocalFolders(final boolean announce) {
        work.execute(new Runnable() {
            @Override public void run() {
                final List<Pin> images = new ArrayList<>();
                int imported = 0;
                int failed = 0;
                for (String treeUri : localFolderStore.folderUris()) {
                    LocalFolderStore.FolderScan scan = localFolderStore.scan(treeUri);
                    images.addAll(scan.images);
                    for (LocalFolderStore.LocalMedia media : scan.animated) {
                        if (gifLibrary.findBySource(media.sourceKey()) != null) continue;
                        try {
                            byte[] data = readUriBytes(media.uri);
                            int kindHint = media.kind == LocalFiles.KIND_GIF
                                    ? LinkParser.KIND_GIF : LinkParser.KIND_VIDEO;
                            gifImporter.importFromBytes(media.sourceKey(), data,
                                    kindHint, null);
                            imported++;
                        } catch (Exception e) {
                            failed++;
                        }
                    }
                }
                PinMerge.dedupe(images); // carpetas solapadas no duplican
                PinMerge.sort(images);
                final int importedF = imported;
                final int failedF = failed;
                main.post(new Runnable() {
                    @Override public void run() {
                        localPins.clear();
                        localPins.addAll(images);
                        // Quitar de la selección locales que ya no existen.
                        java.util.Set<String> alive = new java.util.HashSet<>();
                        for (Pin p : localPins) alive.add(p.key());
                        java.util.Iterator<String> it = selected.iterator();
                        while (it.hasNext()) {
                            String key = it.next();
                            if (key.startsWith(I18n.t("local:")) && !alive.contains(key)) {
                                it.remove();
                            }
                        }
                        gifs.clear();
                        gifs.addAll(gifLibrary.list());
                        updateAll();
                        scheduleExportedReconstruction();
                        if (announce) {
                            String msg = localPins.size() + I18n.t(" imágenes locales");
                            if (importedF > 0) msg += I18n.t(" · ") + importedF + I18n.t(" GIF importados");
                            if (failedF > 0) msg += I18n.t(" · ") + failedF + I18n.t(" sin convertir");
                            toast(msg);
                        }
                    }
                });
            }
        });
    }

    private byte[] readUriBytes(String uriString) throws Exception {
        InputStream in = getContentResolver().openInputStream(Uri.parse(uriString));
        if (in == null) throw new java.io.IOException(I18n.t("sin acceso al archivo"));
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[32768];
        int n;
        while ((n = in.read(buf)) > 0) {
            out.write(buf, 0, n);
            if (out.size() > 40 * 1024 * 1024) {
                in.close();
                throw new java.io.IOException(I18n.t("archivo demasiado grande"));
            }
        }
        in.close();
        return out.toByteArray();
    }

    // ---------- Crear carpeta y WhatsApp ----------

    private String nextKaomoji(){
        SharedPreferences prefs=getSharedPreferences("estado",MODE_PRIVATE);
        java.util.Set<String> used=new java.util.HashSet<>(
            prefs.getStringSet("kaomoji_used",new java.util.HashSet<String>()));
        Kaomoji.Pick pick=Kaomoji.pick(used,new java.util.Random());
        if(pick.cycleReset)used.clear();
        used.add(pick.kaomoji);
        prefs.edit().putStringSet("kaomoji_used",used).apply();
        return pick.kaomoji;
    }
    private void createPack() {
        final String name = nameInput.getText().toString().trim();
        if (name.isEmpty()) {
            toast(I18n.t("Ponle un nombre a la carpeta"));
            return;
        }
        if (currentSelectedCount() < MIN_PACK
                || currentSelectedCount() > MAX_PACK) {
            toast(I18n.t("Elige entre 3 y 30 en total, mezclando stickers y GIF si quieres"));
            return;
        }
        MixedPackLogic.Plan plan = MixedPackLogic.plan(
                selected.size(), selectedGifs.size());
startExport(name, plan);
    }

    /**
     * Crea el/los paquete(s) del plan y los encola para WhatsApp en
     * orden (estático primero, animado después, mismo nombre). La
     * selección no se toca hasta que WhatsApp confirme cada paquete
     * (RESULT_OK): si se cancela, todo sigue seleccionado y lo que
     * quedaba en cola se ofrece antes de lanzarlo.
     */
    private void startExport(final String name,
                             final MixedPackLogic.Plan plan) {
        final List<Pin> chosenPins = new ArrayList<>();
        for (String key : selected) {
            Pin p = findPin(key);
            if (p != null) chosenPins.add(p);
        }
        final List<GifIndex.Item> chosenGifs = new ArrayList<>();
        for (String id : selectedGifs) {
            for (GifIndex.Item item : gifs) {
                if (item.id.equals(id)) { chosenGifs.add(item); break; }
            }
        }
        if (chosenPins.size() != plan.pins || chosenGifs.size() != plan.gifs) {
            // Selección obsoleta (algo ya no está en el feed): replanificar.
            MixedPackLogic.Plan fresh = MixedPackLogic.plan(
                    chosenPins.size(), chosenGifs.size());
            if (fresh.kind == MixedPackLogic.KIND_INVALID) {
                toast(I18n.t("Elige entre 3 y 30 en total, mezclando stickers y GIF si quieres"));
                updateAll();
                return;
            }
            startExport(name, fresh);
            return;
        }
        final String fullName = name + " " + nextKaomoji();
        final List<Pin> staticPins = new ArrayList<>(
                chosenPins.subList(0, plan.staticPins));
        final List<GifIndex.Item> posterGifs = new ArrayList<>(
                chosenGifs.subList(0, plan.posterGifs));
        final List<GifIndex.Item> animatedGifs = new ArrayList<>(
                chosenGifs.subList(plan.posterGifs,
                        plan.posterGifs + plan.animatedGifs));
        final boolean needStatic = plan.staticPackSize() > 0;
        final boolean needAnimated = plan.animatedGifs > 0;
        createBtn.setEnabled(false);
        createBtn.setText(plan.packCount() == 2
                ? I18n.t("Creando carpetas…") : I18n.t("Creando carpeta…"));
        work.execute(new Runnable() {
            @Override public void run() {
                final List<Bitmap> bitmaps = new ArrayList<>();
                final List<Pin> includedPins = new ArrayList<>();
                final List<GifIndex.Item> includedPosters = new ArrayList<>();
                if (needStatic) {
                    for (Pin p : staticPins) {
                        Bitmap bmp = downloadPinBitmap(p);
                        if (bmp != null) { bitmaps.add(bmp); includedPins.add(p); }
                    }
                    for (GifIndex.Item gif : posterGifs) {
                        Bitmap bmp = BitmapFactory.decodeFile(
                                gifLibrary.posterFile(gif).getAbsolutePath());
                        if (bmp == null) {
                            bmp = BitmapFactory.decodeFile(
                                    gifLibrary.webpFile(gif).getAbsolutePath());
                        }
                        if (bmp != null) {
                            bitmaps.add(bmp);
                            includedPosters.add(gif);
                        }
                    }
                }
                for (int r = 0; r < plan.repeatPins && !bitmaps.isEmpty(); r++)
                    bitmaps.add(bitmaps.get(r % includedPins.size()));
                final int staticBitmaps = bitmaps.size();
                PackStore.Pack staticPack = null;
                PackStore.Pack animatedPack = null;
                boolean animatedFailed = false;
                if (needStatic && staticBitmaps >= MIN_PACK) {
                    try {
                        staticPack = packStore.createPack(fullName, bitmaps);
                    } catch (Exception ignored) { }
                }
                // Si el estático no llega a 3 se aborta todo y se
                // reintenta junto; el animado no se lanza por su cuenta.
                if (needAnimated && (!needStatic || staticBitmaps >= MIN_PACK)) {
                    try {
                        List<java.io.File> files = new ArrayList<>();
                        for (GifIndex.Item item : animatedGifs) {
                            files.add(gifLibrary.webpFile(item));
                        }
                        for (int r = 0; r < plan.repeatGifs; r++)
                            files.add(files.get(r % animatedGifs.size()));
                        Bitmap tray = BitmapFactory.decodeFile(gifLibrary
                                .posterFile(animatedGifs.get(0)).getAbsolutePath());
                        if (tray == null) {
                            tray = BitmapFactory.decodeFile(
                                    files.get(0).getAbsolutePath());
                        }
                        if (tray == null && !bitmaps.isEmpty()) {
                            tray = bitmaps.get(0);
                        }
                        if (tray == null) throw new Exception("sin tray");
                        animatedPack = packStore.createAnimatedPack(
                                fullName, files, tray);
                    } catch (Exception e) {
                        animatedFailed = true;
                    }
                }
                for (Bitmap b : bitmaps) b.recycle();
                final PackStore.Pack staticPackF = staticPack;
                final PackStore.Pack animatedPackF = animatedPack;
                final boolean animatedFailedF = animatedFailed;
                main.post(new Runnable() {
                    @Override public void run() {
                        createBtn.setEnabled(true);
                        updateSheetInfo();
                        if (needStatic && staticBitmaps < MIN_PACK) {
                            showError(I18n.t("No se han podido descargar suficientes imágenes. Revisa tu conexión e inténtalo otra vez."),
                                    new Runnable() {
                                        @Override public void run() {
                                            startExport(name, plan);
                                        }
                                    });
                            return;
                        }
                        if (needStatic && staticPackF == null) {
                            showError(I18n.t("No se ha podido crear la carpeta en el móvil."),
                                    new Runnable() {
                                        @Override public void run() {
                                            startExport(name, plan);
                                        }
                                    });
                            return;
                        }
                        if (needAnimated && animatedPackF == null
                                && staticPackF == null) {
                            showError(I18n.t("No se ha podido crear la carpeta animada en el móvil."),
                                    new Runnable() {
                                        @Override public void run() {
                                            startExport(name, plan);
                                        }
                                    });
                            return;
                        }
                        int total = (staticPackF != null ? 1 : 0)
                                + (animatedPackF != null ? 1 : 0);
                        pendingWhatsAppQueue.clear();
                        pendingExportNote = animatedFailedF
                                ? I18n.t("La carpeta animada no se ha podido crear; los GIF quedan seleccionados.")
                                : includedPins.size() < staticPins.size()
                                        || includedPosters.size()
                                                < posterGifs.size()
                                ? I18n.t("Algunas imágenes no se han podido descargar; quedan seleccionadas.")
                                : null;
                        int index = 0;
                        if (staticPackF != null) {
                            pendingWhatsAppQueue.add(new PendingWhatsApp(
                                    staticPackF, includedPins, includedPosters,
                                    index++, total));
                        }
                        if (animatedPackF != null) {
                            pendingWhatsAppQueue.add(new PendingWhatsApp(
                                    animatedPackF, new ArrayList<Pin>(),
                                    animatedGifs, index, total));
                        }
                        closeSheet();
                        launchNextWhatsApp();
                        updateAll();
                    }
                });
            }
        });
    }

    /** Descarga el bitmap de un pin (local o Pinterest, con variantes). */
    private Bitmap downloadPinBitmap(Pin p) {
        if (p.isLocal()) {
            return ImageLoader.decodeUri(this, p.localUri, 1024);
        }
        String[] urls = {
                PinterestClient.resizePinimg(p.fullUrl, I18n.t("originals")),
                p.fullUrl,
                PinterestClient.resizePinimg(p.fullUrl, I18n.t("736x")),
                p.thumbUrl,
        };
        for (String u : urls) {
            if (u == null || u.isEmpty()) continue;
            Bitmap bmp = ImageLoader.downloadBitmap(u);
            if (bmp != null) return bmp;
        }
        return null;
    }

    /** Lanza el siguiente paquete de la cola; false si no queda o falla. */
    private boolean launchNextWhatsApp() {
        currentWhatsApp = pendingWhatsAppQueue.poll();
        if (currentWhatsApp == null) return false;
        if (!addToWhatsApp(currentWhatsApp.pack)) {
            // Sin WhatsApp no se marca ni se deselecciona nada.
            currentWhatsApp = null;
            pendingWhatsAppQueue.clear();
            pendingExportNote = null;
            updateAll();
            return false;
        }
        return true;
    }

    /** Lanza WhatsApp; true si aceptó abrir la carpeta. */
    private boolean addToWhatsApp(PackStore.Pack pack) {
        String pkg = null;
        for (String candidate : new String[]{I18n.t("com.whatsapp"), I18n.t("com.whatsapp.w4b")}) {
            try {
                getPackageManager().getPackageInfo(candidate, 0);
                pkg = candidate;
                break;
            } catch (PackageManager.NameNotFoundException ignored) { }
        }
        if (pkg == null) {
            toast(I18n.t("WhatsApp no está instalado. La carpeta «") + pack.name + I18n.t("» queda guardada en la app."));
            return false;
        }
        Intent intent = new Intent(I18n.t("com.whatsapp.intent.action.ENABLE_STICKER_PACK"));
        intent.setPackage(pkg);
        intent.putExtra(I18n.t("sticker_pack_id"), pack.id);
        intent.putExtra(I18n.t("sticker_pack_authority"), StickerContentProvider.AUTHORITY);
        intent.putExtra(I18n.t("sticker_pack_name"), pack.name);
        try {
            startActivityForResult(intent, REQ_WHATSAPP);
            return true;
        } catch (ActivityNotFoundException e) {
            toast(I18n.t("WhatsApp no ha aceptado abrir la carpeta «") + pack.name + I18n.t("». Queda guardada en la app."));
            return false;
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_FOLDER) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                localFolderStore.addFolder(data.getData());
                toast(I18n.t("Carpeta añadida, escaneando…"));
                scanLocalFolders(true);
            }
            return;
        }
        if (requestCode == REQ_ADD_FILE) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                try { getContentResolver().takePersistableUriPermission(data.getData(),
                        Intent.FLAG_GRANT_READ_URI_PERMISSION); } catch (Exception ignored) { }
                handleAddedFile(data.getData());
            }
            return;
        }
        if (requestCode != REQ_WHATSAPP) return;
        PendingWhatsApp done = currentWhatsApp;
        currentWhatsApp = null;
        if (resultCode == RESULT_OK) {
            if (done != null) {
                // Exportados y deselección solo de este paquete: el
                // resto de la selección (cola y sobrantes) se queda.
                if (!done.pins.isEmpty()) exportedStore.markPins(done.pins);
                if (!done.gifs.isEmpty()) exportedStore.markGifs(done.gifs);
                for (Pin pin : done.pins) selected.remove(pin.key());
                for (GifIndex.Item gif : done.gifs) selectedGifs.remove(gif.id);
            }
            // En feed normal desaparecen; en solo exportadas se quedan en gris.
            pruneHiddenSelections();
            int next = done == null ? -1 : MixedPackLogic.nextAfterResult(
                    done.index, done.total, true);
            if (next >= 0 && !pendingWhatsAppQueue.isEmpty()) {
                // Carpeta mixta: confirmado el estático, va el animado
                // con el mismo nombre sin que haya que pedirlo otra vez.
                toast(I18n.t("Primera carpeta añadida. Ahora la animada, con el mismo nombre: confirma también en WhatsApp."));
                launchNextWhatsApp();
                updateAll();
                return;
            }
            updateAll();
            toast(done != null && done.total == 2
                    ? I18n.t("Las dos carpetas se han añadido a WhatsApp")
                    : I18n.t("Carpeta añadida a WhatsApp"));
            if (pendingExportNote != null) {
                toast(pendingExportNote);
                pendingExportNote = null;
            }
        } else {
            // Cancelado/rechazado: no se marca ni se deselecciona nada.
            String error = data != null ? data.getStringExtra(I18n.t("validation_error")) : null;
            if (error != null && !error.isEmpty()) {
                toast(I18n.t("WhatsApp ha rechazado la carpeta: ") + error);
            } else {
                toast(I18n.t("La carpeta no se ha añadido a WhatsApp"));
            }
            updateAll();
            if (!pendingWhatsAppQueue.isEmpty()) {
                // Queda el segundo paquete: se ofrece, no se impone.
                final PendingWhatsApp remaining = pendingWhatsAppQueue.peek();
                modernAlert()
                        .setTitle(I18n.t("Queda la carpeta animada"))
                        .setMessage(I18n.t("La primera carpeta no se ha añadido. La animada «")
                                + remaining.pack.name + I18n.t("» (")
                                + remaining.gifs.size()
                                + I18n.t(" GIF) ya está creada: ¿la añades a WhatsApp igualmente? Si no, todo sigue seleccionado."))
                        .setPositiveButton(I18n.t("Añadir la animada"),
                                new DialogInterface.OnClickListener() {
                                    @Override public void onClick(
                                            DialogInterface d, int w) {
                                        launchNextWhatsApp();
                                        updateAll();
                                    }
                                })
                        .setNegativeButton(I18n.t("Ahora no"),
                                new DialogInterface.OnClickListener() {
                                    @Override public void onClick(
                                            DialogInterface d, int w) {
                                        pendingWhatsAppQueue.clear();
                                        pendingExportNote = null;
                                        updateAll();
                                    }
                                })
                        .show();
            } else {
                pendingExportNote = null;
            }
        }
    }

    // ---------- Rejilla ----------

    /** Rebind solo celdas visibles al renumerar: sin reconstruir la rejilla. */
    private void refreshVisibleCells() {
        rebuildOrder();
        int first = grid.getFirstVisiblePosition();
        for (int i = 0; i < grid.getChildCount(); i++) {
            int pos = first + i;
            if (pos < 0 || pos >= feed.size()) continue;
            View child = grid.getChildAt(i);
            if (child instanceof Cell) adapter.bindCell((Cell) child, pos);
        }
    }

    private class FeedAdapter extends BaseAdapter {
        @Override public int getCount() { return feed.size(); }
        @Override public Object getItem(int pos) { return feed.get(pos); }
        @Override public long getItemId(int pos) {
            Object item = feed.get(pos);
            return item instanceof Pin ? ((Pin) item).key().hashCode()
                    : ((GifIndex.Item) item).id.hashCode();
        }
        @Override public boolean hasStableIds() { return true; }

        @Override
        public View getView(int pos, View convertView, ViewGroup parent) {
            Cell cell = convertView instanceof Cell
                    ? (Cell) convertView : new Cell(MainActivity.this);
            bindCell(cell, pos);
            return cell;
        }

        void bindCell(Cell cell, int pos) {
            Object item = feed.get(pos);
            if (item instanceof Pin) {
                final Pin pin = (Pin) item;
                boolean manual = manualExported.containsKey(pin.key());
                int order = manual ? 0 : orderOf("pin:" + pin.key());
                cell.bind(pin, order > 0 || manual, order, manual);
                cell.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        if (manualExportedMode) {
                            if (manualExported.containsKey(pin.key()))
                                manualExported.remove(pin.key());
                            else manualExported.put(pin.key(), pin);
                        } else if (selected.contains(pin.key())) {
                            selected.remove(pin.key());
                        } else if (!FeedLogic.canSelect(false, selected.size(), selectedGifs.size())) {
                            toast(I18n.t("Máximo 30 en total entre stickers y GIF"));
                            return;
                        } else {
                            selected.add(pin.key());
                        }
                        refreshVisibleCells();
                        updateSelectionUi();
                        if (!manualExportedMode && currentSelectedCount() == MAX_PACK)
                            toast(I18n.t("30 / 30 · máximo de WhatsApp alcanzado"));
                    }
                });
                cell.setOnLongClickListener(new View.OnLongClickListener() {
                    @Override public boolean onLongClick(View v) {
                        enterManualExportedMode(pin);
                        return true;
                    }
                });
                cell.setLongClickable(true);
            } else {
                final GifIndex.Item gif = (GifIndex.Item) item;
                int order = orderOf("gif:" + gif.id);
                cell.bindGif(gif, order > 0, order);
                cell.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        if (selectedGifs.contains(gif.id)) {
                            selectedGifs.remove(gif.id);
                        } else if (!FeedLogic.canSelect(true, selected.size(), selectedGifs.size())) {
                            toast(I18n.t("Máximo 30 en total entre stickers y GIF"));
                            return;
                        } else {
                            selectedGifs.add(gif.id);
                        }
                        refreshVisibleCells();
                        updateSelectionUi();
                        if (currentSelectedCount() == MAX_PACK)
                            toast(I18n.t("30 / 30 · máximo de WhatsApp alcanzado"));
                    }
                });
                cell.setOnLongClickListener(new View.OnLongClickListener() {
                    @Override public boolean onLongClick(View v) {
                        modernAlert()
                                .setTitle(I18n.t("Borrar GIF"))
                                .setMessage(I18n.t("¿Borrar este GIF de la biblioteca? ")
                                        + I18n.t("Las carpetas ya creadas en WhatsApp no se tocan."))
                                .setPositiveButton(I18n.t("Borrar"), new DialogInterface.OnClickListener() {
                                    @Override public void onClick(DialogInterface d, int w) {
                                        gifDrawableCache.remove(gif.id);
                                        selectedGifs.remove(gif.id);
                                        work.execute(new Runnable() {
                                            @Override public void run() {
                                                gifLibrary.delete(gif);
                                                final List<GifIndex.Item> fresh = gifLibrary.list();
                                                main.post(new Runnable() {
                                                    @Override public void run() {
                                                        gifs.clear();
                                                        gifs.addAll(fresh);
                                                        updateAll();
                                                    }
                                                });
                                            }
                                        });
                                    }
                                })
                                .setNegativeButton(I18n.t("Cancelar"), null)
                                .show();
                        return true;
                    }
                });
                cell.setLongClickable(true);
            }
        }
    }

    private static final ColorMatrixColorFilter GRAY_FILTER;
    static {
        ColorMatrix matrix = new ColorMatrix();
        matrix.setSaturation(0f);
        GRAY_FILTER = new ColorMatrixColorFilter(matrix);
    }

    private class Cell extends FrameLayout {
        final ImageView image;
        final View border;
        final TextView tick;
        final TextView date;
        final TextView play;
        final TextView exportedBadge;
        private final GradientDrawable borderOff =
                rounded(Color.TRANSPARENT, 16, COL_BORDER, 1);
        private final GradientDrawable borderOn =
                rounded(Color.TRANSPARENT, 16, COL_BLUE, 2);

        Cell(Context ctx) {
            super(ctx);
            image = new ImageView(ctx);
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            image.setBackgroundColor(COL_SURFACE);
            image.setClipToOutline(true);
            image.setOutlineProvider(new ViewOutlineProvider() {
                @Override public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(16));
                }
            });
            addView(image, new LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            border = new View(ctx);
            addView(border, new LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            tick = new TextView(ctx);
            tick.setText(I18n.t("✓"));
            tick.setTextColor(Color.WHITE);
            tick.setTextSize(13);
            tick.setTypeface(Typeface.DEFAULT_BOLD);
            tick.setGravity(Gravity.CENTER);
            tick.setBackground(rounded(COL_BLUE, 99, Color.WHITE, 2));
            LayoutParams tlp = new LayoutParams(dp(28), dp(28));
            tlp.gravity = Gravity.TOP | Gravity.END;
            tlp.topMargin = dp(6);
            tlp.rightMargin = dp(6);
            addView(tick, tlp);

            date = new TextView(ctx);
            date.setTextColor(COL_CARD_TEXT);
            date.setTextSize(10);
            date.setTypeface(Typeface.DEFAULT_BOLD);
            date.setPadding(dp(6), dp(2), dp(6), dp(2));
            date.setBackground(rounded(0xE6FFFFFF, 99, COL_BORDER, 1));
            LayoutParams dlp = new LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dlp.gravity = Gravity.BOTTOM | Gravity.START;
            dlp.leftMargin = dp(5);
            dlp.bottomMargin = dp(5);
            addView(date, dlp);

            play = new TextView(ctx);
            play.setText(I18n.t("▶ GIF"));
            play.setTextColor(COL_CARD_TEXT);
            play.setTextSize(10);
            play.setTypeface(Typeface.DEFAULT_BOLD);
            play.setPadding(dp(7), dp(2), dp(7), dp(2));
            play.setBackground(rounded(0xE6FFFFFF, 99, COL_BORDER, 1));
            play.setVisibility(View.GONE);
            LayoutParams plp2 = new LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            plp2.gravity = Gravity.TOP | Gravity.START;
            plp2.leftMargin = dp(5);
            plp2.topMargin = dp(5);
            addView(play, plp2);

            exportedBadge = new TextView(ctx);
            exportedBadge.setText(I18n.t("Exportado"));
            exportedBadge.setTextColor(0xFF59636E);
            exportedBadge.setTextSize(10);
            exportedBadge.setTypeface(Typeface.DEFAULT_BOLD);
            exportedBadge.setPadding(dp(7), dp(2), dp(7), dp(2));
            exportedBadge.setBackground(rounded(0xF2FFFFFF, 99, COL_BORDER, 1));
            exportedBadge.setVisibility(View.GONE);
            LayoutParams elp = new LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            elp.gravity = Gravity.BOTTOM | Gravity.END;
            elp.rightMargin = dp(5);
            elp.bottomMargin = dp(5);
            addView(exportedBadge, elp);
        }

        /** Gris sombreado para lo ya exportado; a color si no. */
        private void applyExported(boolean exported) {
            if (exported) {
                image.setColorFilter(GRAY_FILTER);
                image.setAlpha(0.55f);
            } else {
                image.setColorFilter(null);
                image.setAlpha(1f);
            }
            exportedBadge.setVisibility(exported ? View.VISIBLE : View.GONE);
        }

        private void stopAnimation() {
            Drawable d = image.getDrawable();
            if (d instanceof AnimatedImageDrawable) {
                ((AnimatedImageDrawable) d).stop();
            }
        }

        void bind(Pin pin, boolean isSel, int order, boolean manualGrey) {
            stopAnimation();
            setOnLongClickListener(null);
            if (pin.isLocal()) {
                play.setText(I18n.t("local"));
                play.setVisibility(View.VISIBLE);
                imageLoader.loadUri(MainActivity.this, pin.localUri, image);
            } else {
                play.setText(I18n.t("▶ GIF"));
                play.setVisibility(View.GONE);
                imageLoader.load(pin.thumbUrl, image);
            }
            border.setBackground(isSel ? borderOn : borderOff);
            tick.setText(manualGrey ? I18n.t("✓") : String.valueOf(order));
            tick.setVisibility(isSel ? View.VISIBLE : View.INVISIBLE);
            // Gris al momento en selección manual: se ve qué se clasifica.
            applyExported(manualGrey || isExportedCached("pin:" + pin.key(), false, pin));
            if (manualGrey) exportedBadge.setText(I18n.t("Exportado"));
            String label = dateLabel(pin.createdAt);
            date.setText(label);
            date.setVisibility(label.isEmpty() ? View.GONE : View.VISIBLE);
        }

        void bindGif(GifIndex.Item item, boolean isSel, int order) {
            stopAnimation();
            image.setTag(null); // que una miniatura de pin tardía no pise el GIF
            play.setText(I18n.t("▶ GIF"));
            play.setVisibility(View.VISIBLE);
            border.setBackground(isSel ? borderOn : borderOff);
            tick.setText(String.valueOf(order));
            tick.setVisibility(isSel ? View.VISIBLE : View.INVISIBLE);
            applyExported(isExportedCached("gif:" + item.id, true, item));
            date.setText(item.durationLabel());
            date.setVisibility(View.VISIBLE);
            Drawable drawable = gifDrawableCache.get(item.id);
            if (drawable != null) {
                image.setImageDrawable(drawable);
                if (drawable instanceof AnimatedImageDrawable) {
                    ((AnimatedImageDrawable) drawable).start();
                }
                return;
            }
            // Animado decodificado en segundo plano, una sola vez por GIF:
            // nada de ImageDecoder en el hilo principal al hacer scroll.
            final String tag = I18n.t("gif:") + item.id;
            image.setTag(tag);
            if (!gifDecoding.add(item.id)) return;
            work.execute(new Runnable() {
                @Override public void run() {
                    Drawable decoded = null;
                    if (Build.VERSION.SDK_INT >= 28) {
                        try {
                            decoded = ImageDecoder.decodeDrawable(
                                    ImageDecoder.createSource(
                                            gifLibrary.webpFile(item)));
                        } catch (Exception ignored) { }
                    }
                    final Drawable result = decoded;
                    final Bitmap poster = result == null
                            ? BitmapFactory.decodeFile(
                                    gifLibrary.posterFile(item).getAbsolutePath())
                            : null;
                    main.post(new Runnable() {
                        @Override public void run() {
                            gifDecoding.remove(item.id);
                            if (result != null) {
                                gifDrawableCache.put(item.id, result);
                            }
                            if (!tag.equals(image.getTag())) return;
                            if (result != null) {
                                image.setImageDrawable(result);
                                if (result instanceof AnimatedImageDrawable) {
                                    ((AnimatedImageDrawable) result).start();
                                }
                            } else if (poster != null) {
                                image.setImageBitmap(poster);
                            }
                        }
                    });
                }
            });
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            super.onMeasure(widthSpec, widthSpec); // celda cuadrada
        }
    }

    /**
     * Glifo WhatsApp elegante: globo blanco bien centrado con margen
     * (nada recortado) y teléfono menta oscuro dentro. cx/cy es el
     * centro y r el radio del globo, cola incluida en ese radio.
     */
    private void drawWhatsAppGlyph(Canvas canvas, float cx, float cy, float r,
                                   Paint paint) {
        // Globo: círculo con cola abajo a la izquierda, en un solo trazo.
        Path bubble = new Path();
        float tailX = cx - r * 0.62f;
        float tailY = cy + r * 0.78f;
        bubble.moveTo(tailX, tailY);
        bubble.lineTo(cx - r * 0.92f, cy + r * 1.02f);
        bubble.lineTo(cx - r * 0.30f, cy + r * 0.92f);
        // Arco principal dejando hueco para la cola (abajo a la izquierda).
        bubble.addArc(new RectF(cx - r, cy - r, cx + r, cy + r), 128, 304);
        bubble.close();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.WHITE);
        canvas.drawPath(bubble, paint);

        // Teléfono (trazado Material) reducido y centrado en el globo.
        Path phone = new Path();
        phone.moveTo(6.62f, 10.79f);
        phone.cubicTo(8.06f, 13.62f, 10.38f, 15.93f, 13.21f, 17.38f);
        phone.lineTo(15.41f, 15.18f);
        phone.cubicTo(15.68f, 14.91f, 16.08f, 14.82f, 16.43f, 14.94f);
        phone.cubicTo(17.55f, 15.31f, 18.76f, 15.51f, 20f, 15.51f);
        phone.cubicTo(20.55f, 15.51f, 21f, 15.96f, 21f, 16.51f);
        phone.lineTo(21f, 20f);
        phone.cubicTo(21f, 20.55f, 20.55f, 21f, 20f, 21f);
        phone.cubicTo(10.61f, 21f, 3f, 13.39f, 3f, 4f);
        phone.cubicTo(3f, 3.45f, 3.45f, 3f, 4f, 3f);
        phone.lineTo(7.5f, 3f);
        phone.cubicTo(8.05f, 3f, 8.5f, 3.45f, 8.5f, 4f);
        phone.cubicTo(8.5f, 5.25f, 8.7f, 6.45f, 9.07f, 7.57f);
        phone.cubicTo(9.18f, 7.92f, 9.1f, 8.31f, 8.82f, 8.59f);
        phone.close();
        Matrix m = new Matrix();
        float scale = (r * 1.18f) / 24f;
        m.postScale(scale, scale);
        m.postTranslate(cx - 12f * scale, cy - 12f * scale);
        phone.transform(m);
        paint.setColor(COL_MINT_TEXT);
        canvas.drawPath(phone, paint);
    }

    /** Icono WhatsApp para el botón del panel de crear carpeta. */
    private class WhatsAppIconDrawable extends Drawable {
        private final int size;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        WhatsAppIconDrawable(int size) { this.size = size; }

        @Override public int getIntrinsicWidth() { return size; }
        @Override public int getIntrinsicHeight() { return size; }

        @Override public void draw(Canvas canvas) {
            android.graphics.Rect b = getBounds();
            float cx = b.exactCenterX();
            float cy = b.exactCenterY();
            float r = Math.min(b.width(), b.height()) / 2f;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(COL_MINT);
            canvas.drawCircle(cx, cy, r, paint);
            drawWhatsAppGlyph(canvas, cx, cy - r * 0.06f, r * 0.62f, paint);
        }

        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(android.graphics.ColorFilter cf) {
            paint.setColorFilter(cf);
        }
        @Override public int getOpacity() {
            return android.graphics.PixelFormat.TRANSLUCENT;
        }
    }

    /**
     * Botón WhatsApp circular menta pastel, globo centrado con margen
     * y flecha de exportación ↗ en insignia blanca.
     */
    private class FabView extends View {
        private int count = 0;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        FabView(Context ctx) { super(ctx); }

        void setCount(int c) {
            // El contador no se dibuja en el botón: nada que repintar.
            count = c;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            // Círculo desplazado un pelo para que la insignia ↗ respire
            // dentro de la vista sin recortarse.
            float cx = getWidth() / 2f - dp(3);
            float cy = getHeight() / 2f + dp(3);
            float r = dp(22);

            // Sombra suave
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x1F2F7A4D);
            canvas.drawCircle(cx, cy + dp(2), r, paint);
            // Fondo menta pastel con anillo
            paint.setColor(COL_MINT);
            canvas.drawCircle(cx, cy, r, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(1.5f));
            paint.setColor(COL_MINT_STRONG);
            canvas.drawCircle(cx, cy, r - dp(0.75f), paint);

            drawWhatsAppGlyph(canvas, cx, cy - dp(1), dp(13.5f), paint);

            // Insignia blanca con flecha de exportación ↗
            float bx = getWidth() - dp(11);
            float by = dp(11);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.WHITE);
            canvas.drawCircle(bx, by, dp(10), paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(1.5f));
            paint.setColor(COL_MINT_STRONG);
            canvas.drawCircle(bx, by, dp(9.25f), paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(COL_MINT_TEXT);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(dp(13));
            paint.setTypeface(Typeface.DEFAULT_BOLD);
            Paint.FontMetrics fm = paint.getFontMetrics();
            canvas.drawText(I18n.t("↗"), bx, by - (fm.ascent + fm.descent) / 2f, paint);
        }
    }

}
