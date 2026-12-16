# Zticky

**Convierte un tablero de Pinterest en carpetas de stickers de WhatsApp, y enlaces de Twitter/X o GIF en stickers animados, desde el móvil y sin apps intermediarias.**

Trabajo de **Musse** creado para **Z** · firmado por **Z**.

## Capturas

> Imágenes actualizadas a **Zticky v2.0.0 Veido**: renders fieles generados desde la interfaz/código actual, no capturas de un móvil físico.

<p align="center">
  <img src="docs/images/01-seleccion.svg" width="240" alt="Zticky v2.0.0 Veido, pantalla principal pastel: globito de opciones, Tablero Importados Todo, Exportadas y botón más">
  <img src="docs/images/02-cargar-mas.svg" width="240" alt="Zticky v2.0.0 Veido, pantalla Tus tableros: buscador, tarjetas con portada y tablero en uso marcado">
  <img src="docs/images/03-crear-carpeta.svg" width="240" alt="Zticky v2.0.0 Veido, panel para crear una carpeta de stickers con nombre y añadirla a WhatsApp">
</p>
<p align="center">
  <img src="docs/images/04-barra-lateral.svg" width="240" alt="Zticky v2.0.0 Veido, barra lateral simple con rueda de ajustes, accesos rápidos, globitos Ayuda, Compartir, Reportar y Apoyar, y apartado legal pequeñito">
  <img src="docs/images/05-ajustes.svg" width="240" alt="Zticky v2.0.0 Veido, Ajustes: idioma automático, español o inglés, fondo blanco, negro o sistema siempre pastel, stickers por pantalla, modificar logo, actualizar, caché y documento legal">
  <img src="docs/images/06-ayuda.svg" width="240" alt="Zticky v2.0.0 Veido, Ayuda: infografía pastel de cómo funciona la app">
</p>

## Qué hace

- **v2.0.0 Veido**: todas las ventanas y diálogos —convirtiendo GIF, añadir enlace, configuración, avisos y pantallas propias— con **estilo redondo de Android moderno**: esquinas grandes de 32 dp, fondo atenuado, botones píldora, campos redondeados y filas de menú altas, adaptado al fondo blanco/negro/sistema. Nombre de un sticker del tablero `meme_`, una sola palabra.

