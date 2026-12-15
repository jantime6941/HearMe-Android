package com.hearme.app;

import android.os.Handler;
import android.os.Looper;
import com.google.mlkit.nl.translate.TranslateLanguage;
import com.google.mlkit.nl.translate.Translation;
import com.google.mlkit.nl.translate.Translator;
import com.google.mlkit.nl.translate.TranslatorOptions;
import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.HashMap;

// Process-local, main-thread conversation timeline. Original text is never
// replaced or hidden by a pending or unsuccessful translation.
final class ConversationStore {
    static final class Message {
        final boolean typed;
        final long time = System.currentTimeMillis();
        final String source, target;
        String original, translation = "", state = "";
        boolean partial;
        Message(String text, String from, String to, boolean typed, boolean partial) {
            original=text; source=from; target=to; this.typed=typed; this.partial=partial;
        }
    }
    private static final ArrayList<Message> rows = new ArrayList<>();
    private static final Handler main = new Handler(Looper.getMainLooper());
    private static final HashMap<String, Pipe> pipes = new HashMap<>();
    private static Message live;
    private static long revision;
    private static final int LIMIT=100;
    static long revision() { return revision; }
    static ArrayList<Message> snapshot() { return new ArrayList<>(rows); }
    private static void changed() { revision++; }
    private static boolean retained(Message m) { return rows.contains(m); }
    private static void insert(Message m) {
        rows.add(m);
        while (rows.size()>LIMIT) {
            Message old=rows.remove(0);
            if (old==live) live=null;
        }
        changed();
    }
    static void partial(String text, String from, String to) {
        if (text==null || text.trim().isEmpty()) return;
        if (live==null || !retained(live)) {
            live=new Message(text,from,to,false,true);
            insert(live);
        } else if (!live.original.equals(text)) {
            live.original=text; changed();
        }
    }
    static void microphoneFinal(String text, String from, String to) {
        if (text==null || text.trim().isEmpty()) return;
        Message m=live;
        live=null;
        if (m==null || !retained(m)) {
            m=new Message(text,from,to,false,false); insert(m);
        } else {
            m.original=text; m.partial=false; changed();
        }
        translate(m);
    }
    static void discardPartial() {
        if (live!=null) { rows.remove(live); live=null; changed(); }
    }
    static void speech(String text,String from,String to) {
        add(text,from,to,false);
    }
    static void typed(String text,String from,String to) {
        add(text,from,to,true);
    }
    private static void add(String text,String from,String to,boolean typed) {
        if (text==null || text.trim().isEmpty()) return;
        Message m=new Message(text.trim(),from,to,typed,false);
        insert(m); translate(m);
    }
    private static void translate(Message m) {
        if (m.source==null || m.target==null || m.source.equals(m.target)) return;
        if (!TranslateLanguage.getAllLanguages().contains(m.source)
                || !TranslateLanguage.getAllLanguages().contains(m.target)) {
            m.state="unsupported"; changed(); return;
        }
        String key=m.source+":"+m.target;
        Pipe p=pipes.get(key);
        if (p==null) {
            p=new Pipe(key,m.source,m.target);
            pipes.put(key,p);
        }
        m.state="pending"; changed();
        p.queue.add(m); p.next();
    }
    private static final class Pipe {
        final String key,from,to;
        final ArrayDeque<Message> queue=new ArrayDeque<>();
        Translator client;
        boolean busy, ready;
        Pipe(String key,String from,String to) { this.key=key; this.from=from; this.to=to; }
        void next() {
            if (busy) return;
            while (!queue.isEmpty() && !retained(queue.peek())) queue.remove();
            if (queue.isEmpty()) { close(); return; }
            busy=true;
            if (client==null) {
                try {
                    client=Translation.getClient(new TranslatorOptions.Builder()
                            .setSourceLanguage(from).setTargetLanguage(to).build());
                    client.downloadModelIfNeeded().addOnSuccessListener(v -> {
                        ready=true; busy=false; next();
                    }).addOnFailureListener(e -> failAll("download"));
                } catch (RuntimeException e) { failAll("download"); }
                return;
            }
            if (!ready) { failAll("download"); return; }
            Message m=queue.remove();
            try {
                client.translate(m.original).addOnSuccessListener(v -> {
                    if (retained(m)) {
                        m.translation=v==null ? "" : v.trim();
                        m.state=m.translation.isEmpty() ? "failed" : "";
                        changed();
                    }
                    busy=false; next();
                }).addOnFailureListener(e -> {
                    if (retained(m)) { m.state="failed"; changed(); }
                    busy=false; next();
                });
            } catch (RuntimeException e) {
                if (retained(m)) { m.state="failed"; changed(); }
                busy=false;
                // defer to avoid recursion if multiple requests fail synchronously
                main.post(this::next);
            }
        }
        void failAll(String why) {
            while (!queue.isEmpty()) {
                Message m=queue.remove();
                if (retained(m)) m.state=why;
            }
            changed(); busy=false; close();
        }
        void close() {
            if (client!=null) { client.close(); client=null; }
            ready=false;
            if (pipes.get(key)==this) pipes.remove(key);
        }
    }
    static void retryFailed() {
        for (Message m:new ArrayList<>(rows))
            if ("download".equals(m.state) || "failed".equals(m.state)) translate(m);
    }
}
