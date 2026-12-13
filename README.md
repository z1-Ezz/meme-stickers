# meme_ Stickers

**Convierte un tablero de Pinterest en carpetas de stickers de WhatsApp, desde el móvil y sin apps intermediarias.**

Trabajo de **Musse** creado para **Z** · firmado por **Z**.

![meme_ Stickers en un Pixel 8 Pro](docs/images/hero.svg)

> Las imágenes de este README son mockups fieles de la interfaz dentro de un marco tipo Pixel 8 Pro, no capturas de un móvil físico.

<p align="center">
  <img src="docs/images/01-seleccion.svg" width="240" alt="Selección de pines sin nombres, con filtros por día">
  <img src="docs/images/02-cargar-mas.svg" width="240" alt="Carga de más pines del tablero con contador y progreso">
  <img src="docs/images/03-crear-carpeta.svg" width="240" alt="Panel para crear una carpeta de stickers con nombre">
</p>

## Qué hace

Tenía un tablero de Pinterest lleno de memes de reacción y quería usarlos como stickers de WhatsApp sin descargar imágenes una a una ni pasar por apps de terceros. Esta app hace justo eso:

- **Rejilla directa, sin cabecera**: abre en los filtros por día (Todo / Hoy / Ayer / Últimos 7 días) y la rejilla de pines. Sin nombres: solo la imagen, una etiquetita con la fecha y un tick rojo mate al seleccionar (máximo 30).
- **Cargar muchos más pines cuando tú lo pidas**: fila inferior muy compacta con contador, barrita de progreso y botones `+50` y `Todo`. Pagina el tablero entero de 50 en 50, con cancelación, deduplicación y caché local: lo cargado queda guardado en el móvil y la siguiente vez solo pide lo nuevo.
- **Globo flotante de WhatsApp** a la derecha, con el número de stickers seleccionados. Al pulsarlo sube el panel **«Crear nueva carpeta»**: pones el nombre y se crea el paquete.
- **Exportación directa a WhatsApp** por la vía oficial de Android (ContentProvider + intent `ENABLE_STICKER_PACK`): cada carpeta lleva de 3 a 30 stickers en WebP 512×512 transparente y menos de 100 KB, con su icono tray 96×96. WhatsApp te pide confirmar la adición, como siempre.
- **Arranque rápido**: los 25 pines más recientes llegan por el RSS público del tablero. Si Pinterest corta la paginación sin sesión, la app ofrece conectar tu cuenta de Pinterest una vez dentro de la propia app (WebView; solo quedan las cookies de sesión en tu móvil, sin guardar credenciales).

## Instalar

- Si hay una APK en la pestaña **Releases** de este repositorio, descárgala, ábrela en tu Android y permite instalar desde esa fuente cuando el sistema lo pida (normal fuera de Google Play).
- O compílala tú mismo, que es lo recomendable si vas a personalizarla (ver abajo).

Requisitos: Android 8.0 (API 26) o superior y WhatsApp instalado.

## Compilar

Sin Gradle: un script con `aapt2` + `javac` + `d8` + `zipalign` + `apksigner`.

```bash
OUT=./meme-stickers.apk ./build.sh
```

- Necesita JDK 17, platform android-34 y build-tools 34. Si no los encuentra, el script descarga un toolchain mínimo en `./toolchain/`.
- La primera vez genera tu clave de firma en `./signing/`. **Guárdala**: sin ella no podrás instalar actualizaciones encima de la app ya instalada. Nunca la subas a un repositorio (el `.gitignore` ya la excluye).

## Personalizar

Todo lo importante está en un solo sitio o en archivos sueltos y obvios. Desglosado:

### a) Nombre de la app

| Qué | Dónde | Cómo |
|---|---|---|
| Nombre en el launcher | `AndroidManifest.xml`, atributo `android:label="meme_ Stickers"` en `<application>` | Cambia el texto entre comillas. |
| Nombre propuesto al crear una carpeta | `src/es/z/memestickers/Config.java`, constante `DEFAULT_PACK_NAME` | Por defecto se compone como `BOARD_SLUG + " de " + PUBLISHER`; pon el texto que quieras. |
| Autor que WhatsApp muestra en cada carpeta | `Config.java`, constante `PUBLISHER` | Cambia `"Z"` por tu firma. |

