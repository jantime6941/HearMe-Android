package com.hearme.app;

import android.content.Context;
import com.k2fsa.sherpa.onnx.*;

public class WhisperEngine {

    private OfflineRecognizer recognizer;
    private final String modelPack;
    private final int inferenceThreads;
    boolean isLomasub() { return ModelPacks.THAI_LAB.equals(modelPack); }
    int threadCount() { return inferenceThreads; }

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
        if (!"th".equals(language) && !"auto".equals(language) && !"en".equals(language)) { discardThaiPreload(); return; }
        if (!ModelPacks.ready(context, ModelPacks.group(context, language, false)) || ModelPacks.busy.get()) { discardThaiPreload(); return; }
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

        final String pack = ModelPacks.group(context, language, forceWhisper);
        modelPack = pack;
        OfflineModelConfig model =
                new OfflineModelConfig();

        if ("zipformer_th".equals(pack)) {

            OfflineTransducerModelConfig thai =
                    new OfflineTransducerModelConfig();

            thai.setEncoder(ModelPacks.path(context, pack, "encoder-epoch-12-avg-5.int8.onnx"));
            thai.setDecoder(ModelPacks.path(context, pack, "decoder-epoch-12-avg-5.onnx"));
            thai.setJoiner(ModelPacks.path(context, pack, "joiner-epoch-12-avg-5.int8.onnx"));

            model.setTransducer(thai);
            model.setModelType("transducer");
            model.setTokens(ModelPacks.path(context, pack, "tokens.txt"));

        } else {

            OfflineWhisperModelConfig whisper =
                    new OfflineWhisperModelConfig();

            // Step 98: use the lighter multilingual Base only in auto mode.
            // Keep the proven Small model for manual languages and Thai verification.
            // Step 127: manual English uses the dedicated English checkpoint.
            // Thai Zipformer and the multilingual Thai verifier are unchanged.
            boolean englishOnly = "en".equals(language);
            // The disabled auto mode can reuse multilingual Small if enabled later.
            // Do not package a second multilingual checkpoint solely for hidden auto mode.
            String prefix = ModelPacks.THAI_LAB.equals(pack) ? "" : englishOnly ? (ModelPacks.EN_BASE.equals(pack) ? "base.en-" : "small.en-") : "base-";
            whisper.setEncoder(ModelPacks.path(context, pack, prefix + "encoder.int8.onnx"));
            whisper.setDecoder(ModelPacks.path(context, pack, prefix + "decoder.int8.onnx"));
            whisper.setLanguage("auto".equals(language) ? "" : language);
            whisper.setTask("transcribe");

            model.setWhisper(whisper);
            model.setTokens(ModelPacks.path(context, pack, prefix + "tokens.txt"));
        }

        // Keep Thai and manual models unchanged. Auto uses one extra worker
        // on multicore devices; benchmark on actual hardware before further tuning.
        int cores = Runtime.getRuntime().availableProcessors();
        int threads = (ModelPacks.THAI_LAB.equals(pack) || "zipformer_th".equals(pack)) ? (cores >= 6 ? 3 : 2)
                : "auto".equals(language) ? Math.max(2, Math.min(3, cores))
                : !"th".equals(language) && cores >= 6 ? 3 : 2;
        inferenceThreads = threads;
        model.setNumThreads(threads);
        model.setProvider("cpu");
        model.setDebug(false);

        OfflineRecognizerConfig config =
                new OfflineRecognizerConfig();

        config.setModelConfig(model);

        // Legal 13: compare two candidate paths for Thai Zipformer instead
        // of committing immediately to the single greedy token path.
        // Preserve the model files, audio chunking, and Lomasub settings.
        if ("zipformer_th".equals(pack)) {
            config.setMaxActivePaths(2);
            config.setDecodingMethod("modified_beam_search");
        }

        // The Java AAR file constructor is checked by CI before building.
        try {
            recognizer = OfflineRecognizer.class.getConstructor(OfflineRecognizerConfig.class).newInstance(config);
        } catch (NoSuchMethodException absent) {
            recognizer = new OfflineRecognizer(null, config);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Unable to initialize downloaded model", e);
        }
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
