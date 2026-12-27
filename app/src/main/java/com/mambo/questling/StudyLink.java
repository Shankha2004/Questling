package com.mambo.questling;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.*;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;

/** Reads only public HTTPS study pages. No account cookies, credentials or arbitrary redirects. */
final class StudyLink {
    static boolean video(String value){
        try{String h=new URL(value.trim()).getHost().toLowerCase(Locale.ROOT);
            return h.equals("youtu.be")||h.equals("youtube.com")||h.endsWith(".youtube.com")||h.equals("vimeo.com")||h.endsWith(".vimeo.com")||h.equals("dailymotion.com")||h.endsWith(".dailymotion.com");
        }catch(Exception e){return false;}
    }
    static URL publicUrl(String value)throws Exception{
        URL u=new URL(value.trim());
        if(!"https".equalsIgnoreCase(u.getProtocol())||u.getUserInfo()!=null||u.getHost().isEmpty()||(u.getPort()!=-1&&u.getPort()!=443))
            throw new IOException("Use a public HTTPS webpage or video link.");
        for(InetAddress ip:InetAddress.getAllByName(u.getHost())){
            byte[] b=ip.getAddress();
            if(ip.isAnyLocalAddress()||ip.isLoopbackAddress()||ip.isLinkLocalAddress()||ip.isSiteLocalAddress()||ip.isMulticastAddress()||
                (b.length==4&&((b[0]&255)==0||(b[0]&255)==100&&(b[1]&192)==64||(b[0]&255)>=224))||
                (b.length==16&&(b[0]&254)==252))
                throw new IOException("Private or local network addresses aren't supported.");
        }
        return u;
    }
    static String decode(String s){
        s=s.replace("&nbsp;"," ").replace("&amp;","&").replace("&lt;","<").replace("&gt;",">").replace("&quot;","\"").replace("&#39;","'").replace("&apos;","'");
        Matcher m=Pattern.compile("&#(x[0-9a-fA-F]+|[0-9]+);").matcher(s);
        StringBuffer b=new StringBuffer();while(m.find()){String r=" ";try{
            String n=m.group(1);int k=n.startsWith("x")?Integer.parseInt(n.substring(1),16):Integer.parseInt(n);
            if(Character.isValidCodePoint(k)&&!Character.isISOControl(k))r=new String(Character.toChars(k));
        }catch(Exception ignored){}m.appendReplacement(b,Matcher.quoteReplacement(r));}m.appendTail(b);
        return b.toString().replaceAll("&[A-Za-z]+;"," ");
    }
    static String extract(String html){
        String s=html.replaceAll("(?is)<!--.*?-->"," ").replaceAll("(?is)<(script|style|noscript|svg|nav|footer|header|form|aside)[^>]*>.*?</\\1\\s*>"," ");
        Matcher main=Pattern.compile("(?is)<(article|main)\\b[^>]*>(.*?)</\\1\\s*>").matcher(s);
        if(main.find()&&StudyReview.words(main.group(2)).size()>15)s=main.group(2);
        s=s.replaceAll("(?i)</?(p|div|li|br|h[1-6]|pre|section|tr)\\b[^>]*>","\n").replaceAll("(?s)<[^>]+>"," ");
        s=decode(s).replaceAll("[\\t ]+"," ").replaceAll("(?m)^ +| +$","").replaceAll("\\n{3,}","\n\n").trim();
        return s.substring(0,Math.min(s.length(),StudyReview.MAX_MATERIAL));
    }
    private static boolean youtube(URL u){
        String h=u.getHost().toLowerCase(Locale.ROOT);return h.equals("youtu.be")||h.equals("youtube.com")||h.endsWith(".youtube.com");
    }
    private static String getVideoBody(URL initial,int limit)throws Exception{
        URL url=initial;
        for(int hop=0;hop<4;hop++){
            HttpsURLConnection c=(HttpsURLConnection)url.openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(10000);c.setReadTimeout(12000);
            c.setRequestProperty("User-Agent","Mozilla/5.0 (Linux; Android 13) Questling/0.4");
            c.setRequestProperty("Accept","text/html,application/json,text/xml,*/*");
            try{
                int code=c.getResponseCode();
                if(code>=300&&code<400){String loc=c.getHeaderField("Location");if(loc==null)throw new IOException("Video source could not be read.");url=publicUrl(new URL(url,loc).toString());if(!youtube(url))throw new IOException("Video captions aren't publicly accessible here.");continue;}
                if(code!=200)throw new IOException("Public captions unavailable (HTTP "+code+").");
                ByteArrayOutputStream b=new ByteArrayOutputStream();try(InputStream in=c.getInputStream()){
                    byte[] chunk=new byte[8192];int n;while((n=in.read(chunk))!=-1){if(b.size()+n>limit)break;b.write(chunk,0,n);}
                }
                return new String(b.toByteArray(),StandardCharsets.UTF_8);
            }finally{c.disconnect();}
        }
        throw new IOException("Public captions unavailable.");
    }
    /** Parse only public caption tracks explicitly present in the video page. */
    static JSONArray captionTracks(String page)throws JSONException{
        int key=page.indexOf("\"captionTracks\"");
        if(key<0)throw new JSONException("No public captions");
        int start=page.indexOf('[',key);if(start<0)throw new JSONException("No caption tracks");
        int depth=0;boolean quoted=false,escape=false;
        for(int i=start;i<page.length();i++){
            char ch=page.charAt(i);
            if(quoted){if(escape)escape=false;else if(ch=='\\')escape=true;else if(ch=='"')quoted=false;continue;}
            if(ch=='"'){quoted=true;continue;}if(ch=='[')depth++;if(ch==']'&&--depth==0)return new JSONArray(page.substring(start,i+1));
        }
        throw new JSONException("Incomplete caption data");
    }
    static String captionText(String raw){
        StringBuilder out=new StringBuilder();
        try{JSONArray events=new JSONObject(raw).getJSONArray("events");for(int i=0;i<events.length();i++){
            JSONArray segs=events.getJSONObject(i).optJSONArray("segs");if(segs==null)continue;
            for(int j=0;j<segs.length();j++)out.append(segs.getJSONObject(j).optString("utf8",""));
            out.append(' ');if(out.length()>=StudyReview.MAX_MATERIAL)break;
        }}catch(Exception e){
            Matcher m=Pattern.compile("(?is)<text\\b[^>]*>(.*?)</text>").matcher(raw);
            while(m.find()&&out.length()<StudyReview.MAX_MATERIAL)out.append(decode(m.group(1))).append(' ');
        }
        String text=out.toString().replaceAll("\\s+"," ").trim();return text.substring(0,Math.min(text.length(),StudyReview.MAX_MATERIAL));
    }
    private static String readVideo(String initial)throws Exception{
        URL u=publicUrl(initial);
        if(!youtube(u))throw new IOException("This video host does not expose supported public captions. Paste a transcript or notes.");
        try{
            JSONArray tracks=captionTracks(getVideoBody(u,3_000_000));
            JSONObject track=null;
            for(int i=0;i<tracks.length();i++){
                JSONObject item=tracks.getJSONObject(i);if(track==null)track=item;
                if(item.optString("languageCode").startsWith("en")){track=item;break;}
            }
            if(track==null)throw new IOException("No caption tracks");
            String base=track.getString("baseUrl");URL caption=publicUrl(base+(base.contains("?")?"&":"?")+"fmt=json3");
            if(!youtube(caption))throw new IOException("Unsupported caption location");
            String text=captionText(getVideoBody(caption,2_000_000));
            if(StudyReview.words(text).size()<16)throw new IOException("Not enough captions");
            return text;
        }catch(Exception e){throw new IOException("Couldn't read public video captions. Paste its transcript or your key notes instead.");}
    }
    static String read(String initial)throws Exception{
        if(video(initial))return readVideo(initial);
        URL url=publicUrl(initial);
        for(int hop=0;hop<4;hop++){
            HttpsURLConnection c=(HttpsURLConnection)url.openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(10000);c.setReadTimeout(12000);
            c.setRequestProperty("Accept","text/html,text/plain,application/xhtml+xml");c.setRequestProperty("User-Agent","Questling study reader");
            try{
                int status=c.getResponseCode();
                if(status>=300&&status<400){String loc=c.getHeaderField("Location");if(loc==null)throw new IOException("Page redirected without a destination.");url=publicUrl(new URL(url,loc).toString());if(video(url.toString()))throw new IOException("Video link: paste a transcript or notes.");continue;}
                if(status!=200)throw new IOException("Page is unavailable (HTTP "+status+"). Paste its relevant text instead.");
                String type=c.getContentType();if(type!=null&&!type.toLowerCase(Locale.ROOT).contains("text/")&&!type.toLowerCase(Locale.ROOT).contains("xhtml"))throw new IOException("This source is not a readable webpage. Paste its text or add page photos.");
                ByteArrayOutputStream b=new ByteArrayOutputStream();try(InputStream in=c.getInputStream()){
                    byte[] chunk=new byte[8192];int n;while((n=in.read(chunk))!=-1){if(b.size()+n>1_200_000)break;b.write(chunk,0,n);}
                }
                String raw=new String(b.toByteArray(),StandardCharsets.UTF_8);
                String out=type!=null&&type.contains("text/plain")?raw.substring(0,Math.min(raw.length(),StudyReview.MAX_MATERIAL)):extract(raw);
                if(StudyReview.words(out).size()<16)throw new IOException("Not enough readable source text. Paste notes or a transcript instead.");
                return out;
            }finally{c.disconnect();}
        }
        throw new IOException("Too many redirects. Paste the relevant text instead.");
    }
}
