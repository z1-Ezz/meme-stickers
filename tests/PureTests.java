import es.z.memestickers.Appearance;
import es.z.memestickers.BoardInfoParser;
import es.z.memestickers.Config;
import es.z.memestickers.I18n;
import es.z.memestickers.CachePolicy;
import es.z.memestickers.ExportedIds;
import es.z.memestickers.GifIndex;
import es.z.memestickers.BoardListLogic;
import es.z.memestickers.BoardListParser;
import es.z.memestickers.BoardRef;
import es.z.memestickers.LocalFiles;
import es.z.memestickers.LoginUrlGuard;
import es.z.memestickers.LogoCrop;
import es.z.memestickers.Pin;
import es.z.memestickers.PinMerge;
import es.z.memestickers.PinVisibility;
import es.z.memestickers.UpdateCheck;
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

        // Ejemplo: único tablero concreto, nunca precargado por defecto
        BoardRef ejemplo = BoardRef.exampleBoard();
        check(ejemplo.isValid() && ejemplo.pageUrl().contains("/meme_/"),
                "ejemplo meme_ enlazado");
        check(!new BoardRef("", "", "").isValid(), "sin tablero no válido");
        check(!ejemplo.sameBoard(meme), "ejemplo no es el tablero elegido");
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
                feed, expReg, false, 0, hoy0);
        check(ocultas.visible.size() == 2
                && ocultas.visible.contains(visHoy)
                && ocultas.visible.contains(locVis),
                "exportadas ocultas: solo visibles en el feed");
        check(ocultas.hiddenExported == 3
                && ocultas.exportedInFilter == 3,
                "exportadas ocultas: contador de ocultas");
        PinVisibility.Result solo = PinVisibility.filter(
                feed, expReg, true, 0, hoy0);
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
                feed, expReg, false, 1, hoy0);
        check(hoyOcultas.visible.size() == 2
                && hoyOcultas.hiddenExported == 2,
                "filtro hoy + exportadas ocultas combinados");
        PinVisibility.Result ayerSolo = PinVisibility.filter(
                feed, expReg, true, 2, hoy0);
        check(ayerSolo.visible.size() == 1
                && ayerSolo.visible.contains(expAyer),
                "filtro ayer + solo exportadas");
        PinVisibility.Result hoySolo = PinVisibility.filter(
                feed, expReg, true, 1, hoy0);
        check(hoySolo.visible.size() == 2
                && hoySolo.visible.contains(expHoy)
                && hoySolo.visible.contains(locExp),
                "filtro hoy + solo exportadas, local incluida");
        PinVisibility.Result semanaSolo = PinVisibility.filter(
                feed, expReg, true, 3, hoy0);
        check(semanaSolo.visible.size() == 3,
                "filtro 7 días + solo exportadas");
        check(PinVisibility.filter(null, expReg, false, 0, hoy0)
                .visible.isEmpty(), "filtrado null seguro");
        check(PinVisibility.filter(feed, null, false, 0, hoy0)
                .visible.size() == 5, "sin registro feed normal completo");
        check(PinVisibility.filter(feed, null, true, 0, hoy0)
                .visible.isEmpty(), "sin registro solo exportadas vacío");
        PinVisibility.Result semanaOcultas = PinVisibility.filter(
                feed, expReg, false, 3, hoy0);
        check(semanaOcultas.visible.size() == 2
                && semanaOcultas.hiddenExported == 3
                && semanaOcultas.exportedInFilter == 3,
                "filtro 7 días + exportadas ocultas combinados");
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
                    many, manyReg, true, 0, hoy0);
            check(exact.visible.size() == n
                    && exact.exportedInFilter == n
                    && exact.nonExportedInFilter == 11,
                    "solo exportadas conteo exacto " + n);
            check(PinVisibility.filter(many, manyReg, false, 0, hoy0)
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
        check(Config.VERSION_NAME.equals("1.7.0"), "versión config");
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
        check(Config.VERSION_NAME.equals("1.7.0"), "versión 1.7.0");

        System.out.println("OK " + checks + " checks");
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
