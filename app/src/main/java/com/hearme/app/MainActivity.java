package com.hearme.app;

import android.Manifest;
import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Bundle;
import android.os.IBinder;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

public class MainActivity extends Activity {
    private static final int MIC_REQUEST = 100;
    private static final int NOTIFICATION_REQUEST = 101;
    private static final int INTERNAL_AUDIO_REQUEST = 102;
    private static final int INTERNAL_MIC_REQUEST = 103;
    private static final int INTERNAL_NOTIFICATION_REQUEST = 104;
    private FloatingService service;
    private boolean bound, starting;
    private TextView captions, status;
    private Spinner languageSpinner, translationSpinner, displaySpinner, audioSourceSpinner;
    private boolean internalRequestPending, internalWasActive;
    private long internalStartDeadline;
    private final android.os.Handler uiHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable internalUiTask = new Runnable() {
        @Override public void run() {
            refreshButtons();
            uiHandler.postDelayed(this, 500);
        }
    };

    private boolean internalMode() {
        return audioSourceSpinner != null && audioSourceSpinner.getSelectedItemPosition() == 1;
    }
    // Code for ML Kit, requested speech locale, Thai display name.
    private static final String[][] LANGUAGES = {
        {"th", "th-TH", "ไทย"},
        {"en", "en-US", "อังกฤษ"},
        {"zh", "zh-CN", "จีน (กลาง)"},
        {"ja", "ja-JP", "ญี่ปุ่น"},
        {"ko", "ko-KR", "เกาหลี"},
        {"vi", "vi-VN", "เวียดนาม"},
        {"id", "id-ID", "อินโดนีเซีย"},
        {"ms", "ms-MY", "มลายู"},
        {"tl", "fil-PH", "ฟิลิปปินส์ (ตากาล็อก)"},
        {"hi", "hi-IN", "ฮินดี"},
        {"ar", "ar-SA", "อาหรับ"},
        {"es", "es-ES", "สเปน"},
        {"fr", "fr-FR", "ฝรั่งเศส"},
        {"de", "de-DE", "เยอรมัน"},
        {"ru", "ru-RU", "รัสเซีย"},
        {"pt", "pt-BR", "โปรตุเกส"},
        {"it", "it-IT", "อิตาลี"},
        {"tr", "tr-TR", "ตุรกี"},
        {"af", "af-ZA", "แอฟริคานส์"},
        {"be", "be-BY", "เบลารุส"},
        {"bg", "bg-BG", "บัลแกเรีย"},
        {"bn", "bn-BD", "เบงกาลี"},
        {"ca", "ca-ES", "คาตาลัน"},
        {"cs", "cs-CZ", "เช็ก"},
        {"cy", "cy-GB", "เวลส์"},
        {"da", "da-DK", "เดนมาร์ก"},
        {"el", "el-GR", "กรีก"},
        {"eo", "eo", "เอสเปรันโต"},
        {"et", "et-EE", "เอสโตเนีย"},
        {"fa", "fa-IR", "เปอร์เซีย"},
        {"fi", "fi-FI", "ฟินแลนด์"},
        {"ga", "ga-IE", "ไอริช"},
        {"gl", "gl-ES", "กาลิเซีย"},
        {"gu", "gu-IN", "คุชราต"},
        {"he", "he-IL", "ฮีบรู"},
        {"hr", "hr-HR", "โครเอเชีย"},
        {"ht", "ht-HT", "เฮติครีโอล"},
        {"hu", "hu-HU", "ฮังการี"},
        {"is", "is-IS", "ไอซ์แลนด์"},
        {"ka", "ka-GE", "จอร์เจีย"},
        {"kn", "kn-IN", "กันนาดา"},
        {"lt", "lt-LT", "ลิทัวเนีย"},
        {"lv", "lv-LV", "ลัตเวีย"},
        {"mk", "mk-MK", "มาซิโดเนีย"},
        {"mr", "mr-IN", "มราฐี"},
        {"mt", "mt-MT", "มอลตา"},
        {"nl", "nl-NL", "ดัตช์"},
        {"no", "nb-NO", "นอร์เวย์"},
        {"pl", "pl-PL", "โปแลนด์"},
        {"ro", "ro-RO", "โรมาเนีย"},
        {"sk", "sk-SK", "สโลวัก"},
        {"sl", "sl-SI", "สโลวีเนีย"},
        {"sq", "sq-AL", "แอลเบเนีย"},
        {"sv", "sv-SE", "สวีเดน"},
        {"sw", "sw-KE", "สวาฮีลี"},
        {"ta", "ta-IN", "ทมิฬ"},
        {"te", "te-IN", "เตลูกู"},
        {"uk", "uk-UA", "ยูเครน"},
        {"ur", "ur-PK", "อูรดู"}
    };

