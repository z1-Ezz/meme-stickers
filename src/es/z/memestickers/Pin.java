package es.z.memestickers;

import org.json.JSONObject;

/** Un pin del tablero: id, miniatura, imagen grande y fecha de guardado. */
public class Pin {
    public String id = "";
    public String thumbUrl = "";
    public String fullUrl = "";
    public long createdAt = 0L; // epoch ms, 0 = desconocida
    /** URI SAF si es una imagen de carpeta local; vacío si es un pin. */
    public String localUri = "";

    public boolean isLocal() {
        return localUri != null && !localUri.isEmpty();
    }

    /** Clave principal estable (ver PinIdentity): imagen normalizada,
     *  URI local o id real. Misma imagen = misma clave, venga de
     *  donde venga y con el tamaño de pinimg que venga. */
    public String key() {
        return PinIdentity.primaryKey(this);
    }

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("id", id);
            o.put("thumb", thumbUrl);
            o.put("full", fullUrl);
            o.put("created", createdAt);
            o.put("local", localUri);
        } catch (Exception ignored) { }
        return o;
    }

    public static Pin fromJson(JSONObject o) {
        Pin p = new Pin();
        p.id = o.optString("id", "");
        p.thumbUrl = o.optString("thumb", "");
        p.fullUrl = o.optString("full", "");
        p.createdAt = o.optLong("created", 0L);
        p.localUri = o.optString("local", "");
        return p;
    }
}
