package com.hearme.app;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Spinner;
import android.widget.ArrayAdapter;
import java.util.ArrayList;
import com.google.mlkit.nl.translate.Translator;
import com.google.mlkit.nl.translate.Translation;
import com.google.mlkit.nl.translate.TranslatorOptions;
import com.google.mlkit.nl.translate.TranslateLanguage;
public class MainActivity extends Activity {

    private static final int MIC_REQUEST = 100;

    private SpeechRecognizer recognizer;
    private TextView captions;
    private TextView status;
private Spinner languageSpinner;
private String selectedLanguage = "th-TH";
    private Spinner translationSpinner;
private String targetLanguage = "en";
    private Translator translator;
    private boolean translationReady = false;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final StringBuilder transcript = new StringBuilder();

    private boolean keepListening = false;
    private boolean sessionActive = false;
    private String partialText = "";

    private String partialTranslation = "";
private int translationRequestId = 0;

    private final Runnable restartTask = new Runnable() {
        @Override
        public void run() {
            if (keepListening) {
                beginRecognition();
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
if (savedInstanceState != null) {
    transcript.append(
        savedInstanceState.getString("saved_transcript", "")
    );
    selectedLanguage = savedInstanceState.getString("saved_language", "th-TH");
targetLanguage = savedInstanceState.getString("saved_target_language", "en");
}
        boolean resumeListening = savedInstanceState != null
        && savedInstanceState.getBoolean("was_listening", false);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(30, 50, 30, 30);
        layout.setBackgroundColor(Color.rgb(12, 20, 40));

        TextView title = new TextView(this);
        title.setText("HearMe");
        title.setTextSize(34);
        title.setTextColor(Color.WHITE);
        title.setGravity(Gravity.CENTER);
        layout.addView(title);
languageSpinner = new Spinner(this);

String[] languages = {
    "🇹🇭 ภาษาไทย",
    "🇬🇧 English"
};

ArrayAdapter<String> languageAdapter =
    new ArrayAdapter<String>(
        this,
        android.R.layout.simple_spinner_item,
        languages
    );

languageAdapter.setDropDownViewResource(
    android.R.layout.simple_spinner_dropdown_item
);

languageSpinner.setAdapter(languageAdapter);
languageSpinner.setSelection(selectedLanguage.equals("th-TH") ? 0 : 1);
languageSpinner.setOnItemSelectedListener(
    new android.widget.AdapterView.OnItemSelectedListener() {
        @Override
        public void onItemSelected(
            android.widget.AdapterView<?> parent,
            android.view.View view,
            int position,
            long id
        ) {
            selectedLanguage = position == 0 ? "th-TH" : "en-US";
        }

        @Override
        public void onNothingSelected(
            android.widget.AdapterView<?> parent
        ) {
        }
    }
);

layout.addView(languageSpinner);
        translationSpinner = new Spinner(this);

String[] translationLanguages = {
    "🇬🇧 แปลเป็นภาษาอังกฤษ",
    "🇹🇭 แปลเป็นภาษาไทย"
};

ArrayAdapter<String> translationAdapter =
    new ArrayAdapter<String>(
        this,
        android.R.layout.simple_spinner_item,
        translationLanguages
    );

translationAdapter.setDropDownViewResource(
    android.R.layout.simple_spinner_dropdown_item
);

translationSpinner.setAdapter(translationAdapter);
translationSpinner.setSelection(targetLanguage.equals("en") ? 0 : 1);
translationSpinner.setOnItemSelectedListener(
    new android.widget.AdapterView.OnItemSelectedListener() {
        @Override
        public void onItemSelected(
            android.widget.AdapterView<?> parent,
            android.view.View view,
            int position,
            long id
        ) {
            targetLanguage = position == 0 ? "en" : "th";
        }

        @Override
        public void onNothingSelected(
            android.widget.AdapterView<?> parent
        ) {
        }
    }
);

layout.addView(translationSpinner);
        status = new TextView(this);
        status.setText("พร้อมรับเสียง 🎤");
        status.setTextSize(17);
        status.setTextColor(Color.LTGRAY);
        status.setGravity(Gravity.CENTER);
        status.setPadding(0, 20, 0, 20);
        layout.addView(status);

        ScrollView scrollView = new ScrollView(this);

        captions = new TextView(this);
        captions.setText("ข้อความจากเสียงพูดจะแสดงที่นี่");
        if (transcript.length() > 0) {
    captions.setText(transcript.toString());
        }
        captions.setTextSize(22);
        captions.setTextColor(Color.WHITE);
        captions.setPadding(15, 20, 15, 20);

        scrollView.addView(captions);

        layout.addView(
            scrollView,
            new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1
            )
        );

        Button start = new Button(this);
        start.setText("🎤 เริ่มรับเสียง");
        layout.addView(start);

        Button stop = new Button(this);
        stop.setText("หยุดรับเสียง");
        layout.addView(stop);

        start.setOnClickListener(v -> startListening());
        stop.setOnClickListener(v -> stopListening());
Button floatingButton = new Button(this);
floatingButton.setText("💬 เปิดซับหน้าจอลอย");
layout.addView(floatingButton);
        floatingButton.setOnClickListener(v -> {
    if (!android.provider.Settings.canDrawOverlays(this)) {
        Intent intent = new Intent(
            android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            android.net.Uri.parse("package:" + getPackageName())
        );
        startActivity(intent);
    } else {
        showFloatingWindow();
    }
});
        setContentView(layout);
        if (resumeListening) {
    handler.postDelayed(() -> {
        keepListening = true;
        setupTranslator();
        if (recognizer == null) {
            setupRecognizer();
        }
        beginRecognition();
    }, 500);
        }

        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                new String[]{Manifest.permission.RECORD_AUDIO},
                MIC_REQUEST
            );
        }
    }
    private LinearLayout floatingWindow;