    private String[] languageLabels(String prefix) {
        String[] labels = new String[LANGUAGES.length];
        for (int i = 0; i < labels.length; i++) {
            labels[i] = prefix + LANGUAGES[i][2];
        }
        return labels;
    }

    private int languageIndex(String code, int column) {
        for (int i = 0; i < LANGUAGES.length; i++) {
            if (LANGUAGES[i][column].equals(code)) return i;
        }
        return 0;
    }

    private int safeIndex(int index) {
        return index >= 0 && index < LANGUAGES.length ? index : 0;
    }
    private Button start, stop, floatingButton;
    private String savedText = "";

    private final FloatingService.Listener listener = (text, message, listening) -> {
        starting = false;
        savedText = text;
        String visible = text.isEmpty() ? (listening ? "กำลังรอเสียงพูด..."
            : "ข้อความจากเสียงพูดจะแสดงที่นี่") : text;
        if (!internalMode() || listening) {
            if (!visible.contentEquals(captions.getText())) captions.setText(visible);
            status.setText(message);
        }
        if (listening && service != null) {
            if (internalMode()) audioSourceSpinner.setSelection(0);
            int sourceIndex = languageIndex(service.getSource(), 1);
            int targetIndex = languageIndex(service.getTarget(), 0);
            int displayIndex = service.showsBothLanguages() ? 1 : 0;
            if (displaySpinner.getSelectedItemPosition() != displayIndex) displaySpinner.setSelection(displayIndex);
            if (languageSpinner.getSelectedItemPosition() != sourceIndex) languageSpinner.setSelection(sourceIndex);
            if (translationSpinner.getSelectedItemPosition() != targetIndex) translationSpinner.setSelection(targetIndex);
        }
        refreshButtons();
    };

