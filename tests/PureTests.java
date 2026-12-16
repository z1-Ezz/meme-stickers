import es.z.memestickers.AddMedia;
import es.z.memestickers.Appearance;
import es.z.memestickers.PinIdentity;
import es.z.memestickers.BoardInfoParser;
import es.z.memestickers.Config;
import es.z.memestickers.DialogStyle;
import es.z.memestickers.FeedLogic;
import es.z.memestickers.I18n;
import es.z.memestickers.CachePolicy;
import es.z.memestickers.ExportedIds;
import es.z.memestickers.GifIndex;
import es.z.memestickers.BoardListLogic;
import es.z.memestickers.BoardListParser;
import es.z.memestickers.BoardRef;
import es.z.memestickers.LocalFiles;
import es.z.memestickers.LoginUrlGuard;
import es.z.memestickers.LinkParser;
import es.z.memestickers.LogoCrop;
import es.z.memestickers.MediaDuration;
import es.z.memestickers.MixedPackLogic;
import es.z.memestickers.Kaomoji;
import es.z.memestickers.WebpMuxer;
import es.z.memestickers.Mp4Samples;
import es.z.memestickers.Pin;
import es.z.memestickers.PinMerge;
import es.z.memestickers.PinVisibility;
import es.z.memestickers.UpdateCheck;
import es.z.memestickers.VideoSampling;
import es.z.memestickers.VisualHash;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Tests JVM de la lógica pura (sin compilar la APK). */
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
        I18n.configure(I18n.PREF_ES, "es");
        // BoardRef: rutas, caché por tablero y entrada manual
        BoardRef meme = new BoardRef("ana", "memes", "memes");
        check(meme.boardPath().equals("/ana/memes/"), "boardPath tablero elegido");
        check(meme.rssUrl().endsWith("/ana/memes.rss"), "rssUrl tablero elegido");
        BoardRef otro = new BoardRef("ana", "ilustracion", "ilustracion");
        check(!meme.cacheFileName().equals(otro.cacheFileName()),
                "caché distinta por tablero");
        check(meme.cacheFileName().equals("pins-ana-memes.json"),
                "nombre caché por tablero");
        check(!meme.prefsPrefix().equals(otro.prefsPrefix()),
                "prefs distintas por tablero");
        BoardRef manual = BoardRef.parseManual("ana", "memes");
        check(manual != null && manual.sameBoard(meme), "manual usuario+slug");
        BoardRef url = BoardRef.parseManual("", "https://es.pinterest.com/ana/memes/?x=1");
        check(url != null && url.sameBoard(meme), "manual URL completa");
        check(BoardRef.parseManual("", "https://www.pinterest.com/pin/123/") == null,
                "URL de pin rechazada");
        check(BoardRef.parseManual("", "") == null, "manual vacío rechazado");
        check(BoardRef.parseManual("ana", "con espacios!") == null,
                "slug inválido rechazado");

        // Tablero de Z: único concreto, nunca precargado por defecto
        BoardRef zBoard = BoardRef.zBoard();
        check(zBoard.isValid() && zBoard.pageUrl().equals(Config.Z_BOARD_URL)
                && zBoard.pageUrl().contains("/zz0ne/meme_/"),
                "tablero de Z meme_ enlazado");
        check(zBoard.isZBoard() && !meme.isZBoard(), "isZBoard distingue");
        check(BoardRef.followNoticeNeedsLogin(false)
                && !BoardRef.followNoticeNeedsLogin(true),
                "aviso seguir: login solo sin sesión");
        check(!new BoardRef("", "", "").isValid(), "sin tablero no válido");
        check(!zBoard.sameBoard(meme), "tablero de Z no es el elegido");
        check(Config.shareText().contains(Config.GITHUB_RELEASES_URL),
                "compartir incluye enlace de descarga");
        check(Config.shareText().contains("sin ánimo de lucro")
                && Config.shareText().contains("creado por Z"),
                "compartir firmado Z gratis no comercial");
        check(!Config.shareText().contains("zz0ne"),
                "compartir sin datos personales");

        // Descubrimiento del usuario de la sesión (sin cuenta precargada)
        check(BoardListParser.currentUsername(
                "{\"viewer\":{\"id\":\"1\",\"username\":\"ana\"}}")
                .equals("ana"), "usuario viewer");
        check(BoardListParser.currentUsername(
                "{\"profile_url\":\"\\/ana\\/\"}").equals("ana"),
                "usuario profile_url");
        check(BoardListParser.currentUsername(
                "<a href=\"/ana/_saved/\">guardados</a>").equals("ana"),
                "usuario enlace guardados");
        check(BoardListParser.currentUsername(
                "{\"username\":\"login\"}").isEmpty(),
                "usuario reservado descartado");
        check(BoardListParser.currentUsername("").isEmpty(), "usuario vacío");
        check(BoardListParser.currentUsername(null).isEmpty(), "usuario null");
        List<BoardRef> mezcla = new ArrayList<>();
        mezcla.add(new BoardRef("ana", "a", "a"));
        mezcla.add(new BoardRef("ana", "b", "b"));
        mezcla.add(new BoardRef("luis", "c", "c"));
        check(BoardListParser.dominantUsername(mezcla).equals("ana"),
                "usuario dominante");
        check(BoardListParser.dominantUsername(null).isEmpty(),
                "dominante null seguro");

        // BoardListParser: JSON interno y HTML, dedupe y filtro por usuario
        String json = "{\"resource_response\":{\"data\":["
                + "{\"id\":\"111111111111111111\",\"name\":\"memes\","
                + "\"url\":\"/ana/memes/\",\"pin_count\":928,"
                + "\"image_cover_url\":\"https://i.pinimg.com/236x/aa/bb.jpg\"},"
                + "{\"id\":\"111111111111111112\",\"name\":\"ilustracion\\u2764\","
                + "\"url\":\"/ana/ilustracion/\",\"pin_count\":979},"
                + "{\"id\":\"999999999\",\"name\":\"ajeno\","
                + "\"url\":\"/otro/tablero/\",\"pin_count\":5},"
                + "{\"name\":\"memes\",\"url\":\"/ana/memes/\"}"
                + "]}}";
        List<BoardRef> boards = BoardListParser.parse(json, "ana");
        check(boards.size() == 2, "parseo filtra usuario y deduplica: " + boards.size());
        check(boards.get(0).pinCount == 928, "pin_count tablero");
        check(boards.get(0).boardId.equals("111111111111111111"), "board_id tablero");
        check(boards.get(0).thumbUrl.contains("pinimg.com"), "portada tablero");
        check(boards.get(1).name.contains("ilustracion"), "nombre con unicode");
        check(BoardListParser.parse("", "ana").isEmpty(), "parseo vacío");
        check(BoardListParser.parse("sin tableros", null).isEmpty(), "parseo sin urls");
        String html = "...\"url\":\"\\/ana\\/memes\\/\",\"pin_count\":928...";
        check(BoardListParser.parse(html, "ana").size() == 1,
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

        // Cero duplicados (v1.6.3): identidad multi-clave entre fuentes
        Pin rssSinId = new Pin();
        rssSinId.fullUrl = "https://i.pinimg.com/736x/aa/bb/meme.jpg?x=1";
        rssSinId.thumbUrl = "https://i.pinimg.com/474x/aa/bb/meme.jpg";
        Pin paginaConId = new Pin();
        paginaConId.id = "777";
        paginaConId.fullUrl = "https://i.pinimg.com/originals/aa/bb/meme.jpg";
        paginaConId.createdAt = 5000;
        check(rssSinId.key().equals(paginaConId.key()),
                "dedupe: RSS sin id y página con id, misma clave");
        List<Pin> cacheSucia = new ArrayList<>();
        cacheSucia.add(rssSinId);
        cacheSucia.add(paginaConId);
        Pin repin = new Pin();
        repin.id = "888"; // misma imagen, otro pin
        repin.fullUrl = "http://I.PINIMG.COM/236x/aa/bb/meme.jpg#frag";
        cacheSucia.add(repin);
        check(PinMerge.dedupe(cacheSucia) == 2 && cacheSucia.size() == 1,
                "dedupe caché: id/tamaño/query/http/repin fusionados");
        check(cacheSucia.get(0).id.equals("777")
                && cacheSucia.get(0).createdAt == 5000,
                "dedupe fusiona id y fecha en el superviviente");
        check(PinMerge.dedupe(cacheSucia) == 0, "dedupe idempotente");
        Pin distinto = new Pin();
        distinto.id = "999";
        distinto.fullUrl = "https://i.pinimg.com/736x/aa/bb/otro.jpg";
        List<Pin> conDistinto = new ArrayList<>(cacheSucia);
        conDistinto.add(distinto);
        check(PinMerge.dedupe(conDistinto) == 0 && conDistinto.size() == 2,
                "dedupe: meme distinto no se fusiona");
        // Duplicados dentro de la base y dentro de la página nueva
        List<Pin> baseDup = new ArrayList<>();
        baseDup.add(pin("10", 100)); baseDup.add(pin("10", 100));
        List<Pin> pagDup = new ArrayList<>();
        pagDup.add(pin("11", 200)); pagDup.add(pin("11", 200));
        pagDup.add(pin("10", 300));
        check(PinMerge.merge(baseDup, pagDup) == 1 && baseDup.size() == 2,
                "merge limpia base y página duplicadas");
        check(PinMerge.merge(baseDup, pagDup) == 0 && baseDup.size() == 2,
                "merge idempotente entre páginas solapadas");
        // Locales: misma URI por carpetas solapadas; local != pin
        Pin loc1 = new Pin();
        loc1.id = "local:content://tree/a/document/foto.jpg";
        loc1.localUri = "content://tree/a/document/foto.jpg";
        Pin loc2 = new Pin();
        loc2.localUri = "content://tree/a/document/foto.jpg";
        Pin loc3 = new Pin();
        loc3.localUri = "content://tree/b/document/foto.jpg";
        List<Pin> locales = new ArrayList<>();
        locales.add(loc1); locales.add(loc2); locales.add(loc3);
        check(PinMerge.dedupe(locales) == 1 && locales.size() == 2,
                "dedupe locales solapadas, ruta distinta se conserva");
        // Orden estable: misma fecha, desempate determinista por clave
        List<Pin> orden = new ArrayList<>();
        orden.add(pin("30", 1000)); orden.add(pin("20", 1000));
        orden.add(pin("40", 0));
        PinMerge.sort(orden);
        check(orden.get(2).id.equals("40"), "orden: sin fecha al final");
        List<Pin> orden2 = new ArrayList<>(orden);
        PinMerge.sort(orden2);
        check(orden.get(0).id.equals(orden2.get(0).id)
                && orden.get(1).id.equals(orden2.get(1).id),
                "orden estable y determinista");
        // GIF: mismo origen con query o mismo id no duplican
        GifIndex.Item g1 = new GifIndex.Item();
        g1.id = "gif_1"; g1.sourceUrl = "https://x.example/a.mp4?tag=1";
        GifIndex.Item g2 = new GifIndex.Item();
        g2.id = "gif_2"; g2.sourceUrl = "https://x.example/a.mp4";
        GifIndex.Item g3 = new GifIndex.Item();
        g3.id = "gif_1"; g3.sourceUrl = "https://x.example/b.mp4";
        GifIndex.Item g4 = new GifIndex.Item();
        g4.id = "gif_4"; g4.sourceUrl = "https://x.example/c.mp4";
        List<GifIndex.Item> gifList = new ArrayList<>();
        gifList.add(g1); gifList.add(g2); gifList.add(g3); gifList.add(g4);
        check(GifIndex.dedupe(gifList) == 2 && gifList.size() == 2,
                "dedupe GIF por origen e id");
        check(GifIndex.dedupe(gifList) == 0, "dedupe GIF idempotente");

        // Enlace pegado: URL completa, subdominios, barra final, usuario/slug
        BoardRef pegado = BoardRef.parsePasted(
                "https://www.pinterest.com/ana/memes/");
        check(pegado != null && pegado.sameBoard(meme), "pegado www con barra final");
        pegado = BoardRef.parsePasted("https://es.pinterest.com/ana/memes");
        check(pegado != null && pegado.sameBoard(meme), "pegado es sin barra final");
        pegado = BoardRef.parsePasted(
                "  https://www.pinterest.com/ana/ilustracion/?utm=x#top ");
        check(pegado != null && pegado.slug.equals("ilustracion"),
                "pegado con parámetros y fragmento");
        pegado = BoardRef.parsePasted("ana/memes");
        check(pegado != null && pegado.sameBoard(meme), "pegado usuario/slug");
        pegado = BoardRef.parsePasted("@ana/memes/");
        check(pegado != null && pegado.sameBoard(meme), "pegado con arroba y barra");
        check(BoardRef.parsePasted("https://www.pinterest.com/ana/") == null,
                "pegado solo perfil rechazado");
        check(BoardRef.parsePasted("https://www.pinterest.com/pin/123/") == null,
                "pegado pin rechazado");
        check(BoardRef.parsePasted("memes") == null, "pegado solo slug rechazado");
        check(BoardRef.parsePasted("") == null, "pegado vacío rechazado");
        check(BoardRef.parsePasted(null) == null, "pegado null rechazado");

        // Buscador de tableros: por nombre, slug y usuario, sin distinguir caso
        List<BoardRef> lista = new ArrayList<>();
        lista.add(meme);
        lista.add(otro);
        lista.add(new BoardRef("alguien", "recetas", "Recetas fáciles"));
        check(BoardRef.filterBoards(lista, "").size() == 3, "filtro vacío todo");
        check(BoardRef.filterBoards(lista, null).size() == 3, "filtro null todo");
        check(BoardRef.filterBoards(lista, "MEMES").size() == 1, "filtro por nombre");
        check(BoardRef.filterBoards(lista, "ilustracion").size() == 1,
                "filtro por slug");
        check(BoardRef.filterBoards(lista, "ana").size() == 2, "filtro por usuario");
        check(BoardRef.filterBoards(lista, "recetas").size() == 1,
                "filtro nombre visible");
        check(BoardRef.filterBoards(lista, "inexistente").isEmpty(),
                "filtro sin resultados");
        check(BoardRef.filterBoards(null, "memes").isEmpty(), "filtro lista null");

        // BoardInfoParser: board_id en JSON incrustado y variantes
        BoardInfoParser.Info bi = BoardInfoParser.parse(
                "{\"board_id\":\"111111111111111111\",\"pin_count\":928}",
                "ana", "memes");
        check(bi.boardId.equals("111111111111111111") && bi.pinCount == 928,
                "board_id directo");
        bi = BoardInfoParser.parse(
                "...{\"id\":\"111111111111111111\",\"name\":\"memes\","
                + "\"url\":\"/ana/memes/\",\"pin_count\":928,"
                + "\"images\":{\"cover\":{}}}...",
                "ana", "memes");
        check(bi.boardId.equals("111111111111111111") && bi.pinCount == 928,
                "board_id junto a url con portada");
        bi = BoardInfoParser.parse(
                "{\"pin_count\":979,\"id\":\"111111111111111112\","
                + "\"url\":\"\\/ana\\/ilustracion\\/\"}",
                "ana", "ilustracion");
        check(bi.boardId.equals("111111111111111112") && bi.pinCount == 979,
                "board_id tras pin_count, barras escapadas");
        bi = BoardInfoParser.parse("<html>login</html>", "ana", "memes");
        check(bi.boardId.isEmpty() && bi.pinCount == 0, "sin datos, vacío");
        check(BoardInfoParser.parse(null, "ana", "memes").boardId.isEmpty(),
                "null seguro");

        // LoginUrlGuard: Google OAuth interceptado, Pinterest no
        check(LoginUrlGuard.isGoogleSignIn(
                "https://accounts.google.com/o/oauth2/v2/auth?x=1"), "google oauth");
        check(LoginUrlGuard.isGoogleSignIn(
                "https://accounts.google.es/signin"), "google es");
        check(LoginUrlGuard.isGoogleSignIn(
                "https://www.google.com/accounts/ServiceLogin"), "google accounts");
        check(!LoginUrlGuard.isGoogleSignIn(
                "https://www.pinterest.com/login/"), "pinterest login no google");
        check(!LoginUrlGuard.isGoogleSignIn(
                "https://www.google.com/search?q=pinterest"), "busqueda google no");
        check(!LoginUrlGuard.isGoogleSignIn(null), "google null seguro");
        check(!LoginUrlGuard.isGoogleSignIn(""), "google vacio seguro");
        check(LoginUrlGuard.isHttp("https://es.pinterest.com/login/"), "http ok");
        check(!LoginUrlGuard.isHttp("intent://x#Intent;end"), "intent no http");

        // CachePolicy: formato de tamaño
        check(CachePolicy.formatBytes(0).equals("0 B"), "formato 0 B");
        check(CachePolicy.formatBytes(512).equals("512 B"), "formato B");
        check(CachePolicy.formatBytes(1536).equals("1,5 KB"), "formato KB");
        check(CachePolicy.formatBytes(184 * CachePolicy.MB).equals("184 MB"),
                "formato MB entero");
        check(CachePolicy.formatBytes(1536 * CachePolicy.MB).equals("1,5 GB"),
                "formato GB");
        check(CachePolicy.formatBytes(-5).equals("0 B"), "formato negativo");
        check(CachePolicy.limitLabel(0).equals("Nunca"), "limite nunca");
        check(CachePolicy.limitLabel(500).equals("500 MB"), "limite MB");
        check(CachePolicy.limitLabel(1024).equals("1 GB"), "limite 1 GB");
        check(CachePolicy.limitLabel(2048).equals("2 GB"), "limite 2 GB");
        check(CachePolicy.periodLabel(30).equals("30 días"), "periodo etiqueta");

        // CachePolicy: borrado periódico y por límite
        long now = 100 * CachePolicy.DAY_MS;
        check(!CachePolicy.shouldClear(now, 0, 0, 10 * CachePolicy.GB, 0),
                "sin auto nunca borra");
        check(!CachePolicy.shouldClear(now, 0, 30, 0, 0),
                "periodo sin ultimo borrado no dispara");
        check(CachePolicy.shouldClear(now, now - 30 * CachePolicy.DAY_MS,
                30, 0, 0), "periodo vencido borra");
        check(!CachePolicy.shouldClear(now, now - 29 * CachePolicy.DAY_MS,
                30, 0, 0), "periodo no vencido no borra");
        check(CachePolicy.shouldClear(now, now, 0, 500 * CachePolicy.MB, 500),
                "limite alcanzado borra");
        check(!CachePolicy.shouldClear(now, now, 0, 499 * CachePolicy.MB, 500),
                "bajo el limite no borra");
        check(CachePolicy.autoSummary(0, 0).isEmpty(), "resumen auto vacio");
        check(CachePolicy.autoSummary(30, 500)
                .equals("auto cada 30 días o al llegar a 500 MB"),
                "resumen auto completo");


        // ExportedIds: pin por id y por imagen normalizada
        Pin exp = pin("12345", 0);
        exp.fullUrl = "https://i.pinimg.com/originals/aa/bb/cc/hash.jpg?x=1";
        exp.thumbUrl = "https://i.pinimg.com/236x/aa/bb/cc/hash.jpg";
        Set<String> registry = new HashSet<>(ExportedIds.pinKeys(exp));
        check(registry.contains("pin:12345"), "exportado clave pin id");
        check(registry.contains("img:https://i.pinimg.com/aa/bb/cc/hash.jpg"),
                "exportado imagen sin tamano ni query");
        Pin sameImgOtherPin = pin("99999", 0);
        sameImgOtherPin.fullUrl = "https://I.PINIMG.COM/736x/aa/bb/cc/hash.jpg";
        check(ExportedIds.isExported(registry,
                ExportedIds.pinKeys(sameImgOtherPin)),
                "misma imagen otro pin/tamano cuenta exportada");
        Pin other = pin("555", 0);
        other.fullUrl = "https://i.pinimg.com/736x/dd/ee/ff/otro.jpg";
        check(!ExportedIds.isExported(registry, ExportedIds.pinKeys(other)),
                "pin distinto no exportado");
        check(ExportedIds.normalizeImageUrl(
                "https://i.pinimg.com/474x/a/b.jpg#frag")
                .equals("https://i.pinimg.com/a/b.jpg"),
                "normaliza 474x y fragmento");
        check(ExportedIds.normalizeImageUrl(
                "https://example.com/736x/a/b.jpg?y=2")
                .equals("https://example.com/736x/a/b.jpg"),
                "fuera de pinimg no quita segmento");

        // ExportedIds: local por URI SAF estable
        Pin local = new Pin();
        local.id = "local:content://com.android.externalstorage.documents/tree/primary%3ADCIM/document/primary%3ADCIM%2Ffoto.jpg";
        local.localUri = "content://com.android.externalstorage.documents/tree/primary%3ADCIM/document/primary%3ADCIM%2Ffoto.jpg";
        Set<String> localReg = new HashSet<>(ExportedIds.pinKeys(local));
        check(localReg.size() == 1 && ExportedIds.isExported(localReg,
                ExportedIds.pinKeys(local)), "local exportado por uri");
        Pin local2 = new Pin();
        local2.localUri = local.localUri + "2";
        check(!ExportedIds.isExported(localReg, ExportedIds.pinKeys(local2)),
                "local distinto no exportado");

        // Marcar exportados a mano (v1.6.2): lote pin + local en el
        // mismo registro que usa ExportedStore.markPins
        Set<String> manualReg = new HashSet<>();
        manualReg.addAll(ExportedIds.pinKeys(exp));
        manualReg.addAll(ExportedIds.pinKeys(local));
        check(ExportedIds.isExported(manualReg, ExportedIds.pinKeys(exp)),
                "manual: pin marcado exportado");
        check(ExportedIds.isExported(manualReg, ExportedIds.pinKeys(local)),
                "manual: local marcado exportado");
        check(!ExportedIds.isExported(manualReg, ExportedIds.pinKeys(other)),
                "manual: no elegido sigue sin marcar");

        // Filtro exclusivo Exportadas (v1.6.4): filtrado puro
        long hoy0 = 2000000000000L;
        Pin visHoy = pin("501", hoy0 + 1000);
        Pin expHoy = pin("502", hoy0 + 2000);
        Pin expAyer = pin("503", hoy0 - 1000);
        Pin locExp = new Pin();
        locExp.localUri = "content://tree/a/document/exp.jpg";
        locExp.createdAt = hoy0 + 3000;
        Pin locVis = new Pin();
        locVis.localUri = "content://tree/a/document/vis.jpg";
        locVis.createdAt = hoy0 + 4000;
        List<Pin> feed = new ArrayList<>();
        feed.add(locVis); feed.add(locExp); feed.add(expHoy);
        feed.add(visHoy); feed.add(expAyer);
        Set<String> expReg = new HashSet<>();
        expReg.addAll(ExportedIds.pinKeys(expHoy));
        expReg.addAll(ExportedIds.pinKeys(expAyer));
        expReg.addAll(ExportedIds.pinKeys(locExp));
        PinVisibility.Result ocultas = PinVisibility.filter(
                feed, expReg, false);
        check(ocultas.visible.size() == 2
                && ocultas.visible.contains(visHoy)
                && ocultas.visible.contains(locVis),
                "exportadas ocultas: solo visibles en el feed");
        check(ocultas.hiddenExported == 3
                && ocultas.exportedInFilter == 3,
                "exportadas ocultas: contador de ocultas");
        PinVisibility.Result solo = PinVisibility.filter(
                feed, expReg, true);
        check(solo.visible.size() == 3
                && solo.visible.contains(expHoy)
                && solo.visible.contains(expAyer)
                && solo.visible.contains(locExp)
                && !solo.visible.contains(visHoy)
                && !solo.visible.contains(locVis)
                && solo.hiddenExported == 0
                && solo.exportedInFilter == 3
                && solo.nonExportedInFilter == 2,
                "solo exportadas: ninguna en color mezclada");
        PinVisibility.Result hoyOcultas = PinVisibility.filter(
                feed, expReg, false);
        check(hoyOcultas.visible.size() == 2
                && hoyOcultas.hiddenExported == 3,
                "sin filtro fecha: todo, exportadas ocultas");
        PinVisibility.Result ayerSolo = PinVisibility.filter(
                feed, expReg, true);
        check(ayerSolo.visible.size() == 3
                && ayerSolo.visible.contains(expAyer),
                "sin filtro fecha: solo exportadas de cualquier día");
        PinVisibility.Result hoySolo = PinVisibility.filter(
                feed, expReg, true);
        check(hoySolo.visible.size() == 3
                && hoySolo.visible.contains(expHoy)
                && hoySolo.visible.contains(locExp),
                "sin filtro fecha: exportadas con local incluida");
        PinVisibility.Result semanaSolo = PinVisibility.filter(
                feed, expReg, true);
        check(semanaSolo.visible.size() == 3,
                "sin filtro fecha solo exportadas");
        check(PinVisibility.filter(null, expReg, false)
                .visible.isEmpty(), "filtrado null seguro");
        check(PinVisibility.filter(feed, null, false)
                .visible.size() == 5, "sin registro feed normal completo");
        check(PinVisibility.filter(feed, null, true)
                .visible.isEmpty(), "sin registro solo exportadas vacío");
        PinVisibility.Result semanaOcultas = PinVisibility.filter(
                feed, expReg, false);
        check(semanaOcultas.visible.size() == 2
                && semanaOcultas.hiddenExported == 3
                && semanaOcultas.exportedInFilter == 3,
                "sin filtro fecha exportadas ocultas");
        check(ocultas.visible.get(0) == locVis
                && ocultas.visible.get(1) == visHoy
                && feed.size() == 5,
                "exportadas ocultas: orden conservado, entrada intacta");
        // Conteos exactos pedidos por Z: 5→5 y 757→757
        for (int n : new int[]{5, 757}) {
            List<Pin> many = new ArrayList<>();
            Set<String> manyReg = new HashSet<>();
            for (int i = 0; i < n; i++) {
                Pin e = pin("9" + (10000 + i), hoy0 + i);
                many.add(e);
                manyReg.addAll(ExportedIds.pinKeys(e));
            }
            for (int i = 0; i < 11; i++) {
                many.add(pin("8" + (20000 + i), hoy0 + i));
            }
            PinVisibility.Result exact = PinVisibility.filter(
                    many, manyReg, true);
            check(exact.visible.size() == n
                    && exact.exportedInFilter == n
                    && exact.nonExportedInFilter == 11,
                    "solo exportadas conteo exacto " + n);
            check(PinVisibility.filter(many, manyReg, false)
                    .visible.size() == 11,
                    "feed normal sin exportadas conteo " + n);
        }
        check(PinVisibility.label(false).equals("◎ Exportadas"),
                "globito ◎ en feed normal");
        check(PinVisibility.label(true).equals("◉ Exportadas"),
                "globito ◉ en solo exportadas");

        // ExportedIds: GIF por id y por origen
        GifIndex.Item gif = new GifIndex.Item();
        gif.id = "gif_abc";
        gif.sourceUrl = "https://video.twimg.com/ext_tw_video/1/pu/vid/720x720/x.mp4?tag=12";
        Set<String> gifReg = new HashSet<>(ExportedIds.gifKeys(gif));
        check(gifReg.contains("gif:gif_abc"), "exportado clave gif id");
        GifIndex.Item gifSameSrc = new GifIndex.Item();
        gifSameSrc.id = "gif_otro";
        gifSameSrc.sourceUrl = "https://video.twimg.com/ext_tw_video/1/pu/vid/720x720/x.mp4";
        check(ExportedIds.isExported(gifReg, ExportedIds.gifKeys(gifSameSrc)),
                "gif mismo origen cuenta exportado");
        check(!ExportedIds.isExported(gifReg,
                ExportedIds.gifKeys(new GifIndex.Item())),
                "gif vacio no exportado");
        check(ExportedIds.pinKeys(null).isEmpty(), "pin null sin claves");
        check(!ExportedIds.isExported(null, ExportedIds.pinKeys(exp)),
                "registro null seguro");


        // VisualHash: huella perceptual con imágenes sintéticas
        int[] memeImg = syntheticMeme(120, 90, 0);
        VisualHash.Fingerprint fpMeme = VisualHash.of(memeImg, 120, 90);
        check(fpMeme != null, "huella meme no nula");
        check(VisualHash.matches(fpMeme, fpMeme), "huella consigo misma");
        check(VisualHash.hamming(fpMeme.dHash, fpMeme.dHash) == 0,
                "distancia dHash cero consigo misma");
        // Misma imagen a otra escala (miniatura frente a original)
        int[] memeSmall = syntheticMeme(60, 45, 0);
        VisualHash.Fingerprint fpSmall = VisualHash.of(memeSmall, 60, 45);
        check(VisualHash.matches(fpMeme, fpSmall),
                "misma imagen a mitad de escala coincide d="
                        + VisualHash.hamming(fpMeme.dHash, fpSmall.dHash)
                        + " p=" + VisualHash.hamming(fpMeme.pHash, fpSmall.pHash)
                        + " q=" + VisualHash.quadrantDiff(fpMeme, fpSmall));
        // Misma imagen encajada en lienzo 512 transparente (sticker de carpeta)
        int[] sticker = embedTransparent(memeImg, 120, 90, 256, 256);
        VisualHash.Fingerprint fpSticker = VisualHash.of(sticker, 256, 256);
        check(fpSticker != null && VisualHash.matches(fpMeme, fpSticker),
                "sticker con margenes transparentes coincide d="
                        + VisualHash.hamming(fpMeme.dHash, fpSticker.dHash)
                        + " p=" + VisualHash.hamming(fpMeme.pHash, fpSticker.pHash)
                        + " q=" + VisualHash.quadrantDiff(fpMeme, fpSticker)
                        + " a=" + VisualHash.aspectLogDiff(fpMeme, fpSticker));
        // Recompresión simulada: ruido leve por píxel
        int[] noisy = syntheticMeme(120, 90, 6);
        VisualHash.Fingerprint fpNoisy = VisualHash.of(noisy, 120, 90);
        check(VisualHash.matches(fpMeme, fpNoisy),
                "ruido leve de recompresion coincide d="
                        + VisualHash.hamming(fpMeme.dHash, fpNoisy.dHash)
                        + " p=" + VisualHash.hamming(fpMeme.pHash, fpNoisy.pHash));
        // Imagen distinta: no debe coincidir (umbral conservador)
        int[] otherImg = syntheticOther(120, 90);
        VisualHash.Fingerprint fpOther = VisualHash.of(otherImg, 120, 90);
        check(!VisualHash.matches(fpMeme, fpOther),
                "imagen distinta no coincide d="
                        + VisualHash.hamming(fpMeme.dHash, fpOther.dHash)
                        + " p=" + VisualHash.hamming(fpMeme.pHash, fpOther.pHash)
                        + " q=" + VisualHash.quadrantDiff(fpMeme, fpOther));
        // Misma imagen estirada a otro aspecto: no coincide
        int[] stretched = syntheticMeme(90, 120, 0);
        VisualHash.Fingerprint fpStretched = VisualHash.of(stretched, 90, 120);
        check(VisualHash.aspectLogDiff(fpMeme, fpStretched)
                        > VisualHash.MAX_ASPECT_LOG_DIFF
                && !VisualHash.matches(fpMeme, fpStretched),
                "aspecto distinto no coincide");
        // Todo transparente / inválido: sin huella
        check(VisualHash.of(new int[64 * 64], 64, 64) == null,
                "todo transparente sin huella");
        check(VisualHash.of(null, 10, 10) == null, "null sin huella");
        check(!VisualHash.matches(fpMeme, null), "match con null seguro");
        // Codificación para la caché de huellas
        VisualHash.Fingerprint roundTrip =
                VisualHash.Fingerprint.decode(fpMeme.encode());
        check(roundTrip != null && roundTrip.dHash == fpMeme.dHash
                && roundTrip.pHash == fpMeme.pHash
                && roundTrip.aspectPermille == fpMeme.aspectPermille
                && VisualHash.quadrantDiff(roundTrip, fpMeme) == 0,
                "huella encode/decode ida y vuelta");
        check(VisualHash.Fingerprint.decode("basura") == null,
                "decode basura null");
        check(VisualHash.score(fpMeme, fpMeme) == 0, "score cero consigo misma");


        // BoardListLogic: fallback al tablero en uso y errores clasificados
        check(BoardListLogic.resolveUsername("ana", "luis", "pepe").equals("ana"),
                "usuario guardado manda");
        check(BoardListLogic.resolveUsername("", "luis", "pepe").equals("luis"),
                "usuario descubierto");
        check(BoardListLogic.resolveUsername("", "", "pepe").equals("pepe"),
                "fallback tablero en uso tras actualizar");
        check(BoardListLogic.resolveUsername(null, null, null).isEmpty(),
                "sin usuario ninguno");
        check(BoardListLogic.usernameSource("", "", "pepe").equals("tablero-en-uso"),
                "fuente tablero en uso");
        check(BoardListLogic.classify(401, 0, false, true, 0)
                .equals(BoardListLogic.KIND_SESSION), "401 sesión caducada");
        check(BoardListLogic.classify(403, 429, false, false, 0)
                .equals(BoardListLogic.KIND_SESSION), "403 sesión antes que límite");
        check(BoardListLogic.classify(0, 429, false, true, 0)
                .equals(BoardListLogic.KIND_RATE), "429 límite");
        check(BoardListLogic.classify(0, 0, true, false, 0)
                .equals(BoardListLogic.KIND_NETWORK), "sin respuesta red");
        check(BoardListLogic.classify(0, 0, false, true, 404)
                .equals(BoardListLogic.KIND_PARSE), "200 vacío parseo");
        check(BoardListLogic.classify(0, 0, false, false, 404)
                .equals(BoardListLogic.KIND_HTTP), "404 http");
        check(BoardListLogic.userMessage(BoardListLogic.KIND_SESSION)
                .contains("ha caducado"), "mensaje sesión caducada");
        String diag = BoardListLogic.diagnostic(BoardListLogic.KIND_PARSE, 0,
                "tablero-en-uso", false,
                java.util.Arrays.asList("BoardsResource: HTTP 200, 0 tableros"));
        check(diag.contains("descubierto en sesión: no")
                && diag.contains("BoardsResource")
                && !diag.contains("Cookie"), "diagnóstico sin cookies");


        // LogoCrop: focal y recorte cuadrado inteligente
        int[] blank = new int[40 * 40];
        float[] fc = LogoCrop.focalPoint(blank, 40, 40);
        check(Math.abs(fc[0] - 0.5f) < 0.001 && Math.abs(fc[1] - 0.5f) < 0.001,
                "logo transparente focal centro");
        int[] subject = new int[100 * 60];
        for (int y = 0; y < 60; y++) for (int x = 0; x < 100; x++)
            subject[y * 100 + x] = 0xFFFFFFFF;
        for (int y = 20; y < 40; y++) for (int x = 70; x < 90; x++)
            subject[y * 100 + x] = 0xFFE63C32;
        float[] fs = LogoCrop.focalPoint(subject, 100, 60);
        check(fs[0] > 0.55f, "logo focal hacia sujeto saturado");
        int[] cropS = LogoCrop.squareCrop(subject, 100, 60);
        check(cropS[2] == 60 && cropS[0] >= 0 && cropS[0] + cropS[2] <= 100
                && cropS[1] == 0, "logo recorte cuadrado dentro");
        check(cropS[0] + cropS[2] > 80, "logo recorte incluye sujeto derecha");
        int[] logoSticker = new int[100 * 100];
        for (int y = 35; y < 65; y++) for (int x = 40; x < 60; x++)
            logoSticker[y * 100 + x] = 0xFF3264DC;
        int[] cropT = LogoCrop.squareCrop(logoSticker, 100, 100);
        check(cropT[2] < 45 && cropT[0] <= 40 && cropT[0] + cropT[2] >= 60
                && cropT[1] <= 35 && cropT[1] + cropT[2] >= 65,
                "logo sticker transparente caja ajustada");
        int[] cropBad = LogoCrop.squareCrop(null, 10, 8);
        check(cropBad[2] == 8, "logo recorte nulo seguro");


        // UpdateCheck: versiones y release de GitHub
        check(UpdateCheck.parseVersion("v1.5.3") != null, "parse v1.5.3");
        check(UpdateCheck.parseVersion("1.5.3") != null, "parse 1.5.3");
        check(UpdateCheck.parseVersion("v1.5") == null, "parse incompleta");
        check(UpdateCheck.parseVersion("basura") == null, "parse basura");
        check(UpdateCheck.compare("v1.5.4", "1.5.3") > 0, "1.5.4 > 1.5.3");
        check(UpdateCheck.compare("v1.6.0", "1.5.9") > 0, "1.6.0 > 1.5.9");
        check(UpdateCheck.compare("v2.0.0", "1.9.9") > 0, "2.0.0 > 1.9.9");
        check(UpdateCheck.compare("v1.5.3", "1.5.3") == 0, "iguales");
        check(UpdateCheck.compare("v1.5.2", "1.5.3") < 0, "1.5.2 < 1.5.3");
        check(UpdateCheck.isNewer("1.5.3", "v1.5.4"), "isNewer sí");
        check(!UpdateCheck.isNewer("1.5.3", "v1.5.3"), "isNewer igual no");
        check(!UpdateCheck.isNewer("1.5.3", "v1.5.2"), "isNewer vieja no");
        String relJson = "{\"tag_name\":\"v1.5.4\","
                + "\"html_url\":\"https://github.com/z1-Ezz/meme-stickers/releases/tag/v1.5.4\","
                + "\"assets\":[{\"name\":\"zticky-v1.5.4.apk\","
                + "\"browser_download_url\":\"https://github.com/z1-Ezz/meme-stickers/releases/download/v1.5.4/zticky-v1.5.4.apk\"}]}";
        UpdateCheck.Release rel = UpdateCheck.parseRelease(relJson);
        check(rel != null && rel.tag.equals("v1.5.4"), "release tag");
        check(rel.version.equals("1.5.4"), "release versión");
        check(rel.apkUrl.endsWith("zticky-v1.5.4.apk"), "release apk");
        check(UpdateCheck.downloadUrl(rel, "fb").equals(rel.apkUrl),
                "download apk directo");
        String noApk = "{\"tag_name\":\"v1.5.4\","
                + "\"html_url\":\"https://example.com/r\",\"assets\":[]}";
        UpdateCheck.Release rel2 = UpdateCheck.parseRelease(noApk);
        check(rel2 != null && rel2.apkUrl.isEmpty(), "release sin apk");
        check(UpdateCheck.downloadUrl(rel2, "fb")
                .equals("https://example.com/r"), "download página");
        check(UpdateCheck.parseRelease("{}") == null, "release vacía");
        check(UpdateCheck.parseRelease(null) == null, "release null");
        check(Config.VERSION_NAME.equals("2.0.0"), "versión config");
        check(Config.LEGAL_URL.endsWith("/blob/main/LICENSE"), "legal url");

        // Appearance: fondo siempre pastel, blanco/negro/sistema
        check(Appearance.normalizeFondo(null).equals("blanco"), "fondo null blanco");
        check(Appearance.normalizeFondo("basura").equals("blanco"), "fondo basura blanco");
        check(Appearance.normalizeFondo(" NEGRO ").equals("negro"), "fondo negro normaliza");
        check(Appearance.normalizeFondo("sistema").equals("sistema"), "fondo sistema");
        check(!Appearance.isDark("blanco", true), "blanco nunca oscuro");
        check(Appearance.isDark("negro", false), "negro siempre oscuro");
        check(Appearance.isDark("sistema", true), "sistema noche oscuro");
        check(!Appearance.isDark("sistema", false), "sistema día claro");
        check(!Appearance.isDark(null, true), "fondo defecto claro");
        check(Appearance.normalizeColumns(2) == 2, "columnas 2");
        check(Appearance.normalizeColumns(3) == 3, "columnas 3");
        check(Appearance.normalizeColumns(4) == 4, "columnas 4");
        check(Appearance.normalizeColumns(1) == 2, "columnas mínimo 2");
        check(Appearance.normalizeColumns(9) == 4, "columnas máximo 4");
        check(Appearance.COLUMNS_DEFAULT == 2, "columnas defecto 2");
        check(Config.GITHUB_LATEST_RELEASE_API.contains("releases/latest"),
                "api latest");

        // I18n v1.7.0: misma APK, auto/es/en y cobertura
        check(I18n.resolve(I18n.PREF_AUTO, "es").equals("es"), "auto español dispositivo");
        check(I18n.resolve(I18n.PREF_AUTO, "en").equals("en"), "auto inglés dispositivo");
        check(I18n.resolve(I18n.PREF_AUTO, "fr").equals("en"), "auto otro idioma inglés");
        check(I18n.resolve(I18n.PREF_ES, "en").equals("es"), "manual español manda");
        check(I18n.resolve(I18n.PREF_EN, "es").equals("en"), "manual inglés manda");
        check(I18n.normalizePreference("xx").equals(I18n.PREF_AUTO), "preferencia inválida auto");
        check(I18n.keys().size() >= 600, "diccionario cobertura amplia: " + I18n.keys().size());
        for (String key : I18n.keys()) {
            String value = I18n.translationFor(key);
            check(value != null && !value.isEmpty(), "traducción no vacía: " + key);
        }
        I18n.configure(I18n.PREF_EN, "es");
        check(I18n.t("Tu tablero").equals("Your board"), "inglés cabecera");
        check(I18n.t("Todo").equals("All") && I18n.t("Hoy").equals("Today")
                && I18n.t("Ayer").equals("Yesterday")
                && I18n.t("7 días").equals("7 days"), "inglés filtros");
        check(PinVisibility.label(true).equals("◉ Exported"), "inglés exportadas");
        check(CachePolicy.periodLabel(30).equals("30 days"), "inglés caché periodo");
        check(CachePolicy.formatBytes(1536).equals("1.5 KB"), "inglés decimal punto");
        check(Config.shareText().contains("non-profit")
                && Config.shareText().contains("created by Z"), "inglés compartir");
        check(BoardListLogic.userMessage(BoardListLogic.KIND_SESSION)
                .toLowerCase().contains("expired"), "inglés error sesión");
        check(I18n.t("🌐 Idioma / Language").equals("🌐 Idioma / Language"),
                "selector idioma bilingüe");
        I18n.configure(I18n.PREF_ES, "en");
        check(I18n.t("Tu tablero").equals("Tu tablero"), "español texto original");
        check(PinVisibility.label(false).equals("◎ Exportadas"), "español exportadas");
        check(Config.VERSION_NAME.equals("2.0.0"), "versión 1.8.2");

        // v1.8.0 contador/añadir
        check(AddMedia.counter(0).equals("0 / 30"), "contador 0/30");
        check(AddMedia.counter(12).equals("12 / 30"), "contador 12/30");
        check(AddMedia.counter(99).equals("30 / 30"), "contador tope");
        check(!AddMedia.canCreate(2) && AddMedia.canCreate(3) && AddMedia.canCreate(30) && !AddMedia.canCreate(31), "min3 max30");
        check(AddMedia.isImageUrl("https://x.test/a.JPG?w=1"), "url imagen");
        check(AddMedia.isAnimatedUrl("https://x.test/a.mp4"), "url video");
        check("https://cdn.test/i.jpg?a=1&b=2".equals(AddMedia.ogContent("<meta property=\"og:image\" content=\"https://cdn.test/i.jpg?a=1&amp;b=2\">", "image")), "og image");
        check(AddMedia.ogContent("<html></html>", "video") == null, "og sin video");
        Pin pa = new Pin(); pa.fullUrl = "https://i.pinimg.com/736x/ab/cd/ef.jpg";
        Pin pb = new Pin(); pb.thumbUrl = "http://i.pinimg.com/236x/ab/cd/ef.jpg?x=1";
        check(PinIdentity.same(pa, pb), "same dedupe imagen");
        I18n.configure(I18n.PREF_EN, "es");
        check(I18n.t("➕ Añadir al feed").equals("➕ Add to feed"), "inglés añadir");
        I18n.configure(I18n.PREF_ES, "en");

        // v1.8.1 enlaces sin esquema + duración X/MP4
        String xUrl = "https://x.com/miensha00/status/2119869530327732250";
        check(xUrl.equals(LinkParser.extractFirstUrl("//x.com/miensha00/status/2119869530327732250")), "url //x.com normalizada");
        check(xUrl.equals(LinkParser.extractFirstUrl("x.com/miensha00/status/2119869530327732250")), "url x.com sin esquema");
        check(xUrl.equals(LinkParser.extractFirstUrl("mira esto: x.com/miensha00/status/2119869530327732250.")), "url en frase sin esquema");
        check("https://www.instagram.com/p/ABC123/".equals(LinkParser.extractFirstUrl("www.instagram.com/p/ABC123/")), "instagram sin esquema");
        check("https://cdn.example.com/a/b.gif?x=1".equals(LinkParser.extractFirstUrl("//cdn.example.com/a/b.gif?x=1")), "gif //cdn");
        check(LinkParser.extractFirstUrl("hola.esto no es enlace") == null, "texto sin enlace");
        check(LinkParser.extractFirstUrl("escribe a ana@example.com") == null, "email no es enlace");
        check("2119869530327732250".equals(LinkParser.statusId(LinkParser.extractFirstUrl("//x.com/miensha00/status/2119869530327732250"))), "status id enlace //");
        String syn = "{\"video\":{\"durationMs\":0,\"variants\":[{\"src\":\"https://video.twimg.com/tweet_video/HWtKGOmWcAASIza.mp4\"}]},\"mediaDetails\":[{\"type\":\"animated_gif\",\"video_info\":{\"variants\":[{\"bitrate\":0,\"url\":\"https://video.twimg.com/tweet_video/HWtKGOmWcAASIza.mp4\"}]}}]}";
        java.util.List<LinkParser.Variant> vars = LinkParser.parseSyndicationVariants(syn);
        check(vars.size() == 1 && vars.get(0).url.endsWith("HWtKGOmWcAASIza.mp4"), "syndication variante gif x");
        check(vars.get(0).durationMs == 0, "syndication durationMs 0 ignorada");
        check(LinkParser.parseDeclaredDurationMs("{\"durationMs\":3400}") == 3400, "durationMs declarada");
        check(LinkParser.parseDeclaredDurationMs("{\"duration\":3.4}") == 3400, "duration segundos fx");
        java.util.List<LinkParser.Variant> fx = LinkParser.parseFxTwitterVariants("{\"duration\":3.4,\"url\":\"https://video.twimg.com/tweet_video/HWtKGOmWcAASIza.mp4\"}");
        check(fx.size() == 1 && fx.get(0).durationMs == 3400, "fx variante con duración");
        check(MediaDuration.mp4DurationMs(syntheticMp4(100, 340, 51, 40)) == 3400, "mp4 mvhd 100/340 = 3.4s");
        check(MediaDuration.mp4DurationMs(syntheticMp4(0, 0, 51, 1000)) == 3400, "mp4 stts 51 muestras");
        check(MediaDuration.mp4DurationMs(new byte[]{0,0,0,1}) == 0, "mp4 basura duración 0");
        check(MediaDuration.mp4DurationMs(null) == 0, "mp4 null duración 0");
        I18n.configure(I18n.PREF_EN, "es");
        check(I18n.t("Descárgalo y añádelo con ➕ como archivo, o prueba otro enlace.").contains("Download it"), "inglés error duración");
        I18n.configure(I18n.PREF_ES, "en");
        // v1.8.1 Instagram historias/compartir
        String story = "https://www.instagram.com/stories/usuario/123456789/?igsh=abc";
        check(AddMedia.isInstagramStory(story), "historia instagram detectada");
        check("123456789".equals(AddMedia.instagramStoryId(story)), "id historia");
        check(AddMedia.instagramCandidates(story).size() == 2
                && AddMedia.instagramCandidates(story).get(1).contains("__a=1"), "candidatos historia");
        java.util.List<String> post = AddMedia.instagramCandidates("https://www.instagram.com/p/ABC123/");
        check(post.toString().contains("embed/") && post.toString().contains("media/?size=l"), "candidatos post embed/media");
        String igHtml = "{\"display_url\":\"https:\\/\\/scontent.cdninstagram.com\\/v\\/t51.2885-15\\/s1080x1080\\/foto.jpg?x=1\\u0026y=2\",\"profile_pic_url\":\"https://scontent.cdninstagram.com/v/t51.2885-19/s150x150/perfil.jpg\"}";
        check(AddMedia.extractInstagramImage(igHtml).contains("s1080x1080/foto.jpg?x=1&y=2"), "display_url instagram desescapada");
        check(AddMedia.extractInstagramImage("<meta property=\"og:image\" content=\"https://scontent.cdninstagram.com/v/t51.2885-19/s150x150/perfil.jpg\">") == null, "og perfil rechazada");
        check(AddMedia.extractInstagramVideo("{\"video_url\":\"https:\\/\\/scontent.cdninstagram.com\\/v\\/video.mp4\"}").endsWith("video.mp4"), "video_url instagram");
        check(AddMedia.looksLikeLoginWall("<a href=\"/accounts/login/?next=/stories/\">", ""), "muro login instagram");
        I18n.configure(I18n.PREF_EN, "es");
        check(I18n.t("➕ Añadir archivo").equals("➕ Add file"), "inglés añadir archivo");
        check(I18n.t("Instagram no deja ver el medio de una historia desde su enlace sin iniciar sesión en Instagram, y las historias caducan a las 24 h. Vía que sí funciona: en Instagram descarga o haz captura de la historia y compártela como imagen a Zticky, o añádela aquí con ➕ como archivo.").contains("24 hours"), "inglés historia instagram");
        I18n.configure(I18n.PREF_ES, "en");
        I18n.configure(I18n.PREF_EN, "es");
        check(I18n.t("▶  Ver GIFs animados").equals("▶  View animated GIFs"), "inglés ver gifs desde más");
        I18n.configure(I18n.PREF_ES, "en");
        check(!AddMedia.counterVisible(0) && AddMedia.counterVisible(1) && AddMedia.counterVisible(30), "contador oculto 0 visible >=1");
        check(!AddMedia.whatsappVisible(0, false) && AddMedia.whatsappVisible(1, false)
                && AddMedia.whatsappVisible(30, false), "whatsapp oculto 0 visible >=1");
        check(!AddMedia.whatsappVisible(1, true) && !AddMedia.whatsappVisible(0, true),
                "whatsapp oculto al marcar exportados");
        I18n.configure(I18n.PREF_EN, "es");
        check(I18n.t("El contador y el botón de WhatsApp solo aparecen cuando empiezas a elegir stickers o GIF.").contains("WhatsApp button only appear"), "inglés contador y whatsapp ocultos");
        I18n.configure(I18n.PREF_EN, "es");
        check(I18n.t("📌 Sigue mi tablero de stickers").equals("📌 Follow my sticker board"), "inglés sigue mi tablero");
        check(I18n.t("📌 Para que Pinterest te muestre más de 25 stickers, inicia sesión y añade a tu perfil mi tablero. Después podrás verlo entero en la app.").contains("more than 25"), "inglés aviso +25");
        check(I18n.t("Seguir en Pinterest ↗").equals("Follow on Pinterest ↗"), "inglés seguir pinterest");
        I18n.configure(I18n.PREF_ES, "en");
        // v1.8.2 GIF de X: muestreo secuencial por PTS (sin seeks)
        check(VideoSampling.stepMs(15) == 67, "paso 15fps 67ms");
        check(VideoSampling.stepMs(100) == 40, "paso mínimo 40ms");
        check(VideoSampling.normalizedPtsMs(130000, 130000) == 0, "pts edit-list a cero");
        check(VideoSampling.normalizedPtsMs(0, -130000) == 130, "pts tras dts negativo");
        check(VideoSampling.normalizedPtsMs(50000, 130000) == 0, "pts anterior recortado");
        check(VideoSampling.sampleCount(3400, 67) == 51, "muestras 3.4s a 15fps");
        // PTS reales del MP4 de X 2119869530327732250: 51 fotogramas,
        // 480x476, 15 fps, B-frames; en orden de presentación.
        long[] xPts = new long[51];
        for (int i = 0; i < xPts.length; i++) xPts[i] = Math.round(i * 3400.0 / 51);
        VideoSampling.Sampler sampler15 = new VideoSampling.Sampler(15, 3400);
        int emitted15 = 0;
        for (long pts : xPts) if (sampler15.accept(pts) > 0) emitted15++;
        check(emitted15 >= 49 && emitted15 <= 51, "x gif 15fps emite ~51: " + emitted15);
        VideoSampling.Sampler sampler12 = new VideoSampling.Sampler(12, 3400);
        int emitted12 = 0;
        for (long pts : xPts) if (sampler12.accept(pts) > 0) emitted12++;
        check(emitted12 >= 39 && emitted12 <= 42, "x gif 12fps emite ~41: " + emitted12);
        VideoSampling.Sampler sampler5 = new VideoSampling.Sampler(5, 3400);
        int emitted5 = 0;
        for (long pts : xPts) if (sampler5.accept(pts) > 0) emitted5++;
        check(emitted5 >= 16 && emitted5 <= 18, "x gif 5fps emite ~17: " + emitted5);
        VideoSampling.Sampler sparse = new VideoSampling.Sampler(15, 3400);
        check(sparse.accept(0) > 0 && sparse.accept(1000) > 0
                && sparse.emitted() == 2, "hueco sin duplicar fotograma");
        VideoSampling.Sampler capped = new VideoSampling.Sampler(15, 1000);
        int cappedEmitted = 0;
        for (long pts : xPts) if (capped.accept(pts) > 0) cappedEmitted++;
        check(cappedEmitted <= 15 && capped.done(), "tope 10s respeta cap");
        int[] fitX = VideoSampling.fitDimensions(480, 476, 480, 0);
        check(fitX[0] == 480 && fitX[1] == 476, "fit x 480x476");
        int[] fitRot = VideoSampling.fitDimensions(480, 476, 480, 90);
        check(fitRot[0] == 476 && fitRot[1] == 480, "fit rotado 476x480");
        int[] fitBig = VideoSampling.fitDimensions(1920, 1080, 480, 0);
        check(fitBig[0] == 480 && fitBig[1] == 270, "fit 1080p a 480");
        check(VideoSampling.mapDstToSrc(0, 0, 480, 476, 480, 476, 0) == 0,
                "mapa esquina sin rotar");
        int mapped90 = VideoSampling.mapDstToSrc(0, 0, 476, 480, 480, 476, 90);
        check((mapped90 >> 16) == 0 && (mapped90 & 0xFFFF) == 475,
                "mapa esquina rotada 90");
        check(VideoSampling.yuvToArgb(16, 128, 128, 0, 0) == 0xFF000000,
                "yuv negro limitado");
        check(VideoSampling.yuvToArgb(235, 128, 128, 0, 0) == 0xFFFFFFFF,
                "yuv blanco limitado");
        int yuvRed = VideoSampling.yuvToArgb(81, 90, 240, 2, 2);
        check(((yuvRed >> 16) & 0xFF) > 240 && ((yuvRed >> 8) & 0xFF) < 20
                && (yuvRed & 0xFF) < 20, "yuv rojo bt601");
        check(VideoSampling.yuvToArgb(0, 128, 128, 1, 1) == 0xFF000000,
                "yuv negro completo bt709");
        I18n.configure(I18n.PREF_EN, "es");
        check(I18n.t("Arreglado sacar GIFs de publicaciones de X: ahora el vídeo se decodifica fotograma a fotograma en orden, sin depender de que Android acierte al saltar a un instante.").contains("frame by frame"),
                "inglés gif x secuencial");
        I18n.configure(I18n.PREF_ES, "en");
        // v1.9.0 Asies: origen, mezcla, tipo único y nombre sticker
        check(Config.VERSION_NAME.equals("2.0.0")
                && Config.VERSION_CODENAME.equals("Veido")
                && Config.versionLabel().equals("2.0.0 · Veido")
                && Config.VERSION_CODENAME.matches("[A-Za-z]+"),
                "v2.0.0 Veido una palabra sin símbolos");
        check(FeedLogic.includesBoard(FeedLogic.SOURCE_BOARD)
                && !FeedLogic.includesImported(FeedLogic.SOURCE_BOARD)
                && !FeedLogic.includesBoard(FeedLogic.SOURCE_IMPORTED)
                && FeedLogic.includesImported(FeedLogic.SOURCE_IMPORTED)
                && FeedLogic.includesBoard(FeedLogic.SOURCE_ALL)
                && FeedLogic.includesImported(FeedLogic.SOURCE_ALL)
                && FeedLogic.normalizeSource(99) == FeedLogic.SOURCE_ALL,
                "origen tablero/importados/todo");
        Pin mixPin = pin("700", 3000);
        GifIndex.Item mixGif = new GifIndex.Item(); mixGif.id = "g1"; mixGif.createdAt = 2000;
        Pin mixPin2 = pin("701", 1000);
        java.util.List<Object> mixed = FeedLogic.merge(
                java.util.Arrays.asList(mixPin, mixPin2),
                java.util.Collections.singletonList(mixGif));
        check(mixed.size() == 3 && mixed.get(0) == mixPin
                && mixed.get(1) == mixGif && mixed.get(2) == mixPin2,
                "todo mezclado por fecha");
        check(FeedLogic.canSelect(false, 2, 0) && FeedLogic.canSelect(true, 2, 0)
                && FeedLogic.canSelect(true, 0, 2) && FeedLogic.canSelect(false, 0, 2),
                "carpeta mixta sin bloqueo por tipo");
        Set<String> hiddenKeys = new HashSet<>();
        hiddenKeys.add(visHoy.key());
        check(!PinVisibility.filter(feed, expReg, false, hiddenKeys).visible.contains(visHoy),
                "eliminar del feed oculta pin");
        I18n.configure(I18n.PREF_EN, "es");
        check(I18n.t("Tablero").equals("Board") && I18n.t("Importados").equals("Imported")
                && I18n.t("👁 Visualizar").equals("👁 View")
                && I18n.t("Eliminar del feed").equals("Remove from feed")
                && Config.versionLabel().contains("Veido"),
                "inglés origen visualizar Veido");
        I18n.configure(I18n.PREF_ES, "en");

        // v1.9.2 muestras MP4 sin extractor
        byte[] avcMp4 = syntheticAvcMp4();
        Mp4Samples parsed = Mp4Samples.parse(avcMp4);
        check(parsed != null && parsed.samples.size() == 3, "mp4 muestras 3");
        check(parsed != null && parsed.width == 480 && parsed.height == 476, "mp4 muestras 480x476");
        check(parsed != null && parsed.sps != null && parsed.pps != null && parsed.lengthSize == 4, "mp4 avcC sps/pps");
        check(parsed != null && parsed.samples.get(0).key && !parsed.samples.get(1).key, "mp4 keyframes stss");
        check(parsed != null && parsed.samples.get(2).ptsUs == 134000, "mp4 pts ctts "+(parsed==null?-1:parsed.samples.get(2).ptsUs));
        check(parsed != null && avcMp4[parsed.samples.get(1).offset+4] == 0x41, "mp4 offset muestra");
        check(Mp4Samples.parse(new byte[]{0,0,0,1}) == null, "mp4 basura muestras null");
        // v1.9.3 AVCC->AnnexB: keyframe SPS+PPS+NAL con start codes, sin longitudes
        byte[] annex0 = parsed==null?new byte[0]:parsed.sampleAnnexB(avcMp4, parsed.samples.get(0));
        check(annex0.length>12 && annex0[0]==0&&annex0[1]==0&&annex0[2]==0&&annex0[3]==1
            && annex0[4]==parsed.sps[0], "annexB keyframe sps primero");
        byte[] annex1 = parsed==null?new byte[0]:parsed.sampleAnnexB(avcMp4, parsed.samples.get(1));
        check(annex1.length>=5 && annex1[0]==0&&annex1[3]==1 && annex1[4]==0x41, "annexB muestra nal 0x41");
        check(parsed!=null && parsed.minPtsUs()==0, "mp4 minPts normalizado");
        byte[] csd = parsed==null?new byte[0]:Mp4Samples.annexB(parsed.sps);
        check(csd.length==parsed.sps.length+4 && csd[0]==0&&csd[1]==0&&csd[2]==0&&csd[3]==1
            && csd[4]==parsed.sps[0], "annexB csd start code 00000001");
        I18n.configure(I18n.PREF_EN, "es");
        check(I18n.t("Ver novedades en GitHub ↗").contains("GitHub"), "ingles enlace novedades");
        I18n.configure(I18n.PREF_ES, "en");
        // v1.9.4 carpeta mixta: selección sin bloqueo, total máx. 30
        check(FeedLogic.canSelect(false, 2, 5) && FeedLogic.canSelect(true, 5, 2)
                && FeedLogic.canSelect(false, 29, 0) && FeedLogic.canSelect(true, 0, 29)
                && !FeedLogic.canSelect(false, 15, 15)
                && !FeedLogic.canSelect(true, 30, 0)
                && !FeedLogic.canSelect(false, 0, 30),
                "mixta canSelect solo manda el total 30");
        MixedPackLogic.Plan two = MixedPackLogic.plan(4, 3);
        check(two.kind == MixedPackLogic.KIND_TWO_PACKS && two.packCount() == 2
                && two.staticPackSize() == 4 && two.animatedGifs == 3
                && two.posterGifs == 0 && two.leftoverPins == 0
                && two.leftoverGifs == 0, "mixta 4+3 dos paquetes mismo nombre");
        check(MixedPackLogic.plan(27, 3).packCount() == 2
                && MixedPackLogic.plan(30, 0).kind
                        == MixedPackLogic.KIND_STATIC_ONLY
                && MixedPackLogic.plan(0, 30).kind
                        == MixedPackLogic.KIND_ANIMATED_ONLY
                && MixedPackLogic.plan(1, 1).kind
                        == MixedPackLogic.KIND_INVALID
                && MixedPackLogic.plan(20, 11).kind
                        == MixedPackLogic.KIND_INVALID,
                "mixta limites 3..30 total");
        // v1.9.5: GIF nunca foto fija; tipo corto se repite animado/estático hasta 3
        for (int[] c : new int[][]{{2,2},{1,2},{2,1},{5,2},{2,10},{1,5},{2,3}}) {
            MixedPackLogic.Plan r=MixedPackLogic.plan(c[0],c[1]);
            check(r.kind==MixedPackLogic.KIND_TWO_PACKS && r.posterGifs==0
                && r.animatedGifs==c[1] && r.staticPackSize()>=3
                && r.animatedPackSize()>=3 && !r.needsChoice(),
                "gif animado real sin poster "+c[0]+"+"+c[1]);
        }
        check(MixedPackLogic.plan(5,2).repeatGifs==1
            && MixedPackLogic.plan(2,10).repeatPins==1
            && MixedPackLogic.plan(1,1).kind==MixedPackLogic.KIND_INVALID,
            "repeticion solo minimo whatsapp");
        for(int pins=0;pins<=30;pins++)for(int gifs=0;gifs<=30-pins;gifs++){
            if(pins+gifs<3)continue;MixedPackLogic.Plan r=MixedPackLogic.plan(pins,gifs);
            check(r.posterGifs==0 && (r.staticPackSize()==0||r.staticPackSize()>=3)
                && (r.animatedPackSize()==0||r.animatedPackSize()>=3),
                "exhaustivo sin poster "+pins+"+"+gifs);}
        // Kaomoji: bibliografía amplia, sin repetir hasta agotar
        check(Kaomoji.ALL.length>=120 && Kaomoji.unique(),"kaomoji bibliografia amplia unica");
        java.util.Set<String> used=new java.util.HashSet<>();java.util.Random rnd=new java.util.Random(7);
        for(int i=0;i<Kaomoji.ALL.length;i++){Kaomoji.Pick pk=Kaomoji.pick(used,rnd);
            check(!pk.cycleReset && used.add(pk.kaomoji),"kaomoji sin repetir "+i);}
        check(Kaomoji.pick(used,rnd).cycleReset,"kaomoji reinicia al agotar");
        // WebP animado validado, estático rechazado
        java.util.List<byte[]> frameChunks195=new java.util.ArrayList<>();
        frameChunks195.add(WebpMuxer.extractFrameChunks(syntheticWebp()));
        frameChunks195.add(WebpMuxer.extractFrameChunks(syntheticWebp()));
        byte[] anim=WebpMuxer.muxAnimated(frameChunks195,java.util.Arrays.asList(100,100),512,512,false);
        check(WebpMuxer.isAnimatedWebp(anim) && WebpMuxer.frameCount(anim)==2,"webp animado whatsapp valido");
        check(!WebpMuxer.isAnimatedWebp(syntheticWebp()),"webp estatico rechazado como animado");
        I18n.configure(I18n.PREF_EN,"es");
        check(I18n.t("GIF siempre animado en WhatsApp, nunca foto fija.").contains("always animated")
            && I18n.t("✓ Marcar como exportado").contains("Mark as exported"),"ingles v195");
        I18n.configure(I18n.PREF_ES,"en");
        // Cola secuencial: siguiente solo tras RESULT_OK
        check(MixedPackLogic.nextAfterResult(0, 2, true) == 1
                && MixedPackLogic.nextAfterResult(1, 2, true) == -1
                && MixedPackLogic.nextAfterResult(0, 2, false) == -1
                && MixedPackLogic.nextAfterResult(0, 1, true) == -1,
                "mixta cola tras RESULT_OK");
        // Ajustes limpios v1.9.4: FONDO sin nota, idioma sin explicación,
        // versión sin texto sobre su nombre (claves retiradas)
        check(!I18n.keys().contains("FONDO · SIEMPRE PASTEL")
                && !I18n.keys().contains("Los tonos son siempre pastel; solo cambia el ")
                && !I18n.keys().contains("Cambia al momento y se recuerda")
                && !I18n.keys().contains(
                        " · cada 1.x, nombre de un sticker del tablero de Z")
                && !I18n.keys().contains("Columnas de la rejilla")
                && !I18n.keys().contains("negro o el del sistema (siempre pastel), "),
                "ajustes sin textos explicativos retirados");
        I18n.configure(I18n.PREF_EN, "es");
        check(I18n.t("Crear carpeta mixta").equals("Create mixed folder")
                && I18n.t("FONDO").equals("BACKGROUND")
                && I18n.t("Automático").equals("Automatic")
                && I18n.t("Carpeta mixta: mezcla stickers y GIF (máx. 30 en total). WhatsApp crea dos carpetas con el mismo nombre, estática y animada; confirma dos veces.")
                        .contains("Mixed folder")
                && I18n.t("Máximo 30 en total entre stickers y GIF")
                        .contains("Maximum 30"),
                "ingles mixta y ajustes");
        I18n.configure(I18n.PREF_ES, "en");
        // v2.0.0 Veido: ventanas redondas Android moderno
        check(DialogStyle.RADIUS_DP == 32
                && DialogStyle.BUTTON_RADIUS_DP >= 99
                && DialogStyle.INPUT_RADIUS_DP >= 24
                && DialogStyle.DIM_AMOUNT > 0.3f
                && DialogStyle.DIM_AMOUNT < 0.6f
                && DialogStyle.BUTTON_MIN_HEIGHT_DP >= 52,
                "dialogos modernos esquinas velo pildora");
        check(DialogStyle.widthDp(360) == 328
                && DialogStyle.widthDp(1200) == DialogStyle.MAX_WIDTH_DP
                && DialogStyle.widthDp(20) == 0,
                "dialogos ancho margen y tope");
        check(Config.VERSION_NAME.equals("2.0.0")
                && Config.VERSION_CODENAME.equals("Veido")
                && Config.versionLabel().equals("2.0.0 · Veido"),
                "v2.0.0 Veido");
        I18n.configure(I18n.PREF_EN, "es");
        check(I18n.t("Ventanas redondas estilo Android moderno en toda la app.")
                        .contains("rounded windows")
                && I18n.t("Convirtiendo GIF").equals("Converting GIF"),
                "ingles v2.0.0 Veido");
        I18n.configure(I18n.PREF_ES, "en");
        System.out.println("OK " + checks + " checks");
    }


    private static byte[] syntheticWebp(){
        java.io.ByteArrayOutputStream b=new java.io.ByteArrayOutputStream();
        b.writeBytes("WEBP".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        b.writeBytes("VP8L".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        b.write(1);b.write(0);b.write(0);b.write(0);b.write(0x2f);b.write(0);
        byte[] body=b.toByteArray();java.io.ByteArrayOutputStream o=new java.io.ByteArrayOutputStream();
        o.writeBytes("RIFF".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        o.write(body.length);o.write(0);o.write(0);o.write(0);o.writeBytes(body);return o.toByteArray();}
    private static byte[] syntheticAvcMp4() {
        // mdat primero: 3 muestras AVCC de 6,5,5 bytes en un chunk
        byte[] mdatBody = {0,0,0,2,0x65,1, 0,0,0,1,0x41, 0,0,0,1,0x41};
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        writeBox(out,"ftyp",new byte[]{'i','s','o','5',0,0,2,0,'i','s','o','6'});
        int mdatOffset = out.size() + 8;
        writeBox(out,"mdat",mdatBody);
        java.io.ByteArrayOutputStream moov=new java.io.ByteArrayOutputStream();
        java.io.ByteArrayOutputStream trak=new java.io.ByteArrayOutputStream();
        java.io.ByteArrayOutputStream mdia=new java.io.ByteArrayOutputStream();
        java.io.ByteArrayOutputStream hdlr=new java.io.ByteArrayOutputStream();
        writeU32(hdlr,0);writeU32(hdlr,0);for(char c:"vide".toCharArray())hdlr.write(c);writeU32(hdlr,0);
        writeBox(mdia,"hdlr",hdlr.toByteArray());
        java.io.ByteArrayOutputStream mdhd=new java.io.ByteArrayOutputStream();
        writeU32(mdhd,0);writeU32(mdhd,0);writeU32(mdhd,0);writeU32(mdhd,1000);writeU32(mdhd,200);
        writeBox(mdia,"mdhd",mdhd.toByteArray());
        java.io.ByteArrayOutputStream minf=new java.io.ByteArrayOutputStream();
        java.io.ByteArrayOutputStream stbl=new java.io.ByteArrayOutputStream();
        // stsd avc1 480x476 + avcC
        java.io.ByteArrayOutputStream avcC=new java.io.ByteArrayOutputStream();
        avcC.write(1);avcC.write(0x64);avcC.write(0);avcC.write(0x1f);avcC.write(0xff);
        avcC.write(0xe1);avcC.write(0);avcC.write(3);avcC.write(0x67);avcC.write(0x64);avcC.write(0x1f);
        avcC.write(1);avcC.write(0);avcC.write(2);avcC.write(0x68);avcC.write(0xee);
        java.io.ByteArrayOutputStream avc1=new java.io.ByteArrayOutputStream();
        for(int i=0;i<24;i++)avc1.write(0);
        avc1.write(480>>8);avc1.write(480&255);avc1.write(476>>8);avc1.write(476&255);
        for(int i=0;i<50;i++)avc1.write(0);
        writeBox(avc1,"avcC",avcC.toByteArray());
        java.io.ByteArrayOutputStream stsd=new java.io.ByteArrayOutputStream();
        writeU32(stsd,0);writeU32(stsd,1);writeBox(stsd,"avc1",avc1.toByteArray());
        writeBox(stbl,"stsd",stsd.toByteArray());
        java.io.ByteArrayOutputStream stts=new java.io.ByteArrayOutputStream();
        writeU32(stts,0);writeU32(stts,1);writeU32(stts,3);writeU32(stts,67);
        writeBox(stbl,"stts",stts.toByteArray());
        java.io.ByteArrayOutputStream ctts=new java.io.ByteArrayOutputStream();
        writeU32(ctts,0);writeU32(ctts,1);writeU32(ctts,3);writeU32(ctts,0);
        // pts muestra2 = 134-1? dts 134, ctts 0 -> ajusta abajo con delta 67: 0,67,134
        writeBox(stbl,"ctts",ctts.toByteArray());
        java.io.ByteArrayOutputStream stss=new java.io.ByteArrayOutputStream();
        writeU32(stss,0);writeU32(stss,1);writeU32(stss,1);
        writeBox(stbl,"stss",stss.toByteArray());
        java.io.ByteArrayOutputStream stsc=new java.io.ByteArrayOutputStream();
        writeU32(stsc,0);writeU32(stsc,1);writeU32(stsc,1);writeU32(stsc,3);writeU32(stsc,1);
        writeBox(stbl,"stsc",stsc.toByteArray());
        java.io.ByteArrayOutputStream stsz=new java.io.ByteArrayOutputStream();
        writeU32(stsz,0);writeU32(stsz,0);writeU32(stsz,3);writeU32(stsz,6);writeU32(stsz,5);writeU32(stsz,5);
        writeBox(stbl,"stsz",stsz.toByteArray());
        java.io.ByteArrayOutputStream stco=new java.io.ByteArrayOutputStream();
        writeU32(stco,0);writeU32(stco,1);writeU32(stco,mdatOffset);
        writeBox(stbl,"stco",stco.toByteArray());
        writeBox(minf,"stbl",stbl.toByteArray());
        writeBox(mdia,"minf",minf.toByteArray());
        writeBox(trak,"mdia",mdia.toByteArray());
        writeBox(moov,"trak",trak.toByteArray());
        writeBox(out,"moov",moov.toByteArray());
        return out.toByteArray();
    }
    private static byte[] syntheticMp4(int mvScale, int mvUnits, int samples, int sampleDelta) {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        writeBox(out, "ftyp", new byte[]{'i','s','o','5',0,0,2,0,'i','s','o','6','m','p','4','1'});
        java.io.ByteArrayOutputStream moov = new java.io.ByteArrayOutputStream();
        java.io.ByteArrayOutputStream mvhd = new java.io.ByteArrayOutputStream();
        writeU32(mvhd, 0); writeU32(mvhd, 0); writeU32(mvhd, 0);
        writeU32(mvhd, mvScale); writeU32(mvhd, mvUnits);
        writeBox(moov, "mvhd", mvhd.toByteArray());
        java.io.ByteArrayOutputStream trak = new java.io.ByteArrayOutputStream();
        java.io.ByteArrayOutputStream mdia = new java.io.ByteArrayOutputStream();
        java.io.ByteArrayOutputStream mdhd = new java.io.ByteArrayOutputStream();
        writeU32(mdhd, 0); writeU32(mdhd, 0); writeU32(mdhd, 0);
        writeU32(mdhd, 15000); writeU32(mdhd, mvUnits == 0 ? 0 : 51000);
        writeBox(mdia, "mdhd", mdhd.toByteArray());
        java.io.ByteArrayOutputStream minf = new java.io.ByteArrayOutputStream();
        java.io.ByteArrayOutputStream stbl = new java.io.ByteArrayOutputStream();
        java.io.ByteArrayOutputStream stts = new java.io.ByteArrayOutputStream();
        writeU32(stts, 0); writeU32(stts, 1); writeU32(stts, samples); writeU32(stts, sampleDelta);
        writeBox(stbl, "stts", stts.toByteArray());
        writeBox(minf, "stbl", stbl.toByteArray());
        writeBox(mdia, "minf", minf.toByteArray());
        writeBox(trak, "mdia", mdia.toByteArray());
        writeBox(moov, "trak", trak.toByteArray());
        writeBox(out, "moov", moov.toByteArray());
        return out.toByteArray();
    }
    private static void writeBox(java.io.ByteArrayOutputStream out, String type, byte[] body) {
        writeU32(out, body.length + 8);
        for (int i = 0; i < 4; i++) out.write(type.charAt(i));
        out.write(body, 0, body.length);
    }
    private static void writeU32(java.io.ByteArrayOutputStream out, long v) {
        out.write((int) (v >>> 24) & 0xFF); out.write((int) (v >>> 16) & 0xFF);
        out.write((int) (v >>> 8) & 0xFF); out.write((int) v & 0xFF);
    }
    /** Meme sintético: fondo claro, bloque oscuro, círculo de color, texto falso. */
    private static int[] syntheticMeme(int w, int h, int noise) {
        int[] px = new int[w * h];
        java.util.Random rnd = new java.util.Random(42);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                double fx = (double) x / w;
                double fy = (double) y / h;
                int r = 240, g = 238, b = 230;
                if (fy < 0.22) { r = 40; g = 40; b = 48; }              // banda superior
                double dx = fx - 0.68, dy = fy - 0.55;
                if (dx * dx + dy * dy < 0.045) { r = 220; g = 70; b = 60; } // círculo rojo
                if (fx > 0.08 && fx < 0.45 && fy > 0.38 && fy < 0.78
                        && ((int) (fy * 24) % 2 == 0)) { r = 30; g = 30; b = 30; } // líneas texto
                if (fy > 0.86) { r = 90; g = 160; b = 220; }            // banda inferior azul
                if (noise > 0) {
                    int n = rnd.nextInt(noise * 2 + 1) - noise;
                    r = clamp(r + n); g = clamp(g + n); b = clamp(b + n);
                }
                px[y * w + x] = 0xFF000000 | (r << 16) | (g << 8) | b;
            }
        }
        return px;
    }

    /** Imagen sintética distinta: degradado verde con diagonal. */
    private static int[] syntheticOther(int w, int h) {
        int[] px = new int[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                double fx = (double) x / w;
                double fy = (double) y / h;
                int r = (int) (40 + 120 * fy);
                int g = (int) (180 - 80 * fx);
                int b = 60;
                if (Math.abs(fx - fy) < 0.06) { r = 250; g = 240; b = 120; }
                px[y * w + x] = 0xFF000000 | (r << 16) | (g << 8) | b;
            }
        }
        return px;
    }

    /** Encaja la imagen centrada en un lienzo transparente, como un sticker. */
    private static int[] embedTransparent(int[] src, int sw, int sh,
                                          int cw, int ch) {
        int[] out = new int[cw * ch]; // transparente
        double scale = Math.min((double) (cw - 32) / sw, (double) (ch - 32) / sh);
        int dw = (int) Math.round(sw * scale);
        int dh = (int) Math.round(sh * scale);
        int ox = (cw - dw) / 2;
        int oy = (ch - dh) / 2;
        for (int y = 0; y < dh; y++) {
            for (int x = 0; x < dw; x++) {
                int sx = x * sw / dw;
                int sy = y * sh / dh;
                out[(oy + y) * cw + (ox + x)] = src[sy * sw + sx];
            }
        }
        return out;
    }

    private static int clamp(int v) {
        return Math.max(0, Math.min(255, v));
    }
}
