package es.z.memestickers;

import java.util.List;

/** Lógica pura de «Tus tableros»: usuario a usar y clasificación de errores. */
public final class BoardListLogic {
    public static final String KIND_SESSION = "sesion";
    public static final String KIND_RATE = "limite";
    public static final String KIND_NETWORK = "red";
    public static final String KIND_PARSE = "parseo";
    public static final String KIND_HTTP = "http";

    private BoardListLogic() { }

    private static String clean(String s) {
        return s == null ? I18n.t("") : s.trim();
    }

    /**
     * Usuario para listar tableros: el guardado de la cuenta manda; si no,
     * el descubierto en la sesión; si tampoco, el del tablero elegido
     * (actualización desde el tablero precargado: account_username puede
     * no haberse guardado nunca, pero el tablero en uso sí tiene dueño).
     */
    public static String resolveUsername(String account, String discovered,
                                         String boardUsername) {
        if (!clean(account).isEmpty()) return clean(account);
        if (!clean(discovered).isEmpty()) return clean(discovered);
        return clean(boardUsername);
    }

    /** De dónde salió el usuario usado, para el diagnóstico. */
    public static String usernameSource(String account, String discovered,
                                        String boardUsername) {
        if (!clean(account).isEmpty()) return I18n.t("guardado");
        if (!clean(discovered).isEmpty()) return I18n.t("descubierto");
        if (!clean(boardUsername).isEmpty()) return I18n.t("tablero-en-uso");
        return I18n.t("ninguno");
    }

    /**
     * Clasifica el fallo final de la lista. sessionHttp/rateHttp: códigos
     * vistos durante los intentos (0 si ninguno); sawNetwork: alguna
     * petición sin respuesta; sawEmptyParse: alguna respuesta 200 sin
     * tableros reconocibles.
     */
    public static String classify(int sessionHttp, int rateHttp,
                                  boolean sawNetwork, boolean sawEmptyParse,
                                  int otherHttp) {
        if (sessionHttp == 401 || sessionHttp == 403) return KIND_SESSION;
        if (rateHttp == 429) return KIND_RATE;
        if (sawEmptyParse) return KIND_PARSE;
        if (otherHttp > 0) return KIND_HTTP;
        if (sawNetwork) return KIND_NETWORK;
        return KIND_PARSE;
    }

    /** Mensaje llano según el tipo de fallo. */
    public static String userMessage(String kind) {
        if (KIND_SESSION.equals(kind)) {
            return I18n.t("Tu sesión de Pinterest ha caducado. Vuelve a iniciar ")
                    + I18n.t("sesión con tu correo y te muestro tus tableros; ")
                    + I18n.t("lo ya cargado no se pierde.");
        }
        if (KIND_RATE.equals(kind)) {
            return I18n.t("Pinterest está limitando las peticiones ahora mismo. ")
                    + I18n.t("Espera un minuto y reintenta, o pega el enlace ")
                    + I18n.t("del tablero que quieras usar.");
        }
        if (KIND_NETWORK.equals(kind)) {
            return I18n.t("No se ha podido cargar la lista de tableros. ")
                    + I18n.t("Revisa tu conexión, o pega el enlace del tablero ")
                    + I18n.t("que quieras usar.");
        }
        if (KIND_PARSE.equals(kind)) {
            return I18n.t("Pinterest ha respondido, pero no he reconocido tus ")
                    + I18n.t("tableros en su respuesta. Reintenta o pega el ")
                    + I18n.t("enlace del tablero que quieras usar.");
        }
        return I18n.t("Pinterest ha rechazado la lista de tableros. Reintenta ")
                + I18n.t("o pega el enlace del tablero que quieras usar.");
    }

    /** Diagnóstico copiable sin cookies ni datos sensibles. */
    public static String diagnostic(String kind, int httpCode, String source,
                                    boolean usernameDiscovered,
                                    List<String> attempts) {
        StringBuilder sb = new StringBuilder();
        sb.append(I18n.t("Zticky · Tus tableros\n"));
        sb.append(I18n.t("tipo: ")).append(kind == null ? I18n.t("?") : kind).append('\n');
        sb.append(I18n.t("http: ")).append(httpCode > 0 ? httpCode : I18n.t("sin respuesta"))
                .append('\n');
        sb.append(I18n.t("usuario: ")).append(source == null ? I18n.t("ninguno") : source)
                .append(I18n.t(" (descubierto en sesión: "))
                .append(usernameDiscovered ? I18n.t("sí") : I18n.t("no")).append(I18n.t(")\n"));
        sb.append(I18n.t("intentos:"));
        if (attempts == null || attempts.isEmpty()) {
            sb.append(I18n.t(" ninguno"));
        } else {
            for (String a : attempts) sb.append(I18n.t("\n- ")).append(a);
        }
        return sb.toString();
    }
}