private TextView floatingCaption;

private void showFloatingWindow() {
    if (floatingWindow != null) {
        return;
    }

    android.view.WindowManager wm =
        getSystemService(android.view.WindowManager.class);

    LinearLayout box = new LinearLayout(this);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setBackgroundColor(Color.rgb(20, 30, 50));
    box.setPadding(20, 15, 20, 15);

    TextView text = new TextView(this);
    text.setText("HearMe - ซับหน้าจอลอย");
    text.setTextColor(Color.WHITE);
    text.setTextSize(20);
    box.addView(text);

    Button close = new Button(this);
    close.setText("ปิดหน้าต่าง");
    box.addView(close);
    close.setOnClickListener(v -> hideFloatingWindow());

    android.view.WindowManager.LayoutParams params =
        new android.view.WindowManager.LayoutParams(
            (int) (280 * getResources().getDisplayMetrics().density),
            android.view.WindowManager.LayoutParams.WRAP_CONTENT,
            android.view.WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            android.graphics.PixelFormat.TRANSLUCENT
        );

    params.gravity = Gravity.TOP | Gravity.LEFT;
params.x = 20;
params.y = 100;

text.setOnTouchListener(new android.view.View.OnTouchListener() {

    private int initialX;
    private int initialY;
    private float touchX;
    private float touchY;

    @Override
    public boolean onTouch(android.view.View v,
                           android.view.MotionEvent event) {

        switch (event.getAction()) {

            case android.view.MotionEvent.ACTION_DOWN:
                initialX = params.x;
                initialY = params.y;
                touchX = event.getRawX();
                touchY = event.getRawY();
                return true;

            case android.view.MotionEvent.ACTION_MOVE:
                params.x = initialX + (int)
                    (event.getRawX() - touchX);

                params.y = initialY + (int)
                    (event.getRawY() - touchY);

                wm.updateViewLayout(box, params);
                return true;

            case android.view.MotionEvent.ACTION_UP:
                v.performClick();
                return true;
        }

        return false;
    }
});
    try {
        wm.addView(box, params);
        floatingWindow = box;
        floatingCaption = text;
    } catch (SecurityException |
             android.view.WindowManager.BadTokenException e) {
        status.setText("ไม่สามารถเปิดหน้าต่างลอยได้");
    }
}

