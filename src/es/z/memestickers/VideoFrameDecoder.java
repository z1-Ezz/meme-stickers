package es.z.memestickers;

import android.graphics.Bitmap;
import android.graphics.ImageFormat;
import android.graphics.Rect;
import android.media.Image;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.ImageReader;
import android.view.Surface;

import java.io.File;
import java.nio.ByteBuffer;

/**
 * Extracción de fotogramas de vídeo decodificando en secuencia con
 * MediaExtractor + MediaCodec, sin seeks.
 *
 * Por qué: los GIF de X son MP4 H.264 (Main, B-frames, edit-list con
 * media_time>0 y DTS inicial negativo, 1-2 keyframes). En el Pixel,
 * MediaMetadataRetriever.getFrameAtTime(OPTION_CLOSEST) devolvió null
 * para todos los instantes de ese archivo («No he podido sacar
 * fotogramas»), aunque el MP4 es válido y dura 3,4 s. Decodificar en
 * orden de presentación no depende de seeks ni de keyframes cercanos:
 * cada fotograma sale con su PTS y VideoSampling elige los que tocan.
 *
 * Salida YUV420 flexible (Image) con respaldo a ByteBuffer planar/
 * semiplanar según el formato que negocie el códec. Cada fotograma se
 * convierte a Bitmap ya escalado a la caja destino y rotado.
 */
public final class VideoFrameDecoder {

    public interface Sink {
        /** false para abortar (p. ej. ya supera el tamaño permitido). */
        boolean accept(Bitmap frame, int durationMs);
    }

    /** Resultado: fotogramas entregados y si el sink pidió parar. */
    public static final class Result {
        public int emitted = 0;
        public boolean aborted = false;
    }

    public enum Mode { SURFACE, SOFTWARE, BYTEBUFFER }
    private VideoFrameDecoder() { }

