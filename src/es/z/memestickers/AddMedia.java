package es.z.memestickers;
import java.util.*;import java.util.Locale;import java.util.regex.*;
/** Ayudas puras botón ➕ y contador WhatsApp (testeable). */
public final class AddMedia {
 public static final int MIN=3,MAX=30;
 private AddMedia(){}
 public static String counter(int n){return Math.max(0,Math.min(MAX,n))+" / "+MAX;}
 public static boolean canAdd(int n){return n<MAX;}
 public static boolean counterVisible(int n){return n>0;}
 public static boolean whatsappVisible(int n,boolean manualExportedMode){return n>0&&!manualExportedMode;}
 public static boolean canCreate(int n){return n>=MIN&&n<=MAX;}
 public static boolean isImageUrl(String u){if(u==null)return false;String p=u.toLowerCase(Locale.US);int q=p.indexOf('?');if(q>=0)p=p.substring(0,q);return p.endsWith(".jpg")||p.endsWith(".jpeg")||p.endsWith(".png")||p.endsWith(".webp")||p.contains("pbs.twimg.com/media")||p.contains("cdninstagram")||p.contains("pinimg.com");}
 public static boolean isAnimatedUrl(String u){int k=LinkParser.directKind(u);return k==LinkParser.KIND_GIF||k==LinkParser.KIND_VIDEO||k==LinkParser.KIND_X_STATUS;}
 public static String ogContent(String html,String prop){if(html==null)return null;Matcher m=Pattern.compile("property=[\"']og:"+prop+"(?::url)?[\"']\\s+content=[\"']([^\"']+)[\"']",Pattern.CASE_INSENSITIVE).matcher(html);if(m.find())return m.group(1).replace("&amp;","&");m=Pattern.compile("content=[\"']([^\"']+)[\"']\\s+property=[\"']og:"+prop+"(?::url)?[\"']",Pattern.CASE_INSENSITIVE).matcher(html);return m.find()?m.group(1).replace("&amp;","&"):null;}
 public static int classifyMime(String mime,String name){return LocalFiles.classify(name,mime);}

 public static boolean isInstagramUrl(String u){if(u==null)return false;String x=u.toLowerCase(Locale.US);return x.contains("://instagram.com/")||x.contains("://www.instagram.com/")||x.contains(".instagram.com/");}
 public static boolean isInstagramStory(String u){return isInstagramUrl(u)&&u.toLowerCase(Locale.US).contains("/stories/");}
 public static String instagramStoryId(String u){if(!isInstagramStory(u))return null;Matcher m=Pattern.compile("/stories/[^/]+/(\\d+)").matcher(u);return m.find()?m.group(1):null;}
 public static List<String> instagramCandidates(String u){LinkedHashSet<String> o=new LinkedHashSet<>();if(u==null)return new ArrayList<>(o);String base=u.split("#")[0];o.add(base);String noq=base.split("\\?")[0];if(!noq.endsWith("/"))noq+="/";o.add(noq+"?__a=1&__d=dis");Matcher m=Pattern.compile("^(https://(?:www\\.)?instagram\\.com/(?:p|reel|reels|tv)/[^/?#]+/?)").matcher(base);if(m.find()){String b=m.group(1);if(!b.endsWith("/"))b+="/";o.add(b+"embed/");o.add(b+"media/?size=l");}return new ArrayList<>(o);}
 public static boolean looksLikeLoginWall(String html,String finalUrl){String x=((html==null?"":html)+" "+(finalUrl==null?"":finalUrl)).toLowerCase(Locale.US);return x.contains("/accounts/login")||x.contains("login/?next=")||x.contains("\"require_login\":true")||x.contains("please log in")||x.contains("inicia sesión para ver");}
 private static String unesc(String u){return u==null?null:u.replace("\\/","/").replace("\\u0026","&").replace("&amp;","&");}
 private static boolean profilePic(String u){String x=u.toLowerCase(Locale.US);return x.contains("t51.2885-19")||x.contains("/s150x150/")||x.contains("profile_pic");}
 public static String extractInstagramVideo(String html){if(html==null)return null;String h=unesc(html);String og=ogContent(h,"video");if(og!=null&&!profilePic(og))return unesc(og);Matcher m=Pattern.compile("\"(?:video_url|videoUrl)\"\\s*:\\s*\"([^\"]+)\"").matcher(h);while(m.find()){String u=unesc(m.group(1));if(u.contains("cdninstagram")||u.contains(".mp4"))return u;}m=Pattern.compile("https://[^\"'\\\\ ]+\\.mp4(?:\\?[^\"'\\\\ ]*)?").matcher(h);while(m.find()){String u=unesc(m.group());if(u.contains("cdninstagram"))return u;}return null;}
 public static String extractInstagramImage(String html){if(html==null)return null;String h=unesc(html);List<String> c=new ArrayList<>();Matcher m=Pattern.compile("\"(?:display_url|displayUrl|thumbnail_src|image_url)\"\\s*:\\s*\"([^\"]+)\"").matcher(h);while(m.find())c.add(unesc(m.group(1)));String og=ogContent(h,"image");if(og!=null)c.add(unesc(og));m=Pattern.compile("https://[^\"'\\\\ ]+(?:cdninstagram[^\"'\\\\ ]*)\\.(?:jpg|jpeg|png|webp)(?:\\?[^\"'\\\\ ]*)?").matcher(h);while(m.find())c.add(unesc(m.group()));String best=null;int bs=-1;for(String u:c){if(u==null||profilePic(u)||!isImageUrl(u))continue;int sc=u.length();if(u.contains("s1080x"))sc+=10000;if(u.contains("e35"))sc+=5000;if(u.contains("s640x"))sc+=2000;if(sc>bs){bs=sc;best=u;}}return best;}
}