private void hideFloatingWindow() {
    if (floatingWindow != null) {
        android.view.WindowManager wm =
            getSystemService(android.view.WindowManager.class);

        try {
            wm.removeViewImmediate(floatingWindow);
        } catch (IllegalArgumentException ignored) {
        }

        floatingWindow = null;
        floatingCaption = null;
    }
}
    private void startListening() {

        if (keepListening) {
            status.setText("กำลังรับเสียงอยู่แล้ว");
            return;
        }

        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            status.setText("กรุณาอนุญาตไมโครโฟน");
            requestPermissions(
                new String[]{Manifest.permission.RECORD_AUDIO},
                MIC_REQUEST
            );
            return;
        }

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            status.setText("ไม่พบบริการรู้จำเสียง");
            return;
        }
transcript.setLength(0);
captions.setText("กำลังรอเสียงพูด...");
        keepListening = true;
        partialText = "";
        partialTranslation = "";
translationRequestId++;
        handler.removeCallbacks(restartTask);
setupTranslator();
        if (recognizer == null) {
            setupRecognizer();
        }

        beginRecognition();
    }
private void setupTranslator() {
   translationReady = false;
    if (translator != null) {
        translator.close();
        translator = null;
    }

    String sourceLanguage = selectedLanguage.equals("th-TH")
            ? TranslateLanguage.THAI
            : TranslateLanguage.ENGLISH;

    TranslatorOptions options = new TranslatorOptions.Builder()
            .setSourceLanguage(sourceLanguage)
            .setTargetLanguage(targetLanguage)
            .build();

    translator = Translation.getClient(options);

   status.setText("กำลังเตรียมระบบแปลภาษา...");

translator.downloadModelIfNeeded()
    .addOnSuccessListener(unused -> {
        translationReady = true;
        status.setText("✅ ระบบแปลภาษาพร้อมใช้งาน");
    })
    .addOnFailureListener(e -> {
        status.setText("❌ ดาวน์โหลดภาษาไม่สำเร็จ");
    });
    }
    private void setupRecognizer() {

        recognizer = SpeechRecognizer.createSpeechRecognizer(this);

        recognizer.setRecognitionListener(new RecognitionListener() {

            @Override
            public void onReadyForSpeech(Bundle params) {
                status.setText("🎤 กำลังฟังเสียง...");
            }

            @Override
            public void onBeginningOfSpeech() {
                status.setText("กำลังรับเสียงพูด...");
            }

            @Override
            public void onRmsChanged(float rmsdB) {}

            @Override
            public void onBufferReceived(byte[] buffer) {}

            @Override
            public void onEndOfSpeech() {
                status.setText("กำลังประมวลผล...");
            }

            @Override
            public void onError(int error) {
                sessionActive = false;
                // partialText = "";
                updateCaptions();

                if (!keepListening) {
                    return;
                }

                if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                    keepListening = false;
                    status.setText("ไม่มีสิทธิ์ใช้ไมโครโฟน");
                    return;
                }

                if (error == SpeechRecognizer.ERROR_CLIENT ||
                    error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) {
                    resetRecognizer();
                }

                status.setText(
                    "กำลังเริ่มฟังใหม่ (รหัส " + error + ")"
                );

                scheduleRestart();
            }

            @Override
            public void onResults(Bundle results) {
                sessionActive = false;

                ArrayList<String> texts =
                    results.getStringArrayList(
                        SpeechRecognizer.RESULTS_RECOGNITION
                    );

                if (texts != null && !texts.isEmpty()) {
                    appendTranscript(texts.get(0));
                }

                partialText = "";
                partialTranslation = "";
                translationRequestId++;
                updateCaptions();

                if (keepListening) {
                    status.setText("กำลังฟังต่อ...");
                    scheduleRestart();
                }
            }

            @Override
            public void onPartialResults(Bundle partialResults) {

                ArrayList<String> texts =
                    partialResults.getStringArrayList(
                        SpeechRecognizer.RESULTS_RECOGNITION
                    );

                if (texts != null && !texts.isEmpty()) {
                    partialText = texts.get(0);
status.setText("🎤 ได้รับซับระหว่างพูด: " + partialText.length() + " ตัวอักษร");
updateCaptions();

                    if (translator != null && translationReady) {
    final int requestId = ++translationRequestId;

    translator.translate(partialText)
        .addOnSuccessListener(result -> {
            if (requestId == translationRequestId) {
                partialTranslation = result;
                updateCaptions();
            }
        });
                    }
                    
                }
            }

            @Override
            public void onEvent(int eventType, Bundle params) {}
        });
    }

    private void beginRecognition() {

        if (!keepListening || sessionActive) {
            return;
        }

        if (recognizer == null) {
            setupRecognizer();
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
            selectedLanguage
        );

        intent.putExtra(
            RecognizerIntent.EXTRA_PARTIAL_RESULTS,
            true
        );
intent.putExtra(
    RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS,
    500L
);

intent.putExtra(
    RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,
    300L
);
        try {
            sessionActive = true;
            status.setText("กำลังเปิดไมโครโฟน...");
            recognizer.startListening(intent);

        } catch (Exception e) {
            sessionActive = false;

            if (keepListening) {
                status.setText("กำลังลองเปิดไมโครโฟนใหม่...");
                resetRecognizer();
                scheduleRestart();
            }
        }
    }

    private void appendTranscript(String text) {

        if (text == null || text.trim().isEmpty()) {
            return;
        }

        if (transcript.length() > 0) {
            transcript.append("\n\n");
        }

        transcript.append(text.trim());
   if (translator != null && translationReady) {
    translator.translate(text.trim())
        .addOnSuccessListener(translatedText -> {
            transcript.append("\n🌐 " + translatedText);
            updateCaptions();
        })
        .addOnFailureListener(e -> {
            status.setText("❌ แปลภาษาไม่สำเร็จ");
        });
   }
    }

    private void updateCaptions() {

        String savedText = transcript.toString();

        if (!partialText.isEmpty()) {
            if (!savedText.isEmpty()) {
                savedText += "\n\n";
            }
            savedText += partialText;
            if (!partialTranslation.isEmpty()) {
    savedText += "\n🌐 " + partialTranslation;
            }
        }

        if (savedText.isEmpty()) {
            savedText = "กำลังรอเสียงพูด...";
        }

        captions.setText(savedText);
    }

    private void scheduleRestart() {
        handler.removeCallbacks(restartTask);

        if (keepListening) {
            handler.postDelayed(restartTask, 300);
        }
    }

    private void resetRecognizer() {

        if (recognizer != null) {
            recognizer.destroy();
            recognizer = null;
        }

        sessionActive = false;
    }

    private void stopListening() {
    keepListening = false;
    sessionActive = false;
    partialText = "";
partialTranslation = "";
translationRequestId++;
    handler.removeCallbacks(restartTask);

    if (recognizer != null) {
        recognizer.cancel();
    }

updateCaptions();
status.setText("⏹ หยุดรับเสียงแล้ว");
}
@Override
protected void onSaveInstanceState(Bundle outState) {
    outState.putString("saved_transcript", transcript.toString());
    outState.putString("saved_language", selectedLanguage);
    outState.putString("saved_target_language", targetLanguage);
    outState.putBoolean("was_listening", keepListening);
    super.onSaveInstanceState(outState);
}
@Override
protected void onDestroy() {
hideFloatingWindow();
        keepListening = false;
        handler.removeCallbacks(restartTask);

        if (recognizer != null) {
            recognizer.destroy();
            recognizer = null;
        }
if (translator != null) {
    translator.close();
    translator = null;
    }
        super.onDestroy();
    }
}
