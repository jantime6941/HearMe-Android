package com.hearme.app;

import android.app.Activity;
import android.content.Context;
import android.os.Build;
import android.hardware.display.DisplayManager;
import android.view.Display;
import android.view.WindowManager;
import android.provider.Settings;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.nl.translate.Translation;
import com.google.mlkit.nl.translate.TranslateLanguage;
import com.google.mlkit.nl.translate.Translator;
import com.google.mlkit.nl.translate.TranslatorOptions;
import java.util.ArrayDeque;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.Locale;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.drawable.Icon;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioPlaybackCaptureConfiguration;
import android.media.AudioRecord;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.widget.Toast;

/** Internal playback capture with local, chunk-based Whisper transcription. */
public class InternalAudioService extends Service {
    public static final String EXTRA_RESULT_CODE = "capture_result_code";
    public static final String EXTRA_RESULT_DATA = "capture_result_data";
    private static final String STOP = "com.hearme.app.STOP_INTERNAL_AUDIO";
    private static final String CUT = "com.hearme.app.CUT_INTERNAL_CLIP";
    private int clipCuts;
    private static final String CHANNEL = "hearme_internal_audio";
    private static final int NOTIFICATION_ID = 1002;
    private static final int SAMPLE_RATE = 48000;
    private final Handler main = new Handler(Looper.getMainLooper());
    private MediaProjection projection;
    private volatile boolean running;
    private boolean started;
    private static volatile boolean captureActive;
    private static volatile String captureStatus = "ยังไม่ได้เริ่มรับเสียงภายในเครื่อง";
    private String endMessage = "หยุดรับเสียงภายในเครื่องแล้ว";
    public static boolean isCaptureActive() { return captureActive; }
    public static String getCaptureStatus() { return captureStatus; }
    // Current capture counters only; no recorded speech or persistent data.
    static int[] comparisonCounters() {
        InternalAudioService s = activeInstance;
        if (s == null || !s.running) return null;
        return new int[] {s.droppedChunks, s.emptyRecognitions.get(),
                s.droppedTranslations.get(), s.chunks.size(), s.translations.size(),
                Math.max(0,s.audioOverflow.get()-s.baselineAudioOverflow),
                Math.max(0,s.staleAudioSkipped-s.baselineStale),
                Math.max(0,s.englishBacklogMerged.get()-s.baselineEnglishBacklogMerged)};
    }
    private long lastUpdate;
    private long lastNotificationUpdate;
    private DevicePerformanceMonitor deviceMonitor;
    private volatile String captureFormat = "กำลังเตรียม";
    private long sessionStartedAt;
    private volatile long startupModelMs = -1;
    private volatile long actualModelLoadMs = -1;
    private volatile int activeInferenceThreads;
    private volatile boolean activeLomasub;
    private volatile String preloadState = "ยังไม่ได้โหลด";
    private volatile int staleAudioSkipped;
    private int baselineStale;
    private final java.util.concurrent.atomic.AtomicInteger audioOverflow = new java.util.concurrent.atomic.AtomicInteger();
    private int baselineAudioOverflow;
    private final java.util.concurrent.atomic.AtomicInteger englishBacklogMerged = new java.util.concurrent.atomic.AtomicInteger();
    private int baselineEnglishBacklogMerged;
    private final java.util.concurrent.atomic.AtomicLong englishPeakWaitMs = new java.util.concurrent.atomic.AtomicLong();
    private final java.util.concurrent.atomic.AtomicInteger englishCleanFast = new java.util.concurrent.atomic.AtomicInteger();
    private int baselineEnglishCleanFast;
    private final java.util.concurrent.atomic.AtomicInteger thaiCleanFast = new java.util.concurrent.atomic.AtomicInteger();
    private int baselineThaiCleanFast;
    private volatile String detectedLanguage = "";
    private volatile long autoWhisperMs = -1, autoThaiLoadMs = -1, autoThaiDecodeMs = -1;
    private volatile String autoThaiStatus = "ยังไม่ได้ใช้";
    private final java.util.concurrent.atomic.AtomicInteger autoThaiCount = new java.util.concurrent.atomic.AtomicInteger();
    private final java.util.concurrent.atomic.AtomicInteger autoThaiUnavailable = new java.util.concurrent.atomic.AtomicInteger();
    private int baselineAutoThai, baselineAutoThaiUnavailable;
    private final java.util.concurrent.atomic.AtomicInteger unknownLanguage = new java.util.concurrent.atomic.AtomicInteger();
    private int baselineUnknownLanguage;
    private final java.util.concurrent.atomic.AtomicInteger mixedEnhanced = new java.util.concurrent.atomic.AtomicInteger();
    private int baselineMixedEnhanced;
    // Step 91: one speculative snapshot per Thai segment, never committed to history.
    private static final long PREVIEW_MAX_AGE_MS = 800L;
    private final java.util.concurrent.atomic.AtomicReference<AudioChunk> previewPending =
            new java.util.concurrent.atomic.AtomicReference<>();
    private volatile long lastFinalQueuedId = -1;
    private volatile int finalQueuedEpoch = -1;
    private volatile long previewCooldownUntil;
    // Main-thread-only transient caption and benchmark fields.
    private long previewShownId = -1;
    private ConversationRow previewRow;
    private String previewText = "";
    private int previewPublished;
    private long previewLastMs = -1;
    private volatile long firstCaptionMs = -1;
    // Rolling timing statistics and one optional latest translation pair in memory.
    // No audio or diagnostic text is written to storage or sent to a server.
    // Main-thread ownership.
    private final ArrayDeque<CaptionTiming> timings = new ArrayDeque<>();
    private long paragraphAudioEnd = -1;
    private int paragraphEpoch = -1;
    private long benchmarkStartedAt;
    private long benchmarkFirstMs = -1;
    private int benchmarkPublished;
    private String lastTranslationSource = "", lastTranslationTarget = "";
    private int baselineDropped, baselineEmpty, baselineTranslationDropped;
    private static final class CaptionTiming {
        final long audioMs, queuedAt, asrQueueMs, filterMs, tagMs, maskMs, asrMs, translationQueueMs, translateMs, publishedAt, segmentId;
        CaptionTiming(long audioMs, long queuedAt, long asrQueueMs, long filterMs, long tagMs,
                long maskMs, long asrMs, long translationQueueMs, long translateMs, long publishedAt, long segmentId) {
            this.audioMs = audioMs; this.queuedAt = queuedAt; this.asrQueueMs = asrQueueMs;
            this.filterMs = filterMs; this.tagMs = tagMs; this.maskMs = maskMs; this.asrMs = asrMs;
            this.translationQueueMs = translationQueueMs; this.translateMs = translateMs; this.publishedAt = publishedAt;
            this.segmentId = segmentId;
        }
        CaptionTiming translated(long wait, long elapsed) {
            return new CaptionTiming(audioMs, queuedAt, asrQueueMs, filterMs, tagMs, maskMs, asrMs, wait, elapsed, 0, segmentId);
        }
        CaptionTiming published(long now) {
            return new CaptionTiming(audioMs, queuedAt, asrQueueMs, filterMs, tagMs, maskMs, asrMs, translationQueueMs, translateMs, now, segmentId);
        }
        long afterAudioMs() { return Math.max(0, publishedAt - queuedAt); }
    }
    private void resetBenchmark() {
        timings.clear();
        benchmarkStartedAt = SystemClock.elapsedRealtime();
        benchmarkFirstMs = -1;
        benchmarkPublished = 0;
        clipCuts = 0;
        lastTranslationSource = "";
        lastTranslationTarget = "";
        previewPublished = 0;
        previewLastMs = -1;
        baselineMixedEnhanced = mixedEnhanced.get();
        baselineUnknownLanguage = unknownLanguage.get();
        baselineAutoThai = autoThaiCount.get();
        baselineAutoThaiUnavailable = autoThaiUnavailable.get();
        baselineStale = staleAudioSkipped;
        baselineAudioOverflow = audioOverflow.get();
        baselineEnglishBacklogMerged = englishBacklogMerged.get();
        englishPeakWaitMs.set(0L);
        baselineEnglishCleanFast = englishCleanFast.get();
        baselineThaiCleanFast = thaiCleanFast.get();
        baselineDropped = droppedChunks;
        baselineEmpty = emptyRecognitions.get();
        baselineTranslationDropped = droppedTranslations.get();
        translationOverflow.set(0);
        translationExpired.set(0);
        translationTimeout.set(0);
        translationFailed.set(0);
        translationEmpty.set(0);
        translationRecovered.set(0);
    }
    // Called on main by the existing long-press Settings diagnostic dialog.
    public static String getBenchmarkReport() {
        InternalAudioService s = activeInstance;
        if (s == null || !s.running) return "Step 95 — กดเริ่มเสียงภายในเครื่องก่อน";
        return s.benchmarkReport();
    }
    private String benchmarkReport() {
        StringBuilder out = new StringBuilder("Legal 14 / AI Benchmark");
        LanguageConfig cfg = languageConfig;
        out.append("\nภาษา ").append(cfg.source).append(" → ").append(cfg.target);
        out.append("\nรูปแบบเสียงที่รับจริง: ").append(captureFormat);
        if ("auto".equals(cfg.source)) out.append("\nภาษาที่ตรวจล่าสุด: ").append(detectedLanguage.isEmpty() ? "ยังไม่ทราบ" : detectedLanguage)
                .append(" | ไม่ทราบภาษา/ไม่รองรับ ").append(Math.max(0, unknownLanguage.get() - baselineUnknownLanguage));
        if ("auto".equals(cfg.source)) {
            out.append("\nAI ไทยเฉพาะทาง: ").append(autoThaiStatus)
                    .append(" | ใช้สำเร็จ ").append(Math.max(0, autoThaiCount.get() - baselineAutoThai))
                    .append(" | ไม่พร้อม/ล้มเหลว ").append(Math.max(0, autoThaiUnavailable.get() - baselineAutoThaiUnavailable));
            if (autoWhisperMs >= 0) out.append(String.format(Locale.US, "\nWhisper ล่าสุด %.2f วิ", autoWhisperMs / 1000.0));
            if (autoThaiLoadMs >= 0) out.append(String.format(Locale.US, " | โหลด AI ไทย %.2f วิ", autoThaiLoadMs / 1000.0));
            if (autoThaiDecodeMs >= 0) out.append(String.format(Locale.US, " | AI ไทยล่าสุด %.2f วิ", autoThaiDecodeMs / 1000.0));
        }
        out.append("auto".equals(cfg.source) ? "\nช่วงเสียงอัตโนมัติ: สูงสุด 2.0 วิ ไม่เพิ่มบริบท" : cfg.source.equals(cfg.target)
                ? "\nช่วงเสียง: ตัดตามจังหวะพัก (ไทย 2.8 วิ / อังกฤษ 3.0 วิ)"
                : "\nช่วงเสียง: เพิ่มบริบทเฉพาะพูดต่อเนื่อง สูงสุด +0.6 วิ");
        if (!"auto".equals(cfg.source) && !"th".equals(cfg.source))
            out.append("\nStep 121: ช่วงเป้าหมาย 1.4 วิ; รักษาบริบทและตัดตามจังหวะพัก");
        if (!lastTranslationSource.isEmpty()) {
            out.append("\n\nตัวอย่างคู่แปลล่าสุด (เฉพาะในหน่วยความจำ)");
            out.append("\nต้นฉบับ: ").append(lastTranslationSource);
            out.append("\nคำแปล: ").append(lastTranslationTarget).append("\n");
        }
        if ("th".equals(cfg.source)) out.append("\nโมเดลไทย: ").append(ModelPacks.THAI_LAB.equals(ModelPacks.thaiPack(this)) ? "Lomasub INT8" : "Zipformer INT8");
        if ("en".equals(cfg.source)) out.append("\nโมเดลอังกฤษ: ").append(ModelPacks.EN_BASE.equals(ModelPacks.englishPack(this)) ? "Whisper Base.en INT8" : "Whisper Small.en INT8");
        if (activeInferenceThreads > 0) out.append("\nเธรด AI: ").append(activeInferenceThreads);
        if (activeLomasub) out.append("\nLomasub: ให้ซับจริงมาก่อน งดถอดซับร่างและตรวจบริบทซ้ำ");
        out.append("\nโหลด AI: ").append(preloadState);
        if (startupModelMs >= 0) out.append(String.format(Locale.US,
                " | รอหลังเริ่ม %.2f วิ", startupModelMs / 1000.0));
        if (actualModelLoadMs >= 0) out.append(String.format(Locale.US,
                " | เวลาโหลดจริง %.2f วิ", actualModelLoadMs / 1000.0));
        out.append("\nตัดคิวคลิปโดยผู้ใช้ ").append(clipCuts);
        out.append("\nข้ามคิวเก่าเกินกำหนด (อังกฤษแปล 6.5 วิ / อื่น 4 วิ) ").append(Math.max(0, staleAudioSkipped - baselineStale));
        if ("th".equals(cfg.source) && "th".equals(cfg.target))
            out.append("\nเสียงไทยชัด: ผ่าน VAD โดยไม่กรองซ้ำ ").append(Math.max(0, thaiCleanFast.get() - baselineThaiCleanFast)).append(" ช่วง");
        out.append("\nข้ามเสียงเพราะคิวเต็ม ").append(Math.max(0,audioOverflow.get()-baselineAudioOverflow));
        if ("en".equals(cfg.source)) out.append("\nเสียงอังกฤษชัด: ผ่าน VAD โดยไม่กรองซ้ำ ").append(Math.max(0,englishCleanFast.get()-baselineEnglishCleanFast));
        if ("en".equals(cfg.source)) out.append("\nรวมช่วงเสียงอังกฤษที่รอคิว ").append(Math.max(0,englishBacklogMerged.get()-baselineEnglishBacklogMerged))
                .append(String.format(Locale.US," ครั้ง | รอคิวสูงสุด %.2f วิ",englishPeakWaitMs.get()/1000.0));
        out.append("\nกรองเสียงผสมตามความถี่ ").append(Math.max(0, mixedEnhanced.get() - baselineMixedEnhanced)).append(" ช่วง");
        out.append("\nซับชั่วคราวภาษาเดียวกัน: ").append(previewPublished).append(" ครั้ง");
        if (floatingManager != null) out.append("\nซับลอยรอแสดง ").append(floatingManager.getReadingPendingLines())
                .append(" | ข้ามบรรทัดเพราะคิวเต็ม ").append(floatingManager.getReadingSkippedLines());
        if (previewLastMs >= 0) out.append(String.format(Locale.US,
                " | ล่าสุดจากต้นช่วงโดยประมาณ %.2f วิ", previewLastMs / 1000.0));
        out.append("\nซับที่แสดง ").append(benchmarkPublished)
                .append(" | ตัวอย่างล่าสุด ").append(timings.size());
        out.append("\nข้ามเสียง ").append(Math.max(0, droppedChunks - baselineDropped))
                .append(" | AI ไม่พบข้อความ ").append(Math.max(0, emptyRecognitions.get() - baselineEmpty))
                .append(" | แปลข้าม/ผิดพลาด ").append(Math.max(0, droppedTranslations.get() - baselineTranslationDropped));
        if (!"auto".equals(cfg.source) && !cfg.source.equals(cfg.target)) {
            out.append("\nสาเหตุแปลข้าม: คิวเต็ม ").append(translationOverflow.get())
                    .append(" | คิวหมดอายุ ").append(translationExpired.get())
                    .append(" | แปลเกินเวลา ").append(translationTimeout.get())
                    .append(" | AI แปลผิดพลาด ").append(translationFailed.get())
                    .append(" | ผลว่าง ").append(translationEmpty.get())
                    .append("\nกู้คืนด้วยการลองซ้ำสำเร็จ ").append(translationRecovered.get());
        }
        if (benchmarkFirstMs >= 0)
            out.append(String.format(Locale.US, "\nซับแรกหลังเริ่ม/เปลี่ยนภาษา %.2f วิ (รวมช่วงเงียบ)", benchmarkFirstMs / 1000.0));
        if (deviceMonitor != null) out.append("\n\n").append(deviceMonitor.report()).append("\n");
        if (timings.isEmpty()) return out.append("\nรอซับจริงก่อนวัดผล").toString();
        long[] totals = new long[timings.size()];
        long[] fromAudioStart = new long[timings.size()];
        long audio=0, queue=0, filter=0, tag=0, mask=0, asr=0, twait=0, trans=0;
        int i=0;
        for (CaptionTiming t : timings) {
            totals[i] = t.afterAudioMs();
            fromAudioStart[i++] = t.audioMs + t.afterAudioMs();
            audio += t.audioMs; queue += t.asrQueueMs; filter += t.filterMs; tag += t.tagMs;
            mask += t.maskMs; asr += t.asrMs; twait += t.translationQueueMs; trans += t.translateMs;
        }
        java.util.Arrays.sort(totals);
        java.util.Arrays.sort(fromAudioStart);
        double n = totals.length * 1000.0;
        CaptionTiming latest = timings.peekLast();
        out.append(String.format(Locale.US,
                "\n\nเวลาหลังส่งช่วงเสียงเข้า AI (ถึงอัปเดตประวัติ)\nล่าสุด %.2f วิ | P50 %.2f วิ | P90 %.2f วิ\n\nเฉลี่ยต่อช่วง (วินาที)\nความยาวเสียง %.2f | รอ ASR %.2f\nกรอง+VAD %.2f | ตรวจเพลง %.2f | ลดเพลง %.2f\nถอดเสียง %.2f | รอแปล %.2f | แปล %.2f",
                latest.afterAudioMs()/1000.0, totals[(int)Math.ceil(totals.length*.5)-1]/1000.0,
                totals[(int)Math.ceil(totals.length*.9)-1]/1000.0,
                audio/n, queue/n, filter/n, tag/n, mask/n, asr/n, twait/n, trans/n));
        out.append(String.format(Locale.US,
                "\nจากต้นช่วงเสียงถึงประวัติโดยประมาณ P50 %.2f วิ | P90 %.2f วิ",
                fromAudioStart[(int)Math.ceil(totals.length*.5)-1]/1000.0,
                fromAudioStart[(int)Math.ceil(totals.length*.9)-1]/1000.0));
        out.append("\nเวลาจากเสียงต้นช่วงโดยประมาณ = ความยาวช่วงเสียง + เวลาหลังเข้าคิว");
        out.append("\nตัวเลขเฉพาะผลสำเร็จ ไม่รวมคิวรออ่านในซับลอย; ตรวจคำผิดกับเสียงจริงแยกต่างหาก");
        return out.toString();
    }
    public static final String EXTRA_SOURCE = "internal_source";
    public static final String EXTRA_TARGET = "internal_target";
    public static final String EXTRA_BOTH = "internal_both";
    private static final int ASR_RATE = 16000;
    private static final int PREVIEW_SAMPLES = ASR_RATE * 11 / 10;
    // Step 82.1: restore the previous Thai context window after worse recognition.
    // Preserve natural boundaries and prioritize recognition accuracy.
    private static final int THAI_TARGET_SIZE = ASR_RATE * 16 / 10;
    private static final int THAI_CHUNK_SIZE = ASR_RATE * 28 / 10;
    private static final int OTHER_CHUNK_SIZE = ASR_RATE * 2;
    // Step 126: preserve longer English acoustic context while keeping natural pauses.
    // Thai uses its separate unchanged limits.
    private static final int MANUAL_OTHER_TARGET_SIZE = ASR_RATE * 18 / 10;
    private static final int MANUAL_OTHER_CHUNK_SIZE = ASR_RATE * 3;
    private static final int FOREIGN_TRANSLATION_EXTRA = ASR_RATE * 4 / 10;
    // Step 92: give cross-language ASR/translation a little more continuous
    // context. Keep the first segment, pauses and same-language limits intact.
    private static final int TRANSLATION_CONTEXT_EXTRA = ASR_RATE * 6 / 10;
    private static final long MAX_ASR_BACKLOG_AGE_MS = 4000L;
    private static final long ENGLISH_TRANSLATION_BACKLOG_AGE_MS = 6500L;
    // Step 86: only the first emitted segment gets an earlier endpoint.
    // These are capture durations, not guaranteed end-to-end caption times.
    private static final int FIRST_TARGET_SIZE = ASR_RATE;
    private static final int FIRST_CHUNK_SIZE = ASR_RATE * 14 / 10;
    private final Object captureLock = new Object();
    // Even = capturing, odd = paused. Every transition invalidates old audio/results.
    private volatile int captureEpoch;
    // Approximate clip boundary from near-digital silence, NOT a touch event.
    private static final class ClipBoundary {
        final int epoch;
        final long id;
        ClipBoundary(int epoch,long id) { this.epoch=epoch; this.id=id; }
    }
    private volatile ClipBoundary latestClipBoundary;
    private boolean beforeLatestClip(int epoch,long id) {
        ClipBoundary b=latestClipBoundary;
        return b!=null && b.epoch==epoch && id<b.id;
    }
    private void onAudioTransition(int epoch,long id) {
        if (!isCurrent(epoch)) return;
        ClipBoundary b=new ClipBoundary(epoch,id);
        latestClipBoundary=b;
        main.post(()->{
            if (!isCurrent(epoch) || latestClipBoundary!=b) return;
            clearPreview();
            if (floatingManager!=null) {
                try { floatingManager.startNewReadingClip(); }
                catch(RuntimeException e) { hideOverlay(); }
            }
        });
    }
    private static final class AudioChunk {
        final float[] samples;
        final int epoch;
        final long queuedAt;
        final long segmentId;
        final LanguageConfig previewConfig;
        AudioChunk(float[] samples, int epoch, long segmentId, LanguageConfig previewConfig) {
            this(samples,epoch,segmentId,previewConfig,SystemClock.elapsedRealtime());
        }
        AudioChunk(float[] samples,int epoch,long segmentId,LanguageConfig previewConfig,long queuedAt) {
            this.samples = samples; this.epoch = epoch;
            this.segmentId = segmentId; this.previewConfig = previewConfig;
            this.queuedAt = queuedAt;
        }
    }
    private final ArrayBlockingQueue<AudioChunk> chunks = new ArrayBlockingQueue<>(4);
    private static final class TranslationChunk {
        final String text;
        final int epoch;
        final LanguageConfig config;
        final long queuedAt;
        final CaptionTiming timing;
        final String spokenLanguage;
        TranslationChunk(String text, int epoch, LanguageConfig config, CaptionTiming timing, String spokenLanguage) {
            this(text, epoch, config, timing, spokenLanguage, SystemClock.elapsedRealtime());
        }
        TranslationChunk(String text, int epoch, LanguageConfig config, CaptionTiming timing, String spokenLanguage, long queuedAt) {
            this.text = text; this.epoch = epoch; this.config = config; this.timing = timing; this.spokenLanguage = spokenLanguage; this.queuedAt = queuedAt;
        }
    }
    private final ArrayBlockingQueue<TranslationChunk> translations = new ArrayBlockingQueue<>(6);
    private Thread translationThread;
    private volatile String translationStatus = "";
    private final java.util.concurrent.atomic.AtomicInteger droppedTranslations = new java.util.concurrent.atomic.AtomicInteger();
    // Step 101: diagnostic counters for manual translation only.
    private final java.util.concurrent.atomic.AtomicInteger translationOverflow = new java.util.concurrent.atomic.AtomicInteger();
    private final java.util.concurrent.atomic.AtomicInteger translationExpired = new java.util.concurrent.atomic.AtomicInteger();
    private final java.util.concurrent.atomic.AtomicInteger translationTimeout = new java.util.concurrent.atomic.AtomicInteger();
    private final java.util.concurrent.atomic.AtomicInteger translationFailed = new java.util.concurrent.atomic.AtomicInteger();
    private final java.util.concurrent.atomic.AtomicInteger translationEmpty = new java.util.concurrent.atomic.AtomicInteger();
    private final java.util.concurrent.atomic.AtomicInteger translationRecovered = new java.util.concurrent.atomic.AtomicInteger();
    private final ArrayDeque<String> history = new ArrayDeque<>();
    private static volatile String captionText = "";
    // Main-thread committed display rows; immutable snapshots for the activity.
    private static volatile boolean translatedHistory, latestTranslated;
    static boolean hasTranslatedHistory() { return translatedHistory; }
    private static volatile java.util.List<ConversationRow> conversationRows = java.util.Collections.emptyList();
    // Called on the main thread. A provisional row is never stored in history.
    static java.util.List<ConversationRow> getConversationRows() {
        InternalAudioService s = activeInstance;
        if (s == null || s.previewRow == null) return conversationRows;
        java.util.ArrayList<ConversationRow> rows = new java.util.ArrayList<>(conversationRows);
        rows.add(s.previewRow);
        return rows;
    }
    private static InternalAudioService activeInstance; // main-thread only
    private FloatingWindowManager floatingManager;
    private Thread decodeThread;
    private volatile String aiStatus = "กำลังโหลด Whisper AI...";
    private volatile int droppedChunks;
    private final java.util.concurrent.atomic.AtomicInteger emptyRecognitions = new java.util.concurrent.atomic.AtomicInteger();
    private volatile String filterStatus = "กำลังเตรียมตัวกรองเสียง";
    // Immutable configuration, exchanged only on the main thread under captureLock.
    public static final class LanguageConfig {
        public final String source, target;
        public final boolean both;
        LanguageConfig(String source, String target, boolean both) {
            this.source = source; this.target = target; this.both = false; // Internal audio: target captions only
        }
    }
    private volatile LanguageConfig languageConfig = new LanguageConfig("th", "th", false);
    public static LanguageConfig getLanguageConfig() {
        InternalAudioService s = activeInstance;
        return s != null && s.running ? s.languageConfig : null;
    }
    private static boolean supported(String source, String target) {
        return source != null && target != null
                && ((MainActivity.AUTO_SOURCE_ENABLED && "auto".equals(source)) || (LiveCaptionText.supportsInternalSource(source)
                && TranslateLanguage.getAllLanguages().contains(source)))
                && TranslateLanguage.getAllLanguages().contains(target);
    }
    // Main-thread only. Never stop the MediaProjection or remove the floating window.
    public static boolean changeLanguages(String source, String target, boolean both) {
        InternalAudioService s = activeInstance;
        if (s == null || !supported(source, target) || ModelPacks.busy.get()
                || !ModelPacks.ready(s, ModelPacks.group(s, source, false))) return false;
        boolean targetChanged;
        synchronized (s.captureLock) {
            if (!s.running || s.projection == null) return false;
            LanguageConfig old = s.languageConfig;
            if (old.source.equals(source) && old.target.equals(target)) return true;
            targetChanged = !old.target.equals(target);
            s.languageConfig = new LanguageConfig(source, target, false);
            s.detectedLanguage = "";
            s.translations.clear();
            s.previewPending.set(null);
            s.translationStatus = "";
            s.droppedTranslations.set(0);
            // Only a SOURCE change requires a new speech segment/ASR epoch.
            // A target-only change preserves audio capture, queued speech and the ASR engine.
            if (!old.source.equals(source)) {
                s.captureEpoch += 2;
                s.chunks.clear();
                s.droppedChunks = 0;
                s.emptyRecognitions.set(0);
            }
        }
        s.clearPreview();
        // Discard pending display lines on either language change.
        if (s.floatingManager != null) {
            try { s.floatingManager.updateReadingCaption(""); s.floatingManager.setTranslationCredit(false); }
            catch (RuntimeException e) { s.hideOverlay(); }
        }
        if (targetChanged) {
            // Main thread: clear old-language captions; config identity rejects stale results.
            s.history.clear();
            captionText = "";
            conversationRows = java.util.Collections.emptyList();
            translatedHistory = latestTranslated = false;
        }
        s.resetBenchmark();
        s.aiStatus = isCapturePaused() ? "หยุดรับเสียงแล้ว — ตั้งค่าภาษาใหม่แล้ว"
                : "กำลังเปลี่ยนภาษา...";
        captureStatus = s.aiStatus;
        s.lastUpdate = 0;
        s.getSystemService(NotificationManager.class).notify(NOTIFICATION_ID, s.notification(captureStatus, 0));
        return true;
    }
    public static boolean changeLanguageIndex(String field, int index) {
        LanguageConfig c = getLanguageConfig();
        if (c == null || index < 0 || index > MainActivity.AUTO_SOURCE) return false;
        if (index == MainActivity.AUTO_SOURCE && (!MainActivity.AUTO_SOURCE_ENABLED || !"source".equals(field))) return false;
        String code = index == MainActivity.AUTO_SOURCE ? "auto" : MainActivity.LANGUAGES[index][0];
        if (!"source".equals(field) && !"target".equals(field)) return false;
        return changeLanguages("source".equals(field) ? code : c.source,
                "target".equals(field) ? code : c.target, c.both);
    }

