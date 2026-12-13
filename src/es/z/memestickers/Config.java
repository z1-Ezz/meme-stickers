package es.z.memestickers;

/**
 * Personalización de la app en un solo sitio.
 *
 * Para apuntar la app a otro tablero o cambiar la firma de los paquetes
 * basta con tocar las constantes de esta clase: el resto del código las
 * lee de aquí y las URLs se derivan solas. La identidad pública es
 * siempre «Z».
 */
public final class Config {

    /** Usuario de Pinterest dueño del tablero (sin la arroba). */
    public static final String PINTEREST_USERNAME = "zz0ne";

    /** Slug del tablero en la URL de Pinterest (el tramo tras el usuario). */
    public static final String BOARD_SLUG = "meme_";

    /** Autor que WhatsApp muestra en cada carpeta/paquete de stickers. */
    public static final String PUBLISHER = "Z";

    /** Nombre propuesto por defecto al crear una carpeta nueva. */
    public static final String DEFAULT_PACK_NAME = BOARD_SLUG + " de " + PUBLISHER;

    /** Nombre propuesto por defecto al crear una carpeta animada (GIF). */
    public static final String DEFAULT_GIF_PACK_NAME =
            BOARD_SLUG + " GIF de " + PUBLISHER;

    /** Base web de Pinterest, con barra final. */
    public static final String PINTEREST_BASE_URL = "https://www.pinterest.com/";

    /** Ruta del perfil del usuario, p. ej. para detectar el inicio de sesión. */
    public static final String PROFILE_PATH = "/" + PINTEREST_USERNAME + "/";

    /** Ruta del tablero dentro de Pinterest, p. ej. «/usuario/tablero/». */
    public static final String BOARD_PATH = PROFILE_PATH + BOARD_SLUG + "/";

    /** URL pública completa de la página del tablero. */
    public static final String BOARD_PAGE = PINTEREST_BASE_URL + PINTEREST_USERNAME
            + "/" + BOARD_SLUG + "/";

    /** URL del RSS público del tablero (los pines más recientes). */
    public static final String RSS_URL = PINTEREST_BASE_URL + PINTEREST_USERNAME
            + "/" + BOARD_SLUG + ".rss";

    /** URL de inicio de sesión de Pinterest para el WebView de conexión. */
    public static final String PINTEREST_LOGIN_URL = PINTEREST_BASE_URL + "login/";

    private Config() {
        // Solo constantes; no se instancia.
    }
}
