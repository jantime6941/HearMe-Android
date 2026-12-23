package com.hearme.app;

import android.content.Context;
import com.k2fsa.sherpa.onnx.*;

public class WhisperEngine {

    private OfflineRecognizer recognizer;

    // Step 90: one speculative Thai recognizer; no audio capture or permission
    // request. All native loading/cleanup is off the Activity UI thread.
    private static final Object WARM_LOCK = new Object();
    private static final java.util.concurrent.ExecutorService WARM_WORKER =
            java.util.concurrent.Executors.newSingleThreadExecutor(r -> new Thread(r, "VoxSila-Thai-Warmup"));
    private static final android.os.Handler WARM_MAIN =
            new android.os.Handler(android.os.Looper.getMainLooper());
    private static final Runnable EXPIRE_WARM = WhisperEngine::discardThaiPreload;
    private static ThaiSlot warmSlot;
    static final class PreparedThai {
        final WhisperEngine engine;
        final long loadMs;
        final boolean speculative, readyAtTake;
        PreparedThai(WhisperEngine engine, long loadMs, boolean speculative, boolean readyAtTake) {
            this.engine = engine; this.loadMs = loadMs;
            this.speculative = speculative; this.readyAtTake = readyAtTake;
        }
    }
    private static final class ThaiSlot {
        final Context app;
        final String language;
        final boolean speculative;
        private boolean done, abandoned;
        private WhisperEngine engine;
        private long loadMs = -1;
        ThaiSlot(Context context, String language, boolean speculative) {
            this.app = context.getApplicationContext();
            this.language = language;
            this.speculative = speculative;
        }
        void load() {
            WhisperEngine loaded = null;
            long start = android.os.SystemClock.elapsedRealtime();
            try {
                synchronized (this) { if (abandoned) return; }
                if (speculative) {
                    android.app.ActivityManager manager = app.getSystemService(android.app.ActivityManager.class);
                    android.app.ActivityManager.MemoryInfo memory = new android.app.ActivityManager.MemoryInfo();
                    if (manager != null) {
                        manager.getMemoryInfo(memory);
                        if (memory.lowMemory || memory.availMem < 512L * 1024 * 1024) return;
                    }
                }
                loaded = new WhisperEngine(app, language);
            } catch (RuntimeException | LinkageError | OutOfMemoryError error) {
                android.util.Log.w("VoxSilaWarmup", "Thai preload unavailable; use normal load if necessary", error);
            } finally {
                synchronized (this) {
                    loadMs = android.os.SystemClock.elapsedRealtime() - start;
                    if (!abandoned) {
                        engine = loaded;
                        loaded = null;
                    }
                    done = true;
                    notifyAll();
                }
                if (loaded != null) loaded.close();
            }
        }
        synchronized boolean isReady() { return done && engine != null && !abandoned; }
        synchronized PreparedThai take() throws InterruptedException {
            boolean readyAtTake = isReady();
            while (!done && !abandoned) wait();
            if (abandoned || engine == null) return null;
            PreparedThai value = new PreparedThai(engine, loadMs, speculative, readyAtTake);
            engine = null; // exclusive ownership transfers to ASR worker
            abandoned = true;
            return value;
        }
        void discard() {
            WhisperEngine old;
            synchronized (this) {
                abandoned = true;
                old = engine;
                engine = null;
                notifyAll();
            }
            if (old != null) WARM_WORKER.execute(old::close);
        }
    }
    // Called only while the visible Activity is idle and Thai internal audio is selected.
    static void prepareThai(Context context) { prepareLanguage(context, "th"); }
    static void prepareLanguage(Context context, String language) {
        if (!"th".equals(language) && !"auto".equals(language)) { discardThaiPreload(); return; }
        WARM_MAIN.removeCallbacks(EXPIRE_WARM);
        synchronized (WARM_LOCK) {
            if (warmSlot != null && language.equals(warmSlot.language)) return;
            if (warmSlot != null) warmSlot.discard();
            ThaiSlot slot = new ThaiSlot(context, language, true);
            warmSlot = slot;
            WARM_WORKER.execute(slot::load);
        }
    }
    static void expireThaiPreloadLater() {
        WARM_MAIN.removeCallbacks(EXPIRE_WARM);
        WARM_MAIN.postDelayed(EXPIRE_WARM, 30000L);
    }
    static void discardThaiPreload() {
        WARM_MAIN.removeCallbacks(EXPIRE_WARM);
        synchronized (WARM_LOCK) {
            if (warmSlot == null) return;
            warmSlot.discard();
            warmSlot = null;
        }
    }
    // Initial ASR worker takes the pending slot, or loads on the same executor.
    // This prevents simultaneous speculative and normal Thai model creation.
    static PreparedThai acquireThai(Context context) throws InterruptedException { return acquireLanguage(context, "th"); }
    static PreparedThai acquireLanguage(Context context, String language) throws InterruptedException {
        WARM_MAIN.removeCallbacks(EXPIRE_WARM);
        ThaiSlot slot;
        synchronized (WARM_LOCK) {
            slot = warmSlot;
            warmSlot = null;
            if (slot != null && !language.equals(slot.language)) { slot.discard(); slot = null; }
            if (slot == null) {
                slot = new ThaiSlot(context, language, false);
                ThaiSlot task = slot;
                WARM_WORKER.execute(task::load);
            }
        }
        try {
            return slot.take();
        } catch (InterruptedException e) {
            slot.discard();
            throw e;
        }
    }