    private final ServiceConnection connection = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName name, IBinder binder) {
            service = ((FloatingService.LocalBinder) binder).getService();
            service.restoreIdleSnapshot(savedText);
            service.setListener(listener);
            refreshButtons();
        }
        @Override public void onServiceDisconnected(ComponentName name) {
            service = null;
            starting = false;
            status.setText("ขาดการเชื่อมต่อระบบรับเสียง");
            refreshButtons();
        }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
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

        audioSourceSpinner = makeSpinner(new String[]{"แหล่งเสียง: ไมโครโฟน", "แหล่งเสียง: ภายในเครื่อง (AI ทดลอง)"});
        layout.addView(audioSourceSpinner);
        languageSpinner = makeSpinner(languageLabels("ภาษาเสียง: "));
        translationSpinner = makeSpinner(languageLabels("ภาษาซับ: "));
        displaySpinner = makeSpinner(new String[]{"แสดงเฉพาะภาษาซับ", "แสดงต้นฉบับ + คำแปล"});
        layout.addView(languageSpinner);
        layout.addView(translationSpinner);
        layout.addView(displaySpinner);
        android.content.SharedPreferences choices = getSharedPreferences("world_languages", MODE_PRIVATE);
        languageSpinner.setSelection(safeIndex(choices.getInt("source", 0)));
        translationSpinner.setSelection(safeIndex(choices.getInt("target", 0)));
        displaySpinner.setSelection(choices.getBoolean("both", false) ? 1 : 0);
        audioSourceSpinner.setSelection(InternalAudioService.isCaptureActive() ? 1 : 0);
        if (state != null) {
            if (!InternalAudioService.isCaptureActive()) audioSourceSpinner.setSelection(state.getInt("audio_source", 0) == 1 ? 1 : 0);
            internalRequestPending = state.getBoolean("internal_pending", false);
            internalStartDeadline = state.getLong("internal_deadline", 0);
            languageSpinner.setSelection(safeIndex(state.getInt("world_source_index", languageSpinner.getSelectedItemPosition())));
            translationSpinner.setSelection(safeIndex(state.getInt("world_target_index", translationSpinner.getSelectedItemPosition())));
            displaySpinner.setSelection(state.getBoolean("world_both", displaySpinner.getSelectedItemPosition() == 1) ? 1 : 0);
            savedText = state.getString("saved_transcript", "");
        }

        status = new TextView(this);
        status.setText("กำลังเชื่อมต่อระบบรับเสียง...");
        status.setTextSize(17);
        status.setTextColor(Color.LTGRAY);
        status.setGravity(Gravity.CENTER);
        status.setPadding(0, 20, 0, 20);
        layout.addView(status);

        ScrollView scrollView = new ScrollView(this);
        captions = new TextView(this);
        captions.setText(savedText.isEmpty() ? "ข้อความจากเสียงพูดจะแสดงที่นี่" : savedText);
        captions.setTextSize(22);
        captions.setTextColor(Color.WHITE);
        captions.setPadding(15, 20, 15, 20);
        scrollView.addView(captions);
        layout.addView(scrollView, new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        // Step 60.1: visual styling only; keep all existing click listeners.
        LinearLayout buttonRow = new LinearLayout(this);
        buttonRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rowParams.topMargin = dp(12);
        layout.addView(buttonRow, rowParams);

        start = new Button(this);
        start.setText("เริ่ม");
        styleActionButton(start, 0xFF785067, Color.WHITE, 0xFF785067);
        LinearLayout.LayoutParams startParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        startParams.setMarginEnd(dp(6));
        buttonRow.addView(start, startParams);

        stop = new Button(this);
        stop.setText("หยุด");
        styleActionButton(stop, 0xFFF5E7EC, 0xFF633F52, 0xFFD5B6C4);
        LinearLayout.LayoutParams stopParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        stopParams.setMarginStart(dp(6));
        buttonRow.addView(stop, stopParams);

        floatingButton = new Button(this);
        floatingButton.setText("เปิดซับหน้าจอลอย");
        styleActionButton(floatingButton, 0xFFF8F3EA, 0xFF5F4C3C, 0xFFE2D2BA);
        LinearLayout.LayoutParams floatingParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        floatingParams.topMargin = dp(10);
        layout.addView(floatingButton, floatingParams);
        start.setOnClickListener(v -> {
            if (internalMode()) {
                if (InternalAudioService.isCaptureActive()) {
                    if (InternalAudioService.isCapturePaused()
                            && !InternalAudioService.resumeCapture()) {
                        status.setText("เซสชันสิ้นสุดแล้ว กรุณากดเริ่มใหม่");
                    }
                    refreshButtons();
                } else requestInternalAudio();
            } else startListening();
        });
        stop.setOnClickListener(v -> {
            if (internalMode()) {
                if (InternalAudioService.isCaptureActive()) {
                    if (!InternalAudioService.pauseCapture()) {
                        status.setText("เซสชันสิ้นสุดแล้ว กรุณากดเริ่มใหม่");
                    }
                    refreshButtons();
                }
            } else if (service != null) service.stopListening();
        });
        audioSourceSpinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> parent, android.view.View view, int position, long id) {
                if (internalMode()) {
                    status.setText("พร้อมรับเสียงภายในเครื่อง");
                    String text = InternalAudioService.getCaptionText();
                    captions.setText(text.isEmpty() ? "กดเริ่มเพื่อถอดเสียงภายในเครื่อง" : text);
                    if (service != null && !service.isListening()) service.hideFloatingWindow();
                } else if (service != null) {
                    service.setListener(listener);
                }
                refreshButtons();
            }
            @Override public void onNothingSelected(android.widget.AdapterView<?> parent) {}
        });
        floatingButton.setOnClickListener(v -> showFloatingWindow());

        setContentView(layout);
        refreshButtons();
        bound = bindService(new Intent(this, FloatingService.class), connection, Context.BIND_AUTO_CREATE);
        if (!bound) status.setText("เชื่อมต่อระบบรับเสียงไม่ได้");
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private android.graphics.drawable.GradientDrawable buttonShape(int fill, int stroke) {
        android.graphics.drawable.GradientDrawable shape = new android.graphics.drawable.GradientDrawable();
        shape.setColor(fill);
        shape.setCornerRadius(dp(16));
        shape.setStroke(dp(1), stroke);
        return shape;
    }

    private void styleActionButton(Button button, int fill, int textColor, int stroke) {
        int[][] states = new int[][] {
                new int[] {-android.R.attr.state_enabled}, new int[] {}
        };
        android.graphics.drawable.StateListDrawable backgrounds =
                new android.graphics.drawable.StateListDrawable();
        backgrounds.addState(states[0], buttonShape(0xFFE8E3E6, 0xFFD8D0D5));
        backgrounds.addState(states[1], buttonShape(fill, stroke));
        android.graphics.drawable.RippleDrawable ripple = new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x26000000), backgrounds,
                buttonShape(Color.WHITE, Color.WHITE));
        button.setBackgroundTintList(null);
        button.setBackground(ripple);
        button.setStateListAnimator(null);
        button.setElevation(0f);
        button.setTextColor(new android.content.res.ColorStateList(states,
                new int[] {0xFF68626A, textColor}));
        button.setTextSize(16);
        button.setAllCaps(false);
        button.setGravity(Gravity.CENTER);
        button.setMinHeight(dp(52));
        button.setMinimumHeight(dp(52));
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setPadding(dp(12), dp(12), dp(12), dp(12));
    }

    private Spinner makeSpinner(String[] items) {
        Spinner spinner = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, items) {
            @Override public android.view.View getView(int position, android.view.View convertView, android.view.ViewGroup parent) {
                android.view.View view = super.getView(position, convertView, parent);
                if (view instanceof TextView) ((TextView) view).setTextColor(Color.WHITE);
                return view;
            }
        };
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        return spinner;
    }

    private void refreshButtons() {
        boolean connected = service != null;
        boolean listening = connected && service.isListening();
        boolean internalActive = InternalAudioService.isCaptureActive();
        boolean internal = internalMode();
        if (internalActive && !internal) {
            audioSourceSpinner.setSelection(1);
            internal = true;
        }
        long now = android.os.SystemClock.elapsedRealtime();
        if (internalActive) {
            internalStartDeadline = 0;
            internalWasActive = true;
            status.setText(InternalAudioService.getCaptureStatus());
            String text = InternalAudioService.getCaptionText();
            String visible = text.isEmpty() ? "กำลังรอซับจากเสียงภายในเครื่อง..." : text;
            if (!visible.contentEquals(captions.getText())) {
                captions.setText(visible);
                if (captions.getParent() instanceof ScrollView) {
                    ScrollView scroll = (ScrollView) captions.getParent();
                    scroll.post(() -> scroll.fullScroll(android.view.View.FOCUS_DOWN));
                }
            }
        } else if (internal && (internalWasActive || (internalStartDeadline != 0 && now >= internalStartDeadline))) {
            internalWasActive = false;
            internalStartDeadline = 0;
            status.setText(InternalAudioService.getCaptureStatus());
            String text = InternalAudioService.getCaptionText();
            if (!text.isEmpty()) captions.setText(text);
        }
        boolean internalBusy = internalActive || internalRequestPending || internalStartDeadline > now;
        boolean idle = connected && !listening && !starting && !internalBusy;
        boolean paused = internalActive && InternalAudioService.isCapturePaused();
        start.setText("เริ่ม");
        stop.setText("หยุด");
        start.setEnabled(idle || (internal && paused));
        stop.setEnabled(internal ? (internalActive && !paused) : connected && listening);
        audioSourceSpinner.setEnabled(idle);
        floatingButton.setEnabled(internal ? internalActive && !paused : connected && !internalBusy);
        languageSpinner.setEnabled(idle);
        translationSpinner.setEnabled(idle);
        displaySpinner.setEnabled(idle);
    }

    @Override protected void onStart() {
        super.onStart();
        uiHandler.removeCallbacks(internalUiTask);
        uiHandler.post(internalUiTask);
    }

    @Override protected void onStop() {
        uiHandler.removeCallbacks(internalUiTask);
        super.onStop();
    }

    private void startListening() {
        if (service == null || service.isListening() || starting || InternalAudioService.isCaptureActive()) return;
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, MIC_REQUEST);
            return;
        }
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                && !getPreferences(MODE_PRIVATE).getBoolean("asked_notifications", false)) {
            getPreferences(MODE_PRIVATE).edit().putBoolean("asked_notifications", true).apply();
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, NOTIFICATION_REQUEST);
            return;
        }
        stopService(new Intent(this, InternalAudioService.class));
        int sourceIndex = safeIndex(languageSpinner.getSelectedItemPosition());
        int targetIndex = safeIndex(translationSpinner.getSelectedItemPosition());
        String source = LANGUAGES[sourceIndex][1];
        String target = LANGUAGES[targetIndex][0];
        boolean both = displaySpinner.getSelectedItemPosition() == 1;
        getSharedPreferences("world_languages", MODE_PRIVATE).edit()
            .putInt("source", sourceIndex).putInt("target", targetIndex)
            .putBoolean("both", both).apply();
        Intent intent = new Intent(this, FloatingService.class)
            .setAction(FloatingService.ACTION_START)
            .putExtra(FloatingService.EXTRA_SOURCE, source)
            .putExtra(FloatingService.EXTRA_TARGET, target)
            .putExtra(FloatingService.EXTRA_SHOW_BOTH, both);
        starting = true;
        refreshButtons();
        status.setText("กำลังเริ่มรับเสียง...");
        try {
            startForegroundService(intent);
        } catch (RuntimeException e) {
            starting = false;
            status.setText("เปิดบริการรับเสียงไม่ได้: " + e.getClass().getSimpleName());
            refreshButtons();
        }
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == MIC_REQUEST) {
            boolean granted = grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            status.setText(granted ? "อนุญาตแล้ว กรุณากดเริ่มรับเสียงอีกครั้ง" : "กรุณาอนุญาตไมโครโฟนก่อนรับเสียง");
        } else if (requestCode == INTERNAL_MIC_REQUEST || requestCode == INTERNAL_NOTIFICATION_REQUEST) {
            status.setText("กรุณากดเริ่มอีกครั้งเพื่อทดสอบเสียงภายในเครื่อง");
        } else if (requestCode == NOTIFICATION_REQUEST) {
            status.setText("กรุณากดเริ่มรับเสียงอีกครั้ง");
        }
    }

    private void requestInternalAudio() {
        if (service == null || starting || service.isListening() || internalRequestPending || InternalAudioService.isCaptureActive()) {
            status.setText("กรุณาหยุดระบบเดิมก่อนเริ่มทดสอบ");
            return;
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, INTERNAL_MIC_REQUEST);
            return;
        }
        if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                && !getPreferences(MODE_PRIVATE).getBoolean("asked_notifications", false)) {
            getPreferences(MODE_PRIVATE).edit().putBoolean("asked_notifications", true).apply();
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, INTERNAL_NOTIFICATION_REQUEST);
            return;
        }
        int sourceIndex = safeIndex(languageSpinner.getSelectedItemPosition());
        String sourceCode = LANGUAGES[sourceIndex][0];
        if ("ga".equals(sourceCode) || "eo".equals(sourceCode)) {
            status.setText("Whisper Tiny ยังไม่รองรับภาษาเสียงนี้ กรุณาเลือกภาษาอื่น");
            return;
        }
        MediaProjectionManager manager = getSystemService(MediaProjectionManager.class);
        internalRequestPending = true;
        refreshButtons();
        try {
            startActivityForResult(manager.createScreenCaptureIntent(), INTERNAL_AUDIO_REQUEST);
        } catch (RuntimeException e) {
            internalRequestPending = false;
            status.setText("เปิดหน้าขออนุญาตจับเสียงไม่ได้");
            refreshButtons();
        }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != INTERNAL_AUDIO_REQUEST) return;
        internalRequestPending = false;
        if (resultCode != RESULT_OK || data == null) {
            status.setText("ยกเลิกการทดสอบเสียงภายในเครื่อง");
            refreshButtons();
            return;
        }
        if (service == null || starting) {
            status.setText("ระบบยังไม่พร้อม กรุณากดเริ่มใหม่");
            refreshButtons();
            return;
        }
        if (service.isListening()) service.stopListening();
        service.hideFloatingWindow();
        int sourceIndex = safeIndex(languageSpinner.getSelectedItemPosition());
        int targetIndex = safeIndex(translationSpinner.getSelectedItemPosition());
        boolean both = displaySpinner.getSelectedItemPosition() == 1;
        getSharedPreferences("world_languages", MODE_PRIVATE).edit()
                .putInt("source", sourceIndex).putInt("target", targetIndex)
                .putBoolean("both", both).apply();
        Intent intent = new Intent(this, InternalAudioService.class)
                .putExtra(InternalAudioService.EXTRA_RESULT_CODE, resultCode)
                .putExtra(InternalAudioService.EXTRA_RESULT_DATA, data)
                .putExtra(InternalAudioService.EXTRA_SOURCE, LANGUAGES[sourceIndex][0])
                .putExtra(InternalAudioService.EXTRA_TARGET, LANGUAGES[targetIndex][0])
                .putExtra(InternalAudioService.EXTRA_BOTH, both);
        try {
            internalStartDeadline = android.os.SystemClock.elapsedRealtime() + 5000;
            status.setText("กำลังเตรียมจับเสียงภายในเครื่อง...");
            captions.setText("กำลังเตรียม AI ถอดเสียงภายในเครื่อง...");
            startForegroundService(intent);
        } catch (RuntimeException e) {
            internalStartDeadline = 0;
            status.setText("เริ่มทดสอบไม่ได้: " + e.getClass().getSimpleName());
        }
        refreshButtons();
    }

    private void showFloatingWindow() {
        if (!Settings.canDrawOverlays(this)) {
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + getPackageName())));
            return;
        }
        if (internalMode()) {
            if (!InternalAudioService.showFloatingCaption()) status.setText("เปิดซับลอยไม่ได้ กรุณาเริ่มรับเสียงก่อน");
            return;
        }
        if (service == null || !service.showFloatingWindow()) {
            status.setText("ไม่สามารถเปิดหน้าต่างลอยได้");
        }
    }

    @Override protected void onSaveInstanceState(Bundle outState) {
        String text = internalMode() ? InternalAudioService.getCaptionText() : (service == null ? savedText : service.getText());
        // Limit the saved UI snapshot to avoid oversized Android state transactions.
        if (text.length() > 50000) text = text.substring(text.length() - 50000);
        outState.putString("saved_transcript", text);
        outState.putInt("audio_source", internalMode() ? 1 : 0);
        outState.putBoolean("internal_pending", internalRequestPending);
        outState.putLong("internal_deadline", internalStartDeadline);
        outState.putInt("world_source_index", languageSpinner.getSelectedItemPosition());
        outState.putInt("world_target_index", translationSpinner.getSelectedItemPosition());
        outState.putBoolean("world_both", displaySpinner.getSelectedItemPosition() == 1);
        super.onSaveInstanceState(outState);
    }

    @Override protected void onDestroy() {
        if (service != null) service.clearListener(listener);
        if (bound) { unbindService(connection); bound = false; }
        service = null;
        // Do not stop the active service during rotation or when leaving the screen.
        super.onDestroy();
    }
}
