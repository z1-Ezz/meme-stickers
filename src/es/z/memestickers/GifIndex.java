package es.z.memestickers;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Índice JSON de la biblioteca GIF (files/gifs/index.json), en Java puro
 * para poder probarlo en host. Cada GIF guardado es un WebP animado ya
 * convertido a sticker (512×512) más su póster PNG.
 */
public final class GifIndex {

    public static final class Item {
        public String id = "";
        public String sourceUrl = "";
        public long durationMs = 0;
        public long createdAt = 0;
        public long sizeBytes = 0;

        public String webpFile() { return id + ".webp"; }
        public String posterFile() { return id + ".png"; }

        /** Duración corta tipo 0:03 para la etiqueta de la rejilla. */
        public String durationLabel() {
            long totalSeconds = Math.max(1, Math.round(durationMs / 1000.0));
            return (totalSeconds / 60) + ":"
                    + String.format(java.util.Locale.US, "%02d", totalSeconds % 60);
        }
    }

    private GifIndex() { }

    public static String encode(List<Item> items) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < items.size(); i++) {
            Item it = items.get(i);
            if (i > 0) sb.append(',');
            sb.append("{\"id\":\"").append(escape(it.id))
                    .append("\",\"sourceUrl\":\"").append(escape(it.sourceUrl))
                    .append("\",\"durationMs\":").append(it.durationMs)
                    .append(",\"createdAt\":").append(it.createdAt)
                    .append(",\"sizeBytes\":").append(it.sizeBytes)
                    .append('}');
        }
        return sb.append(']').toString();
    }

    public static List<Item> decode(String json) {
        List<Item> out = new ArrayList<>();
        if (json == null) return out;
        Matcher objects = Pattern.compile("\\{[^{}]*\\}").matcher(json);
        while (objects.find()) {
            String obj = objects.group();
            Item it = new Item();
            it.id = stringField(obj, "id");
            it.sourceUrl = stringField(obj, "sourceUrl");
            it.durationMs = longField(obj, "durationMs");
            it.createdAt = longField(obj, "createdAt");
            it.sizeBytes = longField(obj, "sizeBytes");
            if (!it.id.isEmpty()) out.add(it);
        }
        dedupe(out);
        return out;
    }

    /** Cero GIF duplicados: mismo id o mismo origen normalizado. */
    public static int dedupe(List<Item> items) {
        if (items == null || items.size() < 2) return 0;
        java.util.Set<String> seen = new java.util.HashSet<>();
        java.util.Iterator<Item> it = items.iterator();
        int removed = 0;
        while (it.hasNext()) {
            Item item = it.next();
            java.util.List<String> keys = ExportedIds.gifKeys(item);
            boolean dup = false;
            for (String k : keys) if (seen.contains(k)) { dup = true; break; }
            if (dup) { it.remove(); removed++; }
            else seen.addAll(keys);
        }
        return removed;
    }

    private static String stringField(String obj, String name) {
        Matcher m = Pattern.compile(
                "\"" + name + "\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").matcher(obj);
        return m.find() ? unescape(m.group(1)) : "";
    }

    private static long longField(String obj, String name) {
        Matcher m = Pattern.compile(
                "\"" + name + "\"\\s*:\\s*(-?\\d+)").matcher(obj);
        if (!m.find()) return 0;
        try {
            return Long.parseLong(m.group(1));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static String escape(String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static String unescape(String s) {
        return s.replace("\\\"", "\"").replace("\\\\", "\\");
    }
}
