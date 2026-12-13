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

Es código abierto (MIT) y está pensado para que lo adaptes a tu tablero: el usuario y el tablero de Pinterest se cambian en un solo archivo (`Config.java`), el nombre de la app en el manifest y el icono es un vector que puedes sustituir por el tuyo. Todo desglosado en el README.

Repo: https://github.com/z1-Ezz/meme-stickers

Limitaciones honestas: la paginación más allá de los 25 pines recientes usa una vía no oficial de la web de Pinterest y puede romperse si la cambian (el RSS y la caché local quedan de red de seguridad); las imágenes son de terceros, así que es para uso personal; y WhatsApp siempre te pide confirmar cada carpeta.

Las imágenes son mockups de la interfaz en un Pixel 8 Pro. Si lo pruebas, cuéntame qué tal te va y qué le falta.

— Z

---

## English version (short alternative)

**Title:** I made an app that turns my Pinterest meme board into WhatsApp sticker packs

**Body:**

I had a Pinterest board with 900+ reaction memes and no decent way to use them on WhatsApp without downloading images one by one. So I had an Android app built for me with the help of Musse, my AI assistant — her work, created for me and signed by me, Z.

It opens straight into your board's pin grid (no headers, no names, just images with tiny date labels), filters by day, loads 50 more pins or the whole board on demand with local caching, and a floating WhatsApp button creates a named sticker pack (3–30 stickers) and adds it to WhatsApp through the official Android integration. No middleman apps.

Open source (MIT) and easy to adapt to your own board: Pinterest username/board live in one `Config.java`, the app name in the manifest, and the icon is a replaceable vector. Full breakdown in the README.

Repo: https://github.com/z1-Ezz/meme-stickers

Honest limitations: pagination beyond the 25 most recent pins uses an unofficial Pinterest web route that may break (RSS + local cache as fallback); pin images belong to their authors, so personal use only; WhatsApp always asks you to confirm each pack. Images are UI mockups on a Pixel 8 Pro frame.

— Z
