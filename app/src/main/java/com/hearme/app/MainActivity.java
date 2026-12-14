package com.hearme.app;

import android.widget.Toast;

import android.Manifest;
import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.LinearGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.content.res.ColorStateList;
import android.view.View;
import android.widget.Switch;
import android.widget.SeekBar;
import android.app.AlertDialog;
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

// HEARME_STEP_70: source selection enabled while internal capture is paused.
public class MainActivity extends Activity {
    private static final int MIC_REQUEST = 100;
    private static final int NOTIFICATION_REQUEST = 101;
    private static final int INTERNAL_AUDIO_REQUEST = 102;
    private static final int INTERNAL_MIC_REQUEST = 103;
    private static final int INTERNAL_NOTIFICATION_REQUEST = 104;
    private FloatingService service;
    private boolean bound, starting;
    private TextView captions, status;
    private Spinner languageSpinner, translationSpinner, audioSourceSpinner;
    private Switch displaySwitch;
    private LinearLayout options;
    private Button settingsButton;
    private boolean switchingToMicrophone;
    private int mainFontSize = 22;
    private String pendingField;
    private int pendingValue;
    private boolean pendingConfirmed;
    private boolean settingsDialogShowing;
    private InternalAudioService.LanguageConfig shownLanguageConfig;
    private boolean syncingLanguageViews;
    public static final String EXTRA_SETTING_FIELD = "hearme_setting_field";
    public static final String EXTRA_SETTING_VALUE = "hearme_setting_value";
    private static final String PREF_UI = "hearme_ui";
    private static final int INK = 0xFF192452;
    private static final int PURPLE = 0xFF6738D4;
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
    static final String[][] LANGUAGES = {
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
            if (displaySwitch.isChecked() != (displayIndex == 1)) displaySwitch.setChecked(displayIndex == 1);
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
        // Native views, no external UI libraries or image assets.
        getWindow().setStatusBarColor(0xFFF6F8FF);
        getWindow().setNavigationBarColor(0xFFF6F8FF);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);

