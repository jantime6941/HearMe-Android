package com.hearme.app;

import android.content.Context;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.SystemClock;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;

// Experimental microphone fallback: capture PCM independently of Android SpeechRecognizer.
// Separate recording and decoding workers; bounded queue prevents unbounded memory.
final class DirectMicEngine {
    interface Callback {
        void status(String message);
        void text(String text, boolean draft, long segmentId, boolean paragraphStart);
        void failed(String message);
    }
    private static final int RATE = 16000, CHUNK = RATE * 2;
    private final Context context;
    private final String language;
    private final Callback callback;
    private static final int PREVIEW = RATE * 9 / 10;
    private static final class Work {
        final float[] audio;
        final boolean draft;
        final long id;
        final boolean paragraphStart;
        Work(float[] audio, boolean draft, long id, boolean paragraphStart) {
            this.audio = audio; this.draft = draft; this.id = id;
            this.paragraphStart = paragraphStart;
        }
    }
    private final ArrayBlockingQueue<Work> queue = new ArrayBlockingQueue<>(4);
    private volatile boolean decoding;
    private volatile long previewCooldown;
    private volatile boolean running;
    private volatile AudioRecord record;
    private Thread capture, decoder;
    DirectMicEngine(Context context, String language, Callback callback) {
        this.context = context.getApplicationContext();
        this.language = language;
        this.callback = callback;
    }
    void start() {
        running = true;
        capture = new Thread(this::capture, "VoxSila-DirectMic");
        decoder = new Thread(this::decode, "VoxSila-MicASR");
        capture.start();
        decoder.start();
    }
    void stop() {
        running = false;
        queue.clear();
        if (capture != null) capture.interrupt();
        if (decoder != null) decoder.interrupt();
        // Only the capture thread owns/stops/releases its AudioRecord.
        // Nonblocking reads allow it to exit promptly.
    }
    private void fail(String message) {
        if (!running) return;
        stop();
        callback.failed(message);
    }
    private void capture() {
        AudioRecord local = null;
        try {
            int min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT);
            if (min <= 0) throw new IllegalStateException("format " + min);
            local = new AudioRecord(MediaRecorder.AudioSource.MIC, RATE, AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT, Math.max(min * 2, 16384));
            record = local;
            if (local.getState() != AudioRecord.STATE_INITIALIZED) throw new IllegalStateException("init");
            if (!running) return;
            local.startRecording();
            if (local.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING)
                throw new IllegalStateException("start");
            short[] read = new short[1024];
            float[] frame = new float[CHUNK];
            int at = 0;
            long segmentId = 0;
            long lastVoiceSample = -1;
            while (running) {
                int n = local.read(read, 0, read.length, AudioRecord.READ_NON_BLOCKING);
                if (n < 0) throw new IllegalStateException("read " + n);
                if (n == 0) { SystemClock.sleep(15); continue; }
                for (int i = 0; i < n && running; i++) {
                    frame[at++] = read[i] / 32768f;
                    if (at == PREVIEW && queue.isEmpty() && !decoding
                            && SystemClock.elapsedRealtime() >= previewCooldown) {
                        int firstVoice = voiceBoundary(frame, at, true);
                        boolean paragraphStart = startsParagraph(segmentId, firstVoice, lastVoiceSample);
                        float[] early = prepare(java.util.Arrays.copyOf(frame, at));
                        if (early != null) queue.offer(new Work(early, true, segmentId, paragraphStart));
                    }
                    if (at != CHUNK) continue;
                    double sum = 0, peak = 0;
                    for (float x : frame) { sum += x * x; peak = Math.max(peak, Math.abs(x)); }
                    double rms = Math.sqrt(sum / CHUNK);
                    double db = 20 * Math.log10(Math.max(rms, 0.000001));
                    callback.status(String.format(java.util.Locale.US,
                            "ไมค์โดยตรง: %.1f dBFS", db));
                    // Final work takes priority over optional previews.
                    queue.removeIf(work -> work.draft);
                    int firstVoice = voiceBoundary(frame, frame.length, true);
                    int lastVoice = voiceBoundary(frame, frame.length, false);
                    boolean paragraphStart = startsParagraph(segmentId, firstVoice, lastVoiceSample);
                    if (lastVoice >= 0) lastVoiceSample = segmentId * CHUNK + lastVoice;
                    Work finalWork = new Work(prepare(frame), false, segmentId++, paragraphStart);
                    if (!queue.offer(finalWork)) { queue.poll(); queue.offer(finalWork); }
                    frame = new float[CHUNK];
                    at = 0;
                }
            }
        } catch (RuntimeException e) {
            fail("ไมค์โดยตรงเปิดไม่ได้: " + e.getClass().getSimpleName());
        } finally {
            record = null;
            if (local != null) {
                try { local.stop(); } catch (RuntimeException ignored) {}
                local.release();
            }
        }
    }
    // Presentation-only pause estimation; do not alter recognition input or scheduling.
    private static int voiceBoundary(float[] audio, int length, boolean first) {
        int boundary = -1;
        final int block = RATE / 50;
        for (int at = 0; at + block <= length; at += block) {
            double sum = 0;
            for (int i = at; i < at + block; i++) sum += audio[i] * audio[i];
            if (Math.sqrt(sum / block) >= 0.003) {
                if (first) return at;
                boundary = at + block;
            }
        }
        return boundary;
    }
    private static boolean startsParagraph(long id, int firstVoice, long lastVoice) {
        return id == 0 || lastVoice < 0 ||
                (firstVoice >= 0 && id * CHUNK + firstVoice - lastVoice >= RATE * 8 / 10);
    }

    private float[] prepare(float[] audio) {
        double sum = 0, peak = 0;
        for (float x : audio) { sum += x * x; peak = Math.max(peak, Math.abs(x)); }
        double rms = Math.sqrt(sum / audio.length);
        if (rms < 0.001 || peak < 0.004) return null;
        float gain = (float)Math.max(1, Math.min(6, Math.min(0.04 / rms, 0.85 / peak)));
        for (int i = 0; i < audio.length; i++) audio[i] *= gain;
        return audio;
    }
    private void decode() {
        WhisperEngine engine = null;
        try {
            if (!running) return;
            engine = new WhisperEngine(context, language);
            while (running) {
                Work work = queue.poll(300, TimeUnit.MILLISECONDS);
                if (work == null) continue;
                if (work.draft && !queue.isEmpty()) continue;
                decoding = true;
                long started = SystemClock.elapsedRealtime();
                try {
                    String result = work.audio == null ? "" : engine.transcribe(work.audio, RATE);
                    if (running) callback.text(result == null ? "" : result.trim(), work.draft, work.id, work.paragraphStart);
                } finally {
                    decoding = false;
                    if (work.draft && SystemClock.elapsedRealtime() - started > 650)
                        previewCooldown = SystemClock.elapsedRealtime() + 4000;
                }
            }
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        } catch (RuntimeException | LinkageError | OutOfMemoryError e) {
            fail("AI ไมโครโฟนไม่พร้อม: " + e.getClass().getSimpleName());
        } finally {
            if (engine != null) engine.close();
        }
    }
}
