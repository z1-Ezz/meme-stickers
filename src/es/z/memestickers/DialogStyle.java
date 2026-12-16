package es.z.memestickers;

/** Medidas comunes de las ventanas redondas estilo Android moderno. */
public final class DialogStyle {
    public static final int RADIUS_DP = 32;
    public static final int BUTTON_RADIUS_DP = 99;
    public static final int INPUT_RADIUS_DP = 24;
    public static final int HORIZONTAL_MARGIN_DP = 16;
    public static final int VERTICAL_MARGIN_DP = 24;
    public static final int MAX_WIDTH_DP = 560;
    public static final int BUTTON_MIN_HEIGHT_DP = 52;
    public static final float DIM_AMOUNT = 0.45f;

    private DialogStyle() { }

    /** Ancho útil en dp: margen lateral y tope en pantallas grandes. */
    public static int widthDp(int screenWidthDp) {
        int available = Math.max(0, screenWidthDp - HORIZONTAL_MARGIN_DP * 2);
        return Math.min(available, MAX_WIDTH_DP);
    }
}
