package com.hearme.app;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.hardware.display.DisplayManager;
import android.os.Binder;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.view.Display;
import android.view.WindowManager;
import com.google.mlkit.nl.translate.Translation;
import com.google.mlkit.nl.translate.TranslateLanguage;
import com.google.mlkit.nl.translate.Translator;
import com.google.mlkit.nl.translate.TranslatorOptions;
import java.util.ArrayList;

public class FloatingService extends Service {
    public static final String ACTION_START = "com.hearme.app.START_LISTENING";
    public static final String ACTION_STOP = "com.hearme.app.STOP_LISTENING";
    public static final String EXTRA_SOURCE = "source_language";
    public static final String EXTRA_TARGET = "target_language";
    public static final String EXTRA_SHOW_BOTH = "show_both_languages";
    private static final String CHANNEL = "hearme_microphone";
    private static final int NOTIFICATION_ID = 1001;
    private static final int MAX_ENTRIES = 200;
    // Step 75: reduce the app-imposed gap between recognizer sessions.
    private static final long NEXT_SPEECH_DELAY_MS = 50;
    private static final long NORMAL_RETRY_DELAY_MS = 80;

    public interface Listener {
        void onUpdate(String text, String status, boolean listening);
    }

    public final class LocalBinder extends Binder {
        public FloatingService getService() { return FloatingService.this; }
    }

    private static final class Entry {
        final String text;
        final long id;
        String translation = "";
        boolean requested;
        boolean provisional;
        boolean paragraphStart = true;
        Entry(String text, long id) { this.text = text; this.id = id; }
    }

    private final LocalBinder binder = new LocalBinder();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ArrayList<Entry> entries = new ArrayList<>();
    private final Runnable restartTask = this::beginRecognition;
    private SpeechRecognizer recognizer;
    private DirectMicEngine directMic;
    private int emptyMicSessions;
    private boolean heardSpeech;
    private final Runnable micWatchdog = this::checkMicWatchdog;

    private void checkMicWatchdog() {
        if (listening && !heardSpeech && directMic == null) startDirectMic();
    }
    private Translator translator;
    private FloatingWindowManager floatingManager;
    private Listener listener;
    private boolean listening, sessionActive, translationReady, sameLanguage, hasState;
    private boolean showBothLanguages = true;
    private int generation, partialId, consecutiveErrors;
    private String source = "th-TH", target = "en";
    private String partial = "", partialTranslation = "", restoredText = "";
    private long partialRowId;
    private boolean partialParagraphStart = true;
    private final ArrayList<ConversationRow> restoredRows = new ArrayList<>();
    private String status = "พร้อมรับเสียง 🎤";
    private String translationWarning = "";
    private String lastOverlay = null;