    private boolean isCurrent(int epoch) {
        return running && captureEpoch == epoch && (epoch & 1) == 0;
    }

    // Called on the main thread by MainActivity. The projection itself remains alive.
    public static boolean isCapturePaused() {
        InternalAudioService s = activeInstance;
        return s != null && s.running && (s.captureEpoch & 1) != 0;
    }
    // Explicit user action only. Invalidate old queued/in-flight results
    // while keeping the audio session, loaded models and saved history.
    public static boolean cutCurrentClip() {
        InternalAudioService s = activeInstance;
        if (s == null) return false;
        synchronized (s.captureLock) {
            if (!s.running || s.projection == null || (s.captureEpoch & 1) != 0) return false;
            s.captureEpoch += 2;
            s.chunks.clear();
            s.previewPending.set(null);
            s.translations.clear();
            s.translationStatus = "";
            s.latestClipBoundary = null;
            s.previewCooldownUntil = 0L;
            s.clipCuts++;
        }
        s.clearPreview();
        if (s.floatingManager != null) {
            try { s.floatingManager.startNewReadingClip(); }
            catch(RuntimeException e) { s.hideOverlay(); }
        }
        return true;
    }
    public static boolean pauseCapture() {
        InternalAudioService s = activeInstance;
        return s != null && s.changePause(true);
    }
    public static boolean resumeCapture() {
        InternalAudioService s = activeInstance;
        return s != null && LegalNotice.audioAllowed(s, true) && s.changePause(false);
    }
    private boolean changePause(boolean pause) {
        synchronized (captureLock) {
            if (!running || projection == null) return false;
            if (((captureEpoch & 1) != 0) == pause) return true;
            captureEpoch++;
            chunks.clear();
            previewPending.set(null);
            translations.clear();
            translationStatus = "";
            // Keep the last session's counters when stopping, for the report.
            // Reset only on actual restart, together with the new history.
            if (!pause) {
                droppedTranslations.set(0);
                droppedChunks = 0;
                emptyRecognitions.set(0);
            }
        }
        // Step 87: Stop keeps the transcript available for reading.
        // A real paused -> running transition starts a fresh transcript.
        // The epoch above already invalidates queued/in-flight ASR and translation
        // results. Both this method and publishCaption's UI callback run on main.
        clearPreview();
        if (pause) {
            hideOverlay();
        } else {
            history.clear();
            captionText = "";
            conversationRows = java.util.Collections.emptyList();
            translatedHistory = latestTranslated = false;
            sessionStartedAt = SystemClock.elapsedRealtime();
            firstCaptionMs = -1;
            resetBenchmark();
            if (floatingManager != null) {
                try { floatingManager.updateReadingCaption(""); }
                catch (RuntimeException e) { hideOverlay(); }
            }
        }
        aiStatus = pause ? "กำลังหยุดรับเสียง..." : "กำลังเริ่มรับเสียงต่อ...";
        captureStatus = aiStatus;
        lastUpdate = 0;
        getSystemService(NotificationManager.class).notify(NOTIFICATION_ID, notification(captureStatus, 0));
        return true;
    }

