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
        return s == null ? "" : s.trim();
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
        if (!clean(account).isEmpty()) return "guardado";
        if (!clean(discovered).isEmpty()) return "descubierto";
        if (!clean(boardUsername).isEmpty()) return "tablero-en-uso";
        return "ninguno";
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
            return "Tu sesión de Pinterest ha caducado. Vuelve a iniciar "
                    + "sesión con tu correo y te muestro tus tableros; "
                    + "lo ya cargado no se pierde.";
        }
        if (KIND_RATE.equals(kind)) {
            return "Pinterest está limitando las peticiones ahora mismo. "
                    + "Espera un minuto y reintenta, o pega el enlace "
                    + "del tablero que quieras usar.";
        }
        if (KIND_NETWORK.equals(kind)) {
            return "No se ha podido cargar la lista de tableros. "
                    + "Revisa tu conexión, o pega el enlace del tablero "
                    + "que quieras usar.";
        }
        if (KIND_PARSE.equals(kind)) {
            return "Pinterest ha respondido, pero no he reconocido tus "
                    + "tableros en su respuesta. Reintenta o pega el "
                    + "enlace del tablero que quieras usar.";
        }
        return "Pinterest ha rechazado la lista de tableros. Reintenta "
                + "o pega el enlace del tablero que quieras usar.";
    }

    /** Diagnóstico copiable sin cookies ni datos sensibles. */
    public static String diagnostic(String kind, int httpCode, String source,
                                    boolean usernameDiscovered,
                                    List<String> attempts) {
        StringBuilder sb = new StringBuilder();
        sb.append("Zticky · Tus tableros\n");
        sb.append("tipo: ").append(kind == null ? "?" : kind).append('\n');
        sb.append("http: ").append(httpCode > 0 ? httpCode : "sin respuesta")
                .append('\n');
        sb.append("usuario: ").append(source == null ? "ninguno" : source)
                .append(" (descubierto en sesión: ")
                .append(usernameDiscovered ? "sí" : "no").append(")\n");
        sb.append("intentos:");
        if (attempts == null || attempts.isEmpty()) {
            sb.append(" ninguno");
        } else {
            for (String a : attempts) sb.append("\n- ").append(a);
        }
        return sb.toString();
    }
}
