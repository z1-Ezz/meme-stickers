import es.z.memestickers.BoardListParser;
import es.z.memestickers.BoardRef;
import es.z.memestickers.LocalFiles;
import es.z.memestickers.Pin;
import es.z.memestickers.PinMerge;

import java.util.ArrayList;
import java.util.List;

/** Tests JVM de la lógica pura de la v1.2.0 (sin compilar la APK). */
public class PureTests {
    private static int checks = 0;

    private static void check(boolean cond, String label) {
        checks++;
        if (!cond) throw new AssertionError("FALLO: " + label);
    }

    private static Pin pin(String id, long created) {
        Pin p = new Pin();
        p.id = id;
        p.fullUrl = "https://i.pinimg.com/736x/" + id + ".jpg";
        p.thumbUrl = "https://i.pinimg.com/474x/" + id + ".jpg";
        p.createdAt = created;
        return p;
    }

    public static void main(String[] args) {
        // BoardRef: rutas, caché por tablero y entrada manual
        BoardRef meme = BoardRef.defaultBoard();
        check(meme.boardPath().equals("/zz0ne/meme_/"), "boardPath por defecto");
        check(meme.rssUrl().endsWith("/zz0ne/meme_.rss"), "rssUrl por defecto");
        BoardRef otro = new BoardRef("zz0ne", "illustration_", "illustration_");
        check(!meme.cacheFileName().equals(otro.cacheFileName()),
                "caché distinta por tablero");
        check(meme.cacheFileName().equals("pins-zz0ne-meme_.json"),
                "nombre caché meme_");
        check(!meme.prefsPrefix().equals(otro.prefsPrefix()),
                "prefs distintas por tablero");
        BoardRef manual = BoardRef.parseManual("zz0ne", "meme_");
        check(manual != null && manual.sameBoard(meme), "manual usuario+slug");
        BoardRef url = BoardRef.parseManual("", "https://es.pinterest.com/zz0ne/meme_/?x=1");
        check(url != null && url.sameBoard(meme), "manual URL completa");
        check(BoardRef.parseManual("", "https://www.pinterest.com/pin/123/") == null,
                "URL de pin rechazada");
        check(BoardRef.parseManual("", "") == null, "manual vacío rechazado");
        check(BoardRef.parseManual("zz0ne", "con espacios!") == null,
                "slug inválido rechazado");

        // BoardListParser: JSON interno y HTML, dedupe y filtro por usuario
        String json = "{\"resource_response\":{\"data\":["
                + "{\"id\":\"383791268184934362\",\"name\":\"meme_\","
                + "\"url\":\"/zz0ne/meme_/\",\"pin_count\":928,"
                + "\"image_cover_url\":\"https://i.pinimg.com/236x/aa/bb.jpg\"},"
                + "{\"id\":\"383791268184934363\",\"name\":\"illustration_\\u2764\","
                + "\"url\":\"/zz0ne/illustration_/\",\"pin_count\":979},"
                + "{\"id\":\"999999999\",\"name\":\"ajeno\","
                + "\"url\":\"/otro/tablero/\",\"pin_count\":5},"
                + "{\"name\":\"meme_\",\"url\":\"/zz0ne/meme_/\"}"
                + "]}}";
        List<BoardRef> boards = BoardListParser.parse(json, "zz0ne");
        check(boards.size() == 2, "parseo filtra usuario y deduplica: " + boards.size());
        check(boards.get(0).pinCount == 928, "pin_count meme_");
        check(boards.get(0).boardId.equals("383791268184934362"), "board_id meme_");
        check(boards.get(0).thumbUrl.contains("pinimg.com"), "portada meme_");
        check(boards.get(1).name.contains("illustration_"), "nombre con unicode");
        check(BoardListParser.parse("", "zz0ne").isEmpty(), "parseo vacío");
        check(BoardListParser.parse("sin tableros", null).isEmpty(), "parseo sin urls");
        String html = "...\"url\":\"\\/zz0ne\\/meme_\\/\",\"pin_count\":928...";
        check(BoardListParser.parse(html, "zz0ne").size() == 1,
                "parseo HTML con barras escapadas");

        // LocalFiles: clasificación
        check(LocalFiles.classify("foto.JPG", null) == LocalFiles.KIND_IMAGE, "jpg imagen");
        check(LocalFiles.classify("a.png", "image/png") == LocalFiles.KIND_IMAGE, "png imagen");
        check(LocalFiles.classify("a.webp", null) == LocalFiles.KIND_IMAGE, "webp imagen");
        check(LocalFiles.classify("a.bmp", null) == LocalFiles.KIND_IMAGE, "bmp imagen");
        check(LocalFiles.classify("a.gif", "image/gif") == LocalFiles.KIND_GIF, "gif");
        check(LocalFiles.classify("a.mp4", null) == LocalFiles.KIND_VIDEO, "mp4 vídeo");
        check(LocalFiles.classify("a.webm", null) == LocalFiles.KIND_VIDEO, "webm vídeo");
        check(LocalFiles.classify("a.mov", null) == LocalFiles.KIND_VIDEO, "mov vídeo");
        check(LocalFiles.classify("a.m4v", null) == LocalFiles.KIND_VIDEO, "m4v vídeo");
        check(LocalFiles.classify("a.txt", "text/plain") == LocalFiles.KIND_OTHER, "txt otro");
        check(LocalFiles.classify("sin-extension", "image/jpeg") == LocalFiles.KIND_IMAGE,
                "mime imagen sin extensión");
        check(LocalFiles.isAnimated(LocalFiles.KIND_GIF)
                && LocalFiles.isAnimated(LocalFiles.KIND_VIDEO)
                && !LocalFiles.isAnimated(LocalFiles.KIND_IMAGE), "isAnimated");
        check(!LocalFiles.gifSourceKey("u", "a.gif", 10)
                .equals(LocalFiles.gifSourceKey("u", "a.gif", 11)),
                "clave GIF local distingue tamaño");

        // PinMerge: refresco sin duplicar, orden y relleno de huecos
        List<Pin> base = new ArrayList<>();
        base.add(pin("1", 1000));
        base.add(pin("2", 0));
        List<Pin> nuevos = new ArrayList<>();
        nuevos.add(pin("2", 3000));
        nuevos.add(pin("3", 2000));
        nuevos.add(pin("3", 2000));
        int added = PinMerge.merge(base, nuevos);
        check(added == 1, "merge cuenta solo nuevos: " + added);
        check(base.size() == 3, "merge sin duplicados");
        check(base.get(0).id.equals("2") && base.get(0).createdAt == 3000,
                "merge rellena fecha y ordena");
        check(base.get(2).id.equals("1"), "merge orden descendente");
        check(PinMerge.merge(base, nuevos) == 0, "segundo refresco sin novedades");

        // Enlace pegado: URL completa, subdominios, barra final, usuario/slug
        BoardRef pegado = BoardRef.parsePasted(
                "https://www.pinterest.com/zz0ne/meme_/");
        check(pegado != null && pegado.sameBoard(meme), "pegado www con barra final");
        pegado = BoardRef.parsePasted("https://es.pinterest.com/zz0ne/meme_");
        check(pegado != null && pegado.sameBoard(meme), "pegado es sin barra final");
        pegado = BoardRef.parsePasted(
                "  https://www.pinterest.com/zz0ne/illustration_/?utm=x#top ");
        check(pegado != null && pegado.slug.equals("illustration_"),
                "pegado con parámetros y fragmento");
        pegado = BoardRef.parsePasted("zz0ne/meme_");
        check(pegado != null && pegado.sameBoard(meme), "pegado usuario/slug");
        pegado = BoardRef.parsePasted("@zz0ne/meme_/");
        check(pegado != null && pegado.sameBoard(meme), "pegado con arroba y barra");
        check(BoardRef.parsePasted("https://www.pinterest.com/zz0ne/") == null,
                "pegado solo perfil rechazado");
        check(BoardRef.parsePasted("https://www.pinterest.com/pin/123/") == null,
                "pegado pin rechazado");
        check(BoardRef.parsePasted("meme_") == null, "pegado solo slug rechazado");
        check(BoardRef.parsePasted("") == null, "pegado vacío rechazado");
        check(BoardRef.parsePasted(null) == null, "pegado null rechazado");

        // Buscador de tableros: por nombre, slug y usuario, sin distinguir caso
        List<BoardRef> lista = new ArrayList<>();
        lista.add(meme);
        lista.add(otro);
        lista.add(new BoardRef("alguien", "recetas", "Recetas fáciles"));
        check(BoardRef.filterBoards(lista, "").size() == 3, "filtro vacío todo");
        check(BoardRef.filterBoards(lista, null).size() == 3, "filtro null todo");
        check(BoardRef.filterBoards(lista, "MEME").size() == 1, "filtro por nombre");
        check(BoardRef.filterBoards(lista, "illustration").size() == 1,
                "filtro por slug");
        check(BoardRef.filterBoards(lista, "zz0ne").size() == 2, "filtro por usuario");
        check(BoardRef.filterBoards(lista, "recetas").size() == 1,
                "filtro nombre visible");
        check(BoardRef.filterBoards(lista, "inexistente").isEmpty(),
                "filtro sin resultados");
        check(BoardRef.filterBoards(null, "meme").isEmpty(), "filtro lista null");

        System.out.println("OK " + checks + " checks");
    }
}
