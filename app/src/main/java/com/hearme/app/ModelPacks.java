package com.hearme.app;

import android.content.Context;
import java.io.*;
import java.net.URL;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;
import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream;
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream;

/** Private, versioned ASR packs. No microphone/audio/text is sent by this class. */
final class ModelPacks {
    static final String EN_BASE = "whisper_en_base";
    static final String THAI_LAB = "lomasub_th_lab";
    static final String[] GROUPS = {"zipformer_th", "whisper_en", "whisper", EN_BASE, THAI_LAB};
    static final AtomicBoolean busy = new AtomicBoolean();
    private static JSONObject manifest;
    static final int DOWNLOAD = 0, EXTRACT = 1, ACTIVATE = 2;
    interface Progress { void update(int phase, long done, long total); }

    // Count compressed bytes actually consumed, including entries that are
    // skipped. Bzip2 archives may contain large unused floating-point weights.
    private static InputStream countedArchive(File file, AtomicBoolean cancel,
                                               Progress progress) throws IOException {
        final long total = file.length();
        return new BufferedInputStream(new FilterInputStream(new FileInputStream(file)) {
            private long count;
            private void report(long n) {
                if (n <= 0) return;
                count += n;
                if (progress != null) progress.update(EXTRACT, Math.min(count,total),total);
            }
            @Override public int read() throws IOException {
                cancelled(cancel);
                int n = in.read();
                if(n >= 0) report(1);
                return n;
            }
            @Override public int read(byte[] b,int off,int len) throws IOException {
                cancelled(cancel);
                int n = in.read(b,off,len);
                report(n);
                return n;
            }
            @Override public long skip(long n) throws IOException {
                cancelled(cancel);
                long skipped = in.skip(Math.min(n,65536L));
                report(skipped);
                return skipped;
            }
        },65536);
    }
    static String group(String language, boolean forceWhisper) {
        if ("th".equals(language) && !forceWhisper) return GROUPS[0];
        return "en".equals(language) ? GROUPS[1] : GROUPS[2];
    }
    static boolean isEnglishPack(String id) { return "whisper_en".equals(id) || EN_BASE.equals(id); }
    static String englishPack(Context c) {
        String selected = c.getSharedPreferences("speech_model_choice",Context.MODE_PRIVATE)
                .getString("english","whisper_en");
        return EN_BASE.equals(selected) ? EN_BASE : "whisper_en";
    }
    static void selectEnglishPack(Context c,String id) {
        if (!isEnglishPack(id) || !ready(c,id)) throw new IllegalArgumentException("English pack unavailable");
        c.getSharedPreferences("speech_model_choice",Context.MODE_PRIVATE).edit().putString("english",id).apply();
    }
    static boolean isThaiPack(String id) { return "zipformer_th".equals(id) || THAI_LAB.equals(id); }
    static String thaiPack(Context c) {
        String selected = c.getSharedPreferences("speech_model_choice",Context.MODE_PRIVATE)
                .getString("thai","zipformer_th");
        return THAI_LAB.equals(selected) ? THAI_LAB : "zipformer_th";
    }
    static void selectThaiPack(Context c,String id) {
        if (!isThaiPack(id) || !ready(c,id)) throw new IllegalArgumentException("Thai pack unavailable");
        c.getSharedPreferences("speech_model_choice",Context.MODE_PRIVATE).edit().putString("thai",id).apply();
    }
    static String group(Context c,String language,boolean forceWhisper) {
        if ("th".equals(language) && !forceWhisper) return thaiPack(c);
        return "en".equals(language) ? englishPack(c) : group(language,forceWhisper);
    }
    private static synchronized JSONObject manifest(Context c) throws Exception {
        if (manifest == null) {
            try (InputStream in = c.getAssets().open("model-packs.json");
                 ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] buf = new byte[4096]; int n;
                while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
                manifest = new JSONObject(out.toString("UTF-8"));
            }
        }
        return manifest;
    }
    private static JSONObject pack(Context c, String id) throws Exception {
        if (!java.util.Arrays.asList(GROUPS).contains(id)) throw new IOException("Unknown model");
        return manifest(c).getJSONObject(id);
    }
    private static File root(Context c) { return new File(c.getNoBackupFilesDir(), "asr-packs-v1"); }
    private static File dir(Context c, String id) { return new File(root(c), id); }
    private static String stamp(JSONObject p) throws Exception {
        return p.getString("revision");
    }
    private static boolean complete(File folder, JSONObject p) throws Exception {
        File marker = new File(folder, ".ready");
        if (!marker.isFile() || marker.length() > 128) return false;
        byte[] data = java.nio.file.Files.readAllBytes(marker.toPath());
        String saved = new String(data, java.nio.charset.StandardCharsets.UTF_8);
        boolean legacy = !stamp(p).equals(saved) && p.optString("legacyRevision", "").equals(saved) && !saved.isEmpty();
        if (!stamp(p).equals(saved) && !legacy) return false;
        JSONArray files = p.getJSONArray("files");
        for (int i=0;i<files.length();i++) {
            JSONObject f=files.getJSONObject(i);
            File path=new File(folder,f.getString("name"));
            if (!path.isFile() || path.length()!=f.getLong("size")) return false;
        }
        // Migrate previously verified packs to an identity based only on model
        // filenames, lengths and hashes, not download URLs or archive format.
        if (legacy) {
            File tmp = null;
            try {
                tmp = File.createTempFile(".ready-", ".tmp", folder);
                java.nio.file.Files.write(tmp.toPath(), stamp(p).getBytes(java.nio.charset.StandardCharsets.UTF_8));
                java.nio.file.Files.move(tmp.toPath(), marker.toPath(),
                        java.nio.file.StandardCopyOption.ATOMIC_MOVE,
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ignored) {
                // The matching legacy stamp remains usable if migration fails.
            } finally { if (tmp != null) tmp.delete(); }
        }
        return true;
    }
    static boolean ready(Context c, String id) {
        try { return complete(dir(c,id),pack(c,id)); } catch (Exception e) { return false; }
    }
    static String path(Context c, String id, String file) {
        if (!ready(c,id)) throw new IllegalStateException("Speech model not downloaded: "+id);
        return new File(dir(c,id),file).getAbsolutePath();
    }
    static long size(Context c, String id) {
        try {
            JSONArray a=pack(c,id).getJSONArray("files"); long n=0;
            for(int i=0;i<a.length();i++) n+=a.getJSONObject(i).getLong("size");
            return n;
        } catch(Exception e) { return -1; }
    }
    static boolean usesArchive(Context c, String id) {
        try { return pack(c,id).has("archive"); } catch(Exception e) { return false; }
    }
    static long downloadSize(Context c, String id) {
        try {
            JSONObject p=pack(c,id);
            return p.has("archive") ? p.getJSONObject("archive").getLong("size") : size(c,id);
        } catch(Exception e) { return -1; }
    }
    static boolean hasFiles(Context c,String id) { return dir(c,id).exists() || new File(root(c),id+".part").exists(); }
    private static void erase(File f) throws IOException {
        if (f.isDirectory()) {
            File[] children=f.listFiles();
            if(children==null) throw new IOException("Cannot list model folder");
            for(File child:children) erase(child);
        }
        if(f.exists() && !f.delete()) throw new IOException("Cannot remove model file");
    }
    static void remove(Context c,String id) throws Exception {
        pack(c,id);
        erase(new File(root(c),id+".part"));
        erase(dir(c,id));
    }
    private static void cancelled(AtomicBoolean cancel) throws IOException {
        if(cancel.get() || Thread.currentThread().isInterrupted()) throw new IOException("Cancelled");
    }
    private static String hex(byte[] b) {
        StringBuilder s=new StringBuilder();
        for(byte x:b) s.append(String.format(Locale.ROOT,"%02x",x&255));
        return s.toString();
    }
    private static void verifiedCopy(InputStream in,File dest,JSONObject spec,AtomicBoolean cancel,
                                     Progress progress,long offset,long total,boolean exactEof) throws Exception {
        long expected=spec.getLong("size"), count=0;
        MessageDigest md=MessageDigest.getInstance("SHA-256");
        try(FileOutputStream out=new FileOutputStream(dest)) {
            byte[] buf=new byte[65536];
            while(count<expected) {
                cancelled(cancel);
                int n=in.read(buf,0,(int)Math.min(buf.length,expected-count));
                if(n<0) throw new IOException("Incomplete model");
                if(n==0) continue;
                out.write(buf,0,n); md.update(buf,0,n); count+=n;
                if(progress!=null) progress.update(DOWNLOAD,offset+count,total);
            }
            // The expected length and SHA-256 authenticate the file bytes.
            // Do not wait for a network EOF after all expected bytes arrive.
            out.getFD().sync();
        }
        if(!hex(md.digest()).equalsIgnoreCase(spec.getString("sha256")))
            throw new IOException("Model checksum mismatch");
    }
    private static void fetch(JSONObject spec,File dest,AtomicBoolean cancel,Progress progress,long offset,long total) throws Exception {
        URL url=new URL(spec.getString("url"));
        if(!"https".equals(url.getProtocol())) throw new IOException("HTTPS required");
        HttpsURLConnection conn=(HttpsURLConnection)url.openConnection();
        conn.setConnectTimeout(20000); conn.setReadTimeout(30000);
        conn.setInstanceFollowRedirects(true);
        conn.setRequestProperty("Accept-Encoding","identity");
        try {
            cancelled(cancel);
            if(conn.getResponseCode()!=200 || !"https".equals(conn.getURL().getProtocol()))
                throw new IOException("Download HTTP "+conn.getResponseCode());
            long advertised = conn.getContentLengthLong();
            if(advertised >= 0 && advertised != spec.getLong("size")) throw new IOException("Unexpected download length");
            try(InputStream in=new BufferedInputStream(conn.getInputStream())) {
                verifiedCopy(in,dest,spec,cancel,progress,offset,total,true);
            }
        } finally { conn.disconnect(); }
    }
    static void install(Context c,String id,AtomicBoolean cancel,Progress progress) throws Exception {
        JSONObject p=pack(c,id);
        if(ready(c,id)) return;
        File r=root(c);
        if(!r.isDirectory() && !r.mkdirs()) throw new IOException("Cannot create model storage");
        File stage=new File(r,id+".part"), dest=dir(c,id);
        erase(stage);
        long bytes=size(c,id), download=downloadSize(c,id);
        if(bytes<=0 || download<=0) throw new IOException("Invalid model manifest");
        if(r.getUsableSpace()<bytes+(p.has("archive")?download:0)+32L*1024*1024)
            throw new IOException("Not enough storage");
        if(!stage.mkdir()) throw new IOException("Cannot create temporary model folder");
        try {
            JSONArray files=p.getJSONArray("files");
            if(p.has("archive")) {
                File archive=new File(stage,"archive.tmp");
                if(progress!=null) progress.update(DOWNLOAD,0,download);
                fetch(p.getJSONObject("archive"),archive,cancel,progress,0,download);
                cancelled(cancel);
                if(progress!=null) progress.update(EXTRACT,0,download);
                java.util.HashMap<String,JSONObject> pending=new java.util.HashMap<>();
                for(int i=0;i<files.length();i++){
                    JSONObject f=files.getJSONObject(i); pending.put(f.getString("entry"),f);
                }
                try(TarArchiveInputStream tar=new TarArchiveInputStream(new BZip2CompressorInputStream(
                        countedArchive(archive,cancel,progress)))) {
                    TarArchiveEntry e;
                    while(!pending.isEmpty() && (e=tar.getNextTarEntry())!=null){
                        cancelled(cancel);
                        JSONObject f=pending.remove(e.getName());
                        if(f==null) continue;
                        if(!e.isFile() || e.getSize()!=f.getLong("size")) throw new IOException("Unexpected archive entry");
                        verifiedCopy(tar,new File(stage,f.getString("name")),f,cancel,null,0,0,false);
                    }
                }
                if(!pending.isEmpty()) throw new IOException("Missing model files");
                erase(archive);
            } else {
                long done=0;
                if(progress!=null) progress.update(DOWNLOAD,0,download);
                for(int i=0;i<files.length();i++){
                    JSONObject f=files.getJSONObject(i);
                    fetch(f,new File(stage,f.getString("name")),cancel,progress,done,download);
                    done+=f.getLong("size");
                }
            }
            cancelled(cancel);
            if(progress!=null) progress.update(ACTIVATE,0,1);
            java.nio.file.Files.write(new File(stage,".ready").toPath(),stamp(p).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            if(!complete(stage,p)) throw new IOException("Model validation failed");
            erase(dest);
            cancelled(cancel);
            if(!stage.renameTo(dest)) throw new IOException("Cannot activate model");
            if(progress!=null) progress.update(ACTIVATE,1,1);
        } finally { erase(stage); }
    }
    private ModelPacks(){}
}