    /**
     * Decodifica el archivo y entrega fotogramas muestreados a fps
     * hasta capMs. Lanza Exception si no se pudo ni empezar; si ya se
     * entregaron ≥2 fotogramas y luego algo falla, devuelve lo habido.
     */
    public static Result decode(File file, int fps, int box, long capMs,
                                int rotationHint, Sink sink) throws Exception {
        return decode(file,fps,box,capMs,rotationHint,sink,Mode.BYTEBUFFER,null);
    }
    public static Result decode(File file, int fps, int box, long capMs,
                                int rotationHint, Sink sink, Mode mode,
                                StringBuilder diag) throws Exception {
        return decodeInternal(file,null,fps,box,capMs,rotationHint,sink,mode,diag);
    }
    /** Sin MediaExtractor: muestras H.264 parseadas del MP4 (Mp4Samples). */
    public static Result decodeRaw(byte[] data, int fps, int box, long capMs,
                                int rotationHint, Sink sink, Mode mode,
                                StringBuilder diag) throws Exception {
        return decodeInternal(null,data,fps,box,capMs,rotationHint,sink,mode,diag);
    }
    private static Result decodeInternal(File file, byte[] rawData, int fps, int box, long capMs,
                                int rotationHint, Sink sink, Mode mode,
                                StringBuilder diag) throws Exception {
        Result result = new Result();
        MediaExtractor extractor = rawData==null?new MediaExtractor():null;
        Mp4Samples raw = null; int rawIndex = 0;
        MediaCodec codec = null;
        ImageReader readerRef = null;
        try {
            MediaFormat format = null; String mime = null;
            if (rawData != null) {
                raw = Mp4Samples.parse(rawData);
                if (diag!=null) diag.append("RAW mp4=").append(raw==null?"null":
                    raw.width+"x"+raw.height+" samples="+raw.samples.size()
                    +" lenSize="+raw.lengthSize+" sps="+(raw.sps==null?0:raw.sps.length)
                    +" pps="+(raw.pps==null?0:raw.pps.length)).append("\n");
                if (raw == null) throw new IllegalStateException("mp4 sin muestras avc");
                mime = "video/avc";
                format = MediaFormat.createVideoFormat(mime, Math.max(16,raw.width), Math.max(16,raw.height));
                format.setByteBuffer("csd-0", ByteBuffer.wrap(Mp4Samples.annexB(raw.sps)));
                if (raw.pps!=null) format.setByteBuffer("csd-1", ByteBuffer.wrap(Mp4Samples.annexB(raw.pps)));
            } else {
            extractor.setDataSource(file.getAbsolutePath());
            int track = -1; int bestScore = -1;
            if (diag!=null) diag.append("tracks=").append(extractor.getTrackCount()).append("\n");
            for (int i = 0; i < extractor.getTrackCount(); i++) {
                MediaFormat f = extractor.getTrackFormat(i);
                String m = f.getString(MediaFormat.KEY_MIME);
                if (diag!=null) diag.append(" track").append(i).append(" mime=").append(m)
                    .append(" fmt=").append(f).append("\n");
                int score = 0;
                if (m != null && m.startsWith("video/")) score += 100;
                if (f.containsKey(MediaFormat.KEY_WIDTH) && f.containsKey(MediaFormat.KEY_HEIGHT)) score += 40;
                if (f.containsKey("csd-0")) score += 20;
                if (m != null && (m.contains("avc")||m.contains("h264")||m.contains("hev"))) score += 50;
                if (score > bestScore) { bestScore = score; track = i; format = f; }
            }
            if (track < 0 || format == null || bestScore <= 0) {
                throw new IllegalStateException("sin pista de vídeo tracks="
                    + extractor.getTrackCount() + " best=" + bestScore);
            }
            extractor.selectTrack(track);
            mime = format.getString(MediaFormat.KEY_MIME);
            if (mime == null || !mime.contains("/")) {
                mime = "video/avc"; format.setString(MediaFormat.KEY_MIME, mime);
            }
            }
            int rotation = rotationHint;
            try {
                if (format.containsKey(MediaFormat.KEY_ROTATION)) {
                    rotation = format.getInteger(MediaFormat.KEY_ROTATION);
                }
            } catch (Exception ignored) { }
            rotation = ((rotation % 360) + 360) % 360;

            if (mode != Mode.SURFACE) format.setInteger(MediaFormat.KEY_COLOR_FORMAT,
                    MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible);
            long maxInput = Math.max(1024 * 1024,
                    Math.min(8L * 1024 * 1024, rawData!=null?rawData.length:file.length()));
            try {
                format.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, (int) maxInput);
            } catch (Exception ignored) { }

            ImageReader reader = null; Surface surface = null;
            if (mode == Mode.SURFACE) {
                int w = format.getInteger(MediaFormat.KEY_WIDTH);
                int h = format.getInteger(MediaFormat.KEY_HEIGHT);
                reader = ImageReader.newInstance(w, h, ImageFormat.YUV_420_888, 4);
                surface = reader.getSurface();
            }
            if (mode == Mode.SOFTWARE) {
                try { codec = MediaCodec.createByCodecName("c2.android.avc.decoder"); }
                catch (Exception e1) {
                    try { codec = MediaCodec.createByCodecName("OMX.google.h264.decoder"); }
                    catch (Exception e2) { codec = MediaCodec.createDecoderByType(mime); }
                }
            } else codec = MediaCodec.createDecoderByType(mime);
            if (diag != null) diag.append(mode).append(" codec=").append(codec.getName())
                    .append(" mime=").append(mime).append(" fmt=").append(format).append("\n");
            codec.configure(format, surface, null, 0);
            codec.start();
            readerRef = reader;
            final ImageReader surfaceReader = reader;

            // Síncrono clásico, sin callbacks: alimentar cuando hay
            // input, drenar TODA la salida disponible, EOS y drenar
            // hasta EOS. Nunca tocar el códec tras release (los
            // errores Released/Pending dequeue de v1.9.2).
            VideoSampling.Sampler sampler = new VideoSampling.Sampler(fps, capMs);
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            MediaFormat outFormat = format;
            boolean inputDone=false, outputDone=false;
            long ptsBaseUs = raw!=null ? raw.minPtsUs() : Long.MIN_VALUE;
            long firstPtsUs = Long.MIN_VALUE;
            long deadline = System.currentTimeMillis()+60000;
            int queued=0;
            while(!outputDone && !result.aborted && !sampler.done()){
                if(System.currentTimeMillis()>deadline) throw new IllegalStateException("decodificador sin progreso queued="+queued+" emitted="+result.emitted);
                // Alimentar todo el input que acepte
                while(!inputDone){
                    int inIndex=codec.dequeueInputBuffer(0);
                    if(inIndex<0) break;
                    ByteBuffer in=codec.getInputBuffer(inIndex);
                    if(in==null){codec.queueInputBuffer(inIndex,0,0,0,MediaCodec.BUFFER_FLAG_END_OF_STREAM);inputDone=true;break;}
                    if(raw!=null && rawIndex>=raw.samples.size()){
                        codec.queueInputBuffer(inIndex,0,0,0,MediaCodec.BUFFER_FLAG_END_OF_STREAM);inputDone=true;break;}
                    if(raw!=null){
                        Mp4Samples.Sample sm=raw.samples.get(rawIndex);
                        byte[] annex=raw.sampleAnnexB(rawData,sm); // AVCC->AnnexB
                        int size=Math.min(annex.length,in.capacity());
                        in.clear();in.put(annex,0,size);
                        long pts=Math.max(0,sm.ptsUs-ptsBaseUs);
                        codec.queueInputBuffer(inIndex,0,size,pts,sm.key?MediaCodec.BUFFER_FLAG_KEY_FRAME:0);
                        rawIndex++;queued++;
                    }else{
                        int size=extractor.readSampleData(in,0);
                        if(size<0){codec.queueInputBuffer(inIndex,0,0,0,MediaCodec.BUFFER_FLAG_END_OF_STREAM);inputDone=true;}
                        else{long pts=extractor.getSampleTime();
                            if(ptsBaseUs==Long.MIN_VALUE)ptsBaseUs=Math.min(0,pts);
                            codec.queueInputBuffer(inIndex,0,size,Math.max(0,pts-ptsBaseUs),0);
                            extractor.advance();queued++;}
                    }
                }
                // Drenar salida (timeout corto solo si no hay input que dar)
                boolean drainedAny=false;
                while(true){
                    int outIndex=codec.dequeueOutputBuffer(info, drainedAny?0:10000);
                    if(outIndex==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){outFormat=codec.getOutputFormat();drainedAny=true;continue;}
                    if(outIndex<0) break;
                    drainedAny=true;
                    boolean render=false;
                    try{
                        if((info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0) outputDone=true;
                        if(info.size>0&&(info.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)==0){
                            if(firstPtsUs==Long.MIN_VALUE)firstPtsUs=info.presentationTimeUs;
                            long ptsMs=VideoSampling.normalizedPtsMs(info.presentationTimeUs,firstPtsUs);
                            int durationMs=sampler.accept(ptsMs);
                            if(durationMs>0&&surfaceReader!=null){
                                render=true;
                                codec.releaseOutputBuffer(outIndex,true);
                                outIndex=-1;
                                Bitmap frame=null;
                                for(int wait=0;wait<100&&frame==null;wait++){
                                    Image img=surfaceReader.acquireLatestImage();
                                    if(img==null){Thread.sleep(5);continue;}
                                    try{frame=imageToBitmap(img,box,rotation,intOr(outFormat,MediaFormat.KEY_COLOR_STANDARD,0),intOr(outFormat,MediaFormat.KEY_COLOR_RANGE,0));}
                                    finally{img.close();}
                                }
                                if(frame!=null){result.emitted++;if(!sink.accept(frame,durationMs))result.aborted=true;frame.recycle();}
                            }else if(durationMs>0){
                                Bitmap frame=outputToBitmap(codec,outIndex,outFormat,box,rotation);
                                if(frame!=null){result.emitted++;if(!sink.accept(frame,durationMs))result.aborted=true;frame.recycle();}
                            }
                        }
                    }finally{
                        if(outIndex>=0)codec.releaseOutputBuffer(outIndex,false);
                    }
                    if(outputDone||result.aborted)break;
                }
                if(!inputDone&&!drainedAny)Thread.sleep(2);
            }
            if(diag!=null)diag.append(mode).append(" queued=").append(queued).append(" inputDone=").append(inputDone).append("\n");
            return result;
        } catch (Exception e) {
            if (diag != null) diag.append(mode).append(" error=").append(e)
                    .append(" emitted=").append(result.emitted).append("\n");
            if (result.emitted >= 2) return result;
            throw e;
        } finally {
            if (codec != null) {
                MediaCodec c=codec; codec=null;
                try { c.stop(); } catch (Exception ignored) { }
                try { c.release(); } catch (Exception ignored) { }
            }
            if (extractor != null) extractor.release();
            if (readerRef != null) try { readerRef.close(); } catch (Exception ignored) { }
        }
    }