    public WhisperEngine(Context context, String language) {
        this(context, language, false);
    }

    // Step 75.3: the existing multilingual Whisper Small assets can serve
    // as a second opinion for suspicious standalone Thai recognition results.
    public WhisperEngine(Context context, String language, boolean forceWhisper) {
        // Step 123.1: test a dedicated Korean transducer. Preserve the existing
        // Thai specialist and all other manual Whisper language routes.
        if ("ko".equals(language) && !forceWhisper) {
            try {
                try (java.io.InputStream in = context.getAssets().open("zipformer_ko/tokens.txt")) {
                    if (in.read() == -1) throw new java.io.IOException("Empty Korean token file");
                }
                recognizer = createRecognizer(context, language, false);
                android.util.Log.i("VoxSilaASR", "Korean Zipformer active");
                return;
            } catch (java.io.IOException | RuntimeException | LinkageError | OutOfMemoryError error) {
                android.util.Log.w("VoxSilaASR", "Korean Zipformer unavailable; falling back to Whisper", error);
                if (recognizer != null) { recognizer.release(); recognizer = null; }
                recognizer = createRecognizer(context, language, true);
                return;
            }
        }
        recognizer = createRecognizer(context, language, forceWhisper);
    }

    private OfflineRecognizer createRecognizer(Context context, String language, boolean forceWhisper) {
        OfflineModelConfig model =
                new OfflineModelConfig();

        if ("th".equals(language) && !forceWhisper) {

            OfflineTransducerModelConfig thai =
                    new OfflineTransducerModelConfig();

            thai.setEncoder("zipformer_th/encoder-epoch-12-avg-5.int8.onnx");
            thai.setDecoder("zipformer_th/decoder-epoch-12-avg-5.onnx");
            thai.setJoiner("zipformer_th/joiner-epoch-12-avg-5.int8.onnx");

            model.setTransducer(thai);
            model.setModelType("transducer");
            model.setTokens("zipformer_th/tokens.txt");

        } else if ("ko".equals(language) && !forceWhisper) {
            OfflineTransducerModelConfig korean = new OfflineTransducerModelConfig();
            korean.setEncoder("zipformer_ko/encoder-epoch-99-avg-1.int8.onnx");
            korean.setDecoder("zipformer_ko/decoder-epoch-99-avg-1.onnx");
            korean.setJoiner("zipformer_ko/joiner-epoch-99-avg-1.int8.onnx");
            model.setTransducer(korean);
            model.setModelType("transducer");
            model.setTokens("zipformer_ko/tokens.txt");

        } else {

            OfflineWhisperModelConfig whisper =
                    new OfflineWhisperModelConfig();

            // Step 98: use the lighter multilingual Base only in auto mode.
            // Keep the proven Small model for manual languages and Thai verification.
            String modelDir = "auto".equals(language) ? "whisper_auto/" : "whisper/";
            whisper.setEncoder(modelDir + "base-encoder.int8.onnx");
            whisper.setDecoder(modelDir + "base-decoder.int8.onnx");
            whisper.setLanguage("auto".equals(language) ? "" : language);
            whisper.setTask("transcribe");

            model.setWhisper(whisper);
            model.setTokens(modelDir + "base-tokens.txt");
        }

        // Keep Thai and manual models unchanged. Auto uses one extra worker
        // on multicore devices; benchmark on actual hardware before further tuning.
        int cores = Runtime.getRuntime().availableProcessors();
        int threads = "auto".equals(language) ? Math.max(2, Math.min(3, cores))
                : !"th".equals(language) && cores >= 6 ? 3 : 2;
        model.setNumThreads(threads);
        model.setProvider("cpu");
        model.setDebug(false);

        OfflineRecognizerConfig config =
                new OfflineRecognizerConfig();

        config.setModelConfig(model);

        return new OfflineRecognizer(context.getAssets(), config);
    }

    static final class Recognition {
        final String text, language;
        Recognition(String text, String language) { this.text = text; this.language = language; }
    }

    public synchronized String transcribe(float[] samples, int sampleRate) {
        return recognize(samples, sampleRate).text;
    }

    synchronized Recognition recognize(float[] samples, int sampleRate) {

        if (recognizer == null ||
                samples == null ||
                samples.length == 0) {
            return new Recognition("", "");
        }

        OfflineStream stream =
                recognizer.createStream();

        try {
            stream.acceptWaveform(samples, sampleRate);
            recognizer.decode(stream);

            OfflineRecognizerResult result = recognizer.getResult(stream);
            String detected = "";
            // Older native builds may not supply Whisper language metadata.
            // Fail closed for automatic translation rather than guess a language.
            try {
                Object value = result.getClass().getMethod("getLang").invoke(result);
                if (value instanceof String) detected = (String) value;
            } catch (ReflectiveOperationException | RuntimeException ignored) { }
            detected = detected.trim().toLowerCase(java.util.Locale.ROOT)
                    .replace("<|", "").replace("|>", "");
            if ("iw".equals(detected)) detected = "he";
            if ("in".equals(detected)) detected = "id";
            if ("fil".equals(detected)) detected = "tl";
            if ("nn".equals(detected)) detected = "no";
            return new Recognition(result.getText().trim(), detected);

        } finally {
            stream.release();
        }
    }

    public synchronized void close() {
        if (recognizer != null) {
            recognizer.release();
            recognizer = null;
        }
    }
}
