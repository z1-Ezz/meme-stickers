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
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputFilter;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.webkit.CookieManager;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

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
 * Pantalla única, diseño aprobado v4: sin cabecera, chips de filtro,
 * rejilla de 3 sin nombres, fila compacta de carga abajo y globo
 * flotante de WhatsApp que abre el panel de crear carpeta.
 */
public class MainActivity extends Activity {
    private static final int COL_BG = 0xFF141114;
    private static final int COL_SURFACE = 0xFF211B21;
    private static final int COL_BORDER = 0xFF3A323A;
    private static final int COL_TEXT = 0xFFF2EDEE;
    private static final int COL_MUTED = 0xFFB8AEB6;
    private static final int COL_RED = 0xFFA63D3D;
    private static final int COL_GREEN = 0xFF25D366;
    private static final int COL_GREEN_DARK = 0xFF25A35A;

    private static final int FILTER_TODO = 0, FILTER_HOY = 1, FILTER_AYER = 2, FILTER_SEMANA = 3;
    private static final int REQ_WHATSAPP = 200;

    private PinStore store;
    private PinterestClient client;
    private ImageLoader imageLoader;
    private PackStore packStore;
    private final ExecutorService net = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    private final List<Pin> pins = new ArrayList<>();
    private final List<Pin> filtered = new ArrayList<>();
    private final Set<String> selected = new LinkedHashSet<>();
    private int filter = FILTER_TODO;

    private GridView grid;
    private PinAdapter adapter;
    private TextView counterText;
    private TextView emptyText;
    private ProgressBar progress;
    private Button moreBtn;
    private Button allBtn;
    private final List<Button> chipBtns = new ArrayList<>();
    private FabView fab;
    private FrameLayout sheetOverlay;
    private LinearLayout sheet;
    private TextView sheetInfo;
    private EditText nameInput;
    private Button createBtn;

    private volatile boolean loading = false;
    private volatile boolean loadingAll = false;
    private volatile boolean cancelAll = false;
    private int pendingAfterLogin = 0; // 1 = +50, 2 = todo

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        store = new PinStore(this);
        client = new PinterestClient();
        imageLoader = new ImageLoader(this);
        packStore = new PackStore(this);
        pins.addAll(store.load());
        setContentView(buildUi());
        updateAll();
        if (pins.isEmpty()) {
            fetchRss(true);
        } else {
            fetchRss(false); // refresco silencioso de los recientes
        }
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

        // Chips de filtro (sin cabecera)
        LinearLayout chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setPadding(dp(14), dp(14), dp(14), dp(2));
        String[] labels = {"Todo", "Hoy", "Ayer", "Últimos 7 días"};
        for (int i = 0; i < labels.length; i++) {
            final int f = i;
            Button chip = new Button(this);
            chip.setText(labels[i]);
            chip.setAllCaps(false);
            chip.setTextSize(13);
            chip.setMinHeight(0);
            chip.setMinimumHeight(0);
            chip.setPadding(dp(12), dp(5), dp(12), dp(5));
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    filter = f;
                    updateAll();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = dp(7);
            chips.addView(chip, lp);
            chipBtns.add(chip);
        }
        column.addView(chips);

