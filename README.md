# Z_stickers

**Convierte un tablero de Pinterest en carpetas de stickers de WhatsApp, y enlaces de Twitter/X o GIF en stickers animados, desde el móvil y sin apps intermediarias.**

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
- **Modo GIF** (v1.1.0): el globo de modo encima del de WhatsApp alterna entre stickers y GIF. En modo GIF pegas un enlace —un post de **Twitter/X con GIF/vídeo**, un `.gif`, un `.mp4` o un `.webm`— o compartes el enlace a la app desde X, y se convierte en el móvil a sticker animado y queda guardado en tu biblioteca GIF local. La rejilla los muestra animados, con su duración, y se seleccionan igual que los stickers. Pulsación larga para borrar un GIF de la biblioteca.
- **Carpetas animadas**: WhatsApp no mezcla estáticos y animados, así que las carpetas de GIF van separadas (WebP animado 512×512, máx. 500 KB y 10 s por sticker, tray estático). La conversión usa una escalera adaptativa de fps/calidad/tamaño hasta cumplir el límite, sin librerías nativas: cada frame se codifica como WebP estático con Android y un muxer propio en Java (`WebpMuxer.java`) los envuelve como WebP animado. El decodificador GIF también es propio (`GifDecoder.java`).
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
| Nombre propuesto al crear una carpeta animada | `Config.java`, constante `DEFAULT_GIF_PACK_NAME` | Por defecto `BOARD_SLUG + " GIF de " + PUBLISHER`. |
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

## Estado de Pinterest y sus APIs (diciembre de 2026)

Por qué a veces la app se queda en 25 stickers, explicado sin rodeos: no es un fallo de la app, es Pinterest cerrando el acceso anónimo a propósito.

- **Sin iniciar sesión, solo 25 pines.** Pinterest está desplegando un bloqueo para visitantes no logueados: la página de un tablero solo trae los primeros 25 pines y corta la paginación aunque el tablero tenga cientos. Esos 25 son los mismos que devuelve el RSS público del tablero, que tampoco pagina: 25 recientes y nada más.
- **La API interna de su web devuelve 403.** La web de Pinterest carga los datos con endpoints internos no documentados (`/resource/...`). Sin las cabeceras exactas de su web, o si la petición huele a automatización, responde 403 de forma intermitente. La app reintenta con las cabeceras completas y cambiando entre `www.pinterest.com` y `es.pinterest.com`, pero esa vía anónima está diseñada para cortarse y puede desaparecer sin aviso.
- **La API oficial v5 no sirve para cuentas personales.** Desde el 14 de septiembre de 2026, las apps nuevas reciben `403 PINNER_DATA_ACCESS_DENIED` al leer tableros y pines de cuentas personales, incluso los de la propia cuenta que autorizó la app. Pinterest lo confirmó en su comunidad oficial: ese acceso queda para cuentas business y apps registradas antes de esa fecha. Convertir la cuenta a business es gratis y reversible, pero exige registro de app, revisión manual sin plazo garantizado y gestionar tokens OAuth, desproporcionado para una app personal de stickers.
- **Con sesión sí pagina.** Verificado en diciembre de 2026 con la sesión del dueño del tablero: con la cuenta iniciada, el tablero pagina más allá de los 25 sin muro ni 403. Por eso la app ofrece conectar tu cuenta de Pinterest una vez dentro de la propia app si la carga anónima se corta; solo quedan las cookies de sesión en tu móvil, nunca en este repo ni en la APK.
- **Ojo con los términos:** Pinterest prohíbe el scraping automatizado en sus términos y en sus guías para desarrolladores. Usar tu propia sesión en tu propia app es tu decisión, pero el riesgo si Pinterest marca la actividad como bot es un bloqueo temporal o la desactivación de la cuenta. Ritmo humano, pocas peticiones y solo lectura de tu propio tablero reducen ese riesgo, no lo eliminan.
- **Vía recomendada a futuro: catálogo propio.** Exportar el tablero una vez con tu sesión, generar un índice JSON alojado en este repo y que la app lea de ahí, usando el RSS para detectar pines nuevos entre exportaciones. Cero 403, cero coste y sin exponer la cuenta cada vez que abres la app; a cambio, el catálogo se actualiza por tandas y no en vivo.

Fuentes: [comunidad oficial de Pinterest sobre `PINNER_DATA_ACCESS_DENIED`](https://community.pinterest.biz/t/understanding-the-pinner-data-access-denied-access-error/51738), [términos de servicio](https://policy.pinterest.com/en-gb/terms-of-service), [guías para desarrolladores](https://policy.pinterest.com/en-gb/developer-guidelines) y [widgets oficiales](https://developers.pinterest.com/docs/web-features/widgets/) (el de tablero muestra hasta 50 pines, pero no da datos para crear stickers).

## Limitaciones honestas

- La paginación más allá de los 25 pines recientes usa una vía **no oficial** de la web de Pinterest y puede cortarse con 403, como se explica en la sección anterior. El RSS de recientes y la caché local quedan como red de seguridad, y conectar tu cuenta dentro de la app es la salida cuando la vía anónima se corta.
- Resolver enlaces de Twitter/X usa vías públicas no oficiales (el endpoint syndication del widget de X, con api.fxtwitter.com y raspado de la página como respaldo), sin cuenta ni claves: puede romperse si X las cambia, y los posts privados no se pueden importar. Los enlaces directos `.gif`/`.mp4`/`.webm` no dependen de eso.
- Un GIF/vídeo de más de 10 s se recorta a 10 s, que es el máximo de WhatsApp por sticker animado.
- Las imágenes de los pines son de terceros: esto es para **uso personal**, no para vender ni publicar paquetes comercialmente.
- WhatsApp siempre te pedirá confirmar la adición de cada carpeta; ninguna app puede saltarse eso.
- Sin probar en todos los móviles: si algo falla en el tuyo, abre un issue con el modelo y la versión de Android.

## Estructura

```
AndroidManifest.xml        paquete, label, icono, provider de WhatsApp
build.sh                   compilación sin Gradle
src/es/z/memestickers/
  Config.java              ← personalización: tablero, firma, nombre por defecto
  MainActivity.java        interfaz (rejilla, filtros, globos, panel, modo GIF)
  PinterestClient.java     RSS + paginación del tablero
  PinStore.java            caché local de pines
  ImageLoader.java         miniaturas con caché
  PackStore.java           creación de paquetes WebP (estáticos y animados)
  LinkParser.java          parseo de enlaces X/directos y variantes de vídeo
  GifImporter.java         resolución X, descarga y conversión a sticker animado
  GifDecoder.java          decodificador GIF89a propio en Java
  WebpMuxer.java           muxer WebP animado propio en Java (sin nativos)
  GifLibrary.java          biblioteca GIF local (files/gifs/)
  GifIndex.java            índice JSON de la biblioteca
  StickerContentProvider.java  puente oficial con WhatsApp
res/                       icono vectorial y tema oscuro
docs/                      imágenes y texto de publicación
```

## Licencia

MIT. Úsala, cámbiala y hazla tuya.

— Z