    public static String getCaptionText() { return captionText; }
    public static boolean showFloatingCaption() {
        InternalAudioService instance = activeInstance;
        return instance != null && instance.running && !isCapturePaused() && instance.showOverlay();
    }
    private boolean showOverlay() {
        if (!Settings.canDrawOverlays(this)) return false;
        try {
            if (floatingManager == null) {
                Context context = this;
                if (Build.VERSION.SDK_INT >= 30) {
                    Display display = getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY);
                    if (display != null) context = createDisplayContext(display)
                            .createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null);
                }
                floatingManager = new FloatingWindowManager(context);
                floatingManager.setClipCutAction(() -> cutCurrentClip());
            }
            if (!floatingManager.show()) return false;
            floatingManager.setLowLatencyReading("auto".equals(languageConfig.source));
            floatingManager.setForeignLiveReading(!"th".equals(languageConfig.source) && !"auto".equals(languageConfig.source));
            floatingManager.setTranslationCredit(!history.isEmpty() && latestTranslated);
            floatingManager.showReadingCaption(history.isEmpty() ? "" : history.peekLast());
            return true;
        } catch (RuntimeException e) { return false; }
    }
    private boolean isCurrentLanguage(int epoch, LanguageConfig cfg) {
        return isCurrent(epoch) && languageConfig == cfg;
    }

    private static String normalizeCaption(String rawText) {
        return rawText.replace('๐', '0').replace('๑', '1')
                .replace('๒', '2').replace('๓', '3')
                .replace('๔', '4').replace('๕', '5')
                .replace('๖', '6').replace('๗', '7')
                .replace('๘', '8').replace('๙', '9');
    }

    // A provisional row is separate from confirmed history.
    private void clearPreview() {
        if (previewText.isEmpty()) return;
        previewText = "";
        previewShownId = -1;
        previewRow = null;
        captionText = android.text.TextUtils.join("\n", history);
    }

    private boolean previewCurrent(AudioChunk item) {
        return item.previewConfig != null
                && isCurrentLanguage(item.epoch, item.previewConfig)
                && !(finalQueuedEpoch == item.epoch && lastFinalQueuedId >= item.segmentId);
    }

    private void publishPreview(AudioChunk item, String rawText) {
        String text = normalizeCaption(rawText.trim()) + "…";
        main.post(() -> {
            if (activeInstance != this || !isCurrentLanguage(item.epoch, item.previewConfig)
                    || beforeLatestClip(item.epoch,item.segmentId)) return;
            // Decode worker posts this before the matching final result even
            // if capture queued the final while preview decoding was in flight.
            boolean paragraphStart = conversationRows.isEmpty() || paragraphEpoch != item.epoch
                    || paragraphAudioEnd < 0 || item.queuedAt
                    - Math.round(item.samples.length * 1000.0 / ASR_RATE) - paragraphAudioEnd >= 450L;
            long rowId = previewShownId == item.segmentId && previewRow != null
                    ? previewRow.id : ConversationRow.nextId();
            previewShownId = item.segmentId;
            previewText = text;
            previewRow = new ConversationRow(rowId, text, paragraphStart);
            String confirmed = android.text.TextUtils.join("\n", history);
            captionText = confirmed.isEmpty() ? text : confirmed + "\n" + text;
            previewPublished++;
            previewLastMs = Math.round(item.samples.length * 1000.0 / ASR_RATE)
                    + SystemClock.elapsedRealtime() - item.queuedAt;
            if (floatingManager != null) {
                // Provisional results are not sent to the paced overlay.
            }
            // If the final chunk is rejected/dropped, don't leave a draft indefinitely.
            main.postDelayed(() -> {
                if (activeInstance == this && isCurrentLanguage(item.epoch, item.previewConfig)
                        && previewShownId == item.segmentId) clearPreview();
            }, 3000L);
        });
    }

    private void publishCaption(String rawText, int epoch, LanguageConfig cfg, CaptionTiming timing) {
        publishCaption(rawText, epoch, cfg, timing, null);
    }

    private void publishCaption(String rawText, int epoch, LanguageConfig cfg, CaptionTiming timing, String sourceText) {
        final String text = normalizeCaption(rawText);
        main.post(() -> {
            if (!isCurrentLanguage(epoch, cfg) || activeInstance != this) return;
            if (firstCaptionMs < 0) {
                firstCaptionMs = SystemClock.elapsedRealtime() - sessionStartedAt;
                android.util.Log.i("VoxSilaLatency", "First caption from capture start (includes silence): " + firstCaptionMs + " ms; initial ASR load: " + startupModelMs + " ms");
            }
            long now = SystemClock.elapsedRealtime();
            if (benchmarkFirstMs < 0) benchmarkFirstMs = now - benchmarkStartedAt;
            benchmarkPublished++;
            latestTranslated = sourceText != null && !cfg.source.equals(cfg.target);
            if (latestTranslated) translatedHistory = true;
            if (sourceText != null) {
                lastTranslationSource = sourceText;
                lastTranslationTarget = text;
            }
            timings.addLast(timing.published(now));
            while (timings.size() > 30) timings.removeFirst();
            long rowId = previewRow != null && previewShownId == timing.segmentId
                    ? previewRow.id : ConversationRow.nextId();
            previewText = "";
            previewShownId = -1;
            previewRow = null;
            history.addLast(text);
            while (history.size() > 100) history.removeFirst();
            java.util.ArrayList<ConversationRow> rows = new java.util.ArrayList<>(conversationRows);
            boolean paragraphStart = rows.isEmpty() || paragraphEpoch != epoch || paragraphAudioEnd < 0
                    || timing.queuedAt - timing.audioMs - paragraphAudioEnd >= 450L;
            paragraphAudioEnd = paragraphEpoch == epoch ? Math.max(paragraphAudioEnd, timing.queuedAt) : timing.queuedAt;
            paragraphEpoch = epoch;
            rows.add(new ConversationRow(rowId, text, paragraphStart, latestTranslated ? sourceText : null));
            while (rows.size() > 100) rows.remove(0);
            conversationRows = java.util.Collections.unmodifiableList(rows);
            captionText = android.text.TextUtils.join("\n", history);
            if (floatingManager != null && !beforeLatestClip(epoch,timing.segmentId)) {
                try {
                    floatingManager.setLowLatencyReading("auto".equals(cfg.source));
                    floatingManager.setForeignLiveReading(!"th".equals(cfg.source) && !"auto".equals(cfg.source));
                    if (latestTranslated) floatingManager.setTranslationCredit(true);
                    floatingManager.updateReadingCaption(text);
                }
                catch (RuntimeException e) { hideOverlay(); }
            }
        });
    }
    private void hideOverlay() {
        if (floatingManager != null) {
            try { floatingManager.hide(); } catch (RuntimeException ignored) {}
            floatingManager = null;
        }
    }
    private void enqueuePreview(float[] audio, int epoch, long segmentId) {
        synchronized (captureLock) {
            LanguageConfig cfg = languageConfig;
            if (!isCurrent(epoch) || ("th".equals(cfg.source) && ModelPacks.THAI_LAB.equals(ModelPacks.thaiPack(this))) || "auto".equals(cfg.source) || !cfg.source.equals(cfg.target)
                    || !chunks.isEmpty() || SystemClock.elapsedRealtime() < previewCooldownUntil) return;
            previewPending.set(new AudioChunk(audio, epoch, segmentId, cfg));
        }
    }

    private void enqueue(float[] audio, int epoch, long segmentId) {
        synchronized (captureLock) {
            if (!isCurrent(epoch)) return;
            finalQueuedEpoch = epoch;
            lastFinalQueuedId = segmentId;
            previewPending.set(null);
            AudioChunk chunk = new AudioChunk(audio, epoch, segmentId, null);
            if (!chunks.offer(chunk)) {
                if (chunks.poll() != null) { droppedChunks++; audioOverflow.incrementAndGet(); }
                chunks.offer(chunk);
            }
        }
    }
    private void decodeAudio() {
        WhisperEngine engine = null;
        WhisperEngine verifier = null;
        // At most one additional Thai specialist in auto mode. Never share a
        // recognizer between workers or switch languages based on transcript script.
        WhisperEngine autoThai = null;
        long autoThaiRetryAt = 0L;
        boolean verifierUnavailable = false;
        SpeechFilters filters = null;
        MusicGate musicGate = null;
        String engineSource = null;
        String failedSource = null;
        int failedEpoch = -1, engineFailures = 0;
        long engineRetryAt = 0L;
        float[] previousThaiTail = null;
        String previousThaiText = "";
        int previousThaiEpoch = -1;
        long previousThaiId = -1, previousThaiEnd = -1, contextCooldown = 0;
        long foreignRecheckAfter = 0;
        try {
            filters = new SpeechFilters(this);
            musicGate = new MusicGate(this);
            filterStatus = filters.status() + " | " + musicGate.status;
            // Initialize the selected recognizer before waiting for the first audio chunk.
            // Playback capture is already starting on a separate worker. No extra model
            // or duplicate recognizer is allocated. If preloading fails, the existing
            // per-language error/retry path below remains responsible for reporting it.
            if (running) {
                final String initialSource = languageConfig.source;
                final long modelStart = SystemClock.elapsedRealtime();
                aiStatus = "กำลังโหลด AI ภาษาใหม่...";
                try {
                    if ("th".equals(initialSource) || "auto".equals(initialSource) || "en".equals(initialSource)) {
                        WhisperEngine.PreparedThai prepared = WhisperEngine.acquireLanguage(this, initialSource);
                        if (prepared != null) {
                            engine = prepared.engine;
                            actualModelLoadMs = prepared.loadMs;
                            preloadState = prepared.speculative
                                    ? (prepared.readyAtTake ? "พร้อมล่วงหน้า" : "โหลดล่วงหน้าอยู่")
                                    : "โหลดตามปกติ";
                        }
                    } else {
                        WhisperEngine.discardThaiPreload();
                    }
                    if (engine == null) {
                        if (!running) return;
                        long normalStart = SystemClock.elapsedRealtime();
                        engine = new WhisperEngine(this, initialSource);
                        actualModelLoadMs = SystemClock.elapsedRealtime() - normalStart;
                        preloadState = "โหลดตามปกติ";
                    }
                    activeInferenceThreads = engine.threadCount();
                    activeLomasub = engine.isLomasub();
                    engineSource = initialSource;
                    startupModelMs = SystemClock.elapsedRealtime() - modelStart;
                    if (running) aiStatus = "กำลังรอเสียงพูด";
                } catch (InterruptedException e) { throw e; }
                catch (Exception | LinkageError | OutOfMemoryError e) {
                    android.util.Log.w("VoxSilaLatency", "Initial ASR preload failed; will retry on audio", e);
                }
            }
            while (running) {
                AudioChunk chunk = chunks.poll(40, TimeUnit.MILLISECONDS);
                if (chunk == null) {
                    AudioChunk draft = previewPending.getAndSet(null);
                    if (draft != null && engine != null && !engine.isLomasub() && draft.previewConfig != null
                            && draft.previewConfig.source.equals(engineSource)
                            && previewCurrent(draft) && chunks.isEmpty()
                            && SystemClock.elapsedRealtime() < draft.queuedAt + PREVIEW_MAX_AGE_MS
                            && SystemClock.elapsedRealtime() >= previewCooldownUntil) {
                        long started = SystemClock.elapsedRealtime();
                        try {
                            // Same model and filters, but no expensive independent greeting verifier.
                            // Suppress suspicious standalone greetings until the full result.
                            float[] clean = filters.clean(draft.samples);
                            if (filters.hasSpeech(clean) && previewCurrent(draft) && chunks.isEmpty()
                                    && !musicGate.isLikelyMusicOnly(draft.samples)) {
                                if (musicGate.mixedMusic && filters.hasDenoiser())
                                    clean = filters.attenuateNonSpeech(clean);
                                if (previewCurrent(draft) && chunks.isEmpty()) {
                                    float[] draftAudio = !"auto".equals(engineSource) && musicGate.clearSpeech
                                            ? draft.samples : clean;
                                    String draftText = engine.transcribe(draftAudio, ASR_RATE);
                                    if (!"th".equals(engineSource)) draftText = LiveCaptionText.clean(draftText);
                                    else draftText = ThaiReadingText.correctSpeech(draftText);
                                    if (!draftText.trim().isEmpty() && (!"th".equals(engineSource) || !isGreetingCandidate(draftText))
                                            && ("th".equals(engineSource) || !LiveCaptionText.needsRecheck(draftText)))
                                        publishPreview(draft, draftText);
                                }
                            }
                        } catch (Exception | LinkageError | OutOfMemoryError error) {
                            android.util.Log.w("VoxSilaPreview", "Optional preview failed", error);
                            previewCooldownUntil = SystemClock.elapsedRealtime() + 10000L;
                        } finally {
                            // Skip optional work temporarily if it competes with final captions.
                            long now = SystemClock.elapsedRealtime();
                            if (now - started > 750L || !chunks.isEmpty())
                                previewCooldownUntil = Math.max(previewCooldownUntil, now + 4000L);
                        }
                    }
                    continue;
                }
                final int epoch = chunk.epoch;
                final long originalQueuedAt = chunk.queuedAt;
                final LanguageConfig cfg;
                synchronized (captureLock) {
                    if (!isCurrent(epoch)) continue;
                    boolean englishBacklog = "en".equals(languageConfig.source)
                            && !languageConfig.source.equals(languageConfig.target);
                    long now = SystemClock.elapsedRealtime();
                    if (englishBacklog) {
                        englishPeakWaitMs.accumulateAndGet(Math.max(0L,now-originalQueuedAt),Math::max);
                        AudioChunk next = chunks.peek();
                        // Same epoch and consecutive IDs exclude manual and detected
                        // clip transitions. No future audio is awaited.
                        if (next != null && next.epoch == epoch && next.segmentId == chunk.segmentId + 1
                                && !beforeLatestClip(epoch,chunk.segmentId)
                                && EnglishSpeechBoundary.canRecover(chunk.samples.length,next.samples.length,
                                        ASR_RATE,chunk.queuedAt,next.queuedAt,now)) {
                            chunks.poll();
                            float[] combined = java.util.Arrays.copyOf(chunk.samples,chunk.samples.length+next.samples.length);
                            System.arraycopy(next.samples,0,combined,chunk.samples.length,next.samples.length);
                            chunk = new AudioChunk(combined,epoch,next.segmentId,null,next.queuedAt);
                            englishBacklogMerged.incrementAndGet();
                        }
                    }
                    long maxAge = englishBacklog ? ENGLISH_TRANSLATION_BACKLOG_AGE_MS : MAX_ASR_BACKLOG_AGE_MS;
                    if (now - chunk.queuedAt > maxAge && !chunks.isEmpty()) {
                        // Only discard a very old waiting chunk when newer audio exists.
                        droppedChunks++;
                        staleAudioSkipped++;
                        continue;
                    }
                    cfg = languageConfig;
                }
                // Recovery is tied to the capture epoch and source, not the
                // LanguageConfig object (which survives Stop/Start).
                if (failedEpoch != epoch || !cfg.source.equals(failedSource)) {
                    failedSource = cfg.source;
                    failedEpoch = epoch;
                    engineFailures = 0;
                    engineRetryAt = 0L;
                }
                if (engineFailures > 0 && SystemClock.elapsedRealtime() < engineRetryAt) continue;
                try {
                    if (engine == null || !cfg.source.equals(engineSource)) {
                        aiStatus = "กำลังโหลด AI ภาษาใหม่...";
                        if (engine != null) { engine.close(); engine = null; }
                        if (verifier != null) { verifier.close(); verifier = null; }
                        if (autoThai != null) { autoThai.close(); autoThai = null; }
                        autoThaiRetryAt = 0;
                        autoThaiStatus = "ยังไม่ได้ใช้";
                        autoThaiLoadMs = -1;
                        autoThaiDecodeMs = -1;
                        autoWhisperMs = -1;
                        verifierUnavailable = false;
                        engineSource = null;
                        engine = new WhisperEngine(this, cfg.source);
                        engineSource = cfg.source;
                        activeInferenceThreads = engine.threadCount();
                        activeLomasub = engine.isLomasub();
                    }
                    if (!isCurrent(epoch)) continue;
                    aiStatus = "กำลังตรวจจับเสียงพูด...";
                    // Step 80: enhance the audio before both VAD and ASR.
                    // GTCRN is speech enhancement, not a perfect music/voice separator.
                    // If it is unavailable, clean() falls back to original audio.
                    long queueMs = SystemClock.elapsedRealtime() - originalQueuedAt;
                    // Thai-to-Thai only: the classifier already identifies very clear
                    // speech. A positive raw VAD may avoid unnecessary denoising.
                    // Unknown/mixed audio and raw VAD rejection use the old path.
                    boolean thaiLocal = "th".equals(cfg.source) && "th".equals(cfg.target);
                    boolean englishTranslation = "en".equals(cfg.source) && !cfg.source.equals(cfg.target);
                    boolean classifyFirst = thaiLocal || englishTranslation;
                    boolean musicOnly = false;
                    long taggingMs = 0L;
                    if (classifyFirst) {
                        long taggingStart = SystemClock.elapsedRealtime();
                        musicOnly = musicGate.isLikelyMusicOnly(chunk.samples);
                        taggingMs = SystemClock.elapsedRealtime() - taggingStart;
                    }
                    if (!isCurrent(epoch)) continue;
                    long filterStart = SystemClock.elapsedRealtime();
                    boolean fastClean = classifyFirst && !musicOnly && musicGate.clearSpeech
                            && !musicGate.mixedMusic && filters.hasSpeech(chunk.samples);
                    boolean fastThai = thaiLocal && fastClean;
                    boolean fastEnglish = englishTranslation && fastClean;
                    float[] cleaned = fastClean ? chunk.samples : filters.clean(chunk.samples);
                    boolean hasSpeech = fastClean || filters.hasSpeech(cleaned);
                    long filterMs = SystemClock.elapsedRealtime() - filterStart;
                    if (fastThai && isCurrentLanguage(epoch, cfg)) thaiCleanFast.incrementAndGet();
                    if (fastEnglish && isCurrentLanguage(epoch, cfg)) englishCleanFast.incrementAndGet();
                    filterStatus = filters.status();
                    if (fastEnglish) filterStatus += " | เสียงอังกฤษชัด: VAD ผ่านโดยไม่กรองซ้ำ";
                    if (fastThai) filterStatus += " | เสียงไทยชัด: VAD ผ่านโดยไม่กรองซ้ำ";
                    if (!isCurrent(epoch)) continue;
                    // Step 75.2: never bypass speech validation solely because
                    // the language is Thai or the segment is short. Noise-only
                    // input can produce plausible but invented words in ASR.
                    if (!hasSpeech) {
                        filterStatus += String.format(Locale.US, "\nกรอง+VAD %.2f วิ | ไม่พบเสียงพูด", filterMs / 1000.0);
                        aiStatus = "กำลังรอเสียงพูด"; continue;
                    }
                    // Classify the ORIGINAL mixture; denoising can conceal music cues.
                    // Only skip high-confidence music/singing with little speech evidence.
                    // Never reject a segment merely because music is present.
                    // Other languages keep the original filter-then-classify order.
                    if (!classifyFirst) {
                        long taggingStart = SystemClock.elapsedRealtime();
                        musicOnly = musicGate.isLikelyMusicOnly(chunk.samples);
                        taggingMs = SystemClock.elapsedRealtime() - taggingStart;
                    }
                    filterStatus += " | " + musicGate.status;
                    filterStatus += String.format(Locale.US, " (%.2f วิ)", taggingMs/1000.0);
                    if (!isCurrent(epoch)) continue;
                    if (musicOnly) {
                        aiStatus = "ข้ามช่วงที่น่าจะเป็นเพลง";
                        continue;
                    }
                    // Step 84: preserve the proven Step 83 audio path for clean
                    // speech and unknown scenes. Only mixed music/speech gets
                    // a gentle speech-guided attenuation pass.
                    long adaptiveStart = SystemClock.elapsedRealtime();
                    // Step 124.2: preserve original speech for both Thai Zipformer and English Whisper when confidently clean.
                    // Speech validation remains active and mixed/noisy audio retains enhancement.
                    float[] recognitionAudio = !"auto".equals(cfg.source) && musicGate.clearSpeech
                            ? chunk.samples : cleaned;
                    if (musicGate.mixedMusic && filters.hasDenoiser()) {
                        // Only apply the new spectral filter when music AND speech
                        // are present and the ASR queue is not already backed up.
                        recognitionAudio = filters.attenuateNonSpeech(cleaned, chunks.isEmpty());
                        if (filters.spectralApplied) mixedEnhanced.incrementAndGet();
                    }
                    long adaptiveMs = SystemClock.elapsedRealtime() - adaptiveStart;
                    filterStatus += musicGate.mixedMusic && filters.hasDenoiser() && filters.spectralApplied
                            ? " | ลดเพลงอัตโนมัติ: กรองความถี่"
                            : recognitionAudio == chunk.samples && musicGate.clearSpeech ? " | ใช้เสียงพูดต้นฉบับ"
                            : recognitionAudio != cleaned ? " | ลดเพลงอัตโนมัติ: ทำงาน"
                            : " | ลดเพลงอัตโนมัติ: ใช้เสียงเดิม";
                    if (!isCurrent(epoch)) continue;
                    aiStatus = "AI กำลังถอดเสียง...";
                    long decodeStart = SystemClock.elapsedRealtime();
                    WhisperEngine.Recognition recognized = engine.recognize(recognitionAudio, ASR_RATE);
                    String text = recognized.text;
                    // If the clean Thai source yields no words, use the existing
                    // enhanced waveform as a bounded fallback, not a new model.
                    if ("th".equals(cfg.source) && text.trim().isEmpty()
                            && recognitionAudio == chunk.samples && (fastThai || cleaned != chunk.samples)
                            && chunks.isEmpty() && isCurrentLanguage(epoch, cfg)
                            && SystemClock.elapsedRealtime() - decodeStart <= (fastThai ? 1200L : 350L)
                            && SystemClock.elapsedRealtime() >= contextCooldown) {
                        long retryStart = SystemClock.elapsedRealtime();
                        try {
                            if (fastThai) cleaned = filters.clean(chunk.samples);
                            String alternative = cleaned != chunk.samples
                                    && (!fastThai || filters.hasSpeech(cleaned))
                                    && isCurrentLanguage(epoch, cfg) && chunks.isEmpty()
                                    ? engine.transcribe(cleaned, ASR_RATE) : "";
                            if (isCurrentLanguage(epoch, cfg) && hasThaiText(alternative)) {
                                text = alternative;
                                recognitionAudio = cleaned;
                                filterStatus += " | ใช้เสียงกรองสำรอง";
                            }
                        } catch (RuntimeException | LinkageError | OutOfMemoryError error) {
                            android.util.Log.w("VoxSilaThaiClear", "Optional fallback failed", error);
                            contextCooldown = SystemClock.elapsedRealtime() + 10000L;
                        } finally {
                            long now = SystemClock.elapsedRealtime();
                            if (now - retryStart > 350L || !chunks.isEmpty())
                                contextCooldown = Math.max(contextCooldown, now + 4000L);
                        }
                    }
                    String spokenLanguage = "auto".equals(cfg.source) ? recognized.language : cfg.source;
                    if (!"th".equals(spokenLanguage)) text = LiveCaptionText.clean(text);
                    // Compare a second acoustic path for suspicious fragments or repeated
                    // phrases. Never strip legitimate spoken repetition, and never queue
                    // extra inference when the worker is already behind.
                    boolean englishLoop = "en".equals(cfg.source) && LiveCaptionText.strongEnglishLoop(text);
                    long recheckNow = SystemClock.elapsedRealtime();
                    if (!"th".equals(cfg.source) && !"auto".equals(cfg.source)
                            && (englishLoop || LiveCaptionText.needsRecheck(text))
                            && (englishLoop || fastEnglish || cleaned != chunk.samples) && chunks.isEmpty()
                            && recheckNow >= foreignRecheckAfter
                            && (englishLoop ? recheckNow - chunk.queuedAt <= 2800L
                                            : recheckNow - decodeStart <= 400L)
                            && isCurrentLanguage(epoch, cfg)) {
                        long recheckStart = SystemClock.elapsedRealtime();
                        try {
                            if (fastEnglish) cleaned = filters.clean(chunk.samples);
                            float[] secondAudio = recognitionAudio == chunk.samples ? cleaned : chunk.samples;
                            if (englishLoop && secondAudio == recognitionAudio) {
                                // A different leading context can break a decoder loop when
                                // the denoiser is unavailable. Preserve every original sample.
                                int pad = ASR_RATE / 5;
                                secondAudio = new float[recognitionAudio.length + 2 * pad];
                                System.arraycopy(recognitionAudio, 0, secondAudio, pad, recognitionAudio.length);
                            }
                            String alternative = LiveCaptionText.clean(engine.transcribe(secondAudio, ASR_RATE));
                            boolean preferred = englishLoop
                                    ? LiveCaptionText.preferEnglishLoopAlternative(text, alternative)
                                    : LiveCaptionText.preferAlternative(text, alternative)
                                        || ("ko".equals(cfg.source) && LiveCaptionText.preferKoreanAlternative(text, alternative)
                                            && !LiveCaptionText.needsRecheck(alternative));
                            if (isCurrentLanguage(epoch, cfg) && preferred) {
                                text = alternative;
                                filterStatus += " | ตรวจซ้ำเสียงต้นฉบับ/เสียงกรอง";
                            } else if (englishLoop) {
                                filterStatus += " | English repeat: unconfirmed";
                            }
                        } catch (RuntimeException | LinkageError | OutOfMemoryError error) {
                            android.util.Log.w("VoxSilaMultilingual", "Optional recheck failed", error);
                            foreignRecheckAfter = SystemClock.elapsedRealtime() + 10000L;
                        } finally {
                            long now = SystemClock.elapsedRealtime();
                            if (now - recheckStart > 400L || !chunks.isEmpty())
                                foreignRecheckAfter = Math.max(foreignRecheckAfter, now + 4000L);
                        }
                    }
                    if ("auto".equals(cfg.source)) {
                        autoWhisperMs = SystemClock.elapsedRealtime() - decodeStart;
                        if (!isCurrent(epoch)) continue;
                        detectedLanguage = spokenLanguage;
                        if (!supported(spokenLanguage, cfg.target) || "auto".equals(spokenLanguage)) {
                            if (text.isEmpty()) emptyRecognitions.incrementAndGet();
                            else unknownLanguage.incrementAndGet();
                            aiStatus = "ตรวจภาษาไม่ได้ — ลองเลือกภาษาเสียงเอง";
                            continue;
                        }
                        // Use Whisper's acoustic language metadata, not its Thai text,
                        // to route to the same Zipformer used by manual Thai mode.
                        if ("th".equals(spokenLanguage)) {
                            if (autoThai == null && SystemClock.elapsedRealtime() >= autoThaiRetryAt) {
                                android.app.ActivityManager am = getSystemService(android.app.ActivityManager.class);
                                android.app.ActivityManager.MemoryInfo memory = new android.app.ActivityManager.MemoryInfo();
                                if (am != null) am.getMemoryInfo(memory);
                                if (am != null && !memory.lowMemory && memory.availMem >= 512L * 1024 * 1024) {
                                    try {
                                        long start = SystemClock.elapsedRealtime();
                                        autoThaiStatus = "กำลังโหลด AI ไทย";
                                        autoThai = new WhisperEngine(this, "th");
                                        autoThaiLoadMs = SystemClock.elapsedRealtime() - start;
                                        autoThaiStatus = "พร้อม";
                                    } catch (Exception | LinkageError | OutOfMemoryError error) {
                                        autoThaiRetryAt = SystemClock.elapsedRealtime() + 30000L;
                                        autoThaiStatus = "โหลดไม่สำเร็จ — เลือกไทยเอง";
                                        android.util.Log.w("VoxSilaAutoThai", "Thai specialist unavailable", error);
                                    }
                                } else {
                                    autoThaiRetryAt = SystemClock.elapsedRealtime() + 30000L;
                                    autoThaiStatus = "RAM ไม่พอ — เลือกไทยเอง";
                                }
                            }
                            if (!isCurrent(epoch)) continue;
                            if (autoThai == null) {
                                autoThaiUnavailable.incrementAndGet();
                                // Keep a usable Thai result instead of leaving the screen blank.
                                // The acoustic language must already be Thai; do not guess from script.
                                if (!hasThaiText(text)) {
                                    aiStatus = "AI ไทยเฉพาะทางไม่พร้อม — ลองเลือกภาษาไทยเอง";
                                    continue;
                                }
                                filterStatus += " | ใช้ Whisper สำรอง (ความแม่นยำอาจลดลง)";
                            } else try {
                                long start = SystemClock.elapsedRealtime();
                                String thaiText = autoThai.transcribe(recognitionAudio, ASR_RATE);
                                autoThaiDecodeMs = SystemClock.elapsedRealtime() - start;
                                if (!isCurrent(epoch)) continue;
                                if (!thaiText.trim().isEmpty()) {
                                    text = thaiText;
                                    autoThaiCount.incrementAndGet();
                                    autoThaiStatus = "AI ไทยทำงาน";
                                    filterStatus += " | ตรวจพบไทย: ใช้ AI ไทย";
                                } else {
                                    autoThaiUnavailable.incrementAndGet();
                                    autoThaiStatus = "AI ไทยไม่พบข้อความ";
                                    if (!hasThaiText(text)) continue;
                                    filterStatus += " | ใช้ Whisper สำรอง (ความแม่นยำอาจลดลง)";
                                }
                            } catch (Exception | LinkageError | OutOfMemoryError error) {
                                android.util.Log.w("VoxSilaAutoThai", "Thai specialist inference failed", error);
                                autoThai.close();
                                autoThai = null;
                                autoThaiRetryAt = SystemClock.elapsedRealtime() + 30000L;
                                autoThaiUnavailable.incrementAndGet();
                                autoThaiStatus = "ถอดเสียงไม่สำเร็จ — เลือกไทยเอง";
                                if (!hasThaiText(text)) {
                                    aiStatus = "AI ไทยเฉพาะทางไม่พร้อม — ลองเลือกภาษาไทยเอง";
                                    continue;
                                }
                                filterStatus += " | ใช้ Whisper สำรอง (ความแม่นยำอาจลดลง)";
                            }
                        }
                    }
                    // Verify the recurring standalone false greeting against an
                    // independent model, not a blacklist of legitimate words.
                    if ("th".equals(cfg.source) && isGreetingCandidate(text) && isCurrent(epoch) && chunks.isEmpty()) {
                        if (verifier == null && !verifierUnavailable
                                && ModelPacks.ready(this, ModelPacks.group("th", true))) {
                            android.app.ActivityManager am = getSystemService(android.app.ActivityManager.class);
                            android.app.ActivityManager.MemoryInfo memory = new android.app.ActivityManager.MemoryInfo();
                            if (am != null) am.getMemoryInfo(memory);
                            if (am != null && !memory.lowMemory && memory.availMem >= 512L * 1024 * 1024) {
                                try {
                                    verifier = new WhisperEngine(this, "th", true);
                                } catch (Exception | LinkageError | OutOfMemoryError error) {
                                    verifierUnavailable = true;
                                    android.util.Log.w("VoxSilaVerify", "Thai verifier unavailable", error);
                                }
                            } else {
                                verifierUnavailable = true;
                            }
                        }
                        if (verifier != null && isCurrent(epoch)) {
                            try {
                                // Reuse the enhanced samples rather than running the
                                // denoiser twice on the same speech segment.
                                String alternative = verifier.transcribe(recognitionAudio, ASR_RATE);
                                if (hasThaiText(alternative) && !isGreetingCandidate(alternative)) {
                                    // If the second model hears a different phrase, use
                                    // that reading; if it hears nothing, withhold the greeting.
                                    text = alternative;
                                }
                                filterStatus = filters.status() + " | ตรวจซ้ำคำทักทาย";
                            } catch (Exception | LinkageError | OutOfMemoryError error) {
                                android.util.Log.w("VoxSilaVerify", "Thai verification failed", error);
                                verifier.close();
                                verifier = null;
                                verifierUnavailable = true;
                                filterStatus += " | ตรวจซ้ำไม่สำเร็จ";
                            }
                        } else {
                            // The primary result already uses enhanced audio.
                            // Do not decode identical samples twice, or blacklist greetings.
                            filterStatus = filters.status() + " | ไม่พร้อมตรวจซ้ำด้วย AI ตัวที่สอง";
                        }
                    }
                    // Legal 14: recheck suspicious embedded greetings only in mixed
                    // speech/music, with an alternate acoustic input and no extra queue.
                    if ("th".equals(cfg.source) && musicGate.mixedMusic
                            && !isGreetingCandidate(text) && text.contains("สวัสดี")
                            && recognitionAudio != chunk.samples && chunks.isEmpty()
                            && isCurrentLanguage(epoch, cfg)
                            && SystemClock.elapsedRealtime() >= contextCooldown
                            && SystemClock.elapsedRealtime() - decodeStart <= 650L) {
                        long retryStart = SystemClock.elapsedRealtime();
                        try {
                            String alternative = engine.transcribe(chunk.samples, ASR_RATE);
                            // Accept only when both readings agree on the remaining words.
                            String withoutGreeting = text.replaceAll("สวัสดี(?:ครับ|ค่ะ|คะ|ฮะ)?", "").trim();
                            if (withoutGreeting.length() >= 8 && hasThaiText(alternative)
                                    && !alternative.contains("สวัสดี")
                                    && withoutGreeting.replaceAll("\\s+", "").equals(alternative.replaceAll("\\s+", ""))
                                    && isCurrentLanguage(epoch, cfg)) {
                                text = alternative;
                                filterStatus += " | ตรวจคำแทรกจากเสียงผสม";
                            }
                        } catch (RuntimeException | LinkageError error) {
                            android.util.Log.w("VoxSilaThaiMixed", "Optional recheck failed", error);
                        } finally {
                            contextCooldown = SystemClock.elapsedRealtime()
                                    + (SystemClock.elapsedRealtime() - retryStart > 450L ? 5000L : 2000L);
                        }
                    }
                    // Optional local acoustic context, limited to adjacent Thai-to-Thai
                    // chunks. No model download, network request or text-only guessing.
                    if (!engine.isLomasub() && "th".equals(cfg.source) && "th".equals(cfg.target)
                            && previousThaiTail != null && previousThaiEpoch == epoch
                            && previousThaiId + 1 == chunk.segmentId
                            && Math.abs(chunk.queuedAt - Math.round(chunk.samples.length * 1000.0 / ASR_RATE)
                                    - previousThaiEnd) <= 350L
                            && hasThaiText(text) && !isGreetingCandidate(text)
                            && text.length() >= 6 && previousThaiText.length() >= 5
                            && chunks.isEmpty() && isCurrentLanguage(epoch, cfg)
                            && SystemClock.elapsedRealtime() >= contextCooldown
                            && SystemClock.elapsedRealtime() - decodeStart <= 350L) {
                        long contextStart = SystemClock.elapsedRealtime();
                        try {
                            float[] withContext = new float[previousThaiTail.length + recognitionAudio.length];
                            System.arraycopy(previousThaiTail, 0, withContext, 0, previousThaiTail.length);
                            System.arraycopy(recognitionAudio, 0, withContext, previousThaiTail.length, recognitionAudio.length);
                            String alternative = engine.transcribe(withContext, ASR_RATE);
                            String candidate = ThaiContextJoiner.choose(previousThaiText, text, alternative);
                            if (!text.equals(candidate)) {
                                text = candidate;
                                filterStatus += " | ตรวจบริบทเสียงก่อนหน้า";
                            }
                        } catch (RuntimeException | LinkageError error) {
                            android.util.Log.w("VoxSilaContext", "Optional context failed; keeping primary result", error);
                            contextCooldown = SystemClock.elapsedRealtime() + 10000L;
                        } finally {
                            if (SystemClock.elapsedRealtime() - contextStart > 450L || !chunks.isEmpty())
                                contextCooldown = Math.max(contextCooldown, SystemClock.elapsedRealtime() + 4000L);
                        }
                    }
                    if ("th".equals(cfg.source) && "th".equals(cfg.target) && !text.isEmpty()) {
                        previousThaiTail = java.util.Arrays.copyOfRange(recognitionAudio,
                                Math.max(0, recognitionAudio.length - ASR_RATE * 8 / 10), recognitionAudio.length);
                        previousThaiText = text;
                        previousThaiEpoch = epoch;
                        previousThaiId = chunk.segmentId;
                        previousThaiEnd = chunk.queuedAt;
                    } else {
                        previousThaiTail = null;
                    }
                    long decodeMs = SystemClock.elapsedRealtime() - decodeStart;
                    if (!isCurrent(epoch)) continue;
                    filterStatus += String.format(Locale.US,
                            "\nเสียง %.1f วิ | รอคิว %.2f วิ | กรอง+VAD %.2f วิ | ตรวจเพลง %.2f วิ | ลดเพลง %.2f วิ | AI ใช้ %.2f วิ",
                            recognitionAudio.length / (double) ASR_RATE, queueMs / 1000.0, filterMs / 1000.0, taggingMs / 1000.0, adaptiveMs / 1000.0, decodeMs / 1000.0);
                    engineFailures = 0;
                    engineRetryAt = 0L;
                    if (text.isEmpty()) {
                        emptyRecognitions.incrementAndGet();
                        aiStatus = "กำลังรอเสียงพูด"; continue;
                    }
                    // Reuse recognized speech when only the target changed during ASR.
                    final LanguageConfig targetCfg = languageConfig;
                    if (!isCurrent(epoch) || !cfg.source.equals(targetCfg.source)) continue;
                    if (!isCurrentLanguage(epoch, targetCfg)) continue;
                    // Correct confirmed Thai text before display or translation;
                    // keep the raw previous acoustic context above unchanged.
                    if ("th".equals(spokenLanguage)) text = ThaiReadingText.correctSpeech(text);
                    CaptionTiming timing = new CaptionTiming(
                            Math.round(chunk.samples.length * 1000.0 / ASR_RATE), chunk.queuedAt,
                            queueMs, filterMs, taggingMs, adaptiveMs, decodeMs, 0, 0, 0, chunk.segmentId);
                    if (!"auto".equals(targetCfg.source) && targetCfg.source.equals(targetCfg.target)) {
                        publishCaption(text, epoch, targetCfg, timing);
                    } else {
                        // Automatic same-language results share the translation queue,
                        // so they cannot overtake an earlier foreign-language caption.
                        enqueueTranslation(text, epoch, targetCfg, timing, spokenLanguage);
                    }
                    aiStatus = "ถอดเสียงแล้ว";
                } catch (Exception | LinkageError | OutOfMemoryError e) {
                    android.util.Log.e("HearMeWhisper", "Language engine failed", e);
                    if (verifier != null) {
                        try { verifier.close(); } catch (RuntimeException | LinkageError ignored) { }
                        verifier = null;
                    }
                    if (autoThai != null) {
                        try { autoThai.close(); } catch (RuntimeException | LinkageError ignored) { }
                        autoThai = null;
                    }
                    if (engine != null) {
                        try { engine.close(); } catch (RuntimeException | LinkageError ignored) { }
                        engine = null;
                    }
                    engineSource = null;
                    previousThaiTail = null;
                    if (!isCurrent(epoch) || !cfg.source.equals(languageConfig.source)) continue;
                    engineFailures++;
                    if (engineFailures >= 3 && !"auto".equals(cfg.source)) {
                        final String message = "ระบบถอดเสียงไม่พร้อม — กรุณากดเริ่มและอนุญาตใหม่";
                        aiStatus = message;
                        engineRetryAt = Long.MAX_VALUE;
                        main.post(() -> {
                            if (isCurrent(epoch) && cfg.source.equals(languageConfig.source)) fail(message);
                        });
                        continue;
                    }
                    engineRetryAt = SystemClock.elapsedRealtime() + Math.min(6000L, 1000L * engineFailures);
                    aiStatus = "ระบบถอดเสียงกำลังเริ่มใหม่...";
                    captureStatus = aiStatus;
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception | LinkageError | OutOfMemoryError e) {
            android.util.Log.e("HearMeWhisper", "Audio worker failed", e);
            main.post(() -> { if (running) fail("เปิด AI ไม่สำเร็จ: " + e.getClass().getSimpleName()); });
        } finally {
            if (musicGate != null) musicGate.close();
            if (filters != null) filters.close();
            if (verifier != null) verifier.close();
            if (autoThai != null) autoThai.close();
            if (engine != null) engine.close();
        }
    }

    private static boolean hasThaiText(String text) {
        if (text == null) return false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= '\u0e01' && c <= '\u0e2e') return true;
        }
        return false;
    }

    private static boolean isGreetingCandidate(String text) {
        if (text == null) return false;
        String normalized = text.replaceAll("[\\s\\p{P}]+", "");
        return normalized.matches("(?:สวัสดี(?:ครับ|ค่ะ|คะ|ฮะ|จ้า|จ้ะ|จ๊ะ|นะครับ|นะคะ)?)+");
    }

    // Optional native speech enhancement and speech detection. The Android AAR
    // has changed API shape across releases, so probe the API at runtime.
    // Translation runs in order on a separate worker, so ASR never waits on ML Kit.
    private void enqueueTranslation(String text, int epoch, LanguageConfig cfg, CaptionTiming timing, String spokenLanguage) {
        synchronized (captureLock) {
            if (!isCurrentLanguage(epoch, cfg)) return;
            TranslationChunk item = new TranslationChunk(text, epoch, cfg, timing, spokenLanguage);
            if (!translations.offer(item)) {
                if (translations.poll() != null) {
                    droppedTranslations.incrementAndGet();
                    if (!"auto".equals(cfg.source)) translationOverflow.incrementAndGet();
                }
                translations.offer(item);
            }
        }
    }

    // Step 88: keep a small, worker-owned LRU of translation clients.
    // Model preparation starts on selection, not on the first recognized sentence.
    // Do not pre-download all languages or change the speech recognition pipeline.
    private static final int MAX_TRANSLATORS = 2;
    private static final long MAX_TRANSLATION_AGE_MS = 4500L;
    // Step 130 may produce a 4.2s chunk. Allow time for its recognition
    // only when the preceding English phrase is grammatically unfinished.
    private static final long ENGLISH_FRAGMENT_WAIT_MS = 5000L;
    private static final long ENGLISH_FRAGMENT_AGE_MS = 7000L;
    private static long translationAgeLimit(TranslationChunk item) {
        return "en".equals(item.config.source) && LiveCaptionText.incompleteEnglish(item.text)
                ? ENGLISH_FRAGMENT_AGE_MS : MAX_TRANSLATION_AGE_MS;
    }
    private static final long AUTO_MODEL_WAIT_MS = 900L;
    private static final long AUTO_TRANSLATION_BACKLOG_MS = 2500L;
    private static final class TranslationClient {
        final Translator translator;
        final Task<Void> download;
        TranslationClient(String source, String target) {
            translator = Translation.getClient(new TranslatorOptions.Builder()
                    .setSourceLanguage(source).setTargetLanguage(target).build());
            try {
                download = translator.downloadModelIfNeeded();
            } catch (RuntimeException e) {
                translator.close();
                throw e;
            }
        }
        void close() { translator.close(); }
    }

    private void translateAudio() {
        java.util.LinkedHashMap<String, TranslationClient> clients =
                new java.util.LinkedHashMap<>(4, 0.75f, true);
        LanguageConfig lastConfig = null;
        long retryAt = 0;
        String retryKey = "";
        try {
            while (running) {
                LanguageConfig cfg = languageConfig;
                int epoch = captureEpoch;
                if (cfg != lastConfig) {
                    lastConfig = cfg;
                    retryAt = 0;
                }
                if (cfg.source.equals(cfg.target)) {
                    Thread.sleep(50);
                    continue;
                }
                final boolean automatic = "auto".equals(cfg.source);
                TranslationChunk head = null;
                String spoken = cfg.source;
                if (automatic) {
                    synchronized (captureLock) {
                        if (!isCurrentLanguage(epoch, cfg)) { head = null; }
                        else {
                            head = translations.peek();
                            if (head != null && (!isCurrentLanguage(head.epoch, head.config)
                                    || SystemClock.elapsedRealtime() - head.queuedAt > MAX_TRANSLATION_AGE_MS)) {
                                translations.poll(); droppedTranslations.incrementAndGet(); head = null;
                            }
                            if (head != null && head.spokenLanguage.equals(cfg.target)) {
                                translations.poll();
                                publishCaption(head.text, head.epoch, head.config,
                                        head.timing.translated(SystemClock.elapsedRealtime() - head.queuedAt, 0), head.text);
                                translationStatus = "";
                                continue;
                            }
                        }
                    }
                    if (head == null) { Thread.sleep(40); continue; }
                    spoken = head.spokenLanguage;
                }
                // While a manual translation model is warming or retrying, remove
                // already expired work instead of letting it fill the live queue.
                if (!automatic) synchronized (captureLock) {
                    if (!isCurrentLanguage(epoch, cfg)) continue;
                    TranslationChunk pending;
                    while ((pending = translations.peek()) != null
                            && (!isCurrentLanguage(pending.epoch, pending.config)
                            || SystemClock.elapsedRealtime() - pending.queuedAt > translationAgeLimit(pending))) {
                        translations.poll();
                        if (isCurrentLanguage(pending.epoch, pending.config)) {
                            droppedTranslations.incrementAndGet();
                            translationExpired.incrementAndGet();
                        }
                    }
                }
                String key = spoken + ":" + cfg.target;
                TranslationClient client = clients.get(key);
                if (client == null) {
                    if (key.equals(retryKey) && SystemClock.elapsedRealtime() < retryAt) {
                        if (automatic && head != null) synchronized (captureLock) {
                            if (isCurrentLanguage(epoch, cfg) && translations.peek() == head) { translations.poll(); droppedTranslations.incrementAndGet(); }
                        }
                        Thread.sleep(100);
                        continue;
                    }
                    try {
                        while (clients.size() >= MAX_TRANSLATORS) {
                            java.util.Iterator<TranslationClient> it = clients.values().iterator();
                            TranslationClient old = it.next();
                            it.remove();
                            old.close();
                        }
                        client = new TranslationClient(spoken, cfg.target);
                        clients.put(key, client);
                    } catch (RuntimeException e) {
                        retryKey = key;
                        retryAt = SystemClock.elapsedRealtime() + 10000L;
                        if (running && languageConfig == cfg)
                            translationStatus = "แปลไม่ได้ — ตรวจสอบโมเดลภาษา";
                        Thread.sleep(100);
                        continue;
                    }
                }
                if (!client.download.isComplete()) {
                    // Do not block a new language/Thai clip behind a cold model.
                    // Leave the download running and try the next fresh chunk.
                    if (automatic && head != null && SystemClock.elapsedRealtime() - head.queuedAt > AUTO_MODEL_WAIT_MS) {
                        synchronized (captureLock) {
                            if (isCurrentLanguage(epoch, cfg) && translations.peek() == head) {
                                translations.poll(); droppedTranslations.incrementAndGet();
                            }
                        }
                    }
                    if (running && languageConfig == cfg)
                        translationStatus = "กำลังเตรียมโมเดลภาษา — หากยังไม่มีโมเดลต้องใช้อินเทอร์เน็ต";
                    Thread.sleep(50);
                    continue;
                }
                if (!client.download.isSuccessful()) {
                    clients.remove(key);
                    client.close();
                    retryKey = key;
                        retryAt = SystemClock.elapsedRealtime() + 10000L;
                    if (running && languageConfig == cfg)
                        translationStatus = "ดาวน์โหลดภาษาไม่ได้ — เปลี่ยนภาษาหรือเช็กอินเทอร์เน็ต";
                    continue;
                }
                if (!isCurrentLanguage(epoch, cfg)) {
                    Thread.sleep(50);
                    continue;
                }
                if (translationStatus.startsWith("กำลังเตรียมโมเดลภาษา")
                        || translationStatus.startsWith("ดาวน์โหลดภาษาไม่ได้")) {
                    translationStatus = "";
                }
                TranslationChunk item;
                long itemAgeLimit = MAX_TRANSLATION_AGE_MS;
                synchronized (captureLock) {
                    if (!isCurrentLanguage(epoch, cfg)) continue;
                    if (automatic && translations.peek() != head) continue;
                    // Briefly hold unfinished English in the queue, without sleeping under the lock.
                    TranslationChunk pending = translations.peek();
                    if (!automatic && "en".equals(spoken) && pending != null
                            && translations.size() == 1
                            && !beforeLatestClip(pending.epoch,pending.timing.segmentId)
                            && LiveCaptionText.incompleteEnglish(pending.text)
                            && SystemClock.elapsedRealtime() - pending.queuedAt < ENGLISH_FRAGMENT_WAIT_MS) {
                        item = null;
                    } else {
                        item = translations.poll();
                    }
                    if (item != null) itemAgeLimit = translationAgeLimit(item);
                    // Combine adjacent speech, including plausible English continuations.
                    // Keep the earliest queue deadline and the full source content.
                    if (item != null && !automatic && !"th".equals(spoken)) {
                        TranslationChunk next = translations.peek();
                        if (next != null && next.config == item.config && next.epoch == item.epoch
                                && next.spokenLanguage.equals(item.spokenLanguage)
                                && next.timing.segmentId == item.timing.segmentId + 1
                                && SystemClock.elapsedRealtime() - item.queuedAt < translationAgeLimit(item) - 900L
                                && (LiveCaptionText.canJoinForTranslation(item.text, next.text, spoken,
                                         next.timing.queuedAt - next.timing.audioMs - item.timing.queuedAt)
                                    || ("en".equals(spoken) && LiveCaptionText.canCompleteEnglish(item.text, next.text,
                                         next.timing.queuedAt - next.timing.audioMs - item.timing.queuedAt)))) {
                            translations.poll();
                            CaptionTiming a = item.timing, b = next.timing;
                            CaptionTiming merged = new CaptionTiming(
                                    Math.max(a.audioMs, b.queuedAt - a.queuedAt + a.audioMs), b.queuedAt,
                                    a.asrQueueMs + b.asrQueueMs, a.filterMs + b.filterMs, a.tagMs + b.tagMs,
                                    a.maskMs + b.maskMs, a.asrMs + b.asrMs, 0, 0, 0, b.segmentId);
                            boolean completingEnglish = "en".equals(spoken)
                                    && LiveCaptionText.canCompleteEnglish(item.text, next.text,
                                         next.timing.queuedAt - next.timing.audioMs - item.timing.queuedAt);
                            String joined = completingEnglish ? LiveCaptionText.completeEnglish(item.text, next.text)
                                    : LiveCaptionText.joinSource(item.text, next.text, spoken);
                            item = new TranslationChunk(joined, item.epoch,
                                    item.config, merged, item.spokenLanguage, item.queuedAt);
                        }
                    }
                }
                if (item == null) {
                    Thread.sleep(40);
                    continue;
                }
                if (!isCurrentLanguage(item.epoch, item.config) || !spoken.equals(item.spokenLanguage)) continue;
                if (SystemClock.elapsedRealtime() - item.queuedAt > itemAgeLimit) {
                    droppedTranslations.incrementAndGet();
                    if (!automatic) translationExpired.incrementAndGet();
                    continue;
                }
                try {
                    translationStatus = "กำลังแปลข้อความ...";
                    long translateStart = SystemClock.elapsedRealtime();
                    Task<String> result = client.translator.translate(item.text);
                    long deadline = Math.min(item.queuedAt + itemAgeLimit,
                            SystemClock.elapsedRealtime() + 15000L);
                    // Preserve the longer deadline for isolated speech. Under
                    // automatic-mode backlog, stop waiting on older inference
                    // so the next caption can proceed. Manual mode is unchanged.
                    boolean expiredForBacklog = false;
                    while (isCurrentLanguage(item.epoch, item.config) && !result.isComplete()
                            && SystemClock.elapsedRealtime() < deadline) {
                        if (automatic && !translations.isEmpty()
                                && SystemClock.elapsedRealtime() - item.queuedAt >= AUTO_TRANSLATION_BACKLOG_MS) {
                            expiredForBacklog = true;
                            break;
                        }
                        Thread.sleep(20);
                    }
                    if (!isCurrentLanguage(item.epoch, item.config)) continue;
                    // Retry only a COMPLETED failure, at most once and within the
                    // original deadline. Never duplicate a still-running task.
                    boolean retried = false;
                    if (!automatic && result.isComplete() && !result.isSuccessful()
                            && deadline - SystemClock.elapsedRealtime() >= 700L
                            && translations.size() <= 1) {
                        retried = true;
                        Thread.sleep(80);
                        if (!isCurrentLanguage(item.epoch, item.config)) continue;
                        if (deadline - SystemClock.elapsedRealtime() >= 500L) {
                            result = client.translator.translate(item.text);
                            while (isCurrentLanguage(item.epoch, item.config) && !result.isComplete()
                                    && SystemClock.elapsedRealtime() < deadline) Thread.sleep(20);
                        } else retried = false;
                    }
                    if (!isCurrentLanguage(item.epoch, item.config)) continue;
                    if (expiredForBacklog || !result.isComplete() || SystemClock.elapsedRealtime() > deadline) {
                        droppedTranslations.incrementAndGet();
                        if (!automatic) translationTimeout.incrementAndGet();
                        translationStatus = "แปลไม่ทัน — ข้ามข้อความเก่า";
                        // Do not enqueue more work on a client with a timed-out inference.
                        clients.remove(key);
                        client.close();
                        continue;
                    }
                    if (!result.isSuccessful()) throw new IllegalStateException("Translation unavailable");
                    String translated = result.getResult();
                    if (translated != null && !translated.trim().isEmpty()) {
                        if ("en".equals(item.spokenLanguage) && "th".equals(item.config.target)
                                && LiveCaptionText.invalidArticleTranslation(item.text, translated)) {
                            translated = "[" + item.text + " — แปลไม่สมบูรณ์]";
                        }
                        if (retried) translationRecovered.incrementAndGet();
                        publishCaption(translated, item.epoch, item.config, item.timing.translated(
                                translateStart - item.queuedAt, SystemClock.elapsedRealtime() - translateStart), item.text);
                        translationStatus = "";
                    } else {
                        droppedTranslations.incrementAndGet();
                        if (!automatic) translationEmpty.incrementAndGet();
                    }
                } catch (InterruptedException e) { throw e; }
                catch (Exception e) {
                    if (isCurrentLanguage(item.epoch, item.config)) {
                        droppedTranslations.incrementAndGet();
                        if (!automatic) {
                            translationFailed.incrementAndGet();
                            // Retire a failing translator so the next fresh caption
                            // can obtain a new client. Avoid repeated tight retries.
                            clients.remove(key);
                            try { client.close(); } catch (RuntimeException ignored) { }
                            retryKey = key;
                            retryAt = SystemClock.elapsedRealtime() + 500L;
                        }
                        translationStatus = "แปลไม่ได้ — ตรวจสอบโมเดลภาษา";
                    }
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            for (TranslationClient client : clients.values()) client.close();
            clients.clear();
        }
    }

    // All ASR and speech-filter inference stays off the UI thread.
    // Offline AudioSet tagging. A classifier is NOT source separation:
    // overlapping dialogue and singing are kept rather than discarded.
    // The thresholds below are conservative starting values for device testing.
    private static final class MusicGate {
        private static final String PKG = "com.k2fsa.sherpa.onnx.";
        private Object tagger;
        private java.lang.reflect.Method createStream, compute, accept, streamRelease, getName, getProb;
        String status = "ตรวจเพลง: ไม่พร้อม";
        // Reset on every classification, including short/invalid audio.
        boolean mixedMusic, clearSpeech;
        MusicGate(Context context) {
            try {
                String modelPath = "audio_tagging/model.int8.onnx";
                String labelsPath = "audio_tagging/class_labels_indices.csv";
                try (java.io.InputStream ignored = context.getAssets().open(modelPath);
                     java.io.InputStream ignoredLabels = context.getAssets().open(labelsPath)) {}
                Object zip = SpeechFilters.newConfig("OfflineZipformerAudioTaggingModelConfig");
                SpeechFilters.set(zip,"setModel",String.class,modelPath);
                Object model = SpeechFilters.newConfig("AudioTaggingModelConfig");
                SpeechFilters.set(model,"setZipformer",zip.getClass(),zip);
                SpeechFilters.set(model,"setNumThreads",int.class,1);
                SpeechFilters.set(model,"setProvider",String.class,"cpu");
                Object config = SpeechFilters.newConfig("AudioTaggingConfig");
                SpeechFilters.set(config,"setModel",model.getClass(),model);
                SpeechFilters.set(config,"setLabels",String.class,labelsPath);
                SpeechFilters.set(config,"setTopK",int.class,527);
                Class<?> type = Class.forName(PKG+"AudioTagging");
                Class<?> stream = Class.forName(PKG+"OfflineStream");
                Class<?> event = Class.forName(PKG+"AudioEvent");
                createStream = type.getMethod("createStream");
                compute = type.getMethod("compute",stream,int.class);
                accept = stream.getMethod("acceptWaveform",float[].class,int.class);
                streamRelease = stream.getMethod("release");
                getName = event.getMethod("getName");
                getProb = event.getMethod("getProb");
                tagger = type.getConstructor(android.content.res.AssetManager.class,config.getClass())
                        .newInstance(context.getAssets(),config);
                status = "ตรวจเพลง: เปิด";
            } catch (Exception | LinkageError | OutOfMemoryError error) {
                android.util.Log.w("VoxSilaMusic","Audio tagging unavailable",error);
                close();
                status = "ตรวจเพลง: ไม่พร้อม";
            }
        }

        boolean isLikelyMusicOnly(float[] samples) {
            mixedMusic = false;
            clearSpeech = false;
            // Preserve short utterances; the model has not been validated for them.
            if (tagger==null || samples.length < ASR_RATE) {
                status = tagger==null ? "ตรวจเพลง: ไม่พร้อม" : "ตรวจเพลง: ช่วงเสียงสั้น";
                return false;
            }
            Object stream=null;
            try {
                stream=createStream.invoke(tagger);
                accept.invoke(stream,samples,ASR_RATE);
                Object[] events=(Object[])compute.invoke(tagger,stream,527);
                float speech=0f, singing=0f, music=0f;
                boolean sawSpeech=false, sawSinging=false, sawMusic=false;
                for (Object event:events) {
                    String name=((String)getName.invoke(event)).toLowerCase(java.util.Locale.ROOT).trim();
                    float p=((Number)getProb.invoke(event)).floatValue();
                    if (!Float.isFinite(p) || p<0f || p>1f) return false;
                    if (name.equals("speech")) sawSpeech=true;
                    if (name.equals("singing")) sawSinging=true;
                    if (name.equals("music")) sawMusic=true;
                    if (name.equals("speech") || name.contains("speech") ||
                            name.contains("conversation") || name.contains("narration") ||
                            name.contains("whispering") || name.contains("babbling") ||
                            name.contains("talking")) speech=Math.max(speech,p);
                    if (name.contains("singing") || name.contains("chant") ||
                            name.equals("choir") || name.equals("yodeling") ||
                            name.equals("rapping")) singing=Math.max(singing,p);
                    if (name.equals("music")) music=Math.max(music,p);
                }
                // If labels/API differ, fail open instead of silencing dialogue.
                if (!sawSpeech || !sawSinging || !sawMusic) return false;
                boolean skip = (singing>=0.80f && speech<0.12f) ||
                               (music>=0.92f && speech<0.08f);
                // Do not change the existing music-only thresholds. Apply the
                // optional mask only with simultaneous speech/music evidence.
                mixedMusic = !skip && speech >= 0.15f &&
                        (music >= 0.55f || singing >= 0.45f);
                clearSpeech = !skip && !mixedMusic && speech >= 0.75f && music < 0.15f && singing < 0.10f;
                status=String.format(Locale.US,"ตรวจเพลง: พูด %.2f / ร้อง %.2f / เพลง %.2f%s",
                        speech,singing,music,skip?" (ข้าม)":mixedMusic?" (เสียงผสม)":"");
                return skip;
            } catch (Exception | LinkageError | OutOfMemoryError error) {
                android.util.Log.w("VoxSilaMusic","Audio tagging failed; preserving audio",error);
                close();
                status="ตรวจเพลง: ไม่พร้อม";
                return false;
            } finally {
                if (stream!=null) {
                    try { streamRelease.invoke(stream); }
                    catch (Exception | LinkageError ignored) {}
                }
            }
        }
        void close() {
            SpeechFilters.release(tagger);
            tagger=null;
        }
    }

    private static final class SpeechFilters {
        private static final String PKG = "com.k2fsa.sherpa.onnx.";
        private Object denoiser, vad;
        boolean spectralApplied;
        private String gtcrnError = "ยังไม่พร้อม", vadError = "ยังไม่พร้อม";
        private java.lang.reflect.Method denoiseRun, vadCompute, vadReset;
        private static final int VAD_WINDOW = 512;
        private static final float VAD_THRESHOLD = 0.45f;
        private static final float VAD_STRONG = 0.75f;

        SpeechFilters(Context context) {
            try {
                String path = "speech_filters/gtcrn_simple.onnx";
                try (java.io.InputStream ignored = context.getAssets().open(path)) {}
                Object gtcrn = newConfig("OfflineSpeechDenoiserGtcrnModelConfig");
                set(gtcrn, "setModel", String.class, path);
                Object model = newConfig("OfflineSpeechDenoiserModelConfig");
                set(model, "setGtcrn", gtcrn.getClass(), gtcrn);
                set(model, "setNumThreads", int.class, 1);
                set(model, "setProvider", String.class, "cpu");
                Object config = newConfig("OfflineSpeechDenoiserConfig");
                set(config, "setModel", model.getClass(), model);
                Class<?> type = Class.forName(PKG + "OfflineSpeechDenoiser");
                denoiseRun = type.getMethod("run", float[].class, int.class);
                denoiser = type.getConstructor(android.content.res.AssetManager.class,
                        config.getClass()).newInstance(context.getAssets(), config);
            } catch (Exception | LinkageError e) {
                gtcrnError = reason(e);
                android.util.Log.w("HearMeFilters", "GTCRN unavailable", e);
                release(denoiser); denoiser = null;
            }
            try {
                String path = "speech_filters/silero_vad.onnx";
                try (java.io.InputStream ignored = context.getAssets().open(path)) {}
                Object silero = newConfig("SileroVadModelConfig");
                set(silero, "setModel", String.class, path);
                set(silero, "setWindowSize", int.class, VAD_WINDOW);
                set(silero, "setThreshold", float.class, VAD_THRESHOLD);
                Object config = newConfig("VadModelConfig");
                set(config, "setSileroVadModelConfig", silero.getClass(), silero);
                set(config, "setSampleRate", int.class, ASR_RATE);
                set(config, "setNumThreads", int.class, 1);
                Class<?> type = Class.forName(PKG + "Vad");
                vadCompute = type.getMethod("compute", float[].class);
                vadReset = type.getMethod("reset");
                vad = type.getConstructor(android.content.res.AssetManager.class,
                        config.getClass()).newInstance(context.getAssets(), config);
            } catch (Exception | LinkageError e) {
                vadError = reason(e);
                android.util.Log.w("HearMeFilters", "Silero VAD unavailable", e);
                release(vad); vad = null;
            }
        }

        private static Object newConfig(String name) throws Exception {
            return Class.forName(PKG + name).getConstructor().newInstance();
        }
        private static void set(Object object, String name, Class<?> type, Object value)
                throws Exception {
            object.getClass().getMethod(name, type).invoke(object, value);
        }

        float[] clean(float[] input) {
            if (denoiser == null) return input;
            try {
                Object result = denoiseRun.invoke(denoiser, input, ASR_RATE);
                float[] output = (float[]) result.getClass().getMethod("getSamples").invoke(result);
                int rate = ((Number) result.getClass().getMethod("getSampleRate").invoke(result)).intValue();
                if (rate != ASR_RATE || output == null || output.length == 0)
                    throw new IllegalStateException("Invalid denoised audio");
                for (int i = 0; i < output.length; i++) {
                    if (!Float.isFinite(output[i])) throw new IllegalStateException("Nonfinite audio");
                    output[i] = Math.max(-1f, Math.min(1f, output[i]));
                }
                return output;
            } catch (Exception | LinkageError e) {
                gtcrnError = reason(e);
                android.util.Log.w("HearMeFilters", "GTCRN failed; using original audio", e);
                release(denoiser); denoiser = null;
                return input;
            }
        }

        // Require sustained speech evidence, not an isolated noise spike.
        // Two consecutive high-confidence windows also admit short real words.
        boolean hasSpeech(float[] input) {
            if (input == null || input.length == 0) return false;
            if (vad == null) return hasSustainedEnergy(input);
            try {
                vadReset.invoke(vad);
                float[] window = new float[VAD_WINDOW];
                int speechWindows = 0, strongWindows = 0;
                for (int offset = 0; offset < input.length; offset += VAD_WINDOW) {
                    java.util.Arrays.fill(window, 0f);
                    System.arraycopy(input, offset, window, 0,
                            Math.min(VAD_WINDOW, input.length - offset));
                    float probability = ((Number) vadCompute.invoke(vad, (Object) window)).floatValue();
                    if (!Float.isFinite(probability)) throw new IllegalStateException("Invalid VAD result");
                    speechWindows = probability >= VAD_THRESHOLD ? speechWindows + 1 : 0;
                    strongWindows = probability >= VAD_STRONG ? strongWindows + 1 : 0;
                    if (speechWindows >= 3 || strongWindows >= 2) return true;
                }
                return false;
            } catch (Exception | LinkageError e) {
                vadError = reason(e);
                android.util.Log.w("HearMeFilters", "VAD failed; using sustained energy fallback", e);
                release(vad); vad = null;
                return hasSustainedEnergy(input);
            }
        }

        // Step 84: soft speech mask on the already-enhanced waveform.
        // This is NOT source separation; never remove samples or mute speech.
        // Preserve ~160 ms on each side of plausible speech and taper gain.
        // Fail open when VAD is unavailable, uncertain, or no attenuation is needed.
        float[] attenuateNonSpeech(float[] input) {
            return attenuateNonSpeech(input, false);
        }
        float[] attenuateNonSpeech(float[] input, boolean allowSpectral) {
            spectralApplied = false;
            if (vad == null || input == null || input.length < ASR_RATE) return input;
            try {
                vadReset.invoke(vad);
                int count = (input.length + VAD_WINDOW - 1) / VAD_WINDOW;
                float[] probabilities = new float[count];
                float[] window = new float[VAD_WINDOW];
                boolean hasReliableSpeech = false;
                for (int i = 0; i < count; i++) {
                    java.util.Arrays.fill(window, 0f);
                    int offset = i * VAD_WINDOW;
                    System.arraycopy(input, offset, window, 0, Math.min(VAD_WINDOW, input.length - offset));
                    float p = ((Number) vadCompute.invoke(vad, (Object) window)).floatValue();
                    if (!Float.isFinite(p) || p < 0f || p > 1f) return input;
                    probabilities[i] = p;
                    if (p >= VAD_STRONG) hasReliableSpeech = true;
                }
                if (!hasReliableSpeech) return input;
                float[] enhanced = input;
                if (allowSpectral) {
                    try {
                        enhanced = MixedAudioEnhancer.reduce(input, probabilities);
                        spectralApplied = enhanced != input;
                    } catch (RuntimeException | OutOfMemoryError e) {
                        android.util.Log.w("VoxSilaMusic", "Optional spectral filter failed; using prior mask", e);
                    }
                }
                float[] gains = new float[count];
                boolean reduced = false;
                for (int i = 0; i < count; i++) {
                    float nearby = 0f;
                    for (int j = Math.max(0, i - 5); j <= Math.min(count - 1, i + 5); j++)
                        nearby = Math.max(nearby, probabilities[j]);
                    // Protect quiet consonants and all uncertain frames. Reduce
                    // only sustained low speech probability, by at most ~8 dB.
                    gains[i] = nearby >= 0.30f ? 1f :
                            0.40f + 0.60f * Math.min(1f, nearby / 0.30f);
                    if (gains[i] < 0.95f) reduced = true;
                }
                if (!reduced) return enhanced;
                float[] out = new float[input.length];
                for (int i = 0; i < input.length; i++) {
                    int frame = i / VAD_WINDOW;
                    float fraction = (i % VAD_WINDOW) / (float) VAD_WINDOW;
                    float next = gains[Math.min(frame + 1, count - 1)];
                    float gain = gains[frame] + (next - gains[frame]) * fraction;
                    out[i] = enhanced[i] * gain;
                }
                return out;
            } catch (Exception | LinkageError e) {
                spectralApplied = false;
                android.util.Log.w("VoxSilaMusic", "Adaptive mask failed; preserving original enhanced audio", e);
                return input;
            }
        }

        // Conservative fallback only when Silero is unavailable, not a speech classifier.
        private static boolean hasSustainedEnergy(float[] input) {
            final int frame = ASR_RATE / 50;
            int active = 0;
            double peak = 0;
            for (int offset = 0; offset + frame <= input.length; offset += frame) {
                double sum = 0;
                for (int i = offset; i < offset + frame; i++) {
                    double v = input[i];
                    sum += v * v;
                }
                double rms = Math.sqrt(sum / frame);
                active = rms >= 0.003 ? active + 1 : 0;
                peak = active == 0 ? 0 : Math.max(peak, rms);
                if (active >= 8 && peak >= 0.006) return true;
            }
            return false;
        }

        boolean hasDenoiser() { return denoiser != null; }

        String status() {
            return (denoiser != null ? "GTCRN: เปิด" : "GTCRN: ไม่พร้อม (" + gtcrnError + ")")
                    + " | " + (vad != null ? "VAD: เปิด" : "VAD: ไม่พร้อม (" + vadError + ")");
        }
        private static String reason(Throwable e) {
            Throwable cause = e.getCause();
            return e.getClass().getSimpleName() + (cause == null ? "" : "/" + cause.getClass().getSimpleName());
        }
        private static void release(Object object) {
            if (object == null) return;
            try { object.getClass().getMethod("release").invoke(object); }
            catch (Exception | LinkageError e) { android.util.Log.w("HearMeFilters", "Release failed", e); }
        }
        void close() { release(denoiser); release(vad); denoiser = null; vad = null; }
    }

    private final MediaProjection.Callback projectionCallback = new MediaProjection.Callback() {
        @Override public void onStop() { endMessage = "การอนุญาตจับเสียงสิ้นสุดแล้ว"; running = false; stopSelf(); }
    };

    @Override public void onCreate() {
        super.onCreate();
        getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel(CHANNEL, HearMeText.t("VoxSila - เสียงภายในเครื่อง"),
                        NotificationManager.IMPORTANCE_LOW));
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null || STOP.equals(intent.getAction())) {
            running = false;
            stopSelf();
            return START_NOT_STICKY;
        }
        if (CUT.equals(intent.getAction())) {
            if (started) cutCurrentClip(); else stopSelf();
            return START_NOT_STICKY;
        }
        if (started) return START_NOT_STICKY;
        if (!LegalNotice.audioAllowed(this, true)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        started = true;
        captureActive = true;
        activeInstance = this;
        captionText = "";
        conversationRows = java.util.Collections.emptyList();
        translatedHistory = latestTranslated = false;
        String source = intent.getStringExtra(EXTRA_SOURCE);
        String target = intent.getStringExtra(EXTRA_TARGET);
        if (!MainActivity.AUTO_SOURCE_ENABLED && (source == null || "auto".equals(source)))
            source = MainActivity.LANGUAGES[HearMeText.defaultLanguageIndex()][0];
        else if (source == null) source = "auto";
        if (target == null) target = source;
        if (!supported(source, target) || ModelPacks.busy.get()
                || !ModelPacks.ready(this, ModelPacks.group(this, source, false))) {
            fail("กรุณาดาวน์โหลดโมเดลภาษาเสียงก่อนเริ่ม");
            return START_NOT_STICKY;
        }
        languageConfig = new LanguageConfig(source, target, false);
        captureStatus = "กำลังเตรียมจับเสียงภายในเครื่อง...";
        int resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED);
        Intent resultData = intent.getParcelableExtra(EXTRA_RESULT_DATA);
        if (resultCode != Activity.RESULT_OK || resultData == null) {
            fail("ไม่ได้รับอนุญาตให้จับเสียง");
            return START_NOT_STICKY;
        }
        try {
            startForeground(NOTIFICATION_ID, notification("กำลังเตรียมรับเสียงในเครื่อง", 0),
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
            MediaProjectionManager manager = getSystemService(MediaProjectionManager.class);
            projection = manager.getMediaProjection(resultCode, resultData);
            if (projection == null) throw new IllegalStateException("No projection");
            projection.registerCallback(projectionCallback, main);
            AudioPlaybackCaptureConfiguration config =
                    new AudioPlaybackCaptureConfiguration.Builder(projection)
                            .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                            .addMatchingUsage(AudioAttributes.USAGE_GAME)
                            .build();
            sessionStartedAt = SystemClock.elapsedRealtime();
            resetBenchmark();
            running = true;
            deviceMonitor = new DevicePerformanceMonitor(this);
            deviceMonitor.start();
            decodeThread = new Thread(this::decodeAudio, "HearMe-Whisper");
            decodeThread.start();
            translationThread = new Thread(this::translateAudio, "VoxSila-Translation");
            translationThread.start();
            new Thread(() -> measure(config), "HearMe-PlaybackAudio").start();
        } catch (RuntimeException e) {
            fail("เปิดระบบเสียงภายในเครื่องไม่ได้: " + e.getClass().getSimpleName());
        }
        return START_NOT_STICKY;
    }

    private Notification notification(String message, int level) {
        PendingIntent open = PendingIntent.getActivity(this, 20,
                new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stop = PendingIntent.getService(this, 21,
                new Intent(this, InternalAudioService.class).setAction(STOP),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent cut = PendingIntent.getService(this, 22,
                new Intent(this, InternalAudioService.class).setAction(CUT),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CHANNEL)
                .setContentTitle(HearMeText.t("VoxSila - เสียงภายในเครื่อง"))
                .setContentText(HearMeText.status(message))
                .setStyle(new Notification.BigTextStyle().bigText(HearMeText.status(message)))
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setContentIntent(open)
                .setProgress(100, level, false)
                .addAction(new Notification.Action.Builder(Icon.createWithResource(this,
                        android.R.drawable.ic_media_pause), HearMeText.t("สิ้นสุดการใช้งาน"), stop).build())
                .addAction(new Notification.Action.Builder(Icon.createWithResource(this,
                        android.R.drawable.ic_media_next), "ตัดซับคลิปเดิม / Next clip", cut).build())
                .setOngoing(true).setOnlyAlertOnce(true).build();
    }

    // Energy-based endpointing, not a trained speech activity detector.
    // All processing stays local. Frames are 20 ms at ASR_RATE.
    private static final class SpeechSegmenter {
        private static final int FRAME = ASR_RATE / 50;
        private static final int PRE_ROLL = 15; // 300 ms
        private static final int START_FRAMES = 2; // 40 ms
        private static final int END_FRAMES = 16; // 320 ms
        private static final int SOFT_PAUSE_FRAMES = 6; // 120 ms
        private static final int MIN_ACTIVE = 5; // 100 ms total activity
        private static final int MIN_CONTINUATION = 2; // retain short tails after a hard split
        private static final double ACTIVE_RMS = 0.003; // about -50 dBFS; tune on real audio
        private interface SegmentOutput { void accept(float[] audio, long segmentId); }
        private final SegmentOutput output, preview;
        private final java.util.function.LongConsumer transition;
        private long segmentId;
        private boolean previewSent;
        private final ArrayDeque<float[]> pre = new ArrayDeque<>();
        private final float[] segment;
        private final int targetSamples;
        private final int normalMaxSamples;
        private final boolean english;
        private final java.util.function.BooleanSupplier crossLanguage;
        private boolean segmentUsesTranslationContext;
        private boolean continuation;
        private boolean firstSegment = true;
        private boolean everEmitted, clipGapPending;
        private int digitalQuietFrames;
        private float[] frame = new float[FRAME];
        private int frameAt, segmentAt, consecutive, activeFrames, silentFrames;
        private double energy;
        private boolean started;

        SpeechSegmenter(int targetSamples, int maxSamples, SegmentOutput output, SegmentOutput preview,
                boolean english, java.util.function.BooleanSupplier crossLanguage,
                java.util.function.LongConsumer transition) {
            if (maxSamples % FRAME != 0 || targetSamples % FRAME != 0
                    || targetSamples < PRE_ROLL * FRAME + FRAME || targetSamples > maxSamples)
                throw new IllegalArgumentException("Invalid segment length");
            this.targetSamples = targetSamples;
            this.normalMaxSamples = maxSamples;
            this.english = english;
            this.segment = new float[maxSamples + TRANSLATION_CONTEXT_EXTRA
                    + (english ? ASR_RATE * EnglishSpeechBoundary.EXTRA_MS / 1000 : 0)];
            this.crossLanguage = crossLanguage;
            this.output = output;
            this.preview = preview;
            this.transition = transition;
        }

        void accept(float sample) {
            frame[frameAt++] = sample;
            energy += (double) sample * sample;
            if (frameAt != FRAME) return;
            boolean active = Math.sqrt(energy / FRAME) >= ACTIVE_RMS;
            // 240 ms near-digital silence (RMS <= 0.0001). Ordinary low
            // speech is not sufficient; a pause may still be mistaken for a cut.
            // Ordinary pauses in narrated English can be digitally silent.
            // Require a longer gap in translation mode before declaring a clip change.
            // The explicit next-clip button still cuts immediately.
            int clipGapFrames = english && crossLanguage.getAsBoolean() ? 40 : 12;
            digitalQuietFrames = energy / FRAME <= 1e-8
                    ? Math.min(clipGapFrames,digitalQuietFrames+1) : 0;
            boolean digitalGap = digitalQuietFrames >= clipGapFrames;
            if (digitalGap && everEmitted) clipGapPending = true;
            float[] complete = frame;
            frame = new float[FRAME];
            frameAt = 0;
            energy = 0;
            if (segmentAt == 0) segmentUsesTranslationContext = crossLanguage.getAsBoolean();
            if (!started) {
                pre.addLast(complete);
                while (pre.size() > PRE_ROLL) pre.removeFirst();
                consecutive = active ? consecutive + 1 : 0;
                if (consecutive < START_FRAMES) return;
                if (clipGapPending) {
                    clipGapPending = false;
                    firstSegment = true;
                    // A deliberate ID gap forbids ASR context reuse and
                    // translation joins across a probable clip boundary.
                    segmentId++;
                    transition.accept(segmentId);
                }
                started = true;
                continuation = false;
                activeFrames = 0;
                for (float[] previous : pre) {
                    append(previous);
                    double e = 0;
                    for (float v : previous) e += (double) v * v;
                    if (Math.sqrt(e / FRAME) >= ACTIVE_RMS) activeFrames++;
                }
                pre.clear();
                silentFrames = 0;
                return;
            }
            append(complete);
            if (active) {
                activeFrames++;
                silentFrames = 0;
            } else {
                silentFrames++;
            }
            // After the first actual emission, return to the exact Step 85
            // segmentation settings. Keep the existing pause and activity rules.
            int currentTarget = firstSegment ? Math.min(targetSamples, FIRST_TARGET_SIZE) : targetSamples;
            boolean foreignManual = normalMaxSamples == MANUAL_OTHER_CHUNK_SIZE;
            int extra = foreignManual ? FOREIGN_TRANSLATION_EXTRA : TRANSLATION_CONTEXT_EXTRA;
            int limit = normalMaxSamples + (segmentUsesTranslationContext ? extra : 0);
            boolean manual = normalMaxSamples != OTHER_CHUNK_SIZE;
            int currentLimit = firstSegment ? Math.min(normalMaxSamples,
                    foreignManual ? ASR_RATE * 22 / 10 : manual ? ASR_RATE * 2 : FIRST_CHUNK_SIZE) : limit;
            // Preserve short hesitations in English translation, not Thai or same-language.
            boolean englishTranslation = foreignManual && segmentUsesTranslationContext;
            int softPause = englishTranslation ? 18 : manual ? 10 : SOFT_PAUSE_FRAMES;
            int endPause = englishTranslation ? 24 : END_FRAMES;
            boolean naturalEnd = digitalGap || silentFrames >= endPause
                    || (segmentAt >= currentTarget && silentFrames >= softPause);
            // English translation gets up to 800 ms to find a real pause
            // instead of cutting a word at the nominal time limit.
            // Same-language captions and all other languages keep their old path.
            boolean adaptiveEnglish = english && englishTranslation;
            int englishCut = adaptiveEnglish && !naturalEnd && segmentAt >= currentLimit
                    ? EnglishSpeechBoundary.cut(segment, segmentAt, currentLimit, ASR_RATE, ACTIVE_RMS) : 0;
            if (naturalEnd || (adaptiveEnglish ? englishCut > 0 : segmentAt >= currentLimit)) {
                boolean continuous = !naturalEnd;
                int end = continuous ? segmentAt
                        : segmentAt - Math.max(0, silentFrames - 10) * FRAME;
                // Use the same acoustic pause boundary for every supported language.
                // Carry every sample after the chosen boundary into the next chunk.
                if (continuous) end = adaptiveEnglish ? englishCut : recentQuietCut(segment, segmentAt);
                int minActive = continuation ? MIN_CONTINUATION : MIN_ACTIVE;
                if (activeFrames >= minActive && end > 0) {
                    output.accept(java.util.Arrays.copyOf(segment, end), segmentId);
                    firstSegment = false;
                    everEmitted = true;
                    if (digitalGap) clipGapPending = true;
                }
                // Preserve the unconsumed tail instead of dropping a syllable.
                int carry = continuous ? segmentAt - end : 0;
                if (carry > 0) System.arraycopy(segment, end, segment, 0, carry);
                segmentId++;
                previewSent = false;
                segmentAt = carry;
                consecutive = 0;
                activeFrames = 0;
                silentFrames = 0;
                for (int at = 0; at < carry; at += FRAME) {
                    double e = 0;
                    for (int i = at; i < at + FRAME; i++) e += (double) segment[i] * segment[i];
                    if (Math.sqrt(e / FRAME) >= ACTIVE_RMS) { activeFrames++; silentFrames = 0; }
                    else silentFrames++;
                }
                started = continuous;
                continuation = continuous;
            } else if (preview != null && !previewSent && segmentAt >= PREVIEW_SAMPLES
                    && activeFrames >= MIN_ACTIVE && silentFrames < SOFT_PAUSE_FRAMES) {
                previewSent = true;
                preview.accept(java.util.Arrays.copyOf(segment, segmentAt), segmentId);
            }
        }

        // Find the latest >=60 ms quiet run in the last 600 ms.
        // If speech never pauses, keep the original hard limit.
        private static int recentQuietCut(float[] audio, int length) {
            int earliest = Math.max(FRAME, length - ASR_RATE * 6 / 10);
            int run = 0;
            for (int end = length; end - FRAME >= earliest; end -= FRAME) {
                double energy = 0;
                for (int i = end - FRAME; i < end; i++) energy += (double) audio[i] * audio[i];
                if (Math.sqrt(energy / FRAME) < ACTIVE_RMS) {
                    if (++run >= 3) return end; // middle of the quiet run, aligned to frames
                } else run = 0;
            }
            return length;
        }

        private void append(float[] data) {
            System.arraycopy(data, 0, segment, segmentAt, data.length);
            segmentAt += data.length;
        }
    }

    // Prefer the proven 48 kHz stereo path. Some audio HALs reject that
    // combination; try exact integer multiples of ASR_RATE, with mono fallback.
    // A successful initialization is not a guarantee that an app permits capture.
    private AudioRecord openPlaybackRecord(AudioPlaybackCaptureConfiguration config) {
        int[] rates = {SAMPLE_RATE, 32000, ASR_RATE};
        int[] masks = {AudioFormat.CHANNEL_IN_STEREO, AudioFormat.CHANNEL_IN_MONO};
        String lastError = "";
        for (int rate : rates) {
            for (int mask : masks) {
                if (!running) throw new IllegalStateException("Capture stopped");
                AudioRecord candidate = null;
                boolean keep = false;
                try {
                    int min = AudioRecord.getMinBufferSize(rate, mask, AudioFormat.ENCODING_PCM_16BIT);
                    if (min <= 0) continue;
                    candidate = new AudioRecord.Builder()
                            .setAudioFormat(new AudioFormat.Builder()
                                    .setSampleRate(rate)
                                    .setChannelMask(mask)
                                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
                            .setBufferSizeInBytes(Math.max(min * 2, 16384))
                            .setAudioPlaybackCaptureConfig(config).build();
                    int channels = candidate.getChannelCount();
                    int actualRate = candidate.getSampleRate();
                    if (candidate.getState() != AudioRecord.STATE_INITIALIZED
                            || actualRate < ASR_RATE || actualRate > SAMPLE_RATE
                            || actualRate % ASR_RATE != 0 || (channels != 1 && channels != 2)) {
                        lastError = "Unsupported actual audio format";
                        continue;
                    }
                    // Check start too, so a HAL that initializes but refuses to
                    // record can fall back. Keep successful capture running.
                    candidate.startRecording();
                    if (candidate.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) {
                        lastError = "AudioRecord did not start";
                        continue;
                    }
                    captureFormat = actualRate + " Hz / " + (channels == 2 ? "Stereo" : "Mono")
                            + " → " + ASR_RATE + " Hz";
                    keep = true;
                    return candidate;
                } catch (SecurityException denied) {
                    throw denied; // A different audio format cannot grant permission.
                } catch (RuntimeException error) {
                    lastError = error.getClass().getSimpleName();
                } finally {
                    if (!keep && candidate != null) {
                        try { candidate.stop(); } catch (RuntimeException ignored) {}
                        try { candidate.release(); } catch (RuntimeException ignored) {}
                    }
                }
            }
        }
        throw new IllegalStateException("เครื่องไม่รองรับรูปแบบจับเสียงที่ทดสอบ / " + lastError);
    }

    private void measure(AudioPlaybackCaptureConfiguration config) {
        AudioRecord record = null;
        try {
            record = openPlaybackRecord(config);
            if (!running) return;
            short[] buffer = new short[4096];
            // Convert supported integer-multiple sample rates and channel
            // counts to mono 16 kHz, preserving partial groups across reads.
            final int samplesPerGroup = (record.getSampleRate() / ASR_RATE) * record.getChannelCount();
            SpeechSegmenter segmenter = null;
            int recordEpoch = -1;
            boolean recording = true;
            int groupAt = 0;
            double groupSum = 0;
            double sum = 0;
            long samples = 0;
            long windowStart = SystemClock.elapsedRealtime();
            while (running) {
                final int epoch = captureEpoch;
                if (recordEpoch != epoch) {
                    if (recording && (epoch & 1) != 0) {
                        record.stop();
                        recording = false;
                    }
                    recordEpoch = epoch;
                    segmenter = null;
                    groupAt = 0;
                    groupSum = 0;
                    sum = 0;
                    samples = 0;
                    windowStart = SystemClock.elapsedRealtime();
                    if ((epoch & 1) != 0) {
                        main.post(() -> {
                            if (running && captureEpoch == epoch) {
                                captureStatus = "หยุดรับเสียงแล้ว — สิทธิ์ยังอยู่ กดเริ่มได้เลย";
                                getSystemService(NotificationManager.class).notify(
                                        NOTIFICATION_ID, notification(captureStatus, 0));
                            }
                        });
                    }
                }
                if (!isCurrent(epoch)) {
                    SystemClock.sleep(20);
                    continue;
                }
                if (!recording) {
                    record.startRecording();
                    if (record.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING)
                        throw new IllegalStateException("Recording did not start");
                    recording = true;
                }
                if (segmenter == null) {
                    boolean thai = "th".equals(languageConfig.source);
                    int maxSamples = thai ? THAI_CHUNK_SIZE : "auto".equals(languageConfig.source)
                            ? OTHER_CHUNK_SIZE : MANUAL_OTHER_CHUNK_SIZE;
                    int targetSamples = thai ? THAI_TARGET_SIZE
                            : "auto".equals(languageConfig.source) ? OTHER_CHUNK_SIZE : MANUAL_OTHER_TARGET_SIZE;
                    segmenter = new SpeechSegmenter(targetSamples, maxSamples,
                            (audio, id) -> enqueue(audio, epoch, id),
                            (audio, id) -> enqueuePreview(audio, epoch, id), "en".equals(languageConfig.source), () -> {
                                LanguageConfig current = languageConfig;
                                return !"auto".equals(current.source) && !current.source.equals(current.target);
                            }, id -> onAudioTransition(epoch,id)); // Optional same-language live drafts; final audio remains authoritative.
                }
                if (!isCurrent(epoch)) continue;
                int count = record.read(buffer, 0, buffer.length, AudioRecord.READ_NON_BLOCKING);
                if (!isCurrent(epoch)) continue;
                if (count < 0) throw new IllegalStateException("Audio read " + count);
                for (int i = 0; i < count; i++) {
                    double value = buffer[i] / 32768.0;
                    sum += value * value;
                    groupSum += value;
                    if (++groupAt == samplesPerGroup) {
                        float mono = (float) (groupSum / samplesPerGroup);
                        groupAt = 0;
                        groupSum = 0;
                        segmenter.accept(mono);
                    }
                }
                samples += count;
                long now = SystemClock.elapsedRealtime();
                if (now - windowStart >= 1000) {
                    double rms = samples == 0 ? 0 : Math.sqrt(sum / samples);
                    double db = 20 * Math.log10(Math.max(rms, 0.000001));
                    int level = (int) Math.max(0, Math.min(100, (db + 60) * 100 / 60));
                    String message = samples == 0 ? "ยังไม่ได้ข้อมูลเสียง" : rms == 0
                            ? "สัญญาณเงียบ (0) — ลองเปิดวิดีโอ"
                            : String.format(java.util.Locale.US, "พบสัญญาณเสียง: %.1f dBFS (ระดับ %d/100)", db, level);
                    main.post(() -> {
                        if (isCurrent(epoch) && SystemClock.elapsedRealtime() - lastUpdate >= 750) {
                            lastUpdate = SystemClock.elapsedRealtime();
                            captureStatus = aiStatus + "\n" + filterStatus + "\n" + message +
                                    (startupModelMs < 0 ? "" : String.format(Locale.US, "\nโหลด AI ครั้งแรก %.2f วิ", startupModelMs / 1000.0)) +
                                    (firstCaptionMs < 0 ? "" : String.format(Locale.US, " | ซับแรกนับจากเริ่มจับเสียง %.2f วิ", firstCaptionMs / 1000.0)) +
                                    (droppedChunks == 0 ? "" : "\nเครื่องประมวลผลไม่ทัน ข้าม " + droppedChunks + " ช่วงเสียง") +
                                    (emptyRecognitions.get() == 0 ? "" : "\nAI ไม่พบข้อความ " + emptyRecognitions.get() + " ช่วงเสียง") +
                                    (translationStatus.isEmpty() ? "" : "\n" + translationStatus) +
                                    (droppedTranslations.get() == 0 ? "" : "\nแปลไม่ทันหรือไม่สำเร็จ " + droppedTranslations.get() + " ช่วงข้อความ");
                            // Status text remains live; refresh only the ongoing notification less often.
                            long notificationNow = SystemClock.elapsedRealtime();
                            if (notificationNow - lastNotificationUpdate >= 3000L) {
                                lastNotificationUpdate = notificationNow;
                                getSystemService(NotificationManager.class).notify(NOTIFICATION_ID, notification(captureStatus, level));
                            }
                        }
                    });
                    sum = 0; samples = 0; windowStart = now;
                }
                if (count == 0) SystemClock.sleep(15);
            }
        } catch (SecurityException e) {
            main.post(() -> { if (running) fail("ไม่ได้รับสิทธิ์จับเสียง — กดเริ่มและอนุญาตใหม่"); });
        } catch (RuntimeException e) {
            main.post(() -> { if (running) fail("อ่านเสียงไม่ได้: " + e.getMessage()); });
        } finally {
            if (record != null) {
                try { record.stop(); } catch (RuntimeException ignored) {}
                record.release();
            }
        }
    }

    private void fail(String message) {
        endMessage = message;
        captureStatus = message;
        running = false;
        Toast.makeText(this, HearMeText.status(message), Toast.LENGTH_LONG).show();
        stopSelf();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
    @Override public void onTaskRemoved(Intent rootIntent) { running = false; stopSelf(); }
    @Override public void onDestroy() {
        running = false;
        if (deviceMonitor != null) deviceMonitor.stop();
        if (decodeThread != null) decodeThread.interrupt();
        if (translationThread != null) translationThread.interrupt();
        chunks.clear();
        previewPending.set(null);
        translations.clear();
        clearPreview();
        hideOverlay();
        if (activeInstance == this) {
            activeInstance = null;
            captureStatus = endMessage;
            captureActive = false;
        }
        if (projection != null) {
            projection.unregisterCallback(projectionCallback);
            projection.stop();
            projection = null;
        }
        main.removeCallbacksAndMessages(null);
        stopForeground(STOP_FOREGROUND_REMOVE);
        super.onDestroy();
    }
}
