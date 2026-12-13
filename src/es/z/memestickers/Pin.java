package es.z.memestickers;

import org.json.JSONObject;

/** Un pin del tablero: id, miniatura, imagen grande y fecha de guardado. */
public class Pin {
    public String id = "";
    public String thumbUrl = "";
    public String fullUrl = "";
    public long createdAt = 0L; // epoch ms, 0 = desconocida

    public String key() {
        return id != null && !id.isEmpty() ? id : fullUrl;
    }

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("id", id);
            o.put("thumb", thumbUrl);
            o.put("full", fullUrl);
            o.put("created", createdAt);
        } catch (Exception ignored) { }
        return o;
    }

    public static Pin fromJson(JSONObject o) {
        Pin p = new Pin();
        p.id = o.optString("id", "");
        p.thumbUrl = o.optString("thumb", "");
        p.fullUrl = o.optString("full", "");
        p.createdAt = o.optLong("created", 0L);
        return p;
    }
}
