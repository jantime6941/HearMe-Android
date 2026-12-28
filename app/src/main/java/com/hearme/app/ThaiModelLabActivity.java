package com.hearme.app;

import android.app.Activity;
import android.os.Bundle;
import android.os.SystemClock;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.k2fsa.sherpa.onnx.*;
import java.util.Locale;

// Development smoke test only. No microphone, playback capture or transcription input.
public final class ThaiModelLabActivity extends Activity {
    private boolean thai;
    private String t(String th, String en) { return thai ? th : en; }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if ((getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) == 0) {
            finish(); return;
        }
        HearMeText.initLanguage(this);
        thai = "th".equals(HearMeText.uiLanguage());
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        root.setPadding(pad,pad,pad,pad);
        TextView title = new TextView(this);
        title.setTextSize(22);
        title.setText(t("ทดลอง AI ภาษาไทย — Lomasub", "Thai AI lab — Lomasub"));
        root.addView(title);
        TextView status = new TextView(this);
        status.setTextSize(16);
        status.setTextIsSelectable(true);
        status.setText(t("ทดสอบโหลดโมเดลและเสียงเงียบ 3 วินาที ไม่ใช้ไมค์ ไม่เปลี่ยน AI หลัก ไม่อ้างความแม่นยำ",
                         "Tests model loading and three seconds of silence. No microphone, no main model change, no accuracy claim."));
        root.addView(status);
        Button start = new Button(this);
        start.setText(t("ทดสอบ", "Run test"));
        root.addView(start);
        start.setOnClickListener(v -> {
            if (InternalAudioService.isCaptureActive() || !ModelPacks.ready(this, ModelPacks.THAI_LAB)
                    || !ModelPacks.busy.compareAndSet(false,true)) {
                status.setText(t("หยุดรับเสียงและตรวจโมเดลก่อนทดสอบ", "Stop capture and check the model first"));
                return;
            }
            start.setEnabled(false);
            status.setText(t("กำลังทดสอบ…", "Testing…"));
            new Thread(() -> {
                String message;
                OfflineRecognizer recognizer = null;
                OfflineStream stream = null;
                try {
                    long begin = SystemClock.elapsedRealtime();
                    OfflineWhisperModelConfig whisper = new OfflineWhisperModelConfig();
                    String pack = ModelPacks.THAI_LAB;
                    whisper.setEncoder(ModelPacks.path(this,pack,"encoder.int8.onnx"));
                    whisper.setDecoder(ModelPacks.path(this,pack,"decoder.int8.onnx"));
                    whisper.setLanguage("th");
                    whisper.setTask("transcribe");
                    OfflineModelConfig model = new OfflineModelConfig();
                    model.setWhisper(whisper);
                    model.setTokens(ModelPacks.path(this,pack,"tokens.txt"));
                    model.setNumThreads(2);
                    model.setProvider("cpu");
                    model.setDebug(false);
                    OfflineRecognizerConfig config = new OfflineRecognizerConfig();
                    config.setModelConfig(model);
                    try {
                        recognizer = OfflineRecognizer.class.getConstructor(OfflineRecognizerConfig.class).newInstance(config);
                    } catch (NoSuchMethodException absent) {
                        recognizer = new OfflineRecognizer(null,config);
                    }
                    long load = SystemClock.elapsedRealtime()-begin;
                    stream = recognizer.createStream();
                    long decodeStart = SystemClock.elapsedRealtime();
                    stream.acceptWaveform(new float[48000],16000);
                    recognizer.decode(stream);
                    boolean empty = recognizer.getResult(stream).getText().trim().isEmpty();
                    long decode = SystemClock.elapsedRealtime()-decodeStart;
                    message = String.format(Locale.US,
                        t("โหลด %.2f วินาที\nประมวลผล %.2f วินาที\nเสียงเงียบ: %s", "Load %.2f s\nDecode %.2f s\nSilence: %s"),
                        load/1000.0,decode/1000.0, empty ? t("ไม่มีข้อความ","empty") : t("พบข้อความ","nonempty"));
                } catch (Exception | LinkageError | OutOfMemoryError e) {
                    message = t("ทดสอบไม่สำเร็จ: ", "Test failed: ") + e.getClass().getSimpleName();
                } finally {
                    try { if (stream != null) stream.release(); }
                    finally {
                        try { if (recognizer != null) recognizer.release(); }
                        finally { ModelPacks.busy.set(false); }
                    }
                }
                final String result = message;
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) { status.setText(result); start.setEnabled(true); }
                });
            },"VoxSila-Thai-Lab").start();
        });
        setContentView(root);
    }
}