    @Override public void onCreate() {
        super.onCreate();
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL,
            getString(R.string.app_name) + " - รับเสียง", NotificationManager.IMPORTANCE_LOW));
    }

    @Override public IBinder onBind(Intent intent) { return binder; }

    public boolean isListening() { return listening; }
    boolean hasTranslatedHistory() {
        if (sameLanguage) return false;
        if (!partialTranslation.isEmpty()) return true;
        for (Entry entry : entries) if (!entry.translation.isEmpty()) return true;
        return false;
    }
    private boolean overlayIsTranslated() {
        if (sameLanguage) return false;
        if (!partial.isEmpty()) return !partialTranslation.isEmpty();
        return !entries.isEmpty() && !entries.get(entries.size()-1).translation.isEmpty();
    }
    public String getSource() { return source; }
    public String getTarget() { return target; }
    public boolean showsBothLanguages() { return showBothLanguages; }
    public void setListener(Listener value) { listener = value; publish(); }
    public void clearListener(Listener value) {
        if (listener == value) listener = null;
    }

    public void restoreIdleSnapshot(String text) { restoreIdleSnapshot(text, null); }

    void restoreIdleSnapshot(String text, java.util.List<ConversationRow> rows) {
        if (!hasState && !listening && text != null && !text.isEmpty()) {
            restoredText = text;
            restoredRows.clear();
            if (rows != null && !rows.isEmpty()) restoredRows.addAll(rows);
            else restoredRows.add(new ConversationRow(ConversationRow.nextId(), text));
            hasState = true;
            status = "⏹ หยุดรับเสียงแล้ว";
        }
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) { stopSelf(); return START_NOT_STICKY; }
        if (ACTION_STOP.equals(intent.getAction())) {
            stopListening();
            hideFloatingWindow();
            return START_NOT_STICKY;
        }
        if (!ACTION_START.equals(intent.getAction())) {
            if (!listening) stopSelf();
            return START_NOT_STICKY;
        }
        if (listening) return START_NOT_STICKY;
        if (!LegalNotice.audioAllowed(this, false)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            setStatus("ไม่มีสิทธิ์ใช้ไมโครโฟน");
            stopSelf();
            return START_NOT_STICKY;
        }
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                startForeground(NOTIFICATION_ID, makeNotification(),
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
            } else {
                startForeground(NOTIFICATION_ID, makeNotification());
            }
        } catch (RuntimeException e) {
            setStatus("เปิดบริการรับเสียงไม่ได้: " + e.getClass().getSimpleName());
            stopSelf();
            return START_NOT_STICKY;
        }
        String requestedSource = intent.getStringExtra(EXTRA_SOURCE);
        String requestedTarget = intent.getStringExtra(EXTRA_TARGET);
        source = requestedSource == null ? "th-TH" : requestedSource;
        target = requestedTarget == null ? "th" : requestedTarget;
        if (translationCode(source) == null || !TranslateLanguage.getAllLanguages().contains(target)) {
            endCapture("ภาษาที่เลือกไม่รองรับ");
            return START_NOT_STICKY;
        }
        showBothLanguages = intent.getBooleanExtra(EXTRA_SHOW_BOTH, false);
        startCapture();
        return START_NOT_STICKY;
    }

    private Notification makeNotification() {
        Intent open = new Intent(this, MainActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent openApp = PendingIntent.getActivity(this, 0, open,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Intent stop = new Intent(this, FloatingService.class).setAction(ACTION_STOP);
        PendingIntent stopAction = PendingIntent.getService(this, 1, stop,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CHANNEL)
            .setContentTitle(getString(R.string.app_name))
            .setContentText("กำลังรับเสียงและสร้างซับ")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentIntent(openApp)
            .addAction(new Notification.Action.Builder(
                android.graphics.drawable.Icon.createWithResource(this,
                    android.R.drawable.ic_media_pause), "หยุดรับเสียง", stopAction).build())
            .setOngoing(true).setOnlyAlertOnce(true).build();
    }

    private void startCapture() {
        generation++;
        partialId++;
        entries.clear();
        restoredRows.clear();
        restoredText = "";
        partialRowId = 0;
        partialParagraphStart = true;
        partial = partialTranslation = "";
        translationWarning = "";
        consecutiveErrors = 0;
        emptyMicSessions = 0;
        heardSpeech = false;
        listening = true;
        hasState = true;
        setStatus("กำลังเริ่มรับเสียง...");
        setupTranslator();
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            if (supportsDirectMic()) startDirectMic();
            else endCapture("ไม่พบบริการรู้จำเสียง");
            return;
        }
        beginRecognition();
        handler.removeCallbacks(micWatchdog);
        if (supportsDirectMic()) handler.postDelayed(micWatchdog, 15000);
    }

    private String translationCode(String speechLocale) {
        String code = speechLocale.split("-")[0];
        if ("fil".equals(code)) code = "tl";
        if ("nb".equals(code)) code = "no";
        return TranslateLanguage.getAllLanguages().contains(code) ? code : null;
    }

    private void setupTranslator() {
        translationReady = false;
        String from = translationCode(source);
        sameLanguage = from.equals(target);
        if (sameLanguage) {
            translationReady = true;
            return;
        }
        final int run = generation;
        try {
            Translator client = Translation.getClient(new TranslatorOptions.Builder()
                .setSourceLanguage(from).setTargetLanguage(target).build());
            translator = client;
            translationWarning = "กำลังเตรียมภาษา";
            publish();
            client.downloadModelIfNeeded().addOnSuccessListener(result -> {
                if (!current(run, client)) return;
                translationReady = true;
                translationWarning = "";
                for (Entry entry : entries) translateEntry(entry);
                translatePartial();
                publish();
            }).addOnFailureListener(error -> {
                if (!current(run, client)) return;
                translationWarning = "ดาวน์โหลดภาษาไม่สำเร็จ — ยังถอดเสียงได้";
                publish();
            });
        } catch (RuntimeException e) {
            translationWarning = "เปิดระบบแปลไม่ได้ — ยังถอดเสียงได้";
            publish();
        }
    }

    private boolean current(int run, Translator client) {
        return listening && generation == run && translator == client;
    }

    private void translateEntry(Entry entry) {
        if (sameLanguage) { entry.translation = entry.text; return; }
        if (!translationReady || translator == null || entry.requested) return;
        entry.requested = true;
        final int run = generation;
        final Translator client = translator;
        client.translate(entry.text).addOnSuccessListener(result -> {
            if (!current(run, client) || !entries.contains(entry)) return;
            entry.translation = result;
            publish();
        }).addOnFailureListener(error -> {
            if (current(run, client)) {
                translationWarning = "บางข้อความแปลไม่สำเร็จ";
                publish();
            }
        });
    }

    private void translatePartial() {
        if (partial.isEmpty()) return;
        if (sameLanguage) { partialTranslation = partial; return; }
        if (!translationReady || translator == null) return;
        final String text = partial;
        final int request = ++partialId;
        final int run = generation;
        final Translator client = translator;
        client.translate(text).addOnSuccessListener(result -> {
            if (current(run, client) && partialId == request && text.equals(partial)) {
                partialTranslation = result;
                publish();
            }
        });
    }

    private void addEntry(String text, String existingTranslation, boolean provisional) {
        if (text == null || text.trim().isEmpty()) return;
        Entry entry = new Entry(text.trim(), partialRowId != 0 ? partialRowId : ConversationRow.nextId());
        entry.translation = existingTranslation;
        entry.provisional = provisional;
        entry.paragraphStart = partialParagraphStart;
        entries.add(entry);
        if (entries.size() > MAX_ENTRIES) entries.remove(0);
        if (listening && entry.translation.isEmpty()) translateEntry(entry);
    }

    private void clearPartial() {
        partialRowId = 0;
        partialParagraphStart = true;
        partial = partialTranslation = "";
        partialId++;
    }

    private boolean supportsDirectMic() {
        String code = translationCode(source);
        return "th".equals(code) || "en".equals(code);
    }

    private void startDirectMic() {
        if (!listening || directMic != null || !supportsDirectMic()) return;
        handler.removeCallbacks(micWatchdog);
        handler.removeCallbacks(restartTask);
        resetRecognizer();
        final int run = generation;
        setStatus("กำลังเปิดไมค์โดยตรงและโหลด AI...");
        directMic = new DirectMicEngine(this, translationCode(source), new DirectMicEngine.Callback() {
            private boolean valid() { return listening && generation == run && directMic != null; }
            @Override public void status(String message) {
                handler.post(() -> { if (valid()) setStatus(message); });
            }
            private long draftSegment = -1;
            @Override public void text(String text, boolean draft, long segmentId, boolean paragraphStart) {
                handler.post(() -> {
                    if (!valid()) return;
                    if (draftSegment != -1 && draftSegment != segmentId) {
                        addEntry(partial, partialTranslation, true);
                        clearPartial();
                        draftSegment = -1;
                    }
                    if (draft) {
                        if (text.isEmpty()) return;
                        draftSegment = segmentId;
                        partialParagraphStart = paragraphStart;
                        showLivePartial(text);
                    } else {
                        boolean provisional = text.isEmpty();
                        String result = provisional && draftSegment == segmentId ? partial : text;
                        partialParagraphStart = paragraphStart;
                        addEntry(result, result.equals(partial) ? partialTranslation : "", provisional);
                        clearPartial();
                        draftSegment = -1;
                        publish();
                    }
                });
            }
            @Override public void failed(String message) {
                handler.post(() -> { if (valid()) endCapture(message); });
            }
        });
        // Give the platform recognizer time to release the microphone.
        handler.postDelayed(() -> {
            if (listening && generation == run && directMic != null) directMic.start();
        }, 350);
    }

    private void stopDirectMic() {
        handler.removeCallbacks(micWatchdog);
        DirectMicEngine old = directMic;
        directMic = null;
        if (old != null) old.stop();
    }

    private void setupRecognizer() {
        final SpeechRecognizer instance = SpeechRecognizer.createSpeechRecognizer(this);
        recognizer = instance;
        instance.setRecognitionListener(new RecognitionListener() {
            private boolean valid() { return listening && recognizer == instance; }
            @Override public void onReadyForSpeech(Bundle params) {
                if (valid()) setStatus("🎤 กำลังฟังเสียง...");
            }
            @Override public void onBeginningOfSpeech() {
                if (valid()) setStatus("กำลังรับเสียงพูด...");
            }
            @Override public void onRmsChanged(float rmsdB) {}
            @Override public void onBufferReceived(byte[] buffer) {}
            @Override public void onEndOfSpeech() {
                if (valid()) setStatus("กำลังประมวลผล...");
            }
            @Override public void onError(int error) {
                if (!valid()) return;
                sessionActive = false;
                if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                    endCapture("ไม่มีสิทธิ์ใช้ไมโครโฟน");
                    return;
                }
                if (error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED
                        || error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE) {
                    endCapture("เครื่องนี้ยังไม่รองรับภาษาพูดที่เลือก หรือยังไม่มีโมเดลเสียง (รหัส " + error + ")");
                    return;
                }
                // Keep the last provisional text rather than silently dropping it.
                addEntry(partial, partialTranslation, true);
                clearPartial();
                boolean normal = error == SpeechRecognizer.ERROR_NO_MATCH
                    || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT;
                if (normal && !heardSpeech && supportsDirectMic() && ++emptyMicSessions >= 2) {
                    startDirectMic();
                    return;
                }
                consecutiveErrors = normal ? 0 : consecutiveErrors + 1;
                if (consecutiveErrors >= 6) {
                    endCapture("รับเสียงไม่สำเร็จหลายครั้ง (รหัส " + error + ") กรุณากดเริ่มใหม่");
                    return;
                }
                if (!normal) resetRecognizer();
                setStatus("กำลังเริ่มฟังใหม่ (รหัส " + error + ")");
                scheduleRestart(normal ? NORMAL_RETRY_DELAY_MS : Math.min(5000, 1000L * consecutiveErrors));
            }
            @Override public void onResults(Bundle results) {
                if (!valid()) return;
                sessionActive = false;
                consecutiveErrors = 0;
                String text = firstResult(results);
                boolean provisional = text.isEmpty();
                if (provisional) text = partial;
                if (!text.isEmpty()) {
                    heardSpeech = true;
                    emptyMicSessions = 0;
                    handler.removeCallbacks(micWatchdog);
                }
                addEntry(text, text.equals(partial) ? partialTranslation : "", provisional);
                clearPartial();
                setStatus("กำลังฟังต่อ...");
                scheduleRestart(NEXT_SPEECH_DELAY_MS);
            }
            @Override public void onPartialResults(Bundle results) {
                if (!valid()) return;
                String text = firstResult(results);
                if (text.isEmpty() || text.equals(partial)) return;
                heardSpeech = true;
                emptyMicSessions = 0;
                handler.removeCallbacks(micWatchdog);
                showLivePartial(text);
            }
            @Override public void onEvent(int eventType, Bundle params) {}
        });
    }

    private void showLivePartial(String text) {
        text = normalizeDigits(text);
        if (text.isEmpty() || text.equals(partial)) return;
        if (partialRowId == 0) partialRowId = ConversationRow.nextId();
        partial = text;
        partialTranslation = "";
        partialId++;
        setStatus("🎤 กำลังรับซับระหว่างพูด");
        translatePartial();
    }

    // Normalize Thai numeral glyphs without changing recognition timing or text.
    private static String normalizeDigits(String text) {
        return text == null ? "" : text.replace('๐', '0').replace('๑', '1')
                .replace('๒', '2').replace('๓', '3').replace('๔', '4')
                .replace('๕', '5').replace('๖', '6').replace('๗', '7')
                .replace('๘', '8').replace('๙', '9');
    }

    private String firstResult(Bundle result) {
        if (result == null) return "";
        ArrayList<String> texts = result.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        if (texts == null || texts.isEmpty() || texts.get(0) == null) return "";
        return normalizeDigits(texts.get(0).trim());
    }

    private void beginRecognition() {
        if (!listening || sessionActive || directMic != null) return;
        try {
            if (recognizer == null) setupRecognizer();
            Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, source);
            intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
            // Step 113: experimental longer endpoint window for quiet or distant speech.
            // Recognition providers may ignore these hints; they do not change microphone gain.
            intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1200L);
            intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 800L);
            sessionActive = true;
            setStatus("กำลังเปิดไมโครโฟน...");
            recognizer.startListening(intent);
        } catch (RuntimeException e) {
            resetRecognizer();
            if (++consecutiveErrors >= 6) {
                endCapture("เปิดไมโครโฟนไม่สำเร็จ กรุณากดเริ่มใหม่");
            } else {
                setStatus("กำลังลองเปิดไมโครโฟนใหม่...");
                scheduleRestart(1500);
            }
        }
    }

    private void scheduleRestart(long delay) {
        handler.removeCallbacks(restartTask);
        if (listening) handler.postDelayed(restartTask, delay);
    }

    private void resetRecognizer() {
        SpeechRecognizer old = recognizer;
        recognizer = null;
        sessionActive = false;
        if (old != null) {
            try { old.cancel(); } catch (RuntimeException ignored) {}
            try { old.destroy(); } catch (RuntimeException ignored) {}
        }
    }

    // The output language is independent of the recognition language.
    private String displayCaption(String original, String translated, boolean provisional) {
        original = normalizeDigits(original);
        translated = normalizeDigits(translated);
        String suffix = provisional ? ("en".equals(target) && !showBothLanguages
                ? " (unconfirmed)" : " (ยังไม่ยืนยัน)") : "";
        if (showBothLanguages) {
            return original + suffix + (translated.isEmpty() || sameLanguage
                    ? "" : "\n🌐 " + translated);
        }
        if (sameLanguage) return original + suffix;
        if (!translated.isEmpty()) return translated + suffix;
        if ("en".equals(target)) return listening ? "Translating…" : "Translation unavailable";
        return listening ? "กำลังแปล…" : "ยังไม่มีคำแปล";
    }

    java.util.List<ConversationRow> getConversationRows() {
        ArrayList<ConversationRow> rows = new ArrayList<>(restoredRows);
        for (Entry entry : entries)
            rows.add(new ConversationRow(entry.id, displayCaption(entry.text, entry.translation, entry.provisional), entry.paragraphStart));
        if (!partial.isEmpty() && partialRowId != 0)
            rows.add(new ConversationRow(partialRowId, displayCaption(partial, partialTranslation, false), partialParagraphStart));
        return rows;
    }

    public String getText() {
        StringBuilder text = new StringBuilder(restoredText);
        for (Entry entry : entries) {
            if (text.length() > 0) text.append("\n\n");
            text.append(displayCaption(entry.text, entry.translation, entry.provisional));
        }
        if (!partial.isEmpty()) {
            if (text.length() > 0) text.append("\n\n");
            text.append(displayCaption(partial, partialTranslation, false));
        }
        return text.toString();
    }

    private String overlayText() {
        if (!partial.isEmpty()) return displayCaption(partial, partialTranslation, false);
        if (!entries.isEmpty()) {
            Entry last = entries.get(entries.size() - 1);
            return displayCaption(last.text, last.translation, last.provisional);
        }
        if (!restoredText.isEmpty()) {
            int index = restoredText.lastIndexOf("\n\n");
            return index < 0 ? restoredText : restoredText.substring(index + 2);
        }
        return listening ? "กำลังรอเสียงพูด..." : getString(R.string.app_name) + " - ซับหน้าจอลอย";
    }

    private void setStatus(String text) { status = text; publish(); }

    private void publish() {
        if (floatingManager != null) {
            floatingManager.setTranslationCredit(overlayIsTranslated());
            String text = overlayText();
            if (!text.equals(lastOverlay)) {
                try {
                    floatingManager.updateCaption(text);
                    lastOverlay = text;
                } catch (RuntimeException e) {
                    hideFloatingWindow();
                }
            }
        }
        if (listener != null) {
            listener.onUpdate(getText(), status + (translationWarning.isEmpty() ? "" : "\n" + translationWarning), listening);
        }
    }

    public boolean showFloatingWindow() {
        try {
            if (floatingManager == null) {
                Context overlayContext = this;
                if (Build.VERSION.SDK_INT >= 30) {
                    Display display = getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY);
                    if (display != null) overlayContext = createDisplayContext(display)
                        .createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null);
                }
                floatingManager = new FloatingWindowManager(overlayContext);
            }
            if (!floatingManager.show()) return false;
            lastOverlay = null;
            publish();
            return floatingManager != null;
        } catch (RuntimeException e) { return false; }
    }

    public void hideFloatingWindow() {
        if (floatingManager != null) {
            try { floatingManager.hide(); } catch (RuntimeException ignored) {}
        }
        floatingManager = null;
        lastOverlay = null;
    }

    public void stopListening() { endCapture("⏹ หยุดรับเสียงแล้ว"); }

    private void endCapture(String message) {
        listening = false;
        generation++;
        stopDirectMic();
        handler.removeCallbacks(restartTask);
        addEntry(partial, partialTranslation, true);
        clearPartial();
        resetRecognizer();
        if (translator != null) {
            translator.close();
            translator = null;
        }
        translationReady = false;
        translationWarning = "";
        hasState = true;
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
        setStatus(message);
    }

    @Override public void onTaskRemoved(Intent rootIntent) {
        stopListening();
        hideFloatingWindow();
        super.onTaskRemoved(rootIntent);
    }

    @Override public void onDestroy() {
        listener = null;
        listening = false;
        generation++;
        stopDirectMic();
        handler.removeCallbacksAndMessages(null);
        resetRecognizer();
        if (translator != null) { translator.close(); translator = null; }
        hideFloatingWindow();
        stopForeground(STOP_FOREGROUND_REMOVE);
        super.onDestroy();
    }
}
