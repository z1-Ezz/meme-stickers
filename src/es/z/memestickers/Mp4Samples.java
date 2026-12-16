package es.z.memestickers;
import java.util.ArrayList;import java.util.List;
/** Parser MP4 puro: muestras H.264 sin MediaExtractor (Pixel SDK37: extractor sin pista vídeo en GIF X). */
public final class Mp4Samples{
 public static final class Sample{public int offset,size;public long ptsUs;public boolean key;}
 public int width,height,lengthSize=4;public byte[] sps,pps;public final List<Sample> samples=new ArrayList<>();
 private Mp4Samples(){}
 public static Mp4Samples parse(byte[] d){
  if(d==null||d.length<16)return null;
  Mp4Samples best=null;
  for(int[] moov:boxes(d,0,d.length,"moov"))
   for(int[] trak:boxes(d,moov[0],moov[1],"trak")){
    Mp4Samples t=parseTrak(d,trak[0],trak[1]);
    if(t!=null&&t.samples.size()>1&&t.sps!=null&&(best==null||t.samples.size()>best.samples.size()))best=t;
   }
  return best;
 }
 private static Mp4Samples parseTrak(byte[] d,int s,int e){
  Mp4Samples r=new Mp4Samples();long timescale=0;boolean vide=false;
  int[] mdia=first(d,s,e,"mdia");if(mdia==null)return null;
  int[] hdlr=first(d,mdia[0],mdia[1],"hdlr");
  if(hdlr!=null&&hdlr[0]+12<=hdlr[1])vide="vide".equals(type(d,hdlr[0]+8));
  int[] mdhd=first(d,mdia[0],mdia[1],"mdhd");
  if(mdhd!=null){int v=d[mdhd[0]]&255;int o=mdhd[0]+4+(v==1?16:8);if(o+4<=mdhd[1])timescale=u32(d,o);}
  int[] tkhd=first(d,s,e,"tkhd");
  if(tkhd!=null&&tkhd[1]-tkhd[0]>=8){r.width=(int)(u32(d,tkhd[1]-8)>>16);r.height=(int)(u32(d,tkhd[1]-4)>>16);}
  int[] minf=first(d,mdia[0],mdia[1],"minf");if(minf==null)return null;
  int[] stbl=first(d,minf[0],minf[1],"stbl");if(stbl==null)return null;
  // stsd -> avc1/hev1/mp4v entry + avcC
  int[] stsd=first(d,stbl[0],stbl[1],"stsd");
  if(stsd!=null&&stsd[0]+8<=stsd[1]){
   int p=stsd[0]+8;
   if(p+8<=stsd[1]){long sz=u32(d,p);String codec=type(d,p+4);
    if(!"avc1".equals(codec)&&!"avc3".equals(codec))return null;
    int entryEnd=(int)Math.min(stsd[1],p+Math.max(8,sz));
    if(p+8+24+4<=entryEnd){r.width=u16(d,p+8+24);r.height=u16(d,p+8+26);}
    int[] avcC=first(d,p+8+78,entryEnd,"avcC");
    if(avcC==null)avcC=first(d,p+8,entryEnd,"avcC");
    if(avcC!=null)parseAvcC(d,avcC[0],avcC[1],r);
   }
  }
  if(r.sps==null)return null;
  List<Integer> sizes=new ArrayList<>(),sync=new ArrayList<>();
  int[] stsz=first(d,stbl[0],stbl[1],"stsz");
  if(stsz!=null&&stsz[0]+12<=stsz[1]){long fixed=u32(d,stsz[0]+4);long n=u32(d,stsz[0]+8);
   for(long i=0;i<n&&stsz[0]+12+i*4+4<=stsz[1];i++)sizes.add((int)(fixed>0?fixed:u32(d,(int)(stsz[0]+12+i*4))));}
  int n=sizes.size();if(n<2)return null;
  long[] dts=new long[n],pts=new long[n];
  int[] stts=first(d,stbl[0],stbl[1],"stts");
  if(stts!=null){int idx=0;long t=0;long c=stts[0]+8<=stts[1]?u32(d,stts[0]+4):0;
   for(long i=0;i<c;i++){int p=(int)(stts[0]+8+i*8);if(p+8>stts[1])break;long cnt=u32(d,p),delta=u32(d,p+4);
    for(long j=0;j<cnt&&idx<n;j++){dts[idx++]=t;t+=delta;}}}
  for(int i=0;i<n;i++)pts[i]=dts[i];
  int[] ctts=first(d,stbl[0],stbl[1],"ctts");
  if(ctts!=null){int ver=d[ctts[0]]&255;int idx=0;long c=u32(d,ctts[0]+4);
   for(long i=0;i<c;i++){int p=(int)(ctts[0]+8+i*8);if(p+8>ctts[1])break;long cnt=u32(d,p);long off=ver==1?(int)u32(d,p+4):u32(d,p+4);
    for(long j=0;j<cnt&&idx<n;j++)pts[idx++]+=off;}}
  int[] stss=first(d,stbl[0],stbl[1],"stss");
  if(stss!=null){long c=u32(d,stss[0]+4);for(long i=0;i<c;i++){int p=(int)(stss[0]+8+i*4);if(p+4<=stss[1])sync.add((int)u32(d,p)-1);}}
  // chunks: stsc + stco/co64
  List<long[]> stsc=new ArrayList<>();int[] b=first(d,stbl[0],stbl[1],"stsc");
  if(b!=null){long c=u32(d,b[0]+4);for(long i=0;i<c;i++){int p=(int)(b[0]+8+i*12);if(p+12<=b[1])stsc.add(new long[]{u32(d,p),u32(d,p+4)});}}
  List<Long> chunks=new ArrayList<>();
  b=first(d,stbl[0],stbl[1],"stco");
  if(b!=null){long c=u32(d,b[0]+4);for(long i=0;i<c;i++){int p=(int)(b[0]+8+i*4);if(p+4<=b[1])chunks.add(u32(d,p));}}
  else{b=first(d,stbl[0],stbl[1],"co64");if(b!=null){long c=u32(d,b[0]+4);for(long i=0;i<c;i++){int p=(int)(b[0]+8+i*8);if(p+8<=b[1])chunks.add(u64(d,p));}}}
  if(chunks.isEmpty()||stsc.isEmpty())return null;
  long scale=timescale>0?timescale:1000;
  int sampleIdx=0;
  for(int chunk=0;chunk<chunks.size()&&sampleIdx<n;chunk++){
   int perChunk=0;for(long[] e2:stsc)if(chunk+1>=e2[0])perChunk=(int)e2[1];
   long off=chunks.get(chunk);
   for(int j=0;j<perChunk&&sampleIdx<n;j++){
    int size=sizes.get(sampleIdx);
    if(off<0||off+size>d.length)return null;
    Sample sm=new Sample();sm.offset=(int)off;sm.size=size;
    sm.ptsUs=Math.round(pts[sampleIdx]*1000000.0/scale);
    sm.key=sync.isEmpty()||sync.contains(sampleIdx);
    r.samples.add(sm);off+=size;sampleIdx++;
   }
  }
  if(r.samples.size()<2)return null;
  if(!vide&&r.width<=0)return null;
  return r;
 }
 private static void parseAvcC(byte[] d,int s,int e,Mp4Samples r){
  if(s+7>e)return;r.lengthSize=(d[s+4]&3)+1;int p=s+5;int ns=d[p++]&31;
  for(int i=0;i<ns&&p+2<=e;i++){int len=u16(d,p);p+=2;if(p+len>e)return;if(i==0)r.sps=java.util.Arrays.copyOfRange(d,p,p+len);p+=len;}
  if(p>=e)return;int np=d[p++]&255;
  for(int i=0;i<np&&p+2<=e;i++){int len=u16(d,p);p+=2;if(p+len>e)return;if(i==0)r.pps=java.util.Arrays.copyOfRange(d,p,p+len);p+=len;}
 }
 static List<int[]> boxes(byte[] d,int s,int e,String want){
  List<int[]> out=new ArrayList<>();int p=s;
  while(p+8<=e&&p+8<=d.length){long size=u32(d,p);int hdr=8;
   if(size==1&&p+16<=e){size=u64(d,p+8);hdr=16;}else if(size==0)size=e-p;
   if(size<hdr||size>Integer.MAX_VALUE)break;
   int end=(int)Math.min(e,p+size);
   if(want.equals(type(d,p+4)))out.add(new int[]{p+hdr,end});
   if(size<=0)break;p+=(int)size;}
  return out;
 }
 private static int[] first(byte[] d,int s,int e,String t){List<int[]> l=boxes(d,s,e,t);return l.isEmpty()?null:l.get(0);}
 private static String type(byte[] d,int p){return p+4<=d.length?new String(d,p,4,java.nio.charset.StandardCharsets.US_ASCII):"";}
 private static int u16(byte[] d,int p){return ((d[p]&255)<<8)|(d[p+1]&255);}
 private static long u32(byte[] d,int p){return ((long)(d[p]&255)<<24)|((d[p+1]&255)<<16)|((d[p+2]&255)<<8)|(d[p+3]&255);}
 private static long u64(byte[] d,int p){return (u32(d,p)<<32)|u32(d,p+4);}
 /** AVCC (longitud+NAl) -> Annex B; MediaCodec con csd Annex B no acepta muestras AVCC crudas (emitted=0 en Pixel). Keyframe lleva SPS/PPS en banda. */
 public byte[] sampleAnnexB(byte[] d,Sample sm){
  java.io.ByteArrayOutputStream o=new java.io.ByteArrayOutputStream(sm.size+64);
  if(sm.key){writeAnnex(o,sps);writeAnnex(o,pps);}
  int pos=sm.offset,end=Math.min(d.length,sm.offset+sm.size);
  while(pos+lengthSize<=end){long len=0;for(int i=0;i<lengthSize;i++)len=(len<<8)|(d[pos+i]&255);pos+=lengthSize;
   if(len<=0||pos+len>end)break;
   o.write(0);o.write(0);o.write(0);o.write(1);o.write(d,pos,(int)len);pos+=len;}
  return o.toByteArray();
 }
 private static void writeAnnex(java.io.ByteArrayOutputStream o,byte[] nal){if(nal==null)return;o.write(0);o.write(0);o.write(0);o.write(1);o.write(nal,0,nal.length);}
 public long minPtsUs(){long m=Long.MAX_VALUE;for(Sample sm:samples)m=Math.min(m,sm.ptsUs);return m==Long.MAX_VALUE?0:m;}
 /** Annex B con start codes para csd-0/csd-1. */
 public static byte[] annexB(byte[] nal){if(nal==null)return null;byte[] o=new byte[nal.length+4];o[3]=1;System.arraycopy(nal,0,o,4,nal.length);return o;}
}