        // Rejilla de 3
        FrameLayout gridWrap = new FrameLayout(this);
        grid = new GridView(this);
        grid.setNumColumns(3);
        grid.setHorizontalSpacing(dp(8));
        grid.setVerticalSpacing(dp(8));
        grid.setPadding(dp(14), dp(11), dp(14), dp(14));
        grid.setClipToPadding(false);
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        adapter = new PinAdapter();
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
        column.addView(gridWrap, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // Fila compacta de carga
        LinearLayout loadRow = new LinearLayout(this);
        loadRow.setOrientation(LinearLayout.HORIZONTAL);
        loadRow.setGravity(Gravity.CENTER_VERTICAL);
        loadRow.setBackgroundColor(COL_SURFACE);
        loadRow.setPadding(dp(12), dp(5), dp(12), dp(5));
        counterText = new TextView(this);
        counterText.setTextColor(COL_MUTED);
        counterText.setTextSize(11);
        loadRow.addView(counterText);
        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(914);
        try { progress.setProgressTintList(android.content.res.ColorStateList.valueOf(COL_RED)); }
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
        column.addView(loadRow);

        // Globo flotante de WhatsApp
        fab = new FabView(this);
        fab.setContentDescription("Crear carpeta para WhatsApp");
        FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(dp(68), dp(68));
        flp.gravity = Gravity.BOTTOM | Gravity.END;
        flp.rightMargin = dp(10);
        flp.bottomMargin = dp(52);
        fab.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openSheet(); }
        });
        root.addView(fab, flp);

        // Panel inferior (oculto por defecto)
        sheetOverlay = new FrameLayout(this);
        sheetOverlay.setVisibility(View.GONE);
        View dim = new View(this);
        dim.setBackgroundColor(0x73000000);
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
        b.setTextColor(solid ? Color.WHITE : COL_TEXT);
        b.setBackground(rounded(solid ? COL_RED : Color.TRANSPARENT, 99, COL_RED, solid ? 0 : 1));
        return b;
    }

    private LinearLayout buildSheet() {
        LinearLayout s = new LinearLayout(this);
        s.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF1D191D);
        bg.setCornerRadii(new float[]{dp(22), dp(22), dp(22), dp(22), 0, 0, 0, 0});
        s.setBackground(bg);
        s.setPadding(dp(16), dp(14), dp(16), dp(18));

        FrameLayout head = new FrameLayout(this);
        TextView title = new TextView(this);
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
        nameInput.setBackground(rounded(COL_SURFACE, 12, COL_BORDER, 1));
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
        createBtn.setTextColor(Color.WHITE);
        createBtn.setPadding(dp(12), dp(13), dp(12), dp(13));
        createBtn.setBackground(rounded(COL_GREEN_DARK, 99, 0, 0));
        createBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { createPack(); }
        });
        s.addView(createBtn);

        TextView note = new TextView(this);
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

    private void updateSheetInfo() {
        int n = selected.size();
        if (n < 3) {
            sheetInfo.setText("Llevas " + n + " seleccionados; te faltan " + (3 - n)
                    + " para crear la carpeta.");
        } else {
            sheetInfo.setText("Con tus " + n + " stickers seleccionados.");
        }
        createBtn.setEnabled(n >= 3);
        createBtn.setAlpha(n >= 3 ? 1f : 0.45f);
    }

    @Override
    public void onBackPressed() {
        if (sheetOverlay.getVisibility() == View.VISIBLE) closeSheet();
        else super.onBackPressed();
    }

    // ---------- Estado / refresco ----------

    private void updateAll() {
        for (int i = 0; i < chipBtns.size(); i++) {
            Button chip = chipBtns.get(i);
            boolean on = i == filter;
            chip.setTextColor(on ? Color.WHITE : COL_TEXT);
            chip.setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            chip.setBackground(rounded(on ? COL_RED : COL_SURFACE, 99, on ? COL_RED : COL_BORDER, 1));
        }
        filtered.clear();
        long todayStart = startOfDay(0);
        long yesterdayStart = startOfDay(-1);
        long weekStart = startOfDay(-6);
        for (Pin p : pins) {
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
        int total = Math.max(store.getTotal(), pins.size());
        counterText.setText(pins.size() + "/~" + total);
        progress.setMax(total);
        progress.setProgress(Math.min(pins.size(), total));
        fab.setCount(selected.size());
        if (filtered.isEmpty()) {
            emptyText.setVisibility(View.VISIBLE);
            emptyText.setText(loading ? "Cargando pines…"
                    : pins.isEmpty() ? "Todavía no hay pines cargados."
                    : "Nada de ese día en lo cargado. Carga más abajo.");
        } else {
            emptyText.setVisibility(View.GONE);
        }
        moreBtn.setEnabled(!loading && !store.isReachedEnd());
        moreBtn.setAlpha(moreBtn.isEnabled() ? 1f : 0.45f);
        if (!loadingAll) {
            allBtn.setEnabled(!loading && !store.isReachedEnd());
            allBtn.setText(store.isReachedEnd() ? "Completo" : "Todo");
            allBtn.setAlpha(allBtn.isEnabled() ? 1f : 0.45f);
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
        if (store.isReachedEnd()) {
            if (pins.size() < store.getTotal() * 0.8 && !isLoggedIn()) {
                pendingAfterLogin = all ? 2 : 1;
                offerLogin("Pinterest solo ha dejado cargar " + pins.size()
                        + " pines sin sesión. Conecta tu cuenta una vez y sigo cargando el tablero.");
            } else {
                toast("Ya está todo el tablero cargado");
            }
            return;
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
                        if (!all && addedTotal > 0) break;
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
                                        + " pines, probablemente por falta de sesión. "
                                        + "Conecta tu cuenta una vez y sigo desde ahí.");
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
                                if (code == 401 || code == 403) {
                                    pendingAfterLogin = all ? 2 : 1;
                                    offerLogin("Pinterest ha rechazado la carga (error " + code
                                            + "). Conecta tu cuenta una vez y lo reintento.");
                                    return;
                                }
                            }
                            showError("No se han podido cargar más pines. Revisa tu conexión e inténtalo otra vez.",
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
        try {
            String cookies = CookieManager.getInstance().getCookie(Config.PINTEREST_BASE_URL);
            return cookies != null && cookies.contains("_auth=1");
        } catch (Exception e) {
            return false;
        }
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
        new AlertDialog.Builder(this)
                .setTitle("Conectar Pinterest")
                .setMessage(msg + "\n\nTu contraseña no se guarda: solo quedan las cookies de sesión en tu móvil.")
                .setPositiveButton("Conectar", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { openLogin(); }
                })
                .setNegativeButton("Ahora no", null)
                .show();
    }

    private void openLogin() {
        final Dialog dialog = new Dialog(this, android.R.style.Theme_Material_NoActionBar);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setBackgroundColor(COL_BG);
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(14), dp(10), dp(10), dp(10));
        TextView title = new TextView(this);
        title.setText("Conectar Pinterest");
        title.setTextColor(COL_TEXT);
        title.setTextSize(16);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        bar.addView(title, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button done = smallButton("Ya he entrado", true);
        bar.addView(done);
        layout.addView(bar);

        final WebView web = new WebView(this);
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(web, true);
        final boolean[] finished = {false};
        final Runnable finish = new Runnable() {
            @Override public void run() {
                if (finished[0]) return;
                finished[0] = true;
                CookieManager.getInstance().flush();
                dialog.dismiss();
                int pending = pendingAfterLogin;
                pendingAfterLogin = 0;
                if (pending != 0) {
                    // Reintentar la carga pedida desde el principio de la
                    // paginación; lo ya cargado se deduplica.
                    store.setBookmark("");
                    store.setReachedEnd(false);
                    loadMore(pending == 2);
                }
            }
        };
        done.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish.run(); }
        });
        web.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                if (url != null && url.contains("pinterest.")
                        && !url.contains("/login")
                        && (isLoggedIn() || url.contains(Config.PROFILE_PATH))) {
                    finish.run();
                }
            }
        });
        layout.addView(web, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        dialog.setContentView(layout);
        dialog.show();
        web.loadUrl(Config.PINTEREST_LOGIN_URL);
    }

    // ---------- Crear carpeta y WhatsApp ----------

    private void createPack() {
        final String name = nameInput.getText().toString().trim();
        if (name.isEmpty()) {
            toast("Ponle un nombre a la carpeta");
            return;
        }
        if (selected.size() < 3 || selected.size() > 30) {
            toast("Elige entre 3 y 30 stickers");
            return;
        }
        final List<Pin> chosen = new ArrayList<>();
        for (String key : selected) {
            for (Pin p : pins) {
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

    private class Cell extends FrameLayout {
        final ImageView image;
        final View border;
        final TextView tick;
        final TextView date;

        Cell(Context ctx) {
            super(ctx);
            image = new ImageView(ctx);
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            image.setBackgroundColor(COL_SURFACE);
            image.setClipToOutline(true);
            image.setOutlineProvider(new ViewOutlineProvider() {
                @Override public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(14));
                }
            });
            addView(image, new LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            border = new View(ctx);
            addView(border, new LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            tick = new TextView(ctx);
            tick.setText("✓");
            tick.setTextColor(Color.WHITE);
            tick.setTextSize(13);
            tick.setTypeface(Typeface.DEFAULT_BOLD);
            tick.setGravity(Gravity.CENTER);
            tick.setBackground(rounded(COL_RED, 99, Color.WHITE, 1));
            LayoutParams tlp = new LayoutParams(dp(24), dp(24));
            tlp.gravity = Gravity.TOP | Gravity.END;
            tlp.topMargin = dp(6);
            tlp.rightMargin = dp(6);
            addView(tick, tlp);

            date = new TextView(ctx);
            date.setTextColor(Color.WHITE);
            date.setTextSize(10);
            date.setTypeface(Typeface.DEFAULT_BOLD);
            date.setPadding(dp(6), dp(2), dp(6), dp(2));
            date.setBackground(rounded(0x8C000000, 99, 0, 0));
            LayoutParams dlp = new LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dlp.gravity = Gravity.BOTTOM | Gravity.START;
            dlp.leftMargin = dp(5);
            dlp.bottomMargin = dp(5);
            addView(date, dlp);
        }

        void bind(Pin pin, boolean isSel) {
            imageLoader.load(pin.thumbUrl, image);
            border.setBackground(rounded(Color.TRANSPARENT, 14,
                    isSel ? COL_RED : COL_BORDER, isSel ? 2 : 1));
            tick.setVisibility(isSel ? View.VISIBLE : View.INVISIBLE);
            String label = dateLabel(pin.createdAt);
            date.setText(label);
            date.setVisibility(label.isEmpty() ? View.GONE : View.VISIBLE);
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            super.onMeasure(widthSpec, widthSpec); // celda cuadrada
        }
    }

    /** Globo verde flotante con logo tipo WhatsApp y badge de seleccionados. */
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
            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f + dp(2);
            float r = dp(30);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x59000000);
            canvas.drawCircle(cx, cy + dp(3), r, paint);
            paint.setColor(COL_GREEN);
            canvas.drawCircle(cx, cy, r, paint);

            // Bocadillo blanco
            paint.setColor(Color.WHITE);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(2.4f));
            RectF bubble = new RectF(cx - dp(15), cy - dp(15), cx + dp(15), cy + dp(15));
            Path tail = new Path();
            tail.moveTo(cx - dp(10), cy + dp(11));
            tail.lineTo(cx - dp(14), cy + dp(19));
            tail.lineTo(cx - dp(4), cy + dp(14));
            canvas.drawPath(tail, paint);
            canvas.drawArc(bubble, 55, 300, false, paint);

            // Teléfono blanco (trazado Material, escalado)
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
            float scale = dp(1.05f);
            m.postScale(scale, scale);
            m.postTranslate(cx - 12f * scale, cy - 12f * scale);
            phone.transform(m);
            paint.setStyle(Paint.Style.FILL);
            canvas.drawPath(phone, paint);

            if (count > 0) {
                float bx = getWidth() - dp(13);
                float by = dp(13);
                paint.setColor(COL_RED);
                canvas.drawCircle(bx, by, dp(11), paint);
                paint.setColor(Color.WHITE);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(2));
                canvas.drawCircle(bx, by, dp(11), paint);
                paint.setStyle(Paint.Style.FILL);
                paint.setTextAlign(Paint.Align.CENTER);
                paint.setTextSize(dp(12));
                paint.setTypeface(Typeface.DEFAULT_BOLD);
                Paint.FontMetrics fm = paint.getFontMetrics();
                canvas.drawText(String.valueOf(count), bx,
                        by - (fm.ascent + fm.descent) / 2f, paint);
            }
        }
    }
}
