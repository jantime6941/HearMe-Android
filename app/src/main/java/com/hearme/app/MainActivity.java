package com.hearme.app;

import android.app.Activity;
import android.os.Bundle;
import android.Manifest;
import android.content.pm.PackageManager;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.content.Intent;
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

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER);
        layout.setPadding(30, 30, 30, 30);
        layout.setBackgroundColor(Color.rgb(15, 23, 42));

        TextView title = new TextView(this);
        title.setText("HearMe");
        title.setTextSize(42);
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
        captions.setText("พร้อมเริ่มใช้งาน");
        captions.setTextSize(25);
        captions.setTextColor(Color.WHITE);
        captions.setGravity(Gravity.CENTER);
        captions.setPadding(0, 80, 0, 80);
        layout.addView(captions);

        Button start = new Button(this);
        start.setText("เริ่มรับเสียง");
        layout.addView(start);

        Button stop = new Button(this);
        stop.setText("หยุดรับเสียง");
        layout.addView(stop);

        start.setOnClickListener(v -> {
    captions.setText("กดปุ่มเริ่มรับเสียงแล้ว");
    startListening();
});
        stop.setOnClickListener(v -> stopListening());

        setContentView(layout);

        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                new String[]{Manifest.permission.RECORD_AUDIO}, 100
            );
        }
    }

    private void startListening() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                new String[]{Manifest.permission.RECORD_AUDIO}, 100
            );
            captions.setText("กรุณาอนุญาตไมโครโฟน");
            return;
        }

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            captions.setText("อุปกรณ์ไม่รองรับการรู้จำเสียง");
            return;
        }

        if (recognizer == null) {
            recognizer = SpeechRecognizer.createSpeechRecognizer(this);

            recognizer.setRecognitionListener(new RecognitionListener() {
                public void onReadyForSpeech(Bundle params) {
                    captions.setText("กำลังฟังเสียง...");
                }

                public void onBeginningOfSpeech() {}

                public void onRmsChanged(float rmsdB) {}

                public void onBufferReceived(byte[] buffer) {}

                public void onEndOfSpeech() {}

                public void onError(int error) {
                    listening = false;
                    captions.setText("เกิดข้อผิดพลาด รหัส: " + error);
                }

                public void onResults(Bundle results) {
                    ArrayList<String> texts =
                        results.getStringArrayList(
                            SpeechRecognizer.RESULTS_RECOGNITION
                        );

                    if (texts != null && !texts.isEmpty()) {
                        captions.setText(texts.get(0));
                    }

                    listening = false;
                }

                public void onPartialResults(Bundle partialResults) {
                    ArrayList<String> texts =
                        partialResults.getStringArrayList(
                            SpeechRecognizer.RESULTS_RECOGNITION
                        );

                    if (texts != null && !texts.isEmpty()) {
                        captions.setText(texts.get(0));
                    }
                }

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
            RecognizerIntent.EXTRA_LANGUAGE, "th-TH"
        );

        intent.putExtra(
            RecognizerIntent.EXTRA_PARTIAL_RESULTS, true
        );

        listening = true;
        recognizer.startListening(intent);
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
