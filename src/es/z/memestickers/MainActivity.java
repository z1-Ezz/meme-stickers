package es.z.memestickers;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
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
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.webkit.CookieManager;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebResourceRequest;
import android.webkit.WebViewClient;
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

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Pantalla única, diseño blanco pastel aprobado: cabecera con el
 * tablero en uso, filtros por día en una sola línea, rejilla de 2
 * columnas con pines grandes sin nombres y zona inferior fija (carga,
 * modo GIF, seleccionados y WhatsApp con flecha de exportación) que
 * nunca tapa la rejilla. En modo GIF hay barra para pegar enlaces y
 * carpeta animada separada.
 */
public class MainActivity extends Activity {
    // Paleta blanca pastel aprobada: nada oscuro ni colores vivos.
    private static final int COL_BG = 0xFFFFFFFF;
    private static final int COL_SURFACE = 0xFFF7FBFD;
    private static final int COL_SURFACE2 = 0xFFF2F7FB;
    private static final int COL_BORDER = 0xFFD6E6F2;
    private static final int COL_TEXT = 0xFF3D4A63;
    private static final int COL_MUTED = 0xFFA7B2C4;
    private static final int COL_BLUE = 0xFFA8DCF7;
    private static final int COL_BLUE_LIGHT = 0xFFD6F0FD;
    private static final int COL_BLUE_TEXT = 0xFF2F6F96;
    private static final int COL_PEACH = 0xFFFFE3B3;
    private static final int COL_PEACH_BORDER = 0xFFFFD28A;
    private static final int COL_PEACH_TEXT = 0xFFA86F14;
    private static final int COL_LAV = 0xFFDDD6F7;
    private static final int COL_LAV_TEXT = 0xFF5F549E;
    private static final int COL_MINT = 0xFFCDEEDA;
    private static final int COL_MINT_STRONG = 0xFFB9E8C9;
    private static final int COL_MINT_TEXT = 0xFF1F7A44;
    private static final int COL_MINT_TEXT2 = 0xFF2F7A4D;
    private static final int[] CHIP_BG = {COL_BLUE, COL_PEACH, COL_LAV, COL_MINT};
    private static final int[] CHIP_TEXT = {
            COL_BLUE_TEXT, COL_PEACH_TEXT, COL_LAV_TEXT, COL_MINT_TEXT2};

    private static final int FILTER_TODO = 0, FILTER_HOY = 1, FILTER_AYER = 2, FILTER_SEMANA = 3;
    private static final int REQ_WHATSAPP = 200;
    private static final int REQ_FOLDER = 201;

    private PinStore store;
    private PinterestClient client;
    private ImageLoader imageLoader;
    private PackStore packStore;
    private GifLibrary gifLibrary;
    private GifImporter gifImporter;
    private LocalFolderStore localFolderStore;
    private final ExecutorService net = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    private final List<Pin> pins = new ArrayList<>();
    private final List<Pin> localPins = new ArrayList<>();
    private final List<Pin> filtered = new ArrayList<>();
    private final Set<String> selected = new LinkedHashSet<>();
    private int filter = FILTER_TODO;

    private boolean modeGif = false;
    private final List<GifIndex.Item> gifs = new ArrayList<>();
    private final Set<String> selectedGifs = new LinkedHashSet<>();
    private String nameStickers = Config.DEFAULT_PACK_NAME;
    private String nameGif = Config.DEFAULT_GIF_PACK_NAME;
    private boolean importing = false;
    private final java.util.Map<String, Drawable> gifDrawableCache =
            new java.util.HashMap<>();

    private GridView grid;
    private PinAdapter adapter;
    private GifAdapter gifAdapter;
    private LinearLayout chipsRow;
    private LinearLayout pasteColumn;
    private EditText linkInput;
    private Button addLinkBtn;
    private TextView gifRowLabel;
    private Button modeBtn;
    private TextView boardTitle;
    private TextView selectedText;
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
    private float pullDownX, pullDownY;
    private boolean pullArmed = false, pulling = false;

