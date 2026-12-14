# Publicación de Reddit — meme_ Stickers (lista para copiar/pegar)

> Nota para Z antes de publicar: revisa las normas de autopromoción del subreddit que elijas (muchos exigen participar antes, limitar enlaces o usar un flair concreto). Subreddits afines posibles: r/androidapps, r/Android, r/whatsapp, r/Pinterest, r/opensource, r/SideProject. Las imágenes son mockups fieles de la interfaz en un marco tipo Pixel 8 Pro, no capturas de un móvil físico: dilo si te preguntan.
>
> Orden de imágenes a subir (galería):
> 1. `~/workspace/your_files/meme-stickers-media/hero.png`
> 2. `~/workspace/your_files/meme-stickers-media/01-seleccion.png`
> 3. `~/workspace/your_files/meme-stickers-media/02-cargar-mas.png`
> 4. `~/workspace/your_files/meme-stickers-media/03-crear-carpeta.png`

---

## Título (español)

Hice una app que convierte mi tablero de memes de Pinterest en carpetas de stickers de WhatsApp

## Cuerpo (español)

Tenía un tablero de Pinterest con más de 900 memes de reacción guardados y cero forma cómoda de usarlos en WhatsApp: descargar imagen por imagen y pasar por apps de stickers de terceros era un coñazo. Así que me hice una app Android a medida, con ayuda de Musse, mi asistente de IA: es un trabajo suyo creado para mí, y lo firmo yo, Z.

Cómo funciona:

- Abre directa en la rejilla de pines de tu tablero, sin cabeceras ni nombres: solo la imagen, la fecha en pequeñito y un tick al seleccionar. Filtros por día: hoy, ayer, últimos 7 días.
- Un control compacto abajo te deja cargar 50 pines más o el tablero entero cuando tú lo pidas, con contador, progreso y cancelación. Lo cargado se guarda en el móvil.
- Un globo flotante de WhatsApp a la derecha abre el panel para crear una carpeta con nombre (de 3 a 30 stickers) y la añade a WhatsApp por la vía oficial, sin apps intermediarias.

Es código abierto no comercial (sin ánimo de lucro ni monetización sin autorización de Z) y está pensado para que lo adaptes a tu tablero: el usuario y el tablero de Pinterest se cambian en un solo archivo (`Config.java`), el nombre de la app en el manifest y el icono es un vector que puedes sustituir por el tuyo. Todo desglosado en el README.

Repo: https://github.com/z1-Ezz/meme-stickers

Limitaciones honestas: la paginación más allá de los 25 pines recientes usa una vía no oficial de la web de Pinterest y puede romperse si la cambian (el RSS y la caché local quedan de red de seguridad); las imágenes son de terceros, así que es para uso personal; y WhatsApp siempre te pide confirmar cada carpeta.

Y un aviso importante sobre Pinterest y sus APIs, porque es lo que más me ha dado guerra: si la app se te queda en 25 stickers, no es un fallo suyo. Pinterest está cerrando el acceso anónimo a propósito: sin iniciar sesión, un tablero solo muestra los primeros 25 pines y corta la paginación, y su API interna responde 403 de forma intermitente si la petición huele a automatización. La API oficial v5 tampoco es salida para cuentas personales: desde septiembre de 2026 devuelve `403 PINNER_DATA_ACCESS_DENIED` al leer tableros de cuentas personales, incluso los de la propia cuenta que autorizó la app; ese acceso queda para cuentas business. Con tu sesión iniciada dentro de la app sí pagina sin problema, verificado. Ojo, eso sí: Pinterest prohíbe el scraping automatizado en sus términos, así que usar tu sesión es tu decisión y el riesgo de bloqueo de la cuenta, aunque bajo con uso ligero y solo lectura de tu propio tablero, no es cero. Todo esto, con fuentes oficiales, está explicado en el README del repo.

Las imágenes son mockups de la interfaz en un Pixel 8 Pro. Si lo pruebas, cuéntame qué tal te va y qué le falta.

— Z

---

## English version (short alternative)

**Title:** I made an app that turns my Pinterest meme board into WhatsApp sticker packs

**Body:**

I had a Pinterest board with 900+ reaction memes and no decent way to use them on WhatsApp without downloading images one by one. So I had an Android app built for me with the help of Musse, my AI assistant — her work, created for me and signed by me, Z.

It opens straight into your board's pin grid (no headers, no names, just images with tiny date labels), filters by day, loads 50 more pins or the whole board on demand with local caching, and a floating WhatsApp button creates a named sticker pack (3–30 stickers) and adds it to WhatsApp through the official Android integration. No middleman apps.

Open source, non-commercial (no monetisation without Z’s express authorisation), and easy to adapt to your own board: Pinterest username/board live in one `Config.java`, the app name in the manifest, and the icon is a replaceable vector. Full breakdown in the README.

Repo: https://github.com/z1-Ezz/meme-stickers

Honest limitations: pagination beyond the 25 most recent pins uses an unofficial Pinterest web route that may break (RSS + local cache as fallback); pin images belong to their authors, so personal use only; WhatsApp always asks you to confirm each pack. Images are UI mockups on a Pixel 8 Pro frame.

One important heads-up about Pinterest and its APIs: if the app stops at 25 stickers, that's not a bug. Pinterest is deliberately closing anonymous access: logged-out visitors only get a board's first 25 pins with pagination cut off, and its internal web API intermittently returns 403 to anything that smells automated. The official v5 API is no way out for personal accounts either: since September 2026 it returns `403 PINNER_DATA_ACCESS_DENIED` for personal-account boards, even your own. Signing in with your own account inside the app does paginate fine, verified. Note that Pinterest's terms ban automated scraping, so using your session is your call and the account-block risk, low with light read-only use of your own board, isn't zero. Full write-up with official sources in the repo README.

— Z