- **v1.9.5 Asies**: un GIF llega a WhatsApp **animado de verdad, nunca como foto fija** (validación VP8X/ANIM/ANMF, 512×512, ≤500 KB antes de crear el paquete animado; si un tipo tiene 1-2, se repite ese mismo tipo hasta el mínimo de 3 conservando el movimiento). Cada carpeta nueva lleva en el nombre un **kaomoji aleatorio** de una bibliografía amplia incorporada, sin repetir hasta agotarla. Al seleccionar stickers/GIF aparecen **Eliminar del feed** y **✓ Marcar como exportado** en bloque.
- **v1.9.4 Asies — carpeta mixta**: la selección ya no bloquea mezclar stickers estáticos y GIF (contador total N/30, máximo 30 entre los dos tipos; **👁 Visualizar** los muestra mezclados). WhatsApp sigue sin mezclar tipos dentro de un paquete, así que al exportar con ambos tipos ≥3 se crean **dos carpetas con el mismo nombre** y se añaden en secuencia: primero la estática y, tras confirmarla en WhatsApp, la animada (confirmación dos veces; el panel lo explica antes). Si un tipo tiene 1-2 y el otro ≥3, un diálogo ofrece convertir los GIF a foto fija (póster) —solo los necesarios si el resto animado sigue ≥3—, exportar solo el tipo válido dejando el otro seleccionado, o cancelar; nunca se rellena repitiendo. Si ambos tipos tienen <3 pero el total es ≥3, va una sola carpeta estática con los GIF como póster. Si cancelas en WhatsApp, nada se marca exportado ni se deselecciona, y la carpeta animada pendiente se ofrece antes de lanzarla. Barra lateral parcial (72 % del ancho, se ve la pantalla principal detrás con velo ligero), ajustes sin textos redundantes (**FONDO** con sus opciones sin nota, **🌐 Idioma / Language** sin explicación, versión sin texto sobre su nombre) y novedades de actualización muy reducidas (3 puntos + enlace a GitHub). Optimización: sin decodificar dos veces el mismo GIF al hacer scroll, sin repintar el botón de WhatsApp al cambiar el contador y diccionario ES/EN sin duplicados.
- **v1.9.3 Asies**: decodificación MediaCodec síncrona clásica sin callbacks, software primero, muestras AVCC convertidas a Annex B con SPS/PPS en keyframe y PTS normalizados.
- **v1.9.2 Asies**: GIF de X parseando muestras H.264 del MP4 sin MediaExtractor (en Pixel SDK 37 el extractor no veía pista de vídeo) y botones inferiores con margen seguro mayor.
- **v1.9.1 Asies**: parche GIF de X (Surface/ImageReader, códec software, remux sin edit-list, fotogramas por índice, diagnóstico copiable) y botones inferiores elevados con insets.
- **v1.9.0 Asies** (nombre de sticker del tablero `meme_` de Z; desde ahora cada versión 1.x lleva nombre de un sticker de ese tablero, una sola palabra, como los dulces de Android): arriba **Tablero / Importados / Todo** compacto y sin descripción, sin filtro por fecha —se ve todo—; **Todo** mezcla tablero, importados y GIF, y el menú ➕ ya no lleva «mostrar GIF». Al seleccionar aparece **👁 Visualizar**: elegidos en grande (1 a 30), adelante/atrás, ✕ abajo para cerrar y botones **Deseleccionar**, **Ya exportado** y **Eliminar del feed**. Optimización: clave de pin y estado exportado cacheados, orden 1..30 O(1), renumerado solo en celdas visibles y sin barra de enlace ni adaptadores separados.

Tenía un tablero de Pinterest lleno de memes de reacción y quería usarlos como stickers de WhatsApp sin descargar imágenes una a una ni pasar por apps de terceros. Esta app hace justo eso:

- **Interfaz pastel redondita** (v1.6.0): colores pastel siempre, botones píldora redondos, origen compacto Tablero / Importados / Todo y rejilla de 2-4 columnas (stickers por pantalla en Ajustes). Sin nombres: solo la imagen, fecha pequeña y tick al seleccionar (máximo 30). Bienvenida solo la primera vez y novedades tras cada actualización. La **barra lateral** es simple, solo accesos rápidos (tablero, Pinterest, carpeta local, refrescar feed y **📌 Sigue mi tablero de stickers**), con globitos pequeñitos de **Ayuda**, **Compartir**, **Reportar** y **☕ Apoyar** abajo y el apartado legal en cursiva pequeñita enlazado al documento completo en GitHub. La rueda **⚙ Ajustes** (con puntito si hay actualización) reúne **FONDO** (**blanco / negro / sistema**), **🌐 Idioma / Language** sin explicación, stickers por pantalla, **Modificar logo** (acceso directo fijado con un sticker recortado en redondo; el logo de Zticky sigue en el cajón de apps), **Actualizar** y la caché, sin duplicar nada de la barra. «Tus tableros» usa el tablero en uso como respaldo si la cuenta aún no se descubrió tras actualizar, y distingue sesión caducada, límite de Pinterest, red y respuesta no reconocida, con diagnóstico copiable sin cookies.
- **GIF de X decodificado en orden** (v1.8.2): los GIF de X son MP4 H.264 con B-frames, edit-list y DTS inicial negativo; pedir fotogramas sueltos por tiempo (`getFrameAtTime(OPTION_CLOSEST)`) devolvía null en el Pixel y la importación fallaba con «No he podido sacar fotogramas». Ahora el vídeo se decodifica en secuencia con `MediaExtractor` + `MediaCodec` (YUV420 flexible, con respaldo a ByteBuffer planar/semiplanar y a fotogramas por tiempo/índice), muestreando por PTS normalizado y convirtiendo YUV→ARGB con rotación y recorte. Sirve igual para vídeos de X, Instagram y archivos locales.
- **Contador y WhatsApp solo al seleccionar** (v1.8.1): el globito N/30 y el botón circular de WhatsApp están ocultos con 0, aparecen desde el primer sticker/GIF elegido y desaparecen al deseleccionar todo, cancelar o exportar.
- **Sigue mi tablero de stickers** (v1.8.1): la barra lateral ya no lleva «Muestra»; **📌 Sigue mi tablero de stickers** conecta directamente con el tablero de Z y muestra un globito compacto descartable —no pantalla completa— avisando de que para ver más de 25 hay que iniciar sesión y añadir el tablero a tu perfil en Pinterest, con botones **Iniciar sesión** y **Seguir en Pinterest ↗**.
- **Sin botón GIF** (v1.8.1): la barra inferior ya no lleva ▶ GIF; con ➕ se añade archivo/enlace y los GIF viven en Importados/Todo.
- **Compartir desde Instagram e historias** (v1.8.1): Zticky acepta compartir imagen/vídeo directo (`EXTRA_STREAM`, también múltiple) además de enlaces, y copia la imagen a su almacenamiento para que no caduque el permiso temporal. En enlaces de Instagram prueba la página, `?__a=1&__d=dis`, embed y `media/?size=l` en publicaciones/reels, extrayendo `video_url`/`display_url`/og sin quedarse con la foto de perfil. Las historias no exponen su medio sin sesión de Instagram y caducan a las 24 h: si hay muro, el aviso lo explica y ofrece **➕ Añadir archivo** o pegar otro enlace, sin callejón sin salida.
- **Importar enlaces sin esquema y duración MP4** (v1.8.1): pegar `//x.com/...` o `x.com/...` sin `https:` funciona igual; si X declara duración 0 en un GIF o Android no lee la duración del MP4, Zticky la saca de los metadatos MP4 (mvhd/mdhd/stts) o de las muestras de vídeo antes de rendirse, con error claro en español e inglés.
- **Añadir con ➕, contador y logo ajustable** (v1.8.0): botón ➕ abajo a la izquierda para imagen/vídeo/GIF descargado o enlace de X/Instagram/web (foto al feed, animado a biblioteca GIF, sin duplicados); selección manual de exportados en gris al momento; globo con número de orden en cada sticker y contador N / 30 (mínimo 3, máximo 30 de WhatsApp); editor de logo con arrastre y zoom en el círculo del icono.
- **Español e inglés en la misma APK** (v2.0.0 Veido): Zticky reconoce el idioma del dispositivo y se muestra en español o inglés. En **⚙ Ajustes**, **🌐 Idioma / Language** permite elegir **Automático** (idioma del dispositivo), **Español** o **English**; el cambio se aplica al momento reconstruyendo la interfaz sin perder selección, modo ni filtro, y queda guardado. Toda la interfaz está traducida: feed, filtros, exportadas, GIF, barra lateral, ajustes, ayuda, bienvenida, novedades, diálogos, avisos, errores, compartir, legal visible y fechas.
- **Cargar muchos más pines cuando tú lo pidas**: zona inferior fija que nunca tapa la rejilla, con contador, barrita de progreso y píldoras `+50` y `Todo`. Pagina el tablero entero de 50 en 50, con cancelación, deduplicación y caché local: lo cargado queda guardado en el móvil y la siguiente vez solo pide lo nuevo.
- **Botón de WhatsApp con flecha de exportación ↗** en la zona inferior (nada flotante tapando pines), visible solo mientras hay stickers/GIF seleccionados, con el contador N/30 al lado. Al pulsarlo sube el panel **«Crear carpeta»**: pones el nombre y se crea el paquete.
- **Exportación directa a WhatsApp** por la vía oficial de Android (ContentProvider + intent `ENABLE_STICKER_PACK`): cada carpeta lleva de 3 a 30 stickers en WebP 512×512 transparente y menos de 100 KB, con su icono tray 96×96. WhatsApp te pide confirmar la adición, como siempre.
- **Modo GIF** (v1.1.0): el botón ▶ GIF de la zona inferior alterna entre stickers y GIF. En modo GIF pegas un enlace —un post de **Twitter/X con GIF/vídeo**, un `.gif`, un `.mp4` o un `.webm`— o compartes el enlace a la app desde X, y se convierte en el móvil a sticker animado y queda guardado en tu biblioteca GIF local. La rejilla los muestra animados, con su duración, y se seleccionan igual que los stickers. Pulsación larga para borrar un GIF de la biblioteca.
- **Carpetas animadas y mixtas**: la selección mezcla estáticos y GIF sin bloqueo, pero WhatsApp no los mezcla dentro de un paquete, así que al exportar van en dos carpetas con el mismo nombre, estática primero y animada después (ver v1.9.4 arriba; WebP animado 512×512, máx. 500 KB y 10 s por sticker, tray estático). La conversión usa una escalera adaptativa de fps/calidad/tamaño hasta cumplir el límite, sin librerías nativas: cada frame se codifica como WebP estático con Android y un muxer propio en Java (`WebpMuxer.java`) los envuelve como WebP animado. El decodificador GIF también es propio (`GifDecoder.java`).
- **Sin tablero precargado** (v1.4.0): la app no trae ningún tablero ni cuenta de serie. La primera vez pide pegar el enlace de un tablero público —avisando de que sin sesión Pinterest limita la carga a unos 25 pines— o iniciar sesión con correo y contraseña para elegir entre tus tableros con acceso total. Lo elegido queda guardado en el móvil y las actualizaciones conservan tablero, sesión, caché, exportados, carpetas y GIF. En la barra lateral, **📌 Sigue mi tablero de stickers** conecta directamente con el tablero de memes de Z (https://www.pinterest.com/zz0ne/meme_/) y deja un aviso compacto —globito descartable, no pantalla completa—: para que Pinterest muestre más de 25 stickers hay que iniciar sesión y añadir el tablero a tu perfil; después se puede ver entero en la app. El aviso lleva **Iniciar sesión** (solo sin sesión) y **Seguir en Pinterest ↗**, que abre el tablero en Pinterest para tocar «Seguir» allí: seguirlo de verdad lo hace el usuario en Pinterest, la app no sigue tableros por él.
- **Arranque rápido**: con tablero elegido, los 25 pines más recientes llegan por el RSS público del tablero. Si Pinterest corta la paginación sin sesión, la app ofrece conectar tu cuenta de Pinterest una vez dentro de la propia app (WebView; solo quedan las cookies de sesión en tu móvil, sin guardar credenciales).
- **Barra lateral, conectar y tus tableros** (v1.2.0): globito **⋯** arriba a la izquierda con las opciones limpias. La primera muestra tu tablero en uso () y abre **«Tus tableros»**: tarjetas con portada, buscador y el actual marcado con ✓; tocas otro y se sincroniza al momento, con caché propia por tablero. La segunda, **Pinterest** (✓ verde con sesión), lleva a **«Conectar Pinterest»** si no has entrado —un botón grande; al iniciar sesión la app verifica la sesión (con ✕ para cancelar, estado siempre visible y «Copiar diagnóstico» sin datos sensibles si la página se queda en blanco) y te muestra un popup para elegir tablero— o a «Tus tableros» si ya estás dentro, donde también cierras sesión. Solo correo y contraseña: entrar con Google no funciona dentro de la app (el botón se oculta en el login y Google bloquea su OAuth en WebViews embebidos); si tu cuenta se creó con Google, pon una contraseña de Pinterest desde «¿Olvidaste tu contraseña?» o sus ajustes en el navegador. Sin sesión puedes usar un tablero público pegando su enlace. **Tirar hacia abajo** en la rejilla (estando arriba del todo) recarga desde el tablero seleccionado, y si la sesión caduca o Pinterest corta, la app te lleva a conectar sin perder lo cargado.
- **Carpetas locales** (v1.2.0): eliges una carpeta del dispositivo con el selector del sistema (SAF, permiso solo sobre esa carpeta, sin permisos peligrosos). Sus imágenes entran en la rejilla como stickers con distintivo «local» y sus GIF/vídeos cortos se importan al modo GIF.
- **Exportados en gris** (v1.3.1): los stickers y GIF que ya has metido en una carpeta de WhatsApp quedan marcados en gris sombreado con la insignia «Exportado» (desde la v1.6.4, los stickers exportados no salen en el feed normal; ver filtro exclusivo abajo), para saber cuáles has usado; se pueden volver a seleccionar. El registro se guarda aparte de la caché y borrar la caché no lo borra. El botón de WhatsApp es un círculo menta pastel con el globo centrado y flecha de exportación ↗. **Marcar exportados a mano** (v1.6.2): si alguno se exportó y no sale en gris porque la sincronización no lo detectó, mantén pulsado un sticker (pin de Pinterest o imagen local), elige varios y toca abajo el globito menta **«✓ Marcar como exportado»**; quedan persistidos en gris con «Exportado». La **✕ Cancelar** de al lado sale sin marcar. Es una selección aparte, sin límite de 30, que no toca la selección normal para crear carpetas ni el modo GIF (ahí la pulsación larga sigue borrando).
- **Filtro exclusivo «Exportadas»** (v1.6.4): sin pulsar, el feed normal no contiene ninguna exportada; pulsado el globito lavanda **«◉ Exportadas»** de abajo a la izquierda, únicamente se ven las exportadas en gris con su insignia, sin ninguna en color mezclada y con conteo exacto (si hay 5 exportadas en el filtro de día, se ven 5; si hay 757, se ven 757). También vale para imágenes locales y se combina con Todo/Hoy/Ayer/7 días. Tocándolo otra vez se vuelve al feed normal; la elección se recuerda. Ninguna selección queda contando un pin de la otra vista. Solo stickers: en modo GIF no hay globito, los GIF exportados siguen en gris y la pulsación larga sigue borrando.
- **Cero pines duplicados** (v1.6.3): cada sticker se comprueba por identidad estable (id de Pinterest, imagen normalizada sin tamaño pinimg ni query, o URI local) al abrir desde la caché, en RSS, paginación, refresco, +50/Todo, cambio de tablero, carpetas locales solapadas y biblioteca GIF. Si el mismo pin llega dos veces —otro tamaño, repin de la misma imagen, caché antigua— se fusiona y aparece una sola vez; la caché se reescribe limpia. No se fusionan memes distintos aunque se parezcan (sin huella visual para deduplicar).
- **Reconstrucción de exportados anteriores** (v1.3.2): lo exportado antes de la v1.3.1 no quedó registrado con su pin de origen, así que la app lo reconstruye por huella visual perceptual (dHash + pHash + aspecto + color por cuadrantes, umbral conservador): en segundo plano compara las carpetas ya creadas que guarda en el móvil con los pines cargados/cacheados, las imágenes locales y los GIF de la biblioteca, y marca en gris las coincidencias. Es progresivo —al abrir, al cargar +50/Todo, al refrescar o cambiar de tablero reintenta con lo nuevo— e idempotente, con las huellas cacheadas y límites de descarga por pasada. Si un sticker ya no está en el tablero o la coincidencia no es clara, queda sin marcar antes que marcar de más.
- **Caché de pines** (v1.3.0): en **⚙ Ajustes**, **Caché** muestra cuánto ocupan los pines guardados y las imágenes en el móvil. Puedes borrarla ahora o programar el borrado automático cada 7/30/90 días o al llegar a 100 MB/500 MB/1 GB/2 GB. Solo se borra esa caché: el tablero, la sesión, las carpetas locales, la biblioteca GIF y el historial de exportados no se tocan.
- **Actualización desde GitHub** (v1.5.3): la app comprueba de vez en cuando (como mucho una vez al día, en silencio si no hay red) la última versión publicada en GitHub Releases y, si hay una nueva, muestra un aviso con tu versión y la nueva para descargar e instalar encima sin perder datos, con puntito en la rueda ⚙. En **⚙ Ajustes**, **↻ Actualizar** lo comprueba al momento. Nada se instala solo y no pasa por Google Play.
- **Ayuda dentro de la app** (v1.5.2): infografía/tutorial pastel paso a paso de qué hace cada cosa, con aviso de Pinterest/Google (solo correo) y apartado legal: desde la v1.5.3, licencia no comercial y no autorización de monetización sin permiso expreso de Z.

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
| Nombre en el launcher | `AndroidManifest.xml`, atributo `android:label="Zticky"` en `<application>` | Cambia el texto entre comillas. |
| Nombre propuesto al crear una carpeta | `src/es/z/memestickers/Config.java`, constante `DEFAULT_PACK_NAME` | Por defecto `Stickers de Z` (al elegir tablero se propone `<tablero> de Z`); pon el texto que quieras. |
| Nombre propuesto al crear una carpeta animada | `Config.java`, constante `DEFAULT_GIF_PACK_NAME` | Por defecto `GIF de Z`. |
| Autor que WhatsApp muestra en cada carpeta | `Config.java`, constante `PUBLISHER` | Cambia `"Z"` por tu firma. |

Aviso: cambiar el **paquete** (`package="es.z.memestickers"` en `AndroidManifest.xml`, la carpeta `src/es/z/memestickers/` y las authorities del provider, ver apartado d) crea una app distinta para Android: se instalará al lado de la anterior y WhatsApp tratará sus carpetas como paquetes nuevos. Si solo quieres otro nombre visible, toca solo el `android:label`.

### b) Icono

El icono es un adaptive icon vectorial:

- **Dibujo**: `res/drawable/ic_launcher_foreground.xml` — vector de 108×108 dp (pila de stickers pastel azul/melocotón/menta con la Z lavanda, esquina despegada y play de GIF, como el logo de Canva). Sustitúyelo por tu propio vector con el mismo nombre de archivo y no hay que tocar nada más.
- **Adaptive icon**: `res/mipmap-anydpi-v26/ic_launcher.xml` e `ic_launcher_round.xml` combinan fondo y primer plano. El fondo es `@color/bg`, definido en `res/values/styles.xml` (`#ffffff`); cambia ese color o apunta `<background>` a otro drawable.
- **¿Prefieres PNG?** Borra la carpeta `res/mipmap-anydpi-v26/` y deja `ic_launcher.png` e `ic_launcher_round.png` en `res/mipmap-mdpi/`, `res/mipmap-hdpi/`, `res/mipmap-xhdpi/`, `res/mipmap-xxhdpi/` y `res/mipmap-xxxhdpi/` (48, 72, 96, 144 y 192 px). El manifest ya apunta a `@mipmap/ic_launcher` y `@mipmap/ic_launcher_round`.

### c) Tablero de Pinterest

No hay tablero por defecto ni cuenta precargada en el código. La primera vez, la app pide pegar el enlace de un tablero público (sin sesión, Pinterest limita la carga a unos 25 pines) o iniciar sesión con correo y contraseña para elegir entre tus tableros. El tablero elegido se guarda en el móvil (globito ⋯ → tu tablero en uso → «Tus tableros», o pegando un enlace) y las actualizaciones conservan lo guardado.

La única referencia a un tablero concreto es **📌 Sigue mi tablero de stickers** de la barra lateral, el tablero de memes de Z (https://www.pinterest.com/zz0ne/meme_/), definido en `Config.java` como `Z_BOARD_USERNAME` / `Z_BOARD_SLUG` / `Z_BOARD_URL`: solo se carga si el usuario lo toca, con aviso compacto de iniciar sesión y seguirlo en Pinterest para verlo entero. Cambia esas constantes si quieres otro tablero, o quita la opción de `MainActivity.java` (`followZBoard`). La captura de la bienvenida sigue en res/drawable-nodpi/example_screenshot.webp.

Las URLs del tablero elegido se generan así:

- Página del tablero: `https://www.pinterest.com/<usuario>/<tablero>/`
- RSS de recientes: `https://www.pinterest.com/<usuario>/<tablero>.rss`
- Paginación completa: recursos `BoardResource` (para resolver el tablero y su total de pines) y `BoardFeedResource` (páginas de 50 con cursor) de la web de Pinterest.
- Lista de tus tableros: la app descubre el usuario de tu sesión al conectar (no viene ninguna cuenta de serie) y lo recuerda en el móvil.

Requisitos: para usar un tablero sin sesión debe ser **público**. Los 25 recientes llegan sin sesión por RSS; para paginar el tablero entero, Pinterest puede cortar sin sesión, y entonces la app te ofrece conectar tu cuenta dentro de la app una vez.

### d) Colores, paquete y autoridad de WhatsApp

- **Colores de la interfaz**: paleta pastel en `applyPalette()` de `src/es/z/memestickers/MainActivity.java` (pasteles azul, melocotón, lavanda y menta sobre fondo blanco o negro; el usuario elige blanco/negro/sistema en Ajustes y `Appearance.java` decide). El fondo y el acento del tema base también están en `res/values/styles.xml` (`bg` y `accent`).
- **Paquete y autoridad**: `package` en `AndroidManifest.xml`, `android:authorities="es.z.memestickers.stickercontentprovider"` en el `<provider>` del manifest y la misma cadena en `src/es/z/memestickers/StickerContentProvider.java`. Si cambias el paquete, toca las tres cosas y renombra la carpeta de fuentes en consecuencia.

## Estado de Pinterest y sus APIs (diciembre de 2026)

Por qué a veces la app se queda en 25 stickers, explicado sin rodeos: no es un fallo de la app, es Pinterest cerrando el acceso anónimo a propósito.

- **Sin iniciar sesión, solo 25 pines.** Pinterest está desplegando un bloqueo para visitantes no logueados: la página de un tablero solo trae los primeros 25 pines y corta la paginación aunque el tablero tenga cientos. Esos 25 son los mismos que devuelve el RSS público del tablero, que tampoco pagina: 25 recientes y nada más.
- **La API interna de su web devuelve 403.** La web de Pinterest carga los datos con endpoints internos no documentados (`/resource/...`). Sin las cabeceras exactas de su web, o si la petición huele a automatización, responde 403 de forma intermitente. La app reintenta con las cabeceras completas y cambiando entre `www.pinterest.com` y `es.pinterest.com`, pero esa vía anónima está diseñada para cortarse y puede desaparecer sin aviso.
- **La API oficial v5 no sirve para cuentas personales.** Desde el 14 de septiembre de 2026, las apps nuevas reciben `403 PINNER_DATA_ACCESS_DENIED` al leer tableros y pines de cuentas personales, incluso los de la propia cuenta que autorizó la app. Pinterest lo confirmó en su comunidad oficial: ese acceso queda para cuentas business y apps registradas antes de esa fecha. Convertir la cuenta a business es gratis y reversible, pero exige registro de app, revisión manual sin plazo garantizado y gestionar tokens OAuth, desproporcionado para una app personal de stickers.
- **Con sesión sí pagina.** Verificado en diciembre de 2026 con sesión iniciada: con la cuenta iniciada, el tablero pagina más allá de los 25 sin muro ni 403. Por eso la app ofrece conectar tu cuenta de Pinterest una vez dentro de la propia app si la carga anónima se corta; solo quedan las cookies de sesión en tu móvil, nunca en este repo ni en la APK.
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
  Config.java              ← firma, login, tablero de Z y legal (sin tablero por defecto)
  Appearance.java          fondo blanco/negro/sistema y columnas (lógica pura)
  MainActivity.java        interfaz (bienvenida, rejilla, barra lateral ⋯, ajustes ⚙, seguir tablero de Z, ayuda, modo GIF)
  PinterestClient.java     RSS, paginación y lista de tableros
  BoardRef.java            referencia a un tablero (rutas, caché por tablero)
  BoardListParser.java     parseo defensivo de la lista de tableros
  PinStore.java            caché y paginación por tablero
  ExportedIds.java       claves estables de exportados (pin/imagen/local/GIF)
  ExportedStore.java     registro persistente de exportados, aparte de la caché
  PinVisibility.java     filtro exclusivo de exportadas + filtro por día (lógica pura)
  VisualHash.java        huella visual perceptual (dHash/pHash/aspecto/color)
  ExportedReconstructor.java reconstrucción progresiva de exportados anteriores
  CachePolicy.java         tamaño legible y borrado automático de caché
  PinMerge.java            fusión/deduplicación de pines (refresco)
  LocalFolderStore.java    carpetas locales SAF (escaneo y permisos)
  LocalFiles.java          clasificación de archivos locales
  ImageLoader.java         miniaturas con caché (red y URI local)
  MixedPackLogic.java      carpeta mixta: plan de exportación (lógica pura)
  Kaomoji.java             bibliografía kaomoji sin repetir por carpeta
  PackStore.java           creación de paquetes WebP (estáticos y animados)
  LinkParser.java          parseo de enlaces X/directos y variantes de vídeo
  GifImporter.java         resolución X, descarga y conversión a sticker animado
  GifDecoder.java          decodificador GIF89a propio en Java
  WebpMuxer.java           muxer WebP animado propio en Java (sin nativos)
  GifLibrary.java          biblioteca GIF local (files/gifs/)
  GifIndex.java            índice JSON de la biblioteca
  StickerContentProvider.java  puente oficial con WhatsApp
tests/PureTests.java       tests JVM de la lógica pura (sin compilar la APK)
res/                       icono vectorial pastel y tema claro
docs/                      imágenes y texto de publicación
```

## Apoyar a Z ☕

Zticky es gratis y sin ánimo de lucro. Si te sirve y quieres agradecerlo, puedes hacer una donación voluntaria a Z en Ko-fi: [ko-fi.com/zz0ne](https://ko-fi.com/zz0ne). Donar no desbloquea nada ni da ventajas: es solo un café. Las donaciones voluntarias a Z no son venta ni monetización de la app por terceros, y no autorizan a nadie a monetizarla.

## Legal y manifiesto

Zticky (antes Z_stickers) es una app de libre distribución y sin ánimo de lucro. Apoya el código abierto —código en GitHub para usar, estudiar, modificar y compartir sin ánimo de lucro— y el uso de la inteligencia artificial para democratizar la programación: que cualquier persona pueda crear sus propias herramientas sin ser programadora profesional.

**No autorización de monetización.** Desde su primera versión, Zticky no está autorizada para monetizarse. No puede usarse con ánimo de lucro —venta, anuncios, pagos, suscripciones ni explotación comercial de la app o de versiones derivadas— y cualquier intento de monetización requiere la autorización previa y expresa de Z. Sin esa autorización, no está permitido.

Esta app es y siempre será gratis, sin anuncios ni pagos dentro de la app. Las donaciones voluntarias a Z en Ko-fi no son venta ni monetización de la app por terceros y no desbloquean nada. Las imágenes de los pines pertenecen a sus autores y son para uso personal, no comercial. Sin garantías: úsala bajo tu responsabilidad.

— Z

## Licencia

Desde la v1.5.3, **licencia no comercial** (texto completo en [`LICENSE`](LICENSE)): úsala, estúdiala, cámbiala y compártela sin ánimo de lucro, con atribución a Z y bajo la misma licencia. Prohibida la monetización y cualquier uso comercial sin autorización previa y expresa de Z.

Nota histórica: las copias de versiones anteriores publicadas bajo la licencia MIT conservan los derechos ya concedidos en esas copias; la licencia no comercial rige las versiones y el código desde la v1.5.3 en adelante y cualquier uso no cubierto por una concesión anterior.

— Z