    /** Bitmap escalado a la caja desde la salida YUV del códec. */
    private static Bitmap outputToBitmap(MediaCodec codec, int outIndex,
                                         MediaFormat outFormat, int box,
                                         int rotation) {
        int standard = intOr(outFormat, MediaFormat.KEY_COLOR_STANDARD, 0);
        int range = intOr(outFormat, MediaFormat.KEY_COLOR_RANGE, 0);
        Image image = null;
        try {
            image = codec.getOutputImage(outIndex);
        } catch (Exception ignored) { }
        if (image != null && image.getFormat() == ImageFormat.YUV_420_888
                && image.getPlanes().length >= 3) {
            // La Image del códec vive hasta releaseOutputBuffer; no se
            // cierra por separado.
            return imageToBitmap(image, box, rotation, standard, range);
        }
        ByteBuffer buffer = codec.getOutputBuffer(outIndex);
        if (buffer == null) return null;
        return bufferToBitmap(buffer, outFormat, box, rotation, standard, range);
    }

    private static Bitmap imageToBitmap(Image image, int box, int rotation,
                                        int standard, int range) {
        Rect crop = image.getCropRect();
        int srcW = crop.width();
        int srcH = crop.height();
        if (srcW <= 0 || srcH <= 0) return null;
        Image.Plane[] planes = image.getPlanes();
        int[] dst = VideoSampling.fitDimensions(srcW, srcH, box, rotation);
        int[] pixels = new int[dst[0] * dst[1]];
        ByteBuffer yBuf = planes[0].getBuffer();
        ByteBuffer uBuf = planes[1].getBuffer();
        ByteBuffer vBuf = planes[2].getBuffer();
        int yStride = planes[0].getRowStride();
        int uStride = planes[1].getRowStride();
        int vStride = planes[2].getRowStride();
        int uPix = planes[1].getPixelStride();
        int vPix = planes[2].getPixelStride();
        for (int dy = 0; dy < dst[1]; dy++) {
            for (int dx = 0; dx < dst[0]; dx++) {
                int packed = VideoSampling.mapDstToSrc(dx, dy, dst[0], dst[1],
                        srcW, srcH, rotation);
                int sx = crop.left + (packed >> 16);
                int sy = crop.top + (packed & 0xFFFF);
                int y = yBuf.get(sy * yStride + sx) & 0xFF;
                int u = uBuf.get((sy / 2) * uStride + (sx / 2) * uPix) & 0xFF;
                int v = vBuf.get((sy / 2) * vStride + (sx / 2) * vPix) & 0xFF;
                pixels[dy * dst[0] + dx] =
                        VideoSampling.yuvToArgb(y, u, v, standard, range);
            }
        }
        return Bitmap.createBitmap(pixels, dst[0], dst[1],
                Bitmap.Config.ARGB_8888);
    }

