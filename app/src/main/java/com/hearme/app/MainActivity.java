package com.hearme.app;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.graphics.Color;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;

public class MainActivity extends Activity {

    private SpeechRecognizer recognizer;
    private TextView captions;
    private boolean listening = false;
    private static final int MIC_REQUEST = 100;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(40, 70, 40, 40);
        layout.setGravity(Gravity.CENTER);
        layout.setBackgroundColor(Color.rgb(12, 20, 40));

        TextView title = new TextView(this);
        title.setText("HearMe");
        title.setTextSize(36);
        title.setTextColor(Color.WHITE);
        title.setGravity(Gravity.CENTER);
        layout.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Real-time Captions");
        subtitle.setTextSize(18);
        subtitle.setTextColor(Color.LTGRAY);
        subtitle.setGravity(Gravity.CENTER);
        layout.addView(subtitle);

        captions = new TextView(this);
        captions.setText("พร้อมรับเสียง 🎤");
        captions.setTextSize(24);
        captions.setTextColor(Color.WHITE);
        captions.setGravity(Gravity.CENTER);
        captions.setPadding(10, 60, 10, 60);
        layout.addView(captions);

        Button start = new Button(this);
        start.setText("🎤 เริ่มรับเสียง");
        layout.addView(start);

        Button stop = new Button(this);
        stop.setText("หยุดรับเสียง");
        layout.addView(stop);

        start.setOnClickListener(v -> startListening());
        stop.setOnClickListener(v -> stopListening());

        setContentView(layout);

        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                new String[]{Manifest.permission.RECORD_AUDIO},
                MIC_REQUEST
            );
        }
    }

    private void startListening() {

        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            captions.setText("กรุณาอนุญาตไมโครโฟน");
            requestPermissions(
                new String[]{Manifest.permission.RECORD_AUDIO},
                MIC_REQUEST
            );
            return;
        }

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            captions.setText("ไม่พบบริการรู้จำเสียงในเครื่อง");
            return;
        }

        if (recognizer == null) {
            recognizer = SpeechRecognizer.createSpeechRecognizer(this);

            recognizer.setRecognitionListener(new RecognitionListener() {

                @Override
                public void onReadyForSpeech(Bundle params) {
                    captions.setText("🎤 กำลังฟังเสียง...");
                }

                @Override
                public void onBeginningOfSpeech() {
                    captions.setText("กำลังรับเสียงพูด...");
                }

                @Override
                public void onRmsChanged(float rmsdB) {}

                @Override
                public void onBufferReceived(byte[] buffer) {}

                @Override
                public void onEndOfSpeech() {}

                @Override
                public void onError(int error) {
                    listening = false;
                    captions.setText(
                        "ระบบรับเสียงผิดพลาด รหัส: " + error
                    );
                }

                @Override
                public void onResults(Bundle results) {
                    ArrayList<String> texts =
                        results.getStringArrayList(
                            SpeechRecognizer.RESULTS_RECOGNITION
                        );

                    if (texts != null && !texts.isEmpty()) {
                        captions.setText(texts.get(0));
                    } else {
                        captions.setText("ไม่พบข้อความจากเสียงพูด");
                    }

                    listening = false;
                }

                @Override
                public void onPartialResults(Bundle partialResults) {
                    ArrayList<String> texts =
                        partialResults.getStringArrayList(
                            SpeechRecognizer.RESULTS_RECOGNITION
                        );

                    if (texts != null && !texts.isEmpty()) {
                        captions.setText(texts.get(0));
                    }
                }

                @Override
                public void onEvent(int eventType, Bundle params) {}
            });
        }

        Intent intent = new Intent(
            RecognizerIntent.ACTION_RECOGNIZE_SPEECH
        );

        intent.putExtra(
            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
        );

        intent.putExtra(
            RecognizerIntent.EXTRA_LANGUAGE,
            "th-TH"
        );

        intent.putExtra(
            RecognizerIntent.EXTRA_PARTIAL_RESULTS,
            true
        );

        listening = true;
        captions.setText("กำลังเปิดไมโครโฟน...");

        try {
            recognizer.startListening(intent);
        } catch (Exception e) {
            listening = false;
            captions.setText(
                "เปิดไมโครโฟนไม่สำเร็จ: " + e.getMessage()
            );
        }
    }

    private void stopListening() {
        listening = false;

        if (recognizer != null) {
            recognizer.cancel();
        }

        captions.setText("หยุดรับเสียงแล้ว");
    }

    @Override
    protected void onDestroy() {
        if (recognizer != null) {
            recognizer.destroy();
        }
        super.onDestroy();
    }
}
