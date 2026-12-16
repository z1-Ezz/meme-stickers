package es.z.memestickers;

import org.json.JSONObject;

/** Un pin del tablero: id, miniatura, imagen grande y fecha de guardado. */
public class Pin {
    public String id = I18n.t("");
    public String thumbUrl = I18n.t("");
    public String fullUrl = I18n.t("");
    public long createdAt = 0L; // epoch ms, 0 = desconocida
    /** URI SAF si es una imagen de carpeta local; vacío si es un pin. */
    public String localUri = I18n.t("");

    private transient String cachedKey;
    private transient String cachedKeySource;

    public boolean isLocal() {
        return localUri != null && !localUri.isEmpty();
    }

    /** Clave principal estable (ver PinIdentity): imagen normalizada,
     *  URI local o id real. Misma imagen = misma clave, venga de
     *  donde venga y con el tamaño de pinimg que venga. */
    public String key() {
        // Cacheada: pintar/filtrar miles de pines no renormaliza URLs.
        String src = id + "\0" + fullUrl + "\0" + thumbUrl + "\0" + localUri;
        if (cachedKey == null || !src.equals(cachedKeySource)) {
            cachedKeySource = src;
            cachedKey = PinIdentity.primaryKey(this);
        }
        return cachedKey;
    }

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put(I18n.t("id"), id);
            o.put(I18n.t("thumb"), thumbUrl);
            o.put(I18n.t("full"), fullUrl);
            o.put(I18n.t("created"), createdAt);
            o.put(I18n.t("local"), localUri);
        } catch (Exception ignored) { }
        return o;
    }

    public static Pin fromJson(JSONObject o) {
        Pin p = new Pin();
        p.id = o.optString(I18n.t("id"), I18n.t(""));
        p.thumbUrl = o.optString(I18n.t("thumb"), I18n.t(""));
        p.fullUrl = o.optString(I18n.t("full"), I18n.t(""));
        p.createdAt = o.optLong(I18n.t("created"), 0L);
        p.localUri = o.optString(I18n.t("local"), I18n.t(""));
        return p;
    }
}
