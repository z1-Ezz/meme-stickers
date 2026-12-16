package es.z.memestickers;

/**
 * Constantes de Zticky en un solo sitio.
 *
 * No hay tablero por defecto ni cuenta precargada: la primera vez la
 * app pide pegar el enlace de un tablero o iniciar sesión en Pinterest
 * para elegir uno, y lo elegido queda guardado en el móvil. La única
 * referencia a un tablero concreto es «Sigue mi tablero de
 * stickers» de la barra lateral, que solo se carga si el usuario lo toca.
 * La identidad pública es siempre «Z».
 */
public final class Config {

    /** Nombre visible de la app. */
    public static final String APP_NAME = "Zticky";

    /** Autor que WhatsApp muestra en cada carpeta/paquete de stickers. */
    public static final String PUBLISHER = "Z";

    /** Nombre propuesto al crear una carpeta (se ajusta al tablero en uso). */
    public static final String DEFAULT_PACK_NAME = "Stickers de " + PUBLISHER;

    /** Nombre propuesto al crear una carpeta animada (GIF). */
    public static final String DEFAULT_GIF_PACK_NAME = "GIF de " + PUBLISHER;

    /** Base web de Pinterest, con barra final. */
    public static final String PINTEREST_BASE_URL = "https://www.pinterest.com/";

    /** URL de inicio de sesión de Pinterest para el WebView de conexión. */
    public static final String PINTEREST_LOGIN_URL = PINTEREST_BASE_URL + "login/";

    /** Login alternativo si www devuelve página en blanco en el WebView. */
    public static final String PINTEREST_LOGIN_URL_ES =
            "https://es.pinterest.com/login/";

    // --- Tablero de Z en la barra lateral (no es un tablero por defecto) ---

    /** Usuario del tablero de stickers de Z. */
    public static final String Z_BOARD_USERNAME = "zz0ne";

    /** Slug del tablero de stickers de Z. */
    public static final String Z_BOARD_SLUG = "meme_";

    /** Enlace público del tablero de Z, para seguirlo en Pinterest. */
    public static final String Z_BOARD_URL =
            PINTEREST_BASE_URL + Z_BOARD_USERNAME + "/" + Z_BOARD_SLUG + "/";

    /** Repositorio público (código abierto no comercial, firmado Z). */
    public static final String GITHUB_URL =
            "https://github.com/z1-Ezz/meme-stickers";

    /** Documento legal completo (licencia no comercial) en GitHub. */
    public static final String LEGAL_URL = GITHUB_URL + "/blob/main/LICENSE";

    /** Donación voluntaria a Z en Ko-fi (no desbloquea nada). */
    public static final String KOFI_URL = "https://ko-fi.com/zz0ne";

    /** Descargas públicas de la app en GitHub Releases. */
    public static final String GITHUB_RELEASES_URL = GITHUB_URL + "/releases";

    /** Versión instalada (debe coincidir con versionName del manifest). */
    public static final String VERSION_NAME = "2.0.0";

    /**
     * Nombre de la versión 2.0, estilo nombres dulces de Android pero
     * con un sticker del tablero meme_ de Z: «veido», visto/confirmado.
     * Regla desde v1.9.0: cada versión nueva lleva nombre de un
     * sticker de ese tablero, una sola palabra sin símbolos.
     */
    public static final String VERSION_CODENAME = "Veido";

    /** «2.0.0 · Veido» para Ajustes, novedades y ayuda. */
    public static String versionLabel() {
        return VERSION_NAME + " · " + VERSION_CODENAME;
    }

    /**
     * Última release pública en GitHub (API sin cuenta). La app la
     * comprueba de vez en cuando para avisar si hay actualización;
     * no usa Google Play y nada se instala solo.
     */
    public static final String GITHUB_LATEST_RELEASE_API =
            "https://api.github.com/repos/z1-Ezz/meme-stickers/releases/latest";

    /** Texto para compartir Zticky: breve, gratis y no comercial, sin datos personales. */
    public static String shareText() {
        return I18n.t("Zticky: convierte un tablero de Pinterest en carpetas de ")
                + I18n.t("stickers de WhatsApp. Gratis y sin ánimo de lucro, creado por Z.\n")
                + I18n.t("Descárgala aquí: ") + GITHUB_RELEASES_URL + I18n.t("\n")
                + I18n.t("Código: ") + GITHUB_URL;
    }

    private Config() {
        // Solo constantes; no se instancia.
    }
}
