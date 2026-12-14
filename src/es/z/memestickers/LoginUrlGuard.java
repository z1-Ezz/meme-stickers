package es.z.memestickers;

import java.util.Locale;

/**
 * Clasificación pura de URLs del login de Pinterest.
 *
 * Google bloquea el inicio de sesión OAuth dentro de WebViews
 * embebidos (error «disallowed_useragent»): la app intercepta esa
 * navegación antes de cargarla y explica entrar con correo y
 * contraseña de Pinterest, en vez de dejar que la ventana emergente
 * rompa el flujo (en v1.2.2 reutilizar el WebView principal como
 * ventana hija cerraba la app al tocar «Continuar con Google»).
 */
public final class LoginUrlGuard {

    private LoginUrlGuard() { }

    /** ¿Es una URL de inicio de sesión / OAuth de Google? */
    public static boolean isGoogleSignIn(String url) {
        if (url == null) return false;
        String u = url.trim().toLowerCase(Locale.ROOT);
        if (u.isEmpty()) return false;
        String host = hostOf(u);
        if (host.startsWith(I18n.t("accounts.google."))
                || host.equals(I18n.t("accounts.youtube.com"))
                || host.equals(I18n.t("oauth2.googleapis.com"))) {
            return true;
        }
        // Rutas OAuth servidas desde dominios google.* genéricos.
        if ((host.startsWith(I18n.t("www.google.")) || host.startsWith(I18n.t("google.")))
                && (u.contains(I18n.t("/accounts/")) || u.contains(I18n.t("/o/oauth2"))
                        || u.contains(I18n.t("servicelogin")))) {
            return true;
        }
        return false;
    }

    public static boolean isHttp(String url) {
        if (url == null) return false;
        String u = url.trim().toLowerCase(Locale.ROOT);
        return u.startsWith(I18n.t("http://")) || u.startsWith(I18n.t("https://"));
    }

    /** Host en minúsculas sin puerto, o "" si no se puede sacar. */
    static String hostOf(String lowerUrl) {
        int scheme = lowerUrl.indexOf(I18n.t("://"));
        if (scheme < 0) return I18n.t("");
        String rest = lowerUrl.substring(scheme + 3);
        int end = rest.length();
        for (int i = 0; i < rest.length(); i++) {
            char c = rest.charAt(i);
            if (c == '/' || c == '?' || c == '#' || c == ':') {
                end = i;
                break;
            }
        }
        String host = rest.substring(0, end);
        int at = host.lastIndexOf('@');
        if (at >= 0) host = host.substring(at + 1);
        return host;
    }
}