    /** Respaldo ByteBuffer: YUV420 planar, semiplanar (NV12) o NV21. */
    private static Bitmap bufferToBitmap(ByteBuffer buffer, MediaFormat format,
                                         int box, int rotation,
                                         int standard, int range) {
        int width = intOr(format, MediaFormat.KEY_WIDTH, 0);
        int height = intOr(format, MediaFormat.KEY_HEIGHT, 0);
        int colorFormat = intOr(format, MediaFormat.KEY_COLOR_FORMAT, 0);
        if (width <= 0 || height <= 0) return null;
        int stride = Math.max(width, intOr(format, MediaFormat.KEY_STRIDE, width));
        int slice = Math.max(height,
                intOr(format, MediaFormat.KEY_SLICE_HEIGHT, height));
        int cropLeft = intOr(format, MediaFormat.KEY_CROP_LEFT, 0);
        int cropTop = intOr(format, MediaFormat.KEY_CROP_TOP, 0);
        int cropRight = intOr(format, MediaFormat.KEY_CROP_RIGHT, width - 1);
        int cropBottom = intOr(format, MediaFormat.KEY_CROP_BOTTOM, height - 1);
        int srcW = cropRight - cropLeft + 1;
        int srcH = cropBottom - cropTop + 1;
        if (srcW <= 0 || srcW > width) { cropLeft = 0; srcW = width; }
        if (srcH <= 0 || srcH > height) { cropTop = 0; srcH = height; }
        if (srcW <= 0 || srcH <= 0) return null;
        boolean semiPlanar = colorFormat
                == MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar
                || colorFormat
                == MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420PackedSemiPlanar;
        boolean nv21 = colorFormat == 39 && semiPlanar;
        int chromaStride = semiPlanar ? stride : (stride + 1) / 2;
        int uOffset = stride * slice;
        int vOffset = semiPlanar ? uOffset + 1
                : uOffset + chromaStride * ((slice + 1) / 2);
        int[] dst = VideoSampling.fitDimensions(srcW, srcH, box, rotation);
        int[] pixels = new int[dst[0] * dst[1]];
        int limit = buffer.limit();
        for (int dy = 0; dy < dst[1]; dy++) {
            for (int dx = 0; dx < dst[0]; dx++) {
                int packed = VideoSampling.mapDstToSrc(dx, dy, dst[0], dst[1],
                        srcW, srcH, rotation);
                int sx = cropLeft + (packed >> 16);
                int sy = cropTop + (packed & 0xFFFF);
                int yIndex = sy * stride + sx;
                int y = yIndex < limit ? buffer.get(yIndex) & 0xFF : 16;
                int u, v;
                if (semiPlanar) {
                    int cIndex = uOffset + (sy / 2) * chromaStride + (sx & ~1);
                    int first = cIndex < limit ? buffer.get(cIndex) & 0xFF : 128;
                    int second = cIndex + 1 < limit
                            ? buffer.get(cIndex + 1) & 0xFF : 128;
                    u = nv21 ? second : first;
                    v = nv21 ? first : second;
                } else {
                    int uIndex = uOffset + (sy / 2) * chromaStride + sx / 2;
                    int vIndex = vOffset + (sy / 2) * chromaStride + sx / 2;
                    u = uIndex < limit ? buffer.get(uIndex) & 0xFF : 128;
                    v = vIndex < limit ? buffer.get(vIndex) & 0xFF : 128;
                }
                pixels[dy * dst[0] + dx] =
                        VideoSampling.yuvToArgb(y, u, v, standard, range);
            }
        }
        return Bitmap.createBitmap(pixels, dst[0], dst[1],
                Bitmap.Config.ARGB_8888);
    }

    private static int intOr(MediaFormat format, String key, int fallback) {
        try {
            return format != null && format.containsKey(key)
                    ? format.getInteger(key) : fallback;
        } catch (Exception e) {
            return fallback;
        }
    }
}