        LinearLayout layout = new PastelLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(14), dp(12), dp(14), dp(12));

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setOrientation(LinearLayout.HORIZONTAL);
        View logo = new WaveLogo(this);
        logo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        header.addView(logo, new LinearLayout.LayoutParams(dp(54), dp(54)));
        LinearLayout heading = new LinearLayout(this);
        heading.setOrientation(LinearLayout.VERTICAL);
        heading.setPadding(dp(10), 0, 0, 0);
        TextView title = label("HearMe", 28, INK, true);
        title.setText(android.text.Html.fromHtml("Hear<font color='#6738D4'>Me</font>", android.text.Html.FROM_HTML_MODE_LEGACY));
        heading.addView(title);
        TextView tagline = label("ตัวช่วยสื่อสารสำหรับทุกคน", 12, INK, false);
        heading.addView(tagline);
        header.addView(heading, new LinearLayout.LayoutParams(0, -2, 1f));
        settingsButton = new Button(this);
        settingsButton.setText("⚙︎");
        settingsButton.setTextSize(25);
        settingsButton.setTextColor(PURPLE);
        settingsButton.setAllCaps(false);
        settingsButton.setPadding(0,0,0,0);
        settingsButton.setMinWidth(0);
        settingsButton.setMinimumWidth(0);
        settingsButton.setBackgroundTintList(null);
        settingsButton.setBackground(shape(Color.WHITE, 0xFFDCD5F8, 24));
        settingsButton.setContentDescription("ตั้งค่า");
        header.addView(settingsButton, new LinearLayout.LayoutParams(dp(48),dp(48)));
        layout.addView(header, fullRow(0));

        options = card(0xFFFFFFFF, 0xFFE0E5F6, 22);
        options.setPadding(dp(12), dp(4), dp(12), dp(4));
        layout.addView(options, fullRow(12));
        audioSourceSpinner = makeSpinner(new String[]{"ไมโครโฟน", "ภายในเครื่อง"});
        languageSpinner = makeSpinner(languageLabels(""));
        translationSpinner = makeSpinner(languageLabels(""));
        addChoice(options, "แหล่งเสียง", audioSourceSpinner);
        addDivider(options);
        addChoice(options, "ภาษาเสียง", languageSpinner);
        addDivider(options);
        addChoice(options, "ภาษาซับ", translationSpinner);
        addDivider(options);
        displaySwitch = new Switch(this);
        displaySwitch.setText("แสดงต้นฉบับและคำแปล");
        displaySwitch.setTextColor(INK);
        displaySwitch.setTextSize(14);
        displaySwitch.setMinHeight(dp(48));
        displaySwitch.setSwitchPadding(dp(8));
        displaySwitch.setThumbTintList(ColorStateList.valueOf(Color.WHITE));
        displaySwitch.setTrackTintList(new ColorStateList(
                new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                new int[]{PURPLE, 0xFFB7BED3}));
        options.addView(displaySwitch, fullRow(0));
        addDivider(options);
        mainFontSize = Math.max(14, Math.min(42, getSharedPreferences(PREF_UI, MODE_PRIVATE).getInt("main_font", 22)));
        LinearLayout sizeRow = new LinearLayout(this);
        sizeRow.setGravity(Gravity.CENTER_VERTICAL);
        sizeRow.addView(label("A", 14, INK, true));
        SeekBar sizeSeek = new SeekBar(this);
        sizeSeek.setMax(28);
        sizeSeek.setProgress(mainFontSize - 14);
        sizeSeek.setProgressTintList(ColorStateList.valueOf(PURPLE));
        sizeSeek.setThumbTintList(ColorStateList.valueOf(PURPLE));
        sizeSeek.setContentDescription("ขนาดตัวอักษร");
        sizeRow.addView(sizeSeek, new LinearLayout.LayoutParams(0, dp(44), 1f));
        sizeRow.addView(label("A", 27, INK, true));
        options.addView(sizeRow, fullRow(0));
        sizeSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean user) {
                mainFontSize = progress + 14;
                if (captions != null) captions.setTextSize(mainFontSize);
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { }
            @Override public void onStopTrackingTouch(SeekBar bar) {
                getSharedPreferences(PREF_UI, MODE_PRIVATE).edit().putInt("main_font", mainFontSize).apply();
            }
        });
        options.setVisibility(View.GONE);
        settingsButton.setOnClickListener(v -> setSettingsOpen(options.getVisibility() != View.VISIBLE));
        android.content.SharedPreferences choices = getSharedPreferences("world_languages", MODE_PRIVATE);
        languageSpinner.setSelection(safeIndex(choices.getInt("source", 0)));
        translationSpinner.setSelection(safeIndex(choices.getInt("target", 0)));
        displaySwitch.setChecked(choices.getBoolean("both", false));
        audioSourceSpinner.setSelection(InternalAudioService.isCaptureActive() ? 1 : (choices.getInt("audio_source", 0) == 1 ? 1 : 0));
        if (state != null) {
            switchingToMicrophone = state.getBoolean("switching_to_mic", false);
            if (switchingToMicrophone) audioSourceSpinner.setSelection(0);
            else if (!InternalAudioService.isCaptureActive()) audioSourceSpinner.setSelection(state.getInt("audio_source", 0) == 1 ? 1 : 0);
            internalRequestPending = state.getBoolean("internal_pending", false);
            internalStartDeadline = state.getLong("internal_deadline", 0);
            languageSpinner.setSelection(safeIndex(state.getInt("world_source_index", languageSpinner.getSelectedItemPosition())));
            translationSpinner.setSelection(safeIndex(state.getInt("world_target_index", translationSpinner.getSelectedItemPosition())));
            displaySwitch.setChecked(state.getBoolean("world_both", displaySwitch.isChecked()));
            savedText = state.getString("saved_transcript", "");
            setSettingsOpen(state.getBoolean("settings_open", false));
            pendingField = state.getString("pending_field");
            pendingValue = state.getInt("pending_value", 0);
            pendingConfirmed = state.getBoolean("pending_confirmed", false);
        }

        status = label("กำลังเชื่อมต่อระบบรับเสียง...", 14, 0xFF145A47, true);
        status.setGravity(Gravity.CENTER_VERTICAL);
        status.setPadding(dp(14), dp(10), dp(14), dp(10));
        status.setMinHeight(dp(48));
        status.setBackground(shape(0xFFE3FAF1, 0xFFC7EDDF, 18));
        layout.addView(status, fullRow(10));

        LinearLayout transcriptCard = card(0xFFFFFFFF, 0xFFDCD5F8, 22);
        LinearLayout.LayoutParams transcriptParams = new LinearLayout.LayoutParams(-1, 0, 1f);
        transcriptParams.topMargin = dp(10);
        layout.addView(transcriptCard, transcriptParams);
        TextView transcriptHeading = label("ข้อความจากเสียงพูด", 17, INK, true);
        transcriptHeading.setBackground(shape(0xFFF5F2FF, 0xFFF5F2FF, 12));
        transcriptHeading.setPadding(dp(12), dp(8), dp(12), dp(8));
        transcriptCard.addView(transcriptHeading, fullRow(0));
        ScrollView scrollView = new ScrollView(this);
        scrollView.setFillViewport(true);
        captions = label(savedText.isEmpty() ? "ข้อความจากเสียงพูดจะแสดงที่นี่" : savedText, mainFontSize, INK, false);
        captions.setLineSpacing(dp(4), 1.08f);
        captions.setPadding(dp(8), dp(10), dp(8), dp(10));
        scrollView.addView(captions, new ScrollView.LayoutParams(-1, -2));
        transcriptCard.addView(scrollView, new LinearLayout.LayoutParams(-1, 0, 1f));

        // Step 60.1: visual styling only; keep all existing click listeners.
        LinearLayout buttonRow = new LinearLayout(this);
        buttonRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rowParams.topMargin = dp(12);
        layout.addView(buttonRow, rowParams);

        start = new Button(this);
        start.setText("▶  เริ่ม");
        styleActionButton(start, 0xFF1268CF, 0xFF7430CB, Color.WHITE, 0xFF5969DE);
        LinearLayout.LayoutParams startParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        startParams.setMarginEnd(dp(6));
        buttonRow.addView(start, startParams);

        stop = new Button(this);
        stop.setText("■  หยุด");
        styleActionButton(stop, 0xFFE8EFFF, 0xFFEBE4FF, INK, 0xFFBFCDF5);
        LinearLayout.LayoutParams stopParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        stopParams.setMarginStart(dp(6));
        buttonRow.addView(stop, stopParams);

        floatingButton = new Button(this);
        floatingButton.setText("เปิดซับหน้าจอลอย");
        styleActionButton(floatingButton, 0xFFFFF5AD, 0xFFFFDB58, INK, 0xFFE9C750);
        LinearLayout.LayoutParams floatingParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        floatingParams.topMargin = dp(10);
        layout.addView(floatingButton, floatingParams);
        start.setOnClickListener(v -> {
            setSettingsOpen(false);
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
                if (parent.getSelectedItemPosition() != position) return;
                if (position == 0 && InternalAudioService.isCaptureActive()) {
                    // refreshButtons handles paused internal -> microphone without a dialog.
                    refreshButtons();
                    return;
                }
                if (!InternalAudioService.isCaptureActive()) {
                    getSharedPreferences("world_languages", MODE_PRIVATE).edit()
                            .putInt("audio_source", position).apply();
                }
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
        languageSpinner.setOnItemSelectedListener(languageListener("source"));
        translationSpinner.setOnItemSelectedListener(languageListener("target"));
        // The dual-language switch is only used for microphone mode.
        // Internal audio always publishes the selected target language.
        floatingButton.setOnClickListener(v -> showFloatingWindow());

        setContentView(layout);
        if (state == null) readSettingIntent(getIntent());
        refreshButtons();
        bound = bindService(new Intent(this, FloatingService.class), connection, Context.BIND_AUTO_CREATE);
        if (!bound) status.setText("เชื่อมต่อระบบรับเสียงไม่ได้");
    }

    private android.widget.AdapterView.OnItemSelectedListener languageListener(String field) {
        return new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                if (syncingLanguageViews || parent.getSelectedItemPosition() != position) return;
                InternalAudioService.LanguageConfig cfg = InternalAudioService.getLanguageConfig();
                if (cfg == null || shownLanguageConfig != cfg) return;
                int index = languageIndex("source".equals(field) ? cfg.source : cfg.target, 0);
                if (position == index) return;
                if (!InternalAudioService.changeLanguageIndex(field, position)) {
                    Toast.makeText(MainActivity.this,"ภาษานี้ยังไม่รองรับ",Toast.LENGTH_SHORT).show();
                    shownLanguageConfig = null;
                }
                syncLiveLanguages();
            }
            @Override public void onNothingSelected(android.widget.AdapterView<?> parent) { }
        };
    }

    private void syncLiveLanguages() {
        InternalAudioService.LanguageConfig cfg = InternalAudioService.getLanguageConfig();
        if (cfg == null) { shownLanguageConfig = null; return; }
        if (cfg == shownLanguageConfig) return;
        shownLanguageConfig = cfg;
        int source = languageIndex(cfg.source, 0), target = languageIndex(cfg.target, 0);
        syncingLanguageViews = true;
        try {
            if (languageSpinner.getSelectedItemPosition() != source) languageSpinner.setSelection(source);
            if (translationSpinner.getSelectedItemPosition() != target) translationSpinner.setSelection(target);
            getSharedPreferences("world_languages", MODE_PRIVATE).edit().putInt("source",source)
                    .putInt("target",target).apply();
        } finally { syncingLanguageViews = false; }
    }

    private void setSettingsOpen(boolean open) {
        if (options != null) options.setVisibility(open ? View.VISIBLE : View.GONE);
        if (settingsButton != null) settingsButton.setContentDescription(open ? "ปิดการตั้งค่า" : "ตั้งค่า");
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        readSettingIntent(intent);
        refreshButtons();
    }

    private void readSettingIntent(Intent intent) {
        if (intent == null) return;
        String field = intent.getStringExtra(EXTRA_SETTING_FIELD);
        if (field == null) return;
        int value = intent.getIntExtra(EXTRA_SETTING_VALUE, -1);
        intent.removeExtra(EXTRA_SETTING_FIELD);
        intent.removeExtra(EXTRA_SETTING_VALUE);
        if (("audio_source".equals(field) && value >= 0 && value <= 1)
                || (("source".equals(field) || "target".equals(field)) && value >= 0 && value < LANGUAGES.length)) {
            pendingField = field;
            pendingValue = value;
            pendingConfirmed = false;
            setSettingsOpen(true);
        }
    }

    private void confirmNewSession(boolean fromOverlay) {
        if (settingsDialogShowing || internalRequestPending || starting || internalStartDeadline > android.os.SystemClock.elapsedRealtime()) return;
        settingsDialogShowing = true;
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("เปลี่ยนการตั้งค่า")
                .setMessage("ต้องสิ้นสุดการรับเสียงเดิมก่อน หากใช้เสียงภายใน จะต้องอนุญาตอีกครั้งเมื่อเริ่มใหม่")
                .setNegativeButton("ยกเลิก", (d,w) -> { if (fromOverlay) pendingField = null; })
                .setPositiveButton("เปลี่ยน", (d,w) -> {
                    if (fromOverlay) pendingConfirmed = true;
                    if (InternalAudioService.isCaptureActive()) stopService(new Intent(this, InternalAudioService.class));
                    if (service != null) {
                        if (service.isListening()) service.stopListening();
                        service.hideFloatingWindow();
                    }
                    setSettingsOpen(true);
                    refreshButtons();
                }).create();
        dialog.setOnCancelListener(d -> { if (fromOverlay) pendingField = null; });
        dialog.setOnDismissListener(d -> settingsDialogShowing = false);
        dialog.show();
    }

    private void applyPendingSetting() {
        String field = pendingField;
        int value = pendingValue;
        pendingField = null;
        pendingConfirmed = false;
        if ("audio_source".equals(field)) audioSourceSpinner.setSelection(value);
        else if ("source".equals(field)) languageSpinner.setSelection(value);
        else if ("target".equals(field)) translationSpinner.setSelection(value);
        getSharedPreferences("world_languages", MODE_PRIVATE).edit().putInt(field, value).apply();
        setSettingsOpen(true);
        status.setText("กดเริ่มเพื่อใช้การตั้งค่าใหม่");
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable shape(int fill, int stroke, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(radius));
        d.setStroke(dp(1), stroke);
        return d;
    }

    private GradientDrawable gradient(int left, int right, int stroke) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{left, right});
        d.setCornerRadius(dp(28));
        d.setStroke(dp(1), stroke);
        return d;
    }

    private LinearLayout.LayoutParams fullRow(int margin) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(margin);
        return p;
    }

    private TextView label(String text, float size, int color, boolean bold) {
        TextView v = new TextView(this);
        v.setText(text);
        v.setTextSize(size);
        v.setTextColor(color);
        if (bold) v.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return v;
    }

    private LinearLayout card(int fill, int stroke, int radius) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(shape(fill, stroke, radius));
        card.setPadding(dp(8), dp(8), dp(8), dp(8));
        card.setElevation(dp(2));
        return card;
    }

    private void addDivider(LinearLayout parent) {
        View line = new View(this);
        line.setBackgroundColor(0xFFE7EAF4);
        parent.addView(line, new LinearLayout.LayoutParams(-1, dp(1)));
    }

    private void addChoice(LinearLayout parent, String name, Spinner spinner) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setMinimumHeight(dp(48));
        TextView nameView = label(name, 15, INK, true);
        nameView.setPadding(0, 0, dp(4), 0);
        row.addView(nameView, new LinearLayout.LayoutParams(0, -2, 0.42f));
        spinner.setContentDescription(name);
        row.addView(spinner, new LinearLayout.LayoutParams(0, -2, 0.58f));
        parent.addView(row, fullRow(0));
    }

    private void styleActionButton(Button button, int left, int right, int textColor, int stroke) {
        int[][] states = new int[][] {new int[]{-android.R.attr.state_enabled}, new int[]{}};
        android.graphics.drawable.StateListDrawable bg = new android.graphics.drawable.StateListDrawable();
        bg.addState(states[0], shape(0xFFEEF1F8, 0xFFD8DFEF, 28));
        bg.addState(states[1], gradient(left, right, stroke));
        button.setBackgroundTintList(null);
        button.setBackground(new android.graphics.drawable.RippleDrawable(
                ColorStateList.valueOf(0x24000000), bg, shape(Color.WHITE, Color.WHITE, 28)));
        button.setStateListAnimator(null);
        button.setElevation(dp(2));
        button.setTextColor(new ColorStateList(states, new int[]{0xFF626A80, textColor}));
        button.setTextSize(18);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setAllCaps(false);
        button.setGravity(Gravity.CENTER);
        button.setMinHeight(dp(52));
        button.setMinimumHeight(dp(52));
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setPadding(dp(10), dp(9), dp(10), dp(9));
    }

    private Spinner makeSpinner(String[] items) {
        Spinner spinner = new Spinner(this, Spinner.MODE_DROPDOWN);
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, items) {
            @Override public View getView(int position, View convertView, android.view.ViewGroup parent) {
                View view = super.getView(position, convertView, parent);
                if (view instanceof TextView) {
                    TextView t = (TextView) view;
                    t.setTextColor(INK);
                    t.setTextSize(15);
                }
                return view;
            }
            @Override public View getDropDownView(int position, View convertView, android.view.ViewGroup parent) {
                View view = super.getDropDownView(position, convertView, parent);
                if (view instanceof TextView) {
                    ((TextView) view).setTextColor(INK);
                    ((TextView) view).setTextSize(16);
                    view.setBackgroundColor(Color.WHITE);
                }
                return view;
            }
        };
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        spinner.setMinimumHeight(dp(44));
        spinner.setBackgroundTintList(ColorStateList.valueOf(PURPLE));
        spinner.setPopupBackgroundDrawable(shape(Color.WHITE, 0xFFD8DFEF, 12));
        return spinner;
    }

    // Decorative waves are drawn behind the controls, never over captions.
    private final class PastelLayout extends LinearLayout {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        PastelLayout(Context context) {
            super(context);
            setWillNotDraw(false);
            setBackgroundColor(Color.WHITE);
        }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            paint.setShader(new LinearGradient(0, 0, w, h,
                    new int[]{0xFFF1F6FF, Color.WHITE, 0xFFF9F5FF}, null, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, paint);
            paint.setShader(null);
            float top = dp(115), bottom = dp(90);
            paint.setColor(0xFFDDEFFF);
            path.reset(); path.moveTo(0, 0); path.lineTo(w * .53f, 0);
            path.cubicTo(w * .35f, top * .1f, w * .15f, top, 0, top * .65f);
            path.close(); canvas.drawPath(path, paint);
            paint.setColor(0xFFECE0FF);
            path.reset(); path.moveTo(0, h); path.lineTo(0, h - bottom);
            path.cubicTo(w * .25f, h - bottom * .2f, w * .65f, h - bottom * 1.4f, w, h - bottom * .6f);
            path.lineTo(w, h); path.close(); canvas.drawPath(path, paint);
        }
    }

    private final class WaveLogo extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final float[] heights = {12, 23, 34, 22, 12};
        WaveLogo(Context context) { super(context); }
        @Override protected void onDraw(Canvas c) {
            super.onDraw(c);
            c.save(); c.scale(getWidth() / 66f, getHeight() / 66f);
            paint.setColor(0xFFDDC8FF);
            c.drawRoundRect(new RectF(12, 13, 64, 57), 18, 18, paint);
            paint.setShader(new LinearGradient(5, 5, 57, 56, 0xFF18B6EA, 0xFF6934DB, Shader.TileMode.CLAMP));
            c.drawRoundRect(new RectF(2, 3, 56, 53), 18, 18, paint);
            path.reset(); path.moveTo(15, 48); path.lineTo(12, 61); path.lineTo(30, 51); path.close();
            c.drawPath(path, paint);
            paint.setShader(null); paint.setColor(Color.WHITE);
            for (int i = 0; i < heights.length; i++) {
                float x = 11 + i * 8, hh = heights[i] / 2;
                c.drawRoundRect(new RectF(x, 28 - hh, x + 4, 28 + hh), 2, 2, paint);
            }
            c.restore();
        }
    }

    private void refreshButtons() {
        boolean connected = service != null;
        boolean listening = connected && service.isListening();
        boolean internalActive = InternalAudioService.isCaptureActive();
        boolean internal = internalMode();
        boolean paused = internalActive && InternalAudioService.isCapturePaused();
        // Stop preserves MediaProjection. Only switching to the microphone ends it.
        if (internalActive && paused && !internal && !switchingToMicrophone) {
            switchingToMicrophone = true;
            getSharedPreferences("world_languages", MODE_PRIVATE).edit()
                    .putInt("audio_source", 0).apply();
            stopService(new Intent(this, InternalAudioService.class));
        }
        if (switchingToMicrophone) {
            if (internalActive) {
                status.setText("กำลังเปลี่ยนเป็นไมโครโฟน...");
                start.setEnabled(false);
                stop.setEnabled(false);
                floatingButton.setEnabled(false);
                audioSourceSpinner.setEnabled(false);
                languageSpinner.setEnabled(false);
                translationSpinner.setEnabled(false);
                displaySwitch.setEnabled(false);
                return;
            }
            switchingToMicrophone = false;
            internalWasActive = false;
            internalStartDeadline = 0;
            shownLanguageConfig = null;
            status.setText("พร้อมรับเสียงไมโครโฟน");
            captions.setText("ข้อความจากเสียงพูดจะแสดงที่นี่");
        }
        if (internalActive && !internal) {
            audioSourceSpinner.setSelection(1);
            internal = true;
        }
        long now = android.os.SystemClock.elapsedRealtime();
        if (internalActive) {
            syncLiveLanguages();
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
        if (!internalActive) shownLanguageConfig = null;
        boolean internalBusy = internalActive || internalRequestPending || internalStartDeadline > now;
        boolean idle = connected && !listening && !starting && !internalBusy;
        start.setText("▶  เริ่ม");
        stop.setText("■  หยุด");
        start.setEnabled(idle || (internal && paused));
        stop.setEnabled(internal ? (internalActive && !paused) : connected && listening);
        audioSourceSpinner.setEnabled(idle || paused);
        floatingButton.setEnabled(internal ? internalActive && !paused : connected && !internalBusy);
        boolean liveLanguage = internalActive && InternalAudioService.getLanguageConfig() != null;
        languageSpinner.setEnabled(idle || liveLanguage);
        translationSpinner.setEnabled(idle || liveLanguage);
        displaySwitch.setVisibility(internal ? View.GONE : View.VISIBLE);
        displaySwitch.setEnabled(!internal && idle);
        if (pendingField != null && connected) {
            if (liveLanguage && ("source".equals(pendingField) || "target".equals(pendingField))) {
                String field = pendingField;
                int value = pendingValue;
                pendingField = null;
                pendingConfirmed = false;
                if (!InternalAudioService.changeLanguageIndex(field,value)) {
                    Toast.makeText(this,"ภาษานี้ยังไม่รองรับ",Toast.LENGTH_SHORT).show();
                }
                syncLiveLanguages();
            } else if (paused && "audio_source".equals(pendingField)) {
                int value = pendingValue;
                pendingField = null;
                pendingConfirmed = false;
                audioSourceSpinner.setSelection(value);
                // The selection callback or next UI refresh ends the paused session if needed.
            } else if (idle) applyPendingSetting();
            else if ((internalActive || listening) && !pendingConfirmed && !settingsDialogShowing) {
                confirmNewSession(true);
            }
        }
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
        boolean both = displaySwitch.isChecked();
        getSharedPreferences("world_languages", MODE_PRIVATE).edit()
            .putInt("source", sourceIndex).putInt("target", targetIndex)
            .putBoolean("both", both).putInt("audio_source", 0).apply();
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
        getSharedPreferences("world_languages", MODE_PRIVATE).edit()
                .putInt("source", sourceIndex).putInt("target", targetIndex)
                .putInt("audio_source", 1).apply();
        Intent intent = new Intent(this, InternalAudioService.class)
                .putExtra(InternalAudioService.EXTRA_RESULT_CODE, resultCode)
                .putExtra(InternalAudioService.EXTRA_RESULT_DATA, data)
                .putExtra(InternalAudioService.EXTRA_SOURCE, LANGUAGES[sourceIndex][0])
                .putExtra(InternalAudioService.EXTRA_TARGET, LANGUAGES[targetIndex][0])
                .putExtra(InternalAudioService.EXTRA_BOTH, false);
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
        outState.putBoolean("switching_to_mic", switchingToMicrophone);
        outState.putBoolean("internal_pending", internalRequestPending);
        outState.putLong("internal_deadline", internalStartDeadline);
        outState.putInt("world_source_index", languageSpinner.getSelectedItemPosition());
        outState.putInt("world_target_index", translationSpinner.getSelectedItemPosition());
        outState.putBoolean("world_both", displaySwitch.isChecked());
        outState.putBoolean("settings_open", options.getVisibility() == View.VISIBLE);
        outState.putString("pending_field", pendingField);
        outState.putInt("pending_value", pendingValue);
        outState.putBoolean("pending_confirmed", pendingConfirmed);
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