Aviso: cambiar el **paquete** (`package="es.z.memestickers"` en `AndroidManifest.xml`, la carpeta `src/es/z/memestickers/` y las authorities del provider, ver apartado d) crea una app distinta para Android: se instalará al lado de la anterior y WhatsApp tratará sus carpetas como paquetes nuevos. Si solo quieres otro nombre visible, toca solo el `android:label`.

### b) Icono

El icono es un adaptive icon vectorial:

- **Dibujo**: `res/drawable/ic_launcher_foreground.xml` — vector de 108×108 dp (globo verde `#25d366`, teléfono blanco y acento rojo mate `#a63d3d`). Sustitúyelo por tu propio vector con el mismo nombre de archivo y no hay que tocar nada más.
- **Adaptive icon**: `res/mipmap-anydpi-v26/ic_launcher.xml` e `ic_launcher_round.xml` combinan fondo y primer plano. El fondo es `@color/bg`, definido en `res/values/styles.xml` (`#141114`); cambia ese color o apunta `<background>` a otro drawable.
- **¿Prefieres PNG?** Borra la carpeta `res/mipmap-anydpi-v26/` y deja `ic_launcher.png` e `ic_launcher_round.png` en `res/mipmap-mdpi/`, `res/mipmap-hdpi/`, `res/mipmap-xhdpi/`, `res/mipmap-xxhdpi/` y `res/mipmap-xxxhdpi/` (48, 72, 96, 144 y 192 px). El manifest ya apunta a `@mipmap/ic_launcher` y `@mipmap/ic_launcher_round`.

### c) Tablero de Pinterest

Un solo sitio: `src/es/z/memestickers/Config.java`.

```java
public static final String PINTEREST_USERNAME = "zz0ne";  // usuario dueño del tablero, sin la arroba
public static final String BOARD_SLUG = "meme_";          // tramo del tablero en la URL
```

De esas dos constantes se derivan solas todas las URLs que usa la app:

- Página del tablero: `https://www.pinterest.com/<usuario>/<tablero>/`
- RSS de recientes: `https://www.pinterest.com/<usuario>/<tablero>.rss`
- Paginación completa: recursos `BoardResource` (para resolver el tablero y su total de pines) y `BoardFeedResource` (páginas de 50 con cursor) de la web de Pinterest.
- Detección de sesión iniciada y URL de login del WebView.

Requisitos: el tablero debe ser **público**. Los 25 recientes llegan sin sesión por RSS; para paginar el tablero entero, Pinterest puede cortar sin sesión, y entonces la app te ofrece conectar tu cuenta dentro de la app una vez.

### d) Colores, paquete y autoridad de WhatsApp

- **Colores de la interfaz**: constantes `COL_*` al principio de `src/es/z/memestickers/MainActivity.java` (fondo, superficie, borde, texto, rojo mate, verdes de WhatsApp). El fondo y el acento del tema también están en `res/values/styles.xml` (`bg` y `accent`); cambia ambos sitios si quieres coherencia total.
- **Paquete y autoridad**: `package` en `AndroidManifest.xml`, `android:authorities="es.z.memestickers.stickercontentprovider"` en el `<provider>` del manifest y la misma cadena en `src/es/z/memestickers/StickerContentProvider.java`. Si cambias el paquete, toca las tres cosas y renombra la carpeta de fuentes en consecuencia.

## Limitaciones honestas

- La paginación más allá de los 25 pines recientes usa una vía **no oficial** de la web de Pinterest: puede cambiar o bloquearse en cualquier momento. El RSS de recientes y la caché local quedan como red de seguridad.
- Las imágenes de los pines son de terceros: esto es para **uso personal**, no para vender ni publicar paquetes comercialmente.
- WhatsApp siempre te pedirá confirmar la adición de cada carpeta; ninguna app puede saltarse eso.
- Sin probar en todos los móviles: si algo falla en el tuyo, abre un issue con el modelo y la versión de Android.

## Estructura

```
AndroidManifest.xml        paquete, label, icono, provider de WhatsApp
build.sh                   compilación sin Gradle
src/es/z/memestickers/
  Config.java              ← personalización: tablero, firma, nombre por defecto
  MainActivity.java        interfaz (rejilla, filtros, globo, panel)
  PinterestClient.java     RSS + paginación del tablero
  PinStore.java            caché local de pines
  ImageLoader.java         miniaturas con caché
  PackStore.java           creación de paquetes WebP
  StickerContentProvider.java  puente oficial con WhatsApp
res/                       icono vectorial y tema oscuro
docs/                      imágenes y texto de publicación
```

## Licencia

MIT. Úsala, cámbiala y hazla tuya.

— Z