    private volatile boolean loading = false;
    private volatile boolean loadingAll = false;
    private volatile boolean cancelAll = false;
    private int pendingAfterLogin = 0; // 1 = +50, 2 = todo, 3 = tus tableros, 4 = refrescar

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        store = new PinStore(this);
        client = new PinterestClient(store.getBoard());
        imageLoader = new ImageLoader(this);
        packStore = new PackStore(this);
        gifLibrary = new GifLibrary(this);
        gifImporter = new GifImporter(this, gifLibrary);
        localFolderStore = new LocalFolderStore(this);
        pins.addAll(store.load());
        gifs.addAll(gifLibrary.list());
        nameStickers = store.getBoard().slug + " de " + Config.PUBLISHER;
        setContentView(buildUi());
        nameInput.setText(nameStickers);
        updateAll();
        if (localFolderStore.hasFolders()) scanLocalFolders(false);
        handleShareIntent(getIntent());
        if (pins.isEmpty()) {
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

    /** Enlace compartido a la app (p. ej. desde X): modo GIF e importar. */
    private void handleShareIntent(Intent intent) {
        if (intent == null || !Intent.ACTION_SEND.equals(intent.getAction())) return;
        String text = intent.getStringExtra(Intent.EXTRA_TEXT);
        if (text == null || LinkParser.extractFirstUrl(text) == null) return;
        modeGif = true;
        updateAll();
        importLink(text);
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
        header.setPadding(dp(14), dp(12), dp(14), dp(8));
        TextView plusBtn = new TextView(this);
        plusBtn.setText("⋯");
        plusBtn.setTextColor(COL_BLUE_TEXT);
        plusBtn.setTextSize(20);
        plusBtn.setTypeface(Typeface.DEFAULT_BOLD);
        plusBtn.setGravity(Gravity.CENTER);
        plusBtn.setBackground(rounded(COL_BLUE, 99, 0, 0));
        plusBtn.setContentDescription("Abrir opciones");
        plusBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openDrawer(); }
        });
        header.addView(plusBtn, new LinearLayout.LayoutParams(dp(42), dp(42)));
        LinearLayout headerTexts = new LinearLayout(this);
        headerTexts.setOrientation(LinearLayout.VERTICAL);
        headerTexts.setPadding(dp(12), 0, 0, 0);
        TextView headerSmall = new TextView(this);
        headerSmall.setText("Tu tablero");
        headerSmall.setTextColor(COL_MUTED);
        headerSmall.setTextSize(12);
        headerTexts.addView(headerSmall);
        boardTitle = new TextView(this);
        boardTitle.setTextColor(COL_TEXT);
        boardTitle.setTextSize(19);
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
        chips.setPadding(dp(14), dp(2), dp(14), dp(4));
        String[] labels = {"Todo", "Hoy", "Ayer", "7 días"};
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
            chip.setPadding(dp(2), dp(6), dp(2), dp(6));
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    filter = f;
                    updateAll();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i < labels.length - 1) lp.rightMargin = dp(6);
            chips.addView(chip, lp);
            chipBtns.add(chip);
        }
        column.addView(chips);

        // Barra de pegar enlace, solo en modo GIF
        pasteColumn = new LinearLayout(this);
        pasteColumn.setOrientation(LinearLayout.VERTICAL);
        pasteColumn.setPadding(dp(14), dp(2), dp(14), dp(4));
        LinearLayout pasteRow = new LinearLayout(this);
        pasteRow.setOrientation(LinearLayout.HORIZONTAL);
        pasteRow.setGravity(Gravity.CENTER_VERTICAL);
        linkInput = new EditText(this);
        linkInput.setHint("Pega un enlace de Twitter/X, .gif o .mp4");
        linkInput.setTextColor(COL_TEXT);
        linkInput.setHintTextColor(COL_MUTED);
        linkInput.setTextSize(13);
        linkInput.setSingleLine(true);
        linkInput.setBackground(rounded(COL_SURFACE2, 99, COL_PEACH_BORDER, 1));
        linkInput.setPadding(dp(14), dp(11), dp(14), dp(11));
        pasteRow.addView(linkInput, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        addLinkBtn = new Button(this);
        addLinkBtn.setText("Añadir");
        addLinkBtn.setAllCaps(false);
        addLinkBtn.setTextSize(13);
        addLinkBtn.setTypeface(Typeface.DEFAULT_BOLD);
        addLinkBtn.setTextColor(COL_PEACH_TEXT);
        addLinkBtn.setMinHeight(0);
        addLinkBtn.setMinimumHeight(0);
        addLinkBtn.setPadding(dp(16), dp(11), dp(16), dp(11));
        addLinkBtn.setBackground(rounded(COL_PEACH, 99, 0, 0));
        LinearLayout.LayoutParams ablp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ablp.leftMargin = dp(8);
        addLinkBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                importLink(linkInput.getText().toString());
            }
        });
        pasteRow.addView(addLinkBtn, ablp);
        pasteColumn.addView(pasteRow);
        TextView pasteHint = new TextView(this);
        pasteHint.setText("También podrás compartir el enlace a la app desde X. "
                + "Se convierte aquí y queda guardado.");
        pasteHint.setTextColor(COL_MUTED);
        pasteHint.setTextSize(11);
        pasteHint.setPadding(dp(4), dp(7), dp(4), 0);
        pasteColumn.addView(pasteHint);
        pasteColumn.setVisibility(View.GONE);
        column.addView(pasteColumn);

        // Rejilla de 2 columnas: pines grandes
        FrameLayout gridWrap = new FrameLayout(this);
        grid = new GridView(this);
        grid.setNumColumns(2);
        grid.setHorizontalSpacing(dp(10));
        grid.setVerticalSpacing(dp(10));
        grid.setPadding(dp(14), dp(11), dp(14), dp(14));
        grid.setClipToPadding(false);
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        adapter = new PinAdapter();
        gifAdapter = new GifAdapter();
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
        bottomZone.setPadding(dp(12), dp(6), dp(12), dp(10));
        View bottomDivider = new View(this);
        bottomDivider.setBackgroundColor(COL_SURFACE2);
        LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        divLp.bottomMargin = dp(6);
        bottomZone.addView(bottomDivider, divLp);

        // Fila compacta de carga
        LinearLayout loadRow = new LinearLayout(this);
        loadRow.setOrientation(LinearLayout.HORIZONTAL);
        loadRow.setGravity(Gravity.CENTER_VERTICAL);
        loadRow.setPadding(0, dp(2), 0, dp(8));
        counterText = new TextView(this);
        counterText.setTextColor(COL_MUTED);
        counterText.setTextSize(11);
        loadRow.addView(counterText);
        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(914);
        try { progress.setProgressTintList(android.content.res.ColorStateList.valueOf(COL_BLUE)); }
        catch (Exception ignored) { }
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(0, dp(5), 1f);
        plp.leftMargin = dp(8);
        plp.rightMargin = dp(8);
        loadRow.addView(progress, plp);
        moreBtn = smallButton("+50", false);
        moreBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { loadMore(false); }
        });
        loadRow.addView(moreBtn);
        allBtn = smallButton("Todo", true);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        alp.leftMargin = dp(7);
        allBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (loadingAll) {
                    cancelAll = true;
                    allBtn.setText("Cancelando…");
                    allBtn.setEnabled(false);
                } else {
                    loadMore(true);
                }
            }
        });
        loadRow.addView(allBtn, alp);
        gifRowLabel = new TextView(this);
        gifRowLabel.setText("carpeta animada");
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
        modeBtn = new Button(this);
        modeBtn.setText("▶ GIF");
        modeBtn.setAllCaps(false);
        modeBtn.setTextSize(13);
        modeBtn.setTypeface(Typeface.DEFAULT_BOLD);
        modeBtn.setTextColor(COL_PEACH_TEXT);
        modeBtn.setMinHeight(0);
        modeBtn.setMinimumHeight(0);
        modeBtn.setPadding(dp(16), dp(11), dp(16), dp(11));
        modeBtn.setBackground(rounded(COL_PEACH, 99, 0, 0));
        modeBtn.setContentDescription("Cambiar entre stickers y GIF");
        modeBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { toggleMode(); }
        });
        actionsRow.addView(modeBtn);
        selectedText = new TextView(this);
        selectedText.setTextColor(COL_MUTED);
        selectedText.setTextSize(12);
        selectedText.setGravity(Gravity.CENTER);
        actionsRow.addView(selectedText, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        fab = new FabView(this);
        fab.setContentDescription("Crear carpeta para WhatsApp");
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
        dim.setBackgroundColor(0x333D4A63);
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
        helpOverlay = buildHelpOverlay();
        root.addView(helpOverlay, new FrameLayout.LayoutParams(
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
        b.setBackground(rounded(solid ? COL_BLUE : COL_SURFACE2, 99,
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
        title.setText("Crear nueva carpeta");
        title.setTextColor(COL_TEXT);
        title.setTextSize(17);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        head.addView(title);
        TextView close = new TextView(this);
        close.setText("✕");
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
        label.setText("NOMBRE DE LA CARPETA");
        label.setTextColor(COL_MUTED);
        label.setTextSize(11);
        label.setTypeface(Typeface.DEFAULT_BOLD);
        label.setLetterSpacing(0.06f);
        s.addView(label);

        nameInput = new EditText(this);
        nameInput.setText(Config.DEFAULT_PACK_NAME);
        nameInput.setHint("Ej.: reacciones diciembre");
        nameInput.setTextColor(COL_TEXT);
        nameInput.setHintTextColor(COL_MUTED);
        nameInput.setTextSize(15);
        nameInput.setSingleLine(true);
        nameInput.setFilters(new InputFilter[]{new InputFilter.LengthFilter(128)});
        nameInput.setBackground(rounded(COL_SURFACE2, 14, COL_BORDER, 1));
        nameInput.setPadding(dp(12), dp(11), dp(12), dp(11));
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.topMargin = dp(6);
        nlp.bottomMargin = dp(12);
        s.addView(nameInput, nlp);

        createBtn = new Button(this);
        createBtn.setText("Crear y añadir a WhatsApp");
        createBtn.setAllCaps(false);
        createBtn.setTextSize(15);
        createBtn.setTypeface(Typeface.DEFAULT_BOLD);
        createBtn.setTextColor(COL_MINT_TEXT);
        createBtn.setPadding(dp(12), dp(13), dp(12), dp(13));
        createBtn.setBackground(rounded(COL_MINT_STRONG, 99, 0, 0));
        createBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { createPack(); }
        });
        s.addView(createBtn);

        TextView note = new TextView(this);
        sheetNote = note;
        note.setText("Entre 3 y 30 stickers. WhatsApp te pedirá confirmar.");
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

    private void toggleMode() {
        // Cada modo recuerda su nombre de carpeta.
        if (modeGif) nameGif = nameInput.getText().toString();
        else nameStickers = nameInput.getText().toString();
        modeGif = !modeGif;
        nameInput.setText(modeGif ? nameGif : nameStickers);
        updateAll();
        toast(modeGif ? "Modo GIF" : "Modo stickers");
    }

    private int currentSelectedCount() {
        return modeGif ? selectedGifs.size() : selected.size();
    }

    /** Importa un enlace en segundo plano con indicador de conversión. */
    private void importLink(final String text) {
        if (importing) return;
        if (LinkParser.extractFirstUrl(text) == null) {
            toast("Pega primero un enlace de Twitter/X, un .gif o un .mp4");
            return;
        }
        importing = true;
        addLinkBtn.setEnabled(false);
        final TextView progressText = new TextView(this);
        progressText.setText("Convirtiendo…");
        progressText.setTextColor(COL_TEXT);
        progressText.setTextSize(14);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setPadding(dp(22), dp(18), dp(22), dp(18));
        ProgressBar spinner = new ProgressBar(this);
        box.addView(spinner);
        LinearLayout.LayoutParams ptlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ptlp.leftMargin = dp(14);
        box.addView(progressText, ptlp);
        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(box).setCancelable(false).create();
        dialog.show();
        net.execute(new Runnable() {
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
                            selectedGifs.add(done.item.id);
                            linkInput.setText("");
                            updateAll();
                            toast(done.alreadyExisted
                                    ? "Ese GIF ya estaba en tu biblioteca"
                                    : done.trimmedTo10s
                                    ? "GIF añadido (recortado a 10 s, el máximo de WhatsApp)"
                                    : "GIF convertido y añadido ✓");
                        }
                    });
                } catch (final GifImporter.ImportException e) {
                    main.post(new Runnable() {
                        @Override public void run() {
                            importing = false;
                            addLinkBtn.setEnabled(true);
                            dialog.dismiss();
                            new AlertDialog.Builder(MainActivity.this)
                                    .setTitle("No se ha podido importar")
                                    .setMessage(e.getMessage())
                                    .setPositiveButton("Vale", null)
                                    .show();
                        }
                    });
                }
            }
        });
    }

    private void updateSheetInfo() {
        int n = currentSelectedCount();
        sheetTitle.setText(modeGif ? "Crear carpeta animada" : "Crear nueva carpeta");
        sheetNote.setText(modeGif
                ? "WhatsApp separa animados y estáticos: esta carpeta va solo de GIF, "
                        + "máx. 500 KB y 10 s por sticker."
                : "Entre 3 y 30 stickers. WhatsApp te pedirá confirmar.");
        if (n < 3) {
            sheetInfo.setText("Llevas " + n + " seleccionados; te faltan " + (3 - n)
                    + " para crear la carpeta.");
        } else {
            sheetInfo.setText("Con tus " + n
                    + (modeGif ? " GIF seleccionados." : " stickers seleccionados."));
        }
        createBtn.setEnabled(n >= 3);
        createBtn.setAlpha(n >= 3 ? 1f : 0.45f);
    }

    @Override
    public void onBackPressed() {
        if (helpOverlay.getVisibility() == View.VISIBLE) {
            helpOverlay.setVisibility(View.GONE);
        } else if (drawerOverlay.getVisibility() == View.VISIBLE) {
            closeDrawer();
        } else if (sheetOverlay.getVisibility() == View.VISIBLE) {
            closeSheet();
        } else {
            super.onBackPressed();
        }
    }

    // ---------- Estado / refresco ----------

    private void updateAll() {
        chipsRow.setVisibility(modeGif ? View.GONE : View.VISIBLE);
        pasteColumn.setVisibility(modeGif ? View.VISIBLE : View.GONE);
        modeBtn.setText(modeGif ? "Stickers" : "▶ GIF");
        boardTitle.setText(store.getBoard().displayName() + " 👋");
        selectedText.setText(currentSelectedCount() + " seleccionados");
        if (modeGif && grid.getAdapter() != gifAdapter) grid.setAdapter(gifAdapter);
        if (!modeGif && grid.getAdapter() != adapter) grid.setAdapter(adapter);
        for (int i = 0; i < chipBtns.size(); i++) {
            Button chip = chipBtns.get(i);
            boolean on = i == filter;
            chip.setTextColor(CHIP_TEXT[i]);
            chip.setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            chip.setBackground(rounded(CHIP_BG[i], 99,
                    on ? CHIP_TEXT[i] : CHIP_BG[i], on ? 2 : 1));
        }
        filtered.clear();
        long todayStart = startOfDay(0);
        long yesterdayStart = startOfDay(-1);
        long weekStart = startOfDay(-6);
        List<Pin> all = new ArrayList<>(pins);
        all.addAll(localPins);
        PinMerge.sort(all);
        for (Pin p : all) {
            boolean show;
            switch (filter) {
                case FILTER_HOY: show = p.createdAt >= todayStart; break;
                case FILTER_AYER: show = p.createdAt >= yesterdayStart && p.createdAt < todayStart; break;
                case FILTER_SEMANA: show = p.createdAt >= weekStart; break;
                default: show = true;
            }
            if (show) filtered.add(p);
        }
        adapter.notifyDataSetChanged();
        gifAdapter.notifyDataSetChanged();
        fab.setCount(currentSelectedCount());
        if (modeGif) {
            counterText.setText(gifs.size() + " GIF guardados");
            progress.setMax(1);
            progress.setProgress(1);
            moreBtn.setVisibility(View.GONE);
            allBtn.setVisibility(View.GONE);
            gifRowLabel.setVisibility(View.VISIBLE);
            if (gifs.isEmpty()) {
                emptyText.setVisibility(View.VISIBLE);
                emptyText.setText("Todavía no hay GIF guardados.\n\n"
                        + "Pega arriba un enlace de Twitter/X, un .gif o un .mp4, "
                        + "o comparte el enlace a esta app desde X.");
            } else {
                emptyText.setVisibility(View.GONE);
            }
        } else {
            moreBtn.setVisibility(View.VISIBLE);
            allBtn.setVisibility(View.VISIBLE);
            gifRowLabel.setVisibility(View.GONE);
            int total = Math.max(store.getTotal(), pins.size());
            counterText.setText(pins.size() + "/~" + total
                    + (localPins.isEmpty() ? "" : " · " + localPins.size() + " locales"));
            progress.setMax(total);
            progress.setProgress(Math.min(pins.size(), total));
            if (filtered.isEmpty()) {
                emptyText.setVisibility(View.VISIBLE);
                emptyText.setText(loading ? "Cargando pines…"
                        : pins.isEmpty() && localPins.isEmpty()
                                ? "Todavía no hay pines cargados."
                        : "Nada de ese día en lo cargado. Carga más abajo.");
            } else {
                emptyText.setVisibility(View.GONE);
            }
            moreBtn.setEnabled(!loading);
            moreBtn.setAlpha(moreBtn.isEnabled() ? 1f : 0.45f);
            if (!loadingAll) {
                allBtn.setEnabled(!loading);
                allBtn.setText(store.isReachedEnd() ? "Completo" : "Todo");
                allBtn.setAlpha(allBtn.isEnabled() ? 1f : 0.45f);
            }
        }
        if (sheetOverlay.getVisibility() == View.VISIBLE) updateSheetInfo();
    }

    private long startOfDay(int offsetDays) {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        c.add(Calendar.DAY_OF_YEAR, offsetDays);
        return c.getTimeInMillis();
    }

    private String dateLabel(long createdAt) {
        if (createdAt <= 0) return "";
        if (createdAt >= startOfDay(0)) return "hoy";
        if (createdAt >= startOfDay(-1)) return "ayer";
        long days = (startOfDay(0) - createdAt) / 86400000L;
        if (days < 30) return "hace " + days + "d";
        return new SimpleDateFormat("d MMM yyyy", new Locale("es", "ES"))
                .format(new java.util.Date(createdAt));
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
    }

    // ---------- Carga de pines ----------

    private void fetchRss(final boolean initial) {
        if (loading) return;
        loading = true;
        updateAll();
        net.execute(new Runnable() {
            @Override public void run() {
                try {
                    List<Pin> rss = client.fetchRss();
                    final int added = PinStore.merge(pins, rss);
                    store.save(pins);
                    main.post(new Runnable() {
                        @Override public void run() {
                            loading = false;
                            updateAll();
                            if (initial && pins.isEmpty()) {
                                showError("Pinterest no ha devuelto pines del tablero.",
                                        new Runnable() {
                                            @Override public void run() { fetchRss(true); }
                                        });
                            } else if (added > 0 && !initial) {
                                toast(added + " pines nuevos");
                            }
                        }
                    });
                } catch (final Exception e) {
                    main.post(new Runnable() {
                        @Override public void run() {
                            loading = false;
                            updateAll();
                            if (initial) {
                                showError("No se han podido cargar los pines. Revisa tu conexión e inténtalo otra vez.",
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
        if (store.isReachedEnd() && pins.size() >= store.getTotal() * 0.8) {
            toast("Ya está todo el tablero cargado");
            return;
        }
        if (store.isReachedEnd()) {
            // Fin marcado pero con muchos pines sin cargar: fue un corte,
            // no el final real. Reintentar paginación fresca antes de
            // pedir login; solo si este intento se corta se ofrece conectar.
            store.setReachedEnd(false);
            store.setBookmark("");
        }
        loading = true;
        loadingAll = all;
        cancelAll = false;
        if (all) {
            allBtn.setText("Cancelar");
            allBtn.setEnabled(true);
            allBtn.setAlpha(1f);
        } else {
            moreBtn.setText("…");
        }
        updateAll();
        if (all) { // updateAll no toca el botón en modo cancelar; reponer
            allBtn.setText("Cancelar");
            allBtn.setEnabled(true);
            allBtn.setAlpha(1f);
        }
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
                            throw new IllegalStateException("sin board_id");
                        }
                    }
                    String bookmark = store.getBookmark();
                    int maxPages = all ? 60 : 12;
                    while (pages < maxPages && !cancelAll) {
                        PinterestClient.Page page = client.fetchPage(boardId, bookmark);
                        pages++;
                        int added = PinStore.merge(pins, page.pins);
                        addedTotal += added;
                        store.save(pins);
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
                    final int addedF = addedTotal;
                    final boolean cutF = cutShort;
                    final boolean cancelled = cancelAll;
                    main.post(new Runnable() {
                        @Override public void run() {
                            finishLoad();
                            if (cancelled) {
                                toast("Carga cancelada. Quedan " + pins.size() + " pines guardados.");
                            } else if (cutF && !isLoggedIn()) {
                                pendingAfterLogin = all ? 2 : 1;
                                offerLogin("Pinterest ha cortado la carga en " + pins.size()
                                        + " de ~" + store.getTotal() + " pines (fin de "
                                        + "paginación sin sesión). Conecta tu cuenta una "
                                        + "vez y sigo desde ahí.");
                            } else if (cutF) {
                                pendingAfterLogin = all ? 2 : 1;
                                offerLogin("Pinterest ha cortado la carga en "
                                        + pins.size() + " de ~" + store.getTotal()
                                        + " pines aun con sesión. Puede que haya "
                                        + "caducado o que te pida verificación. "
                                        + "Vuelve a entrar y sigo desde ahí; lo "
                                        + "ya cargado no se pierde.");
                            } else if (store.isReachedEnd()) {
                                toast("Tablero completo: " + pins.size() + " pines");
                            } else if (addedF > 0) {
                                toast("+" + addedF + " pines (" + pins.size() + " en total)");
                            } else {
                                toast("No han llegado pines nuevos");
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
                                    offerLogin("Pinterest ha rechazado la carga (error HTTP "
                                            + code + ") tras reintentar. Conecta tu cuenta "
                                            + "una vez y lo reintento.");
                                    return;
                                }
                                showError("No se han podido cargar más pines (error HTTP "
                                        + code + "). Revisa tu conexión e inténtalo otra vez.",
                                        new Runnable() {
                                            @Override public void run() { loadMore(all); }
                                        });
                                return;
                            }
                            String detail = e.getMessage();
                            showError("No se han podido cargar más pines"
                                    + (detail != null && !detail.isEmpty()
                                            ? " (" + detail + ")" : "")
                                    + ". Revisa tu conexión e inténtalo otra vez.",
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
                if (loadingAll && !cancelAll) {
                    allBtn.setText("Cancelar");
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
        moreBtn.setText("+50");
        updateAll();
    }

    private boolean isLoggedIn() {
        // Sesión real en www o es.pinterest.com (_auth con id, no solo
        // cookies anónimas); la detección vive en PinterestClient.
        return PinterestClient.isLoggedIn();
    }

    private void showError(String msg, final Runnable retry) {
        new AlertDialog.Builder(this)
                .setTitle("Algo ha fallado")
                .setMessage(msg)
                .setPositiveButton("Reintentar", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { retry.run(); }
                })
                .setNegativeButton("Cerrar", null)
                .show();
    }

    private void offerLogin(String msg) {
        showConnectScreen(msg);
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
        final Dialog dialog = new Dialog(this, android.R.style.Theme_Material_NoActionBar);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(COL_BG);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(22), dp(26), dp(22), dp(26));
        TextView title = new TextView(this);
        title.setText("Conectar Pinterest");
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
        body.setText("Entra con tu cuenta para cargar todos tus pines y elegir "
                + "tablero. La sesión queda solo en tu móvil; la app no ve tu "
                + "contraseña.");
        body.setTextColor(COL_MUTED);
        body.setTextSize(15);
        body.setLineSpacing(dp(3), 1f);
        body.setPadding(0, 0, 0, dp(20));
        layout.addView(body);
        Button login = new Button(this);
        login.setText("Iniciar sesión en Pinterest");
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
        publicBoard.setText("Usar un tablero público sin entrar");
        publicBoard.setTextColor(COL_TEXT);
        publicBoard.setTextSize(14);
        publicBoard.setAllCaps(false);
        publicBoard.setPadding(dp(16), dp(12), dp(16), dp(12));
        publicBoard.setBackground(rounded(COL_SURFACE2, 99, COL_BORDER, 1));
        publicBoard.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                dialog.dismiss();
                manualBoardDialog("Pega el enlace de un tablero público, "
                        + "o escribe usuario/tablero:");
            }
        });
        layout.addView(publicBoard, llp);
        TextView warn = new TextView(this);
        warn.setText("Si Pinterest te pide verificación o te corta, espera un "
                + "poco y vuelve a intentarlo.");
        warn.setTextColor(COL_MUTED);
        warn.setTextSize(13);
        warn.setLineSpacing(dp(3), 1f);
        warn.setPadding(0, dp(8), 0, dp(18));
        layout.addView(warn);
        Button close = smallButton("Ahora no", false);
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
        final Dialog dialog = new Dialog(this, android.R.style.Theme_Material_NoActionBar);
        dialog.setCanceledOnTouchOutside(false);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setBackgroundColor(COL_BG);
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(16), dp(10), dp(8), dp(10));
        TextView title = new TextView(this);
        title.setText("Iniciar sesión en Pinterest");
        title.setTextColor(COL_TEXT);
        title.setTextSize(16);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        bar.addView(title, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        // Solo una ✕ gris, sin botón ni fondo: cancela y vuelve atrás.
        final TextView closeX = new TextView(this);
        closeX.setText("✕");
        closeX.setTextColor(0xFF59636E);
        closeX.setTextSize(22);
        closeX.setGravity(Gravity.CENTER);
        closeX.setPadding(dp(12), dp(6), dp(12), dp(6));
        closeX.setContentDescription("Cancelar inicio de sesión");
        bar.addView(closeX);
        layout.addView(bar);

        final FrameLayout webWrap = new FrameLayout(this);
        final WebView web = new WebView(this);
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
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
        final Button retryBtn = new Button(this);
        retryBtn.setText("Reintentar");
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
        cancelBtn.setText("Cancelar");
        cancelBtn.setAllCaps(false);
        cancelBtn.setTextColor(COL_MUTED);
        cancelBtn.setBackground(rounded(COL_SURFACE2, 99, COL_BORDER, 1));
        cancelBtn.setPadding(dp(22), dp(12), dp(22), dp(12));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = dp(10);
        status.addView(cancelBtn, clp);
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

        final Runnable cancel = new Runnable() {
            @Override public void run() {
                if (finished[0]) return;
                finished[0] = true;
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
        dialog.setOnCancelListener(new DialogInterface.OnCancelListener() {
            @Override public void onCancel(DialogInterface d) {
                if (!finished[0]) {
                    finished[0] = true;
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
                statusTitle.setText("Verificando tu sesión…");
                statusBody.setText("Comprobando si Pinterest te ha dejado entrar.");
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
                        main.post(new Runnable() {
                            @Override public void run() {
                                if (finished[0]) return;
                                verifying[0] = false;
                                if (resultF == PinterestClient.SESSION_OK
                                        || resultF == PinterestClient.SESSION_CUT) {
                                    finished[0] = true;
                                    CookieManager.getInstance().flush();
                                    dialog.dismiss();
                                    // Popup dentro de la app para elegir
                                    // tablero de esta sesión.
                                    showBoards(true);
                                } else {
                                    spinner.setVisibility(View.GONE);
                                    retryBtn.setVisibility(View.VISIBLE);
                                    cancelBtn.setVisibility(View.VISIBLE);
                                    statusTitle.setText(
                                            "No se ha podido verificar la sesión");
                                    statusBody.setText("Pinterest no confirma que "
                                            + "hayas entrado. Puede pedirte "
                                            + "verificación, haber cortado por "
                                            + "anti-bot o que la sesión siga en "
                                            + "otro dispositivo. Reinténtalo o "
                                            + "cancela con la ✕.");
                                    status.setVisibility(View.VISIBLE);
                                }
                            }
                        });
                    }
                }).start();
            }
        };
        retryBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                status.setVisibility(View.GONE);
                visitedLogin[0] = false;
                leftLogin[0] = false;
                blankSince[0] = 0L;
                web.loadUrl(Config.PINTEREST_LOGIN_URL);
            }
        });

        // Vigilancia: cookies de sesión, salida del login, página en
        // blanco o salto a la app de Pinterest disparan la verificación.
        final Runnable poll = new Runnable() {
            @Override public void run() {
                if (finished[0]) return;
                String url = web.getUrl();
                boolean blank = url == null || url.isEmpty()
                        || "about:blank".equals(url);
                if (isLoggedIn()) {
                    verify.run();
                } else if (blank && visitedLogin[0]) {
                    if (blankSince[0] == 0L) {
                        blankSince[0] = System.currentTimeMillis();
                    } else if (System.currentTimeMillis() - blankSince[0] > 4000) {
                        verify.run();
                    }
                } else {
                    blankSince[0] = 0L;
                }
                if (!finished[0]) main.postDelayed(this, 700);
            }
        };

        web.setWebViewClient(new WebViewClient() {
            private boolean isAuthPage(String url) {
                if (url == null) return false;
                return url.contains("/login") || url.contains("/signup")
                        || url.contains("/password") || url.contains("/reset")
                        || url.contains("/oauth") || url.contains("/auth/")
                        || url.contains("accounts.google.");
            }
            private boolean handle(String url) {
                if (url == null) return false;
                if (!url.startsWith("http://") && !url.startsWith("https://")) {
                    // Salto a la app de Pinterest u otro esquema: la
                    // sesión puede haber quedado puesta; verificar.
                    verify.run();
                    return true;
                }
                return false;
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
                if (url != null && url.contains("pinterest.")) {
                    if (isAuthPage(url)) {
                        visitedLogin[0] = true;
                    } else if (visitedLogin[0]) {
                        leftLogin[0] = true;
                    }
                }
            }
            @Override
            public void onPageFinished(WebView view, String url) {
                if (finished[0]) return;
                if (isLoggedIn()) {
                    verify.run();
                } else if (leftLogin[0] && url != null
                        && url.contains("pinterest.") && !isAuthPage(url)) {
                    // Salió del login a una página de Pinterest (aunque
                    // se quede en blanco): verificar si entró.
                    verify.run();
                }
            }
        });
        dialog.setContentView(layout);
        dialog.show();
        web.loadUrl(Config.PINTEREST_LOGIN_URL);
        main.postDelayed(poll, 700);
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
        GradientDrawable drawerBg = new GradientDrawable();
        drawerBg.setColor(COL_BG);
        drawerBg.setCornerRadii(new float[]{0, 0, dp(28), dp(28), dp(28), dp(28), 0, 0});
        scroll.setBackground(drawerBg);
        drawerPanel = new LinearLayout(this);
        drawerPanel.setOrientation(LinearLayout.VERTICAL);
        drawerPanel.setPadding(dp(14), dp(16), dp(14), dp(16));
        scroll.addView(drawerPanel);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                dp(292), ViewGroup.LayoutParams.MATCH_PARENT);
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
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.HORIZONTAL);
        item.setGravity(Gravity.CENTER_VERTICAL);
        item.setPadding(dp(12), dp(13), dp(12), dp(13));
        item.setBackground(rounded(highlighted ? COL_BLUE_LIGHT : COL_SURFACE, 16,
                highlighted ? COL_BLUE : COL_BORDER, highlighted ? 2 : 1));
        TextView text = new TextView(this);
        text.setText(label);
        text.setTextColor(COL_TEXT);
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
        item.setOnClickListener(listener);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        item.setLayoutParams(lp);
        return item;
    }

    private void refreshDrawer() {
        if (drawerPanel == null) return;
        drawerPanel.removeAllViews();
        TextView title = new TextView(this);
        title.setText("Z_stickers");
        title.setTextColor(COL_TEXT);
        title.setTextSize(19);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(dp(4), dp(2), dp(4), dp(14));
        drawerPanel.addView(title);

        drawerPanel.addView(drawerItem("📌 " + store.getBoard().displayName(),
                "›", COL_MUTED, true, new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        closeDrawer();
                        showBoards();
                    }
                }));
        drawerPanel.addView(drawerItem("🔐 Pinterest",
                isLoggedIn() ? "✓" : null, COL_MINT_TEXT, false,
                new View.OnClickListener() {
                    @Override public void onClick(View v) { accountAction(); }
                }));
        drawerPanel.addView(drawerItem("📁 Añadir carpeta local", false,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        closeDrawer();
                        pickLocalFolder();
                    }
                }));
        for (final String treeUri : localFolderStore.folderUris()) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            TextView folder = new TextView(this);
            folder.setText("📁 " + localFolderStore.folderName(treeUri));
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
            remove.setText("Quitar");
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
        drawerPanel.addView(drawerItem("↻ Refrescar tablero", false,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        closeDrawer();
                        refreshBoard();
                    }
                }));
        drawerPanel.addView(drawerItem("❓ Ayuda", false,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        closeDrawer();
                        helpOverlay.setVisibility(View.VISIBLE);
                    }
                }));
    }

    private void accountAction() {
        closeDrawer();
        if (isLoggedIn()) {
            // Con sesión, un toque lleva a Tus tableros (ahí se cierra sesión).
            showBoards();
        } else {
            pendingAfterLogin = 3;
            showConnectScreen(null);
        }
    }

    private FrameLayout buildHelpOverlay() {
        FrameLayout overlay = new FrameLayout(this);
        overlay.setVisibility(View.GONE);
        View dim = new View(this);
        dim.setBackgroundColor(0x333D4A63);
        dim.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                helpOverlay.setVisibility(View.GONE);
            }
        });
        overlay.addView(dim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(COL_BG);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(18), dp(18), dp(18), dp(28));
        TextView title = new TextView(this);
        title.setText("❓ Ayuda");
        title.setTextColor(COL_TEXT);
        title.setTextSize(20);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(0, 0, 0, dp(12));
        content.addView(title);
        String[][] sections = {
                {"⋯ Globito de tres puntitos",
                        "Abre la barra lateral con las opciones de la app: tu "
                                + "tablero, Pinterest, carpeta local, refrescar y "
                                + "esta ayuda."},
                {"↻ Tirar hacia abajo",
                        "Estando arriba del todo en la rejilla, desliza hacia abajo "
                                + "para recargar los pines más recientes del tablero "
                                + "seleccionado. También reescanea tus carpetas locales."},
                {"📌 Tu tablero",
                        "La primera opción de la barra lateral muestra el tablero "
                                + "que se sincroniza ahora mismo. Al tocarla se abre "
                                + "«Tus tableros» para cambiarlo cuando quieras."},
                {"🔐 Pinterest",
                        "Con un ✓ verde si tu sesión está conectada. Sin sesión, "
                                + "tocarla abre «Conectar Pinterest»: un botón grande "
                                + "para iniciar sesión dentro de la app y, al entrar, "
                                + "la app verifica la sesión y te muestra un popup "
                                + "para elegir tablero. Tu contraseña no "
                                + "se guarda: solo quedan las cookies de sesión en tu "
                                + "móvil. También puedes usar un tablero público sin "
                                + "entrar, pegando su enlace. Con sesión, tocarla "
                                + "lleva a «Tus tableros», donde está cerrar sesión."},
                {"🗂 Tus tableros",
                        "Tus tableros como tarjetas con portada, buscador arriba "
                                + "y el que está en uso marcado con ✓. Toca otro y "
                                + "se sincroniza al momento, sin tocar ningún "
                                + "archivo. Cada tablero guarda su propia caché, así "
                                + "que al volver a uno anterior no pierdes lo ya "
                                + "cargado. Abajo puedes pegar el enlace de un "
                                + "tablero (también público, sin sesión) y cerrar "
                                + "sesión."},
                {"📁 Carpeta local",
                        "Elige una carpeta de tu dispositivo con el selector del "
                                + "sistema. Sus imágenes aparecen en la rejilla como "
                                + "stickers seleccionables (con distintivo «local») y "
                                + "sus GIF y vídeos cortos se importan al modo GIF. "
                                + "Solo se concede permiso a la carpeta que elijas; "
                                + "puedes quitarla cuando quieras desde la barra lateral."},
                {"↻ Refrescar tablero",
                        "Lo mismo que tirar hacia abajo, desde la barra lateral."},
                {"Filtros por día",
                        "Todo, Hoy, Ayer y 7 días, siempre en la misma línea, filtran por la fecha en "
                                + "que guardaste cada pin (o la fecha del archivo local)."},
                {"+50 y Todo",
                        "Cargan más pines del tablero, de 50 en 50 o el tablero "
                                + "entero, con contador de cargados sobre el total. "
                                + "Lo cargado se guarda en el móvil."},
                {"▶ Botón GIF",
                        "Alterna entre stickers y GIF. En modo GIF pegas enlaces de "
                                + "Twitter/X o directos .gif/.mp4, o compartes el enlace "
                                + "a esta app desde X, y se convierten aquí. WhatsApp "
                                + "separa animados y estáticos: los GIF van en su "
                                + "propia carpeta animada. Pulsación larga para borrar "
                                + "un GIF de la biblioteca."},
                {"✆ Botón WhatsApp ↗",
                        "Abre el panel para crear la carpeta con nombre (de 3 a 30 "
                                + "stickers) y añadirla a WhatsApp por la vía oficial. "
                                + "WhatsApp siempre te pedirá confirmar."},
                {"⚠ Pinterest, bots y sesiones",
                        "Sin iniciar sesión, Pinterest solo deja ver los primeros 25 "
                                + "pines de un tablero y corta la paginación: si la app "
                                + "se queda en 25, no es un fallo suyo.\n\n"
                                + "Pinterest tiene un sistema anti-bot que vigila si las "
                                + "peticiones parecen automatizadas (ritmo, cabeceras, "
                                + "huella del navegador). Si algo le huele raro responde "
                                + "con errores 403 o 429 y corta la carga, a veces solo "
                                + "un rato. La app reintenta con calma, pero no puede "
                                + "saltarse ese muro.\n\n"
                                + "Si tu sesión está abierta a la vez en otros "
                                + "dispositivos o navegadores, Pinterest puede pedir "
                                + "verificación, cerrar alguna de las sesiones o dar "
                                + "errores de acceso, y la app puede fallar al cargar "
                                + "hasta que vuelvas a iniciar sesión en ella. No es "
                                + "que se haya roto nada: es Pinterest protegiendo la "
                                + "cuenta.\n\n"
                                + "La API oficial de Pinterest (v5) no sirve para cuentas "
                                + "personales desde septiembre de 2026: devuelve error "
                                + "incluso para leer tus propios tableros. Por eso la "
                                + "app usa tu sesión dentro de la propia app.\n\n"
                                + "Usar tu propia sesión es tu decisión. Los términos de "
                                + "Pinterest prohíben el scraping automatizado, y aunque "
                                + "con uso ligero y solo lectura de tu propio tablero el "
                                + "riesgo es bajo, existe la posibilidad de un bloqueo "
                                + "temporal o incluso la desactivación de la cuenta.\n\n"
                                + "Consejos: no abuses de refrescar ni de «Todo» varias "
                                + "veces seguidas; si sale 403 o 429, espera un rato "
                                + "antes de reintentar. Si la sesión caduca o Pinterest "
                                + "corta, la app te lo dice y te lleva a «Conectar "
                                + "Pinterest» con un botón directo, sin perder lo ya "
                                + "cargado."},
                {"⚖ Legal y manifiesto",
                        "Z_stickers es una app de libre distribución y sin ánimo de "
                                + "lucro. Apoya el código libre y abierto —licencia MIT, "
                                + "código en GitHub para usar, estudiar, modificar y "
                                + "compartir— y el uso de la inteligencia artificial para "
                                + "democratizar la programación: que cualquier persona "
                                + "pueda crear sus propias herramientas sin ser "
                                + "programadora profesional.\n\n"
                                + "Esta app es y siempre será gratis, sin anuncios ni "
                                + "pagos. Las imágenes de los pines pertenecen a sus "
                                + "autores y son para uso personal, no comercial. Sin "
                                + "garantías: úsala bajo tu responsabilidad.\n\n"
                                + "— Z"},
        };
        for (String[] section : sections) {
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setBackground(rounded(COL_SURFACE, 16, COL_BORDER, 1));
            box.setPadding(dp(13), dp(11), dp(13), dp(11));
            TextView head = new TextView(this);
            head.setText(section[0]);
            head.setTextColor(COL_TEXT);
            head.setTextSize(14);
            head.setTypeface(Typeface.DEFAULT_BOLD);
            head.setPadding(0, 0, 0, dp(4));
            box.addView(head);
            TextView body = new TextView(this);
            body.setText(section[1]);
            body.setTextColor(COL_MUTED);
            body.setTextSize(13);
            body.setLineSpacing(dp(2), 1f);
            box.addView(body);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            blp.bottomMargin = dp(9);
            content.addView(box, blp);
        }
        Button close = smallButton("Cerrar", true);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                helpOverlay.setVisibility(View.GONE);
            }
        });
        content.addView(close);
        scroll.addView(content);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        lp.topMargin = dp(36);
        overlay.addView(scroll, lp);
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
                ? "↓ Suelta para actualizar ↻"
                : "↓ Tira para actualizar");
        refreshIndicator.setVisibility(View.VISIBLE);
    }

    private void resetPullVisual() {
        grid.animate().translationY(0f).setDuration(180).start();
        if (!refreshing) refreshIndicator.setVisibility(View.GONE);
    }

    /** Recarga desde el tablero seleccionado y reescanea carpetas locales. */
    private void refreshBoard() {
        if (refreshing || loading) return;
        if (modeGif) {
            scanLocalFolders(true);
            return;
        }
        refreshing = true;
        refreshIndicator.setText("↻ Actualizando desde "
                + store.getBoard().displayName() + "…");
        refreshIndicator.setVisibility(View.VISIBLE);
        final BoardRef board = store.getBoard();
        net.execute(new Runnable() {
            @Override public void run() {
                int added = 0;
                Exception failure = null;
                try {
                    added += PinStore.merge(pins, client.fetchRss());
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
                            PinterestClient.Page page = client.fetchPage(boardId, "");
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
                        if (failureF instanceof PinterestClient.HttpError) {
                            int code = ((PinterestClient.HttpError) failureF).code;
                            if (code == 401 || code == 403 || code == 429) {
                                pendingAfterLogin = 4;
                                offerLogin("Pinterest ha cortado el refresco "
                                        + "(error HTTP " + code + "). Puede que "
                                        + "la sesión haya caducado o que te pida "
                                        + "verificación. Vuelve a entrar y "
                                        + "refresco al momento; lo ya cargado "
                                        + "no se pierde.");
                            } else {
                                toast("Pinterest ha cortado el refresco (error HTTP "
                                        + code + "). Espera un rato e inténtalo "
                                        + "de nuevo.");
                            }
                        } else if (failureF != null && addedF == 0) {
                            toast("No se ha podido refrescar desde "
                                    + board.displayName() + ". Revisa tu conexión.");
                        } else if (addedF > 0) {
                            toast(addedF + " pines nuevos en " + board.displayName());
                        } else {
                            toast("Sin novedades en " + board.displayName());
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
        if (pending == 1 || pending == 2) {
            store.setBookmark("");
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
        final Dialog dialog = new Dialog(this, android.R.style.Theme_Material_NoActionBar);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setBackgroundColor(COL_BG);
        layout.setPadding(dp(16), dp(20), dp(16), dp(16));
        if (justLoggedIn) {
            TextView ok = new TextView(this);
            ok.setText("✓ Sesión iniciada");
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
        title.setText(justLoggedIn ? "Elige tu tablero" : "Tus tableros");
        title.setTextColor(COL_TEXT);
        title.setTextSize(21);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(dp(2), 0, 0, dp(12));
        titleRow.addView(title, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView closeX = new TextView(this);
        closeX.setText("✕");
        closeX.setTextColor(0xFF59636E);
        closeX.setTextSize(22);
        closeX.setGravity(Gravity.CENTER);
        closeX.setPadding(dp(12), dp(6), dp(12), dp(6));
        closeX.setContentDescription("Cerrar");
        titleRow.addView(closeX);
        layout.addView(titleRow);

        final EditText search = new EditText(this);
        search.setHint("⌕ Buscar tablero…");
        search.setSingleLine(true);
        search.setTextColor(COL_TEXT);
        search.setHintTextColor(COL_MUTED);
        search.setPadding(dp(14), dp(10), dp(14), dp(10));
        search.setBackground(rounded(COL_SURFACE2, 99, COL_BORDER, 1));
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
                    loadingText.setText("Cargando tus tableros…");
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
                            ? "Pinterest no ha devuelto ningún tablero. "
                                    + "Pega el enlace del tuyo abajo."
                            : "Ningún tablero coincide con esa búsqueda.");
                    empty.setTextColor(COL_MUTED);
                    empty.setTextSize(14);
                    empty.setLineSpacing(dp(3), 1f);
                    empty.setPadding(dp(6), dp(18), dp(6), dp(18));
                    list.addView(empty);
                    if (loadError[0] != null) {
                        Button retryBoards = new Button(MainActivity.this);
                        retryBoards.setText("Reintentar");
                        retryBoards.setAllCaps(false);
                        retryBoards.setTextColor(COL_BLUE_TEXT);
                        retryBoards.setTypeface(Typeface.DEFAULT_BOLD);
                        retryBoards.setBackground(rounded(COL_BLUE, 99, 0, 0));
                        retryBoards.setPadding(dp(22), dp(12), dp(22), dp(12));
                        retryBoards.setOnClickListener(new View.OnClickListener() {
                            @Override public void onClick(View v) {
                                dialog.dismiss();
                                showBoards(justLoggedIn);
                            }
                        });
                        list.addView(retryBoards);
                    }
                    return;
                }
                for (final BoardRef board : shown) {
                    boolean current = board.sameBoard(store.getBoard());
                    LinearLayout row = new LinearLayout(MainActivity.this);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setPadding(dp(10), dp(9), dp(10), dp(9));
                    row.setBackground(rounded(COL_SURFACE, 12,
                            current ? COL_BLUE : COL_BORDER, current ? 2 : 1));
                    ImageView thumb = new ImageView(MainActivity.this);
                    thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    thumb.setBackgroundColor(COL_BG);
                    row.addView(thumb, new LinearLayout.LayoutParams(dp(46), dp(46)));
                    if (!board.thumbUrl.isEmpty()) {
                        imageLoader.load(board.thumbUrl, thumb);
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
                            ? board.pinCount + " pines"
                            : board.username + "/" + board.slug;
                    if (current) countText += " · en uso";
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
                        tick.setText("✓");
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
        paste.setText("Pegar enlace de un tablero");
        paste.setTextColor(COL_TEXT);
        paste.setTextSize(14);
        paste.setAllCaps(false);
        paste.setPadding(dp(16), dp(12), dp(16), dp(12));
        paste.setBackground(rounded(COL_SURFACE2, 99, COL_BORDER, 1));
        paste.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                dialog.dismiss();
                manualBoardDialog("Pega el enlace de un tablero, "
                        + "o escribe usuario/tablero:");
            }
        });
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = dp(12);
        blp.bottomMargin = dp(9);
        layout.addView(paste, blp);

        Button logout = new Button(this);
        logout.setText("Cerrar sesión");
        logout.setTextColor(COL_MUTED);
        logout.setTextSize(14);
        logout.setAllCaps(false);
        logout.setPadding(dp(16), dp(12), dp(16), dp(12));
        logout.setBackground(rounded(COL_SURFACE2, 99, COL_BORDER, 1));
        logout.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                PinterestClient.logout();
                dialog.dismiss();
                toast("Sesión de Pinterest cerrada");
                refreshDrawer();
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
                    final List<BoardRef> boards =
                            client.fetchBoards(store.getBoard().username);
                    main.post(new Runnable() {
                        @Override public void run() {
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
                            if (justLoggedIn) {
                                // Sesión verificada pero la lista falla:
                                // error dentro del popup, con reintentar
                                // y pegar enlace abajo. No se cierra.
                                loaded[0] = true;
                                loadError[0] = "Sesión iniciada, pero no se ha "
                                        + "podido cargar la lista de tableros "
                                        + "(Pinterest puede estar cortando por "
                                        + "anti-bot). Reintenta o pega el "
                                        + "enlace de tu tablero abajo.";
                                render.run();
                                return;
                            }
                            dialog.dismiss();
                            boolean authCut = e instanceof PinterestClient.HttpError
                                    && (((PinterestClient.HttpError) e).code == 401
                                    || ((PinterestClient.HttpError) e).code == 403
                                    || ((PinterestClient.HttpError) e).code == 429);
                            if (authCut || !isLoggedIn()) {
                                pendingAfterLogin = 3;
                                showConnectScreen("Pinterest ha cortado el acceso "
                                        + "a tus tableros. Puede que la sesión haya "
                                        + "caducado o que te haya pedido "
                                        + "verificación. Vuelve a entrar y te los "
                                        + "muestro; lo ya cargado no se pierde.");
                            } else {
                                showBoardsError();
                            }
                        }
                    });
                }
            }
        });
    }

    /** Error al listar tableros: mensaje llano, reintentar o pegar enlace. */
    private void showBoardsError() {
        new AlertDialog.Builder(this)
                .setTitle("Tus tableros")
                .setMessage("No se ha podido cargar la lista de tableros. "
                        + "Revisa tu conexión, o pega el enlace del tablero "
                        + "que quieras usar.")
                .setPositiveButton("Reintentar", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        showBoards();
                    }
                })
                .setNeutralButton("Pegar enlace", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        manualBoardDialog("Pega el enlace de un tablero, "
                                + "o escribe usuario/tablero:");
                    }
                })
                .setNegativeButton("Cerrar", null)
                .show();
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
        input.setHint("https://www.pinterest.com/usuario/tablero/");
        input.setSingleLine(true);
        box.addView(input);
        new AlertDialog.Builder(this)
                .setTitle("Pegar enlace de un tablero")
                .setView(box)
                .setPositiveButton("Usar este tablero",
                        new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int w) {
                                BoardRef board = BoardRef.parsePasted(
                                        input.getText().toString());
                                if (board == null) {
                                    toast("No he entendido ese enlace. Prueba "
                                            + "con la URL completa del tablero.");
                                    return;
                                }
                                switchBoard(board);
                            }
                        })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void switchBoard(BoardRef board) {
        if (board.sameBoard(store.getBoard())) {
            toast("Tablero: " + board.displayName());
            return;
        }
        store.setBoard(board);
        client.setBoard(board);
        pins.clear();
        pins.addAll(store.load());
        selected.clear();
        filter = FILTER_TODO;
        nameStickers = board.slug + " de " + Config.PUBLISHER;
        if (!modeGif) nameInput.setText(nameStickers);
        updateAll();
        toast("Tablero: " + board.displayName());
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
            toast("Este dispositivo no tiene selector de carpetas.");
        }
    }

    private void confirmRemoveFolder(final String treeUri) {
        new AlertDialog.Builder(this)
                .setTitle("Quitar carpeta")
                .setMessage("«" + localFolderStore.folderName(treeUri)
                        + "» dejará de aparecer en la rejilla. Los GIF ya "
                        + "importados y las carpetas de WhatsApp no se tocan.")
                .setPositiveButton("Quitar", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        localFolderStore.removeFolder(treeUri);
                        refreshDrawer();
                        scanLocalFolders(false);
                    }
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    /**
     * Reescanea las carpetas locales: imágenes a la rejilla y GIF/vídeos
     * nuevos a la biblioteca GIF (deduplicados por URI+nombre+tamaño).
     */
    private void scanLocalFolders(final boolean announce) {
        net.execute(new Runnable() {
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
                            if (key.startsWith("local:") && !alive.contains(key)) {
                                it.remove();
                            }
                        }
                        gifs.clear();
                        gifs.addAll(gifLibrary.list());
                        updateAll();
                        if (announce) {
                            String msg = localPins.size() + " imágenes locales";
                            if (importedF > 0) msg += " · " + importedF + " GIF importados";
                            if (failedF > 0) msg += " · " + failedF + " sin convertir";
                            toast(msg);
                        }
                    }
                });
            }
        });
    }

    private byte[] readUriBytes(String uriString) throws Exception {
        InputStream in = getContentResolver().openInputStream(Uri.parse(uriString));
        if (in == null) throw new java.io.IOException("sin acceso al archivo");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[32768];
        int n;
        while ((n = in.read(buf)) > 0) {
            out.write(buf, 0, n);
            if (out.size() > 40 * 1024 * 1024) {
                in.close();
                throw new java.io.IOException("archivo demasiado grande");
            }
        }
        in.close();
        return out.toByteArray();
    }

    // ---------- Crear carpeta y WhatsApp ----------

    private void createPack() {
        final String name = nameInput.getText().toString().trim();
        if (name.isEmpty()) {
            toast("Ponle un nombre a la carpeta");
            return;
        }
        if (currentSelectedCount() < 3 || currentSelectedCount() > 30) {
            toast(modeGif ? "Elige entre 3 y 30 GIF" : "Elige entre 3 y 30 stickers");
            return;
        }
        if (modeGif) {
            createAnimatedPack(name);
            return;
        }
        final List<Pin> chosen = new ArrayList<>();
        List<Pin> allPins = new ArrayList<>(pins);
        allPins.addAll(localPins);
        for (String key : selected) {
            for (Pin p : allPins) {
                if (p.key().equals(key)) { chosen.add(p); break; }
            }
        }
        createBtn.setEnabled(false);
        createBtn.setText("Creando carpeta…");
        net.execute(new Runnable() {
            @Override public void run() {
                final List<Bitmap> bitmaps = new ArrayList<>();
                for (Pin p : chosen) {
                    Bitmap bmp = null;
                    if (p.isLocal()) {
                        bmp = ImageLoader.decodeUri(MainActivity.this, p.localUri, 1024);
                        if (bmp != null) bitmaps.add(bmp);
                        continue;
                    }
                    String[] urls = {
                            PinterestClient.resizePinimg(p.fullUrl, "originals"),
                            p.fullUrl,
                            PinterestClient.resizePinimg(p.fullUrl, "736x"),
                            p.thumbUrl,
                    };
                    for (String u : urls) {
                        if (u == null || u.isEmpty()) continue;
                        bmp = ImageLoader.downloadBitmap(u);
                        if (bmp != null) break;
                    }
                    if (bmp != null) bitmaps.add(bmp);
                }
                main.post(new Runnable() {
                    @Override public void run() {
                        createBtn.setEnabled(true);
                        createBtn.setText("Crear y añadir a WhatsApp");
                        if (bitmaps.size() < 3) {
                            showError("No se han podido descargar suficientes imágenes. Revisa tu conexión e inténtalo otra vez.",
                                    new Runnable() {
                                        @Override public void run() { createPack(); }
                                    });
                            return;
                        }
                        try {
                            PackStore.Pack pack = packStore.createPack(name, bitmaps);
                            closeSheet();
                            selected.clear();
                            updateAll();
                            addToWhatsApp(pack);
                        } catch (Exception e) {
                            showError("No se ha podido crear la carpeta en el móvil.",
                                    new Runnable() {
                                        @Override public void run() { createPack(); }
                                    });
                        }
                    }
                });
            }
        });
    }

    private void createAnimatedPack(final String name) {
        final List<GifIndex.Item> chosen = new ArrayList<>();
        for (String id : selectedGifs) {
            for (GifIndex.Item item : gifs) {
                if (item.id.equals(id)) { chosen.add(item); break; }
            }
        }
        createBtn.setEnabled(false);
        createBtn.setText("Creando carpeta…");
        net.execute(new Runnable() {
            @Override public void run() {
                try {
                    List<java.io.File> files = new ArrayList<>();
                    for (GifIndex.Item item : chosen) files.add(gifLibrary.webpFile(item));
                    Bitmap tray = BitmapFactory.decodeFile(
                            gifLibrary.posterFile(chosen.get(0)).getAbsolutePath());
                    if (tray == null) {
                        tray = BitmapFactory.decodeFile(files.get(0).getAbsolutePath());
                    }
                    final PackStore.Pack pack =
                            packStore.createAnimatedPack(name, files, tray);
                    main.post(new Runnable() {
                        @Override public void run() {
                            createBtn.setEnabled(true);
                            createBtn.setText("Crear y añadir a WhatsApp");
                            closeSheet();
                            selectedGifs.clear();
                            updateAll();
                            addToWhatsApp(pack);
                        }
                    });
                } catch (Exception e) {
                    main.post(new Runnable() {
                        @Override public void run() {
                            createBtn.setEnabled(true);
                            createBtn.setText("Crear y añadir a WhatsApp");
                            showError("No se ha podido crear la carpeta animada en el móvil.",
                                    new Runnable() {
                                        @Override public void run() { createPack(); }
                                    });
                        }
                    });
                }
            }
        });
    }

    private void addToWhatsApp(PackStore.Pack pack) {
        String pkg = null;
        for (String candidate : new String[]{"com.whatsapp", "com.whatsapp.w4b"}) {
            try {
                getPackageManager().getPackageInfo(candidate, 0);
                pkg = candidate;
                break;
            } catch (PackageManager.NameNotFoundException ignored) { }
        }
        if (pkg == null) {
            toast("WhatsApp no está instalado. La carpeta «" + pack.name + "» queda guardada en la app.");
            return;
        }
        Intent intent = new Intent("com.whatsapp.intent.action.ENABLE_STICKER_PACK");
        intent.setPackage(pkg);
        intent.putExtra("sticker_pack_id", pack.id);
        intent.putExtra("sticker_pack_authority", StickerContentProvider.AUTHORITY);
        intent.putExtra("sticker_pack_name", pack.name);
        try {
            startActivityForResult(intent, REQ_WHATSAPP);
        } catch (ActivityNotFoundException e) {
            toast("WhatsApp no ha aceptado abrir la carpeta «" + pack.name + "». Queda guardada en la app.");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_FOLDER) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                localFolderStore.addFolder(data.getData());
                toast("Carpeta añadida, escaneando…");
                scanLocalFolders(true);
            }
            return;
        }
        if (requestCode != REQ_WHATSAPP) return;
        if (resultCode == RESULT_OK) {
            toast("Carpeta añadida a WhatsApp");
        } else {
            String error = data != null ? data.getStringExtra("validation_error") : null;
            if (error != null && !error.isEmpty()) {
                toast("WhatsApp ha rechazado la carpeta: " + error);
            } else {
                toast("La carpeta no se ha añadido a WhatsApp");
            }
        }
    }

    // ---------- Rejilla ----------

    private class PinAdapter extends BaseAdapter {
        @Override public int getCount() { return filtered.size(); }
        @Override public Object getItem(int pos) { return filtered.get(pos); }
        @Override public long getItemId(int pos) { return pos; }

        @Override
        public View getView(int pos, View convertView, ViewGroup parent) {
            Cell cell;
            if (convertView instanceof Cell) {
                cell = (Cell) convertView;
            } else {
                cell = new Cell(MainActivity.this);
            }
            final Pin pin = filtered.get(pos);
            boolean isSel = selected.contains(pin.key());
            cell.bind(pin, isSel);
            cell.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (selected.contains(pin.key())) {
                        selected.remove(pin.key());
                    } else if (selected.size() >= 30) {
                        toast("Máximo 30 stickers por carpeta");
                        return;
                    } else {
                        selected.add(pin.key());
                    }
                    updateAll();
                }
            });
            return cell;
        }
    }

    private class GifAdapter extends BaseAdapter {
        @Override public int getCount() { return gifs.size(); }
        @Override public Object getItem(int pos) { return gifs.get(pos); }
        @Override public long getItemId(int pos) { return pos; }

        @Override
        public View getView(int pos, View convertView, ViewGroup parent) {
            Cell cell;
            if (convertView instanceof Cell) {
                cell = (Cell) convertView;
            } else {
                cell = new Cell(MainActivity.this);
            }
            final GifIndex.Item item = gifs.get(pos);
            cell.bindGif(item, selectedGifs.contains(item.id));
            cell.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (selectedGifs.contains(item.id)) {
                        selectedGifs.remove(item.id);
                    } else if (selectedGifs.size() >= 30) {
                        toast("Máximo 30 GIF por carpeta");
                        return;
                    } else {
                        selectedGifs.add(item.id);
                    }
                    updateAll();
                }
            });
            cell.setOnLongClickListener(new View.OnLongClickListener() {
                @Override public boolean onLongClick(View v) {
                    new AlertDialog.Builder(MainActivity.this)
                            .setTitle("Borrar GIF")
                            .setMessage("¿Borrar este GIF de la biblioteca? "
                                    + "Las carpetas ya creadas en WhatsApp no se tocan.")
                            .setPositiveButton("Borrar", new DialogInterface.OnClickListener() {
                                @Override public void onClick(DialogInterface d, int w) {
                                    gifLibrary.delete(item);
                                    gifDrawableCache.remove(item.id);
                                    selectedGifs.remove(item.id);
                                    gifs.clear();
                                    gifs.addAll(gifLibrary.list());
                                    updateAll();
                                }
                            })
                            .setNegativeButton("Cancelar", null)
                            .show();
                    return true;
                }
            });
            return cell;
        }
    }

    private class Cell extends FrameLayout {
        final ImageView image;
        final View border;
        final TextView tick;
        final TextView date;
        final TextView play;

        Cell(Context ctx) {
            super(ctx);
            image = new ImageView(ctx);
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            image.setBackgroundColor(COL_SURFACE);
            image.setClipToOutline(true);
            image.setOutlineProvider(new ViewOutlineProvider() {
                @Override public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(18));
                }
            });
            addView(image, new LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            border = new View(ctx);
            addView(border, new LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            tick = new TextView(ctx);
            tick.setText("✓");
            tick.setTextColor(COL_PEACH_TEXT);
            tick.setTextSize(13);
            tick.setTypeface(Typeface.DEFAULT_BOLD);
            tick.setGravity(Gravity.CENTER);
            tick.setBackground(rounded(COL_PEACH, 99, Color.WHITE, 2));
            LayoutParams tlp = new LayoutParams(dp(24), dp(24));
            tlp.gravity = Gravity.TOP | Gravity.END;
            tlp.topMargin = dp(6);
            tlp.rightMargin = dp(6);
            addView(tick, tlp);

            date = new TextView(ctx);
            date.setTextColor(COL_TEXT);
            date.setTextSize(10);
            date.setTypeface(Typeface.DEFAULT_BOLD);
            date.setPadding(dp(6), dp(2), dp(6), dp(2));
            date.setBackground(rounded(0xE6FFFFFF, 99, 0, 0));
            LayoutParams dlp = new LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dlp.gravity = Gravity.BOTTOM | Gravity.START;
            dlp.leftMargin = dp(5);
            dlp.bottomMargin = dp(5);
            addView(date, dlp);

            play = new TextView(ctx);
            play.setText("▶ GIF");
            play.setTextColor(COL_PEACH_TEXT);
            play.setTextSize(10);
            play.setTypeface(Typeface.DEFAULT_BOLD);
            play.setPadding(dp(7), dp(2), dp(7), dp(2));
            play.setBackground(rounded(COL_PEACH, 99, 0, 0));
            play.setVisibility(View.GONE);
            LayoutParams plp2 = new LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            plp2.gravity = Gravity.TOP | Gravity.START;
            plp2.leftMargin = dp(5);
            plp2.topMargin = dp(5);
            addView(play, plp2);
        }

        private void stopAnimation() {
            Drawable d = image.getDrawable();
            if (d instanceof AnimatedImageDrawable) {
                ((AnimatedImageDrawable) d).stop();
            }
        }

        void bind(Pin pin, boolean isSel) {
            stopAnimation();
            setOnLongClickListener(null);
            if (pin.isLocal()) {
                play.setText("local");
                play.setVisibility(View.VISIBLE);
                imageLoader.loadUri(MainActivity.this, pin.localUri, image);
            } else {
                play.setText("▶ GIF");
                play.setVisibility(View.GONE);
                imageLoader.load(pin.thumbUrl, image);
            }
            border.setBackground(rounded(Color.TRANSPARENT, 18,
                    isSel ? COL_PEACH_BORDER : COL_BORDER, isSel ? 3 : 1));
            tick.setVisibility(isSel ? View.VISIBLE : View.INVISIBLE);
            String label = dateLabel(pin.createdAt);
            date.setText(label);
            date.setVisibility(label.isEmpty() ? View.GONE : View.VISIBLE);
        }

        void bindGif(GifIndex.Item item, boolean isSel) {
            stopAnimation();
            image.setTag(null); // que una miniatura de pin tardía no pise el GIF
            play.setText("▶ GIF");
            play.setVisibility(View.VISIBLE);
            border.setBackground(rounded(Color.TRANSPARENT, 18,
                    isSel ? COL_PEACH_BORDER : COL_BORDER, isSel ? 3 : 1));
            tick.setVisibility(isSel ? View.VISIBLE : View.INVISIBLE);
            date.setText(item.durationLabel());
            date.setVisibility(View.VISIBLE);
            boolean shown = false;
            if (Build.VERSION.SDK_INT >= 28) {
                try {
                    Drawable drawable = gifDrawableCache.get(item.id);
                    if (drawable == null) {
                        ImageDecoder.Source source = ImageDecoder.createSource(
                                gifLibrary.webpFile(item));
                        drawable = ImageDecoder.decodeDrawable(source);
                        if (gifDrawableCache.size() > 60) gifDrawableCache.clear();
                        gifDrawableCache.put(item.id, drawable);
                    }
                    image.setImageDrawable(drawable);
                    if (drawable instanceof AnimatedImageDrawable) {
                        ((AnimatedImageDrawable) drawable).start();
                    }
                    shown = true;
                } catch (Exception ignored) { }
            }
            if (!shown) {
                Bitmap poster = BitmapFactory.decodeFile(
                        gifLibrary.posterFile(item).getAbsolutePath());
                image.setImageBitmap(poster);
            }
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            super.onMeasure(widthSpec, widthSpec); // celda cuadrada
        }
    }

    /** Botón WhatsApp menta pastel con flecha de exportación ↗. */
    private class FabView extends View {
        private int count = 0;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        FabView(Context ctx) { super(ctx); }

        void setCount(int c) {
            count = c;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float cx = getWidth() / 2f - dp(2);
            float cy = getHeight() / 2f + dp(2);
            float r = dp(24);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(COL_MINT_STRONG);
            canvas.drawCircle(cx, cy, r, paint);

            // Bocadillo en verde menta oscuro pastel
            paint.setColor(COL_MINT_TEXT);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(2.2f));
            RectF bubble = new RectF(cx - dp(13), cy - dp(13), cx + dp(13), cy + dp(13));
            Path tail = new Path();
            tail.moveTo(cx - dp(9), cy + dp(9));
            tail.lineTo(cx - dp(12), cy + dp(16));
            tail.lineTo(cx - dp(3), cy + dp(12));
            canvas.drawPath(tail, paint);
            canvas.drawArc(bubble, 55, 300, false, paint);

            // Teléfono (trazado Material, escalado)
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
            float scale = dp(0.92f);
            m.postScale(scale, scale);
            m.postTranslate(cx - 12f * scale, cy - 12f * scale);
            phone.transform(m);
            paint.setStyle(Paint.Style.FILL);
            canvas.drawPath(phone, paint);

            // Insignia blanca con flecha de exportación ↗
            float bx = getWidth() - dp(11);
            float by = dp(11);
            paint.setColor(Color.WHITE);
            canvas.drawCircle(bx, by, dp(10), paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(1));
            paint.setColor(COL_MINT);
            canvas.drawCircle(bx, by, dp(10), paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(COL_MINT_TEXT);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(dp(13));
            paint.setTypeface(Typeface.DEFAULT_BOLD);
            Paint.FontMetrics fm = paint.getFontMetrics();
            canvas.drawText("↗", bx, by - (fm.ascent + fm.descent) / 2f, paint);
        }
    }

}
