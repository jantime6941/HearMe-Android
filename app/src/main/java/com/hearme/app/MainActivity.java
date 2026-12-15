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

// VOXSILA_STEP_74_3: use the selected original logo image instead of redrawing it. VOXSILA_STEP_74_1: centered ribbon logo and reference-inspired main screen. VOXSILA_STEP_74: new visual identity and icon-only controls. HEARME_STEP_73_3: align language labels beside selection indicators. HEARME_STEP_73_2: expand app language options to 25. HEARME_STEP_73_1: show usage guide only during onboarding. HEARME_STEP_73: first-launch language and guide; expanded UI languages. HEARME_STEP_72: persistent app-language selector; HEARME_STEP_71: localized UI; HEARME_STEP_70: source selection enabled while internal capture is paused.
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
    private LinearLayout typingPanel;
    private android.widget.EditText replyInput;
    private TextView replyMessage;
    private Button keyboardButton;
    private android.speech.tts.TextToSpeech replyTts;
    private boolean replyTtsReady, replyTtsFailed, activityDestroyed;
    private String lastReply = "";
    private String pendingSpokenReply;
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
    private static final int INK = 0xFF19184D;
    private static final int PURPLE = 0xFF6935E4;
    private boolean internalRequestPending, internalWasActive;
    private long internalStartDeadline;
    private final android.os.Handler uiHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable internalUiTask = new Runnable() {
        @Override public void run() {
            refreshButtons();
            uiHandler.postDelayed(this, InternalAudioService.isCaptureActive() ? 100 : 500);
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
            labels[i] = prefix + HearMeText.languageName(LANGUAGES[i]);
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

    // Compact only the displayed transcript; keep original microphone history
    // separators for restoring the last bilingual caption in the floating window.
    private static String compactTranscript(String text) {
        return text.replaceAll("\\n{2,}", "\n");
    }

    private final FloatingService.Listener listener = (text, message, listening) -> {
        starting = false;
        savedText = text;
        String visible = text.isEmpty() ? (listening ? HearMeText.t("กำลังรอเสียงพูด...")
            : "") : compactTranscript(text);
        if (!internalMode() || listening) {
            if (!visible.contentEquals(captions.getText())) {
                captions.setText(visible);
                if (listening && captions.getParent() instanceof ScrollView) {
                    ScrollView scroll = (ScrollView) captions.getParent();
                    scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
                }
            }
            status.setText(HearMeText.status(message));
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
            showStatusMessage(HearMeText.t("ขาดการเชื่อมต่อระบบรับเสียง"));
            refreshButtons();
        }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        HearMeText.initLanguage(this);
        // Native views, no external UI libraries or image assets.
        getWindow().setStatusBarColor(0xFFF0E9FF);
        getWindow().setNavigationBarColor(0xFFE4EEFF);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);

        LinearLayout layout = new PastelLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(14), dp(12), dp(14), dp(12));

        // Step 76: no branding in the reading area; the launcher icon remains.
        layout.setFocusableInTouchMode(true);
        getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                | android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        android.widget.FrameLayout header = new android.widget.FrameLayout(this);

        settingsButton = new Button(this);
        settingsButton.setText("⚙︎");
        settingsButton.setTextSize(26);
        settingsButton.setTextColor(PURPLE);
        settingsButton.setAllCaps(false);
        settingsButton.setPadding(0,0,0,0);
        settingsButton.setMinWidth(0);
        settingsButton.setMinimumWidth(0);
        settingsButton.setMinHeight(0);
        settingsButton.setMinimumHeight(0);
        settingsButton.setBackgroundTintList(null);
        settingsButton.setBackground(shape(0xFFFCFAFF, 0xFFD5C9FA, 26));
        settingsButton.setElevation(dp(4));
        settingsButton.setContentDescription(HearMeText.t("ตั้งค่า"));
        android.widget.FrameLayout.LayoutParams gearParams = new android.widget.FrameLayout.LayoutParams(
                dp(48), dp(48), Gravity.TOP | Gravity.RIGHT);
        gearParams.topMargin = 0;
        header.addView(settingsButton, gearParams);
        layout.addView(header, fullRow(0));

        options = card(0xFFFCFAFF, 0xFFD5C9FA, 22);
        options.setPadding(dp(12), dp(4), dp(12), dp(4));
        layout.addView(options, fullRow(12));
        addAppLanguageChoice(options);
        addDivider(options);
        audioSourceSpinner = makeSpinner(new String[]{HearMeText.t("ไมโครโฟน"), HearMeText.t("ภายในเครื่อง")});
        languageSpinner = makeSpinner(languageLabels(""));
        translationSpinner = makeSpinner(languageLabels(""));
        addChoice(options, HearMeText.t("แหล่งเสียง"), audioSourceSpinner);
        addDivider(options);
        addChoice(options, HearMeText.t("ภาษาเสียง"), languageSpinner);
        addDivider(options);
        addChoice(options, HearMeText.t("ภาษาซับ"), translationSpinner);
        addDivider(options);
        displaySwitch = new Switch(this);
        displaySwitch.setText(HearMeText.t("แสดงต้นฉบับและคำแปล"));
        displaySwitch.setTextColor(INK);
        displaySwitch.setTextSize(14);
        displaySwitch.setMinHeight(dp(48));
        displaySwitch.setSwitchPadding(dp(8));
        displaySwitch.setThumbTintList(ColorStateList.valueOf(Color.WHITE));
        displaySwitch.setTrackTintList(new ColorStateList(
                new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                new int[]{PURPLE, 0xFFC6C0DC}));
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
        sizeSeek.setContentDescription(HearMeText.t("ขนาดตัวอักษร"));
        sizeRow.addView(sizeSeek, new LinearLayout.LayoutParams(0, dp(44), 1f));
        sizeRow.addView(label("A", 27, INK, true));
        options.addView(sizeRow, fullRow(0));
        sizeSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean user) {
                mainFontSize = progress + 14;
                if (captions != null) captions.setTextSize(mainFontSize);
                if (replyMessage != null) replyMessage.setTextSize(Math.max(24, mainFontSize));
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { }
            @Override public void onStopTrackingTouch(SeekBar bar) {
                getSharedPreferences(PREF_UI, MODE_PRIVATE).edit().putInt("main_font", mainFontSize).apply();
            }
        });
        options.setVisibility(View.GONE);
        settingsButton.setOnClickListener(v -> setSettingsOpen(options.getVisibility() != View.VISIBLE));
        android.content.SharedPreferences choices = getSharedPreferences("world_languages", MODE_PRIVATE);
        // First launch: choose the device language if supported. Preserve existing user choices.
        android.content.SharedPreferences.Editor defaults = choices.edit();
        if (!choices.contains("source")) defaults.putInt("source", HearMeText.defaultLanguageIndex());
        if (!choices.contains("target")) defaults.putInt("target", HearMeText.defaultLanguageIndex());
        defaults.apply();
        languageSpinner.setSelection(safeIndex(choices.getInt("source", HearMeText.defaultLanguageIndex())));
        translationSpinner.setSelection(safeIndex(choices.getInt("target", HearMeText.defaultLanguageIndex())));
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

        status = label(HearMeText.t("กำลังเชื่อมต่อระบบรับเสียง..."), 14, 0xFF145A47, true);
        // Step 75.3: keep diagnostics out of the reading area. Long-press
        // Settings to inspect the current status without stopping capture.
        settingsButton.setOnLongClickListener(v -> {
            new AlertDialog.Builder(this)
                    .setTitle(getString(R.string.app_name))
                    .setMessage(status.getText())
                    .setPositiveButton(android.R.string.ok, null)
                    .show();
            return true;
        });

        LinearLayout transcriptCard = card(0xFFFFFFFF, 0xFFC8BDFF, 24);
        LinearLayout.LayoutParams transcriptParams = new LinearLayout.LayoutParams(-1, 0, 1f);
        transcriptParams.topMargin = dp(10);
        layout.addView(transcriptCard, transcriptParams);
        LinearLayout transcriptHeader = new LinearLayout(this);
        transcriptHeader.setOrientation(LinearLayout.HORIZONTAL);
        transcriptHeader.setGravity(Gravity.CENTER_VERTICAL);
        transcriptHeader.setBackground(shape(0xFFEAE1FF, 0xFFEAE1FF, 18));
        transcriptHeader.setPadding(dp(10), dp(7), dp(10), dp(7));
        View wave = new WaveGlyph(this);
        wave.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams waveParams = new LinearLayout.LayoutParams(dp(30), dp(30));
        waveParams.setMarginEnd(dp(9));
        transcriptHeader.addView(wave, waveParams);
        TextView transcriptHeading = label(HearMeText.t("ข้อความจากเสียงพูด"), 17, INK, true);
        transcriptHeader.addView(transcriptHeading, new LinearLayout.LayoutParams(0,-2,1f));
        transcriptCard.addView(transcriptHeader, fullRow(0));
        ScrollView scrollView = new ScrollView(this);
        scrollView.setFillViewport(true);
        captions = label(compactTranscript(savedText), mainFontSize, INK, false);
        captions.setLineSpacing(dp(1), 1.0f);
        captions.setPadding(dp(8), dp(10), dp(8), dp(10));
        scrollView.addView(captions, new ScrollView.LayoutParams(-1, -2));
        transcriptCard.addView(scrollView, new LinearLayout.LayoutParams(-1, 0, 1f));

        // Four icon-only controls, including a real keyboard toggle.
        LinearLayout buttonRow = new LinearLayout(this);
        buttonRow.setOrientation(LinearLayout.HORIZONTAL);
        buttonRow.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        buttonRow.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
        rowParams.topMargin = dp(12);
        rowParams.bottomMargin = dp(6);
        layout.addView(buttonRow, rowParams);

        int availableDp = Math.max(144, (int)(getResources().getDisplayMetrics().widthPixels /
                getResources().getDisplayMetrics().density) - 28);
        int side = Math.max(40, Math.min(64, availableDp / 4 - 12));
        int center = Math.max(48, Math.min(78, availableDp / 4 - 2));
        floatingButton = new IconControl(this, 0);
        styleIconControl(floatingButton, HearMeText.t("เปิดซับหน้าจอลอย"), side, 0);
        start = new IconControl(this, 1);
        styleIconControl(start, HearMeText.t("▶  เริ่ม"), center, 1);
        stop = new IconControl(this, 2);
        styleIconControl(stop, HearMeText.t("■  หยุด"), side, 2);
        addControl(buttonRow, floatingButton, side);
        addControl(buttonRow, start, center);
        addControl(buttonRow, stop, side);
        keyboardButton = new IconControl(this, 3);
        styleIconControl(keyboardButton, HearMeText.t("แป้นพิมพ์"), side, 3);
        addControl(buttonRow, keyboardButton, side);
        createTypingPanel(layout);
        keyboardButton.setOnClickListener(v -> setTypingOpen(typingPanel.getVisibility() != View.VISIBLE, true));
        if (state != null) {
            replyInput.setText(state.getString("reply_draft", ""));
            lastReply = state.getString("reply_last", "");
            updateReplyMessage();
            if (state.getBoolean("typing_open", false) && options.getVisibility() != View.VISIBLE)
                setTypingOpen(true, false);
        }
        start.setOnClickListener(v -> {
            setSettingsOpen(false);
            if (internalMode()) {
                if (InternalAudioService.isCaptureActive()) {
                    if (InternalAudioService.isCapturePaused()
                            && !InternalAudioService.resumeCapture()) {
                        status.setText(HearMeText.t("เซสชันสิ้นสุดแล้ว กรุณากดเริ่มใหม่"));
                    }
                    refreshButtons();
                } else requestInternalAudio();
            } else startListening();
        });
        stop.setOnClickListener(v -> {
            if (internalMode()) {
                if (InternalAudioService.isCaptureActive()) {
                    if (!InternalAudioService.pauseCapture()) {
                        status.setText(HearMeText.t("เซสชันสิ้นสุดแล้ว กรุณากดเริ่มใหม่"));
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
                    status.setText(HearMeText.t("พร้อมรับเสียงภายในเครื่อง"));
                    String text = InternalAudioService.getCaptionText();
                    captions.setText(text.isEmpty() ? HearMeText.t("กดเริ่มเพื่อถอดเสียงภายในเครื่อง") : text);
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
        if (!bound) showStatusMessage(HearMeText.t("เชื่อมต่อระบบรับเสียงไม่ได้"));
        showFirstLaunch();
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
                    Toast.makeText(MainActivity.this,HearMeText.t("ภาษานี้ยังไม่รองรับ"),Toast.LENGTH_SHORT).show();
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

    private void showStatusMessage(CharSequence message) {
        status.setText(message);
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private void setSettingsOpen(boolean open) {
        if (options != null) options.setVisibility(open ? View.VISIBLE : View.GONE);
        if (open && typingPanel != null) setTypingOpen(false, false);
        if (settingsButton != null) settingsButton.setContentDescription(open ? HearMeText.t("ปิดการตั้งค่า") : HearMeText.t("ตั้งค่า"));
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
                .setTitle(HearMeText.t("เปลี่ยนการตั้งค่า"))
                .setMessage(HearMeText.t("ต้องสิ้นสุดการรับเสียงเดิมก่อน หากใช้เสียงภายใน จะต้องอนุญาตอีกครั้งเมื่อเริ่มใหม่"))
                .setNegativeButton(HearMeText.t("ยกเลิก"), (d,w) -> { if (fromOverlay) pendingField = null; })
                .setPositiveButton(HearMeText.t("เปลี่ยน"), (d,w) -> {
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
        status.setText(HearMeText.t("กดเริ่มเพื่อใช้การตั้งค่าใหม่"));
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
        line.setBackgroundColor(0xFFE5DDF7);
        parent.addView(line, new LinearLayout.LayoutParams(-1, dp(1)));
    }

    // UI language is independent of speech recognition and translation languages.
    private static final String[] APP_LANGUAGE_CODES = {"auto", "th", "en", "ja", "ko", "zh", "vi", "id", "ms", "es", "fr", "de", "pt", "ru", "it", "tr", "nl", "pl", "uk", "ar", "hi", "bn", "tl", "sv", "ta", "ur"};
    private String[] appLanguageLabels() {
        return new String[]{HearMeText.t("ตามภาษาของเครื่อง"), "ไทย", "English", "日本語", "한국어", "简体中文",
                "Tiếng Việt", "Bahasa Indonesia", "Bahasa Melayu", "Español", "Français", "Deutsch", "Português", "Русский",
                "Italiano", "Türkçe", "Nederlands", "Polski", "Українська", "العربية", "हिन्दी", "বাংলা", "Filipino", "Svenska", "தமிழ்", "اردو"};
    }

    // Keep the list's visual alignment consistent even for Arabic and Urdu.
    // FIRST_STRONG preserves each language's natural reading direction.
    private ArrayAdapter<String> appLanguageAdapter(Context dialogContext) {
        return new ArrayAdapter<String>(dialogContext, android.R.layout.select_dialog_singlechoice, appLanguageLabels()) {
            @Override public View getView(int position, View convertView, android.view.ViewGroup parent) {
                View view = super.getView(position, convertView, parent);
                if (view instanceof TextView) {
                    TextView text = (TextView) view;
                    text.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
                    text.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
                    text.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);
                    text.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
                    text.setTextColor(INK);
                }
                return view;
            }
        };
    }

    private void showFirstLaunch() {
        android.content.SharedPreferences prefs = getSharedPreferences(PREF_UI, MODE_PRIVATE);
        if (prefs.getBoolean("onboarding_done_v1", false)) return;
        if (prefs.getBoolean("onboarding_language_v1", false)) {
            showUsageGuide();
            return;
        }
        int selected = 0;
        for (int i = 0; i < APP_LANGUAGE_CODES.length; i++) {
            if (APP_LANGUAGE_CODES[i].equals(HearMeText.languagePreference())) selected = i;
        }
        AlertDialog.Builder languageDialog = new AlertDialog.Builder(this);
        languageDialog.setTitle(getString(R.string.app_name) + " — Choose language / เลือกภาษา")
                .setSingleChoiceItems(appLanguageAdapter(languageDialog.getContext()), selected, (dialog, which) -> {
                    String next = APP_LANGUAGE_CODES[which];
                    boolean changed = !next.equals(HearMeText.languagePreference());
                    HearMeText.setLanguage(this, next);
                    prefs.edit().putBoolean("onboarding_language_v1", true).apply();
                    dialog.dismiss();
                    if (changed) recreate(); else showUsageGuide();
                })
                .setCancelable(false)
                .show();
    }

    private void showUsageGuide() {
        String[] steps = {
                "เลือกแหล่งเสียง: ไมโครโฟน หรือเสียงภายในเครื่อง",
                "เลือกภาษาเสียงและภาษาซับในการตั้งค่า",
                "กดเริ่ม แล้วอนุญาตสิทธิ์ที่จำเป็น",
                "กดหยุดเพื่อหยุดฟัง หรือเปิดซับหน้าจอลอย",
                "เสียงภายในเครื่องใช้ได้เฉพาะแอปที่อนุญาตให้จับเสียง"
        };
        StringBuilder message = new StringBuilder();
        for (int i = 0; i < steps.length; i++) {
            if (i > 0) message.append("\n\n");
            message.append(i + 1).append(". ").append(HearMeText.t(steps[i]));
        }
        boolean first = !getSharedPreferences(PREF_UI, MODE_PRIVATE).getBoolean("onboarding_done_v1", false);
        new AlertDialog.Builder(this)
                .setTitle(HearMeText.t("วิธีใช้งาน"))
                .setMessage(message.toString())
                .setPositiveButton(HearMeText.t("เข้าใจแล้ว"), (dialog, which) ->
                        getSharedPreferences(PREF_UI, MODE_PRIVATE).edit()
                                .putBoolean("onboarding_done_v1", true).apply())
                .setCancelable(!first)
                .show();
    }

    private void addAppLanguageChoice(LinearLayout parent) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setMinimumHeight(dp(48));
        TextView name = label(HearMeText.t("ภาษาแอป"), 15, INK, true);
        name.setPadding(0, 0, dp(4), 0);
        row.addView(name, new LinearLayout.LayoutParams(0, -2, 0.42f));
        Button choice = new Button(this);
        choice.setAllCaps(false);
        choice.setTextColor(INK);
        choice.setTextSize(15);
        choice.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        choice.setMinWidth(0);
        choice.setMinimumWidth(0);
        choice.setMinHeight(dp(48));
        choice.setPadding(dp(8), 0, dp(4), 0);
        choice.setBackgroundTintList(null);
        choice.setBackground(new android.graphics.drawable.RippleDrawable(
                ColorStateList.valueOf(0x226738D4), null, shape(Color.WHITE, Color.WHITE, 10)));
        int selected = 0;
        for (int i = 0; i < APP_LANGUAGE_CODES.length; i++) {
            if (APP_LANGUAGE_CODES[i].equals(HearMeText.languagePreference())) selected = i;
        }
        choice.setText(appLanguageLabels()[selected] + " ▾");
        choice.setContentDescription(HearMeText.t("ภาษาแอป") + ": " + appLanguageLabels()[selected]);
        row.addView(choice, new LinearLayout.LayoutParams(0, -2, 0.58f));
        parent.addView(row, fullRow(0));
        final int checked = selected;
        choice.setOnClickListener(v -> {
            if (starting || internalRequestPending || switchingToMicrophone ||
                    internalStartDeadline > android.os.SystemClock.elapsedRealtime()) {
                Toast.makeText(this, HearMeText.t("กรุณารอให้ระบบพร้อมก่อน"), Toast.LENGTH_SHORT).show();
                return;
            }
            AlertDialog.Builder languageDialog = new AlertDialog.Builder(this);
            languageDialog.setTitle(HearMeText.t("ภาษาแอป"))
                    .setSingleChoiceItems(appLanguageAdapter(languageDialog.getContext()), checked, (dialog, which) -> {
                        dialog.dismiss();
                        String next = APP_LANGUAGE_CODES[which];
                        if (next.equals(HearMeText.languagePreference())) return;
                        HearMeText.setLanguage(this, next);
                        // Rebuild only the Activity. The running audio service is not stopped.
                        recreate();
                    })
                    .setNegativeButton(HearMeText.t("ยกเลิก"), null)
                    .show();
        });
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

    private void createTypingPanel(LinearLayout layout) {
        typingPanel = card(Color.WHITE, 0xFFC8BDFF, 20);
        typingPanel.setPadding(dp(8), dp(5), dp(8), dp(6));
        // Step 76.1: display only the typed reply inline, never a modal dialog.
        replyMessage = label("", Math.max(24, mainFontSize), INK, true);
        replyMessage.setBackground(shape(0xFFF0E9FF, 0xFFD5C9FA, 16));
        replyMessage.setPadding(dp(12), dp(8), dp(12), dp(8));
        replyMessage.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
        replyMessage.setMaxLines(3);
        replyMessage.setHorizontallyScrolling(false);
        replyMessage.setVerticalScrollBarEnabled(true);
        replyMessage.setMovementMethod(android.text.method.ScrollingMovementMethod.getInstance());
        replyMessage.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        replyMessage.setVisibility(View.GONE);
        LinearLayout.LayoutParams replyParams = new LinearLayout.LayoutParams(-1, -2);
        replyParams.bottomMargin = dp(6);
        typingPanel.addView(replyMessage, replyParams);
        LinearLayout entry = new LinearLayout(this);
        entry.setOrientation(LinearLayout.HORIZONTAL);
        entry.setGravity(Gravity.CENTER_VERTICAL);
        entry.setBackground(shape(Color.WHITE, 0xFFAD83F5, 20));
        replyInput = new android.widget.EditText(this);
        replyInput.setTextColor(INK);
        replyInput.setHintTextColor(0xFF77718E);
        replyInput.setTextSize(18);
        replyInput.setHint(HearMeText.t("พิมพ์ข้อความที่นี่"));
        replyInput.setContentDescription(HearMeText.t("พิมพ์ข้อความที่นี่"));
        replyInput.setBackgroundColor(Color.TRANSPARENT);
        replyInput.setPadding(dp(12), dp(6), dp(5), dp(6));
        replyInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        replyInput.setMinLines(1);
        replyInput.setMaxLines(3);
        replyInput.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(2000)});
        entry.addView(replyInput, new LinearLayout.LayoutParams(0, -2, 1f));
        Button send = replyAction(HearMeText.t("ส่ง"), true);
        send.setContentDescription(HearMeText.t("ส่ง"));
        entry.addView(send, new LinearLayout.LayoutParams(-2, dp(48)));
        typingPanel.addView(entry, fullRow(0));

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        Button speak = replyAction(HearMeText.t("พูด"), false);
        Button clear = replyAction(HearMeText.t("ล้างข้อความ"), false);
        actions.addView(speak, new LinearLayout.LayoutParams(0, dp(48), 1f));
        LinearLayout.LayoutParams clearParams = new LinearLayout.LayoutParams(0, dp(48), 1f);
        clearParams.setMarginStart(dp(6));
        actions.addView(clear, clearParams);
        typingPanel.addView(actions, fullRow(4));
        typingPanel.setVisibility(View.GONE);
        layout.addView(typingPanel, fullRow(2));

        send.setOnClickListener(v -> {
            String text = replyInput.getText().toString().trim();
            if (text.isEmpty()) return;
            lastReply = text;
            replyInput.setText("");
            hideReplyKeyboard();
            updateReplyMessage();
        });
        speak.setOnClickListener(v -> {
            String text = replyInput.getText().toString().trim();
            if (text.isEmpty()) text = lastReply;
            if (!text.isEmpty()) speakReply(text);
        });
        clear.setOnClickListener(v -> {
            replyInput.setText("");
            lastReply = "";
            updateReplyMessage();
            pendingSpokenReply = null;
            if (replyTts != null) replyTts.stop();
        });
    }

    private void updateReplyMessage() {
        if (replyMessage == null) return;
        replyMessage.setText(lastReply);
        replyMessage.scrollTo(0, 0);
        replyMessage.setVisibility(lastReply.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private Button replyAction(String text, boolean primary) {
        Button button = new Button(this);
        button.setText(text);
        button.setAllCaps(false);
        button.setTextSize(15);
        button.setTextColor(primary ? Color.WHITE : 0xFF5131B5);
        button.setMinWidth(0); button.setMinimumWidth(0);
        button.setMinHeight(0); button.setMinimumHeight(0);
        button.setPadding(dp(10), 0, dp(10), 0);
        button.setBackgroundTintList(null);
        button.setStateListAnimator(null);
        button.setBackground(new android.graphics.drawable.RippleDrawable(
                ColorStateList.valueOf(0x337B3FE4),
                shape(primary ? PURPLE : 0xFFEDE5FF, primary ? PURPLE : 0xFFD5C9FA, 18), null));
        return button;
    }

    private void hideReplyKeyboard() {
        if (replyInput == null) return;
        android.view.inputmethod.InputMethodManager ime = getSystemService(android.view.inputmethod.InputMethodManager.class);
        if (ime != null) ime.hideSoftInputFromWindow(replyInput.getWindowToken(), 0);
        replyInput.clearFocus();
    }

    private void setTypingOpen(boolean open, boolean showKeyboard) {
        if (typingPanel == null) return;
        if (open && options.getVisibility() == View.VISIBLE) setSettingsOpen(false);
        typingPanel.setVisibility(open ? View.VISIBLE : View.GONE);
        keyboardButton.setSelected(open);
        keyboardButton.setAlpha(open ? 0.78f : 1f);
        keyboardButton.setContentDescription(HearMeText.t(open ? "ปิดแป้นพิมพ์" : "แป้นพิมพ์"));
        if (!open) hideReplyKeyboard();
        else if (showKeyboard) {
            replyInput.requestFocus();
            replyInput.post(() -> {
                if (typingPanel.getVisibility() != View.VISIBLE || !replyInput.hasFocus()) return;
                android.view.inputmethod.InputMethodManager ime = getSystemService(android.view.inputmethod.InputMethodManager.class);
                if (ime != null) ime.showSoftInput(replyInput, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
            });
        }
    }

    private void speakReply(String text) {
        if (text.trim().isEmpty()) return;
        if (service != null && service.isListening()) {
            // Avoid feeding the synthesized reply back into the live microphone.
            showStatusMessage(HearMeText.t("กรุณาหยุดไมโครโฟนก่อนให้แอปพูด"));
            return;
        }
        if (replyTtsFailed) {
            showStatusMessage(HearMeText.t("ระบบอ่านออกเสียงไม่พร้อม"));
            return;
        }
        if (replyTts == null) {
            pendingSpokenReply = text;
            replyTts = new android.speech.tts.TextToSpeech(this, result -> uiHandler.post(() -> {
                if (activityDestroyed) return;
                replyTtsReady = result == android.speech.tts.TextToSpeech.SUCCESS;
                replyTtsFailed = !replyTtsReady;
                String pending = pendingSpokenReply;
                pendingSpokenReply = null;
                if (replyTtsReady && pending != null) speakReply(pending);
                else if (replyTtsFailed && pending != null) showStatusMessage(HearMeText.t("ระบบอ่านออกเสียงไม่พร้อม"));
            }));
            return;
        }
        if (!replyTtsReady) { pendingSpokenReply = text; return; }
        // Use the selected speech language and a locally installed voice only.
        java.util.Locale locale = java.util.Locale.forLanguageTag(LANGUAGES[safeIndex(languageSpinner.getSelectedItemPosition())][1]);
        try {
            java.util.Set<android.speech.tts.Voice> voices = replyTts.getVoices();
            android.speech.tts.Voice chosen = null;
            if (voices != null) for (android.speech.tts.Voice voice : voices) {
                if (voice.isNetworkConnectionRequired()
                        || (voice.getFeatures() != null && voice.getFeatures().contains(android.speech.tts.TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED))
                        || !voice.getLocale().getLanguage().equals(locale.getLanguage())) continue;
                if (chosen == null || voice.getLocale().equals(locale)) chosen = voice;
                if (voice.getLocale().equals(locale)) break;
            }
            if (chosen == null || replyTts.setVoice(chosen) != android.speech.tts.TextToSpeech.SUCCESS) {
                showStatusMessage(HearMeText.t("กรุณาติดตั้งเสียงอ่านภาษานี้ในโทรศัพท์"));
                return;
            }
            replyTts.setAudioAttributes(new android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH).build());
            if (replyTts.speak(text, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null,
                    "voxsila-reply-" + android.os.SystemClock.elapsedRealtime()) == android.speech.tts.TextToSpeech.ERROR)
                showStatusMessage(HearMeText.t("ระบบอ่านออกเสียงไม่พร้อม"));
        } catch (RuntimeException error) {
            showStatusMessage(HearMeText.t("ระบบอ่านออกเสียงไม่พร้อม"));
        }
    }

    private void addControl(LinearLayout row, Button button, int size) {
        android.widget.FrameLayout slot = new android.widget.FrameLayout(this);
        row.addView(slot, new LinearLayout.LayoutParams(0, -2, 1f));
        android.widget.FrameLayout.LayoutParams p =
                new android.widget.FrameLayout.LayoutParams(dp(size), dp(size), Gravity.CENTER);
        slot.addView(button, p);
    }

    private GradientDrawable controlCircle(int[] colors, int border) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR, colors);
        d.setShape(GradientDrawable.OVAL);
        d.setStroke(dp(3), border);
        return d;
    }

    private void styleIconControl(Button button, String description, int size, int kind) {
        int[][] states = { new int[]{-android.R.attr.state_enabled}, new int[]{} };
        int[] active = kind == 1 ? new int[]{0xFFC45BFA, 0xFF5324E7, 0xFF009CDC}
                : kind == 0 ? new int[]{0xFF8F51F3, 0xFF2C3DE1, 0xFF00B5D9}
                : new int[]{0xFFB187F7, 0xFF6542D4};
        android.graphics.drawable.StateListDrawable bg = new android.graphics.drawable.StateListDrawable();
        bg.addState(states[0], controlCircle(new int[]{0xFFE8D8FA, 0xFFBEB1E9}, 0xFFFFFFFF));
        bg.addState(states[1], controlCircle(active, 0xFFFFFFFF));
        button.setBackgroundTintList(null);
        button.setBackground(new android.graphics.drawable.RippleDrawable(
                ColorStateList.valueOf(0x35FFFFFF), bg,
                controlCircle(new int[]{Color.WHITE, Color.WHITE}, Color.WHITE)));
        button.setStateListAnimator(null);
        button.setElevation(dp(6));
        button.setText("");
        button.setAllCaps(false);
        button.setPadding(0,0,0,0);
        button.setMinHeight(0); button.setMinimumHeight(0);
        button.setMinWidth(0); button.setMinimumWidth(0);
        button.setContentDescription(description);
        button.setTooltipText(description);
    }

    private final class IconControl extends Button {
        private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int kind;
        IconControl(Context context, int kind) { super(context); this.kind = kind; }
        @Override protected void onDraw(Canvas c) {
            super.onDraw(c);
            float side = Math.min(getWidth(), getHeight());
            if (side <= 0) return;
            c.save();
            c.translate((getWidth()-side)/2f, (getHeight()-side)/2f);
            c.scale(side/100f, side/100f);
            ink.setColor(isEnabled() ? Color.WHITE : 0xFF8582A7);
            ink.setStyle(Paint.Style.FILL);
            if (kind == 1) {
                Path p = new Path();
                p.moveTo(39,29); p.lineTo(72,50); p.lineTo(39,71); p.close();
                c.drawPath(p,ink);
            } else if (kind == 2) {
                c.drawRoundRect(new RectF(34,34,66,66),5,5,ink);
            } else if (kind == 3) {
                ink.setStyle(Paint.Style.STROKE);
                ink.setStrokeWidth(4.5f);
                c.drawRoundRect(new RectF(19,27,81,73),8,8,ink);
                ink.setStyle(Paint.Style.FILL);
                for (int row=0; row<2; row++) {
                    for (int col=0; col<5; col++) {
                        float x=29+col*10, y=37+row*10;
                        c.drawRoundRect(new RectF(x,y,x+5,y+5),1.4f,1.4f,ink);
                    }
                }
                c.drawRoundRect(new RectF(34,58,66,63),2,2,ink);
            } else {
                ink.setStyle(Paint.Style.STROKE);
                ink.setStrokeWidth(4.5f);
                ink.setStrokeJoin(Paint.Join.ROUND);
                Path bubble = new Path();
                bubble.addRoundRect(new RectF(20,25,80,67),10,10,Path.Direction.CW);
                c.drawPath(bubble,ink);
                Path tail = new Path();
                tail.moveTo(32,66); tail.lineTo(32,76); tail.lineTo(45,66);
                c.drawPath(tail,ink);
                ink.setStyle(Paint.Style.FILL);
                ink.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));
                ink.setTextAlign(Paint.Align.CENTER);
                ink.setTextSize(26);
                c.drawText("CC",50,55,ink);
            }
            c.restore();
        }
        @Override protected void drawableStateChanged() {
            super.drawableStateChanged();
            invalidate();
        }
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
        spinner.setPopupBackgroundDrawable(shape(Color.WHITE, 0xFFD5C9FA, 12));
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
                    new int[]{0xFFEDE5FF, 0xFFFCFAFF, 0xFFE1F5FF}, null, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, paint);
            paint.setShader(null);
            float top = dp(150), bottom = dp(132);
            paint.setShader(new LinearGradient(0,0,w*.5f,top,
                    new int[]{0xFFD2B6FA,0xFFE0DCFF,0xFFD2F3FC},null,Shader.TileMode.CLAMP));
            path.reset(); path.moveTo(0, 0); path.lineTo(w * .53f, 0);
            path.cubicTo(w * .35f, top * .1f, w * .15f, top, 0, top * .65f);
            path.close(); canvas.drawPath(path, paint);
            paint.setShader(null);
            paint.setShader(new LinearGradient(0, h - bottom, w, h,
                    new int[]{0xFFC69BF9, 0xFFB4C8FF, 0xFF81EAF9}, null, Shader.TileMode.CLAMP));
            path.reset(); path.moveTo(0, h); path.lineTo(0, h - bottom);
            path.cubicTo(w * .25f, h - bottom * .2f, w * .65f, h - bottom * 1.4f, w, h - bottom * .6f);
            path.lineTo(w, h); path.close(); canvas.drawPath(path, paint);
            paint.setShader(new LinearGradient(0,h,w,h-bottom,
                    new int[]{0xFF9D4CF2,0xFF5078F0,0xFF08CBEF},null,Shader.TileMode.CLAMP));
            path.reset(); path.moveTo(0,h); path.lineTo(0,h-bottom*.28f);
            path.cubicTo(w*.32f,h-bottom*.02f,w*.62f,h+bottom*.04f,w,h-bottom*.55f);
            path.lineTo(w,h); path.close(); canvas.drawPath(path,paint);
            paint.setShader(null);
        }
    }

    private final class WaveGlyph extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float[] heights = {10,21,29,21,10};
        WaveGlyph(Context context) { super(context); }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float side = Math.min(getWidth(),getHeight());
            canvas.save();
            canvas.translate((getWidth()-side)/2f,(getHeight()-side)/2f);
            canvas.scale(side/32f,side/32f);
            paint.setColor(0xFF8627EF);
            for (int i=0;i<heights.length;i++) {
                float x=2+i*6, hh=heights[i]/2;
                canvas.drawRoundRect(new RectF(x,16-hh,x+4,16+hh),2,2,paint);
            }
            canvas.restore();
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
                status.setText(HearMeText.t("กำลังเปลี่ยนเป็นไมโครโฟน..."));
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
            status.setText(HearMeText.t("พร้อมรับเสียงไมโครโฟน"));
            captions.setText("");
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
            status.setText(HearMeText.status(InternalAudioService.getCaptureStatus()));
            String text = InternalAudioService.getCaptionText();
            String visible = text.isEmpty() ? HearMeText.t("กำลังรอซับจากเสียงภายในเครื่อง...") : text;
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
            status.setText(HearMeText.status(InternalAudioService.getCaptureStatus()));
            String text = InternalAudioService.getCaptionText();
            if (!text.isEmpty()) captions.setText(text);
        }
        if (!internalActive) shownLanguageConfig = null;
        boolean internalBusy = internalActive || internalRequestPending || internalStartDeadline > now;
        boolean idle = connected && !listening && !starting && !internalBusy;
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
                    Toast.makeText(this,HearMeText.t("ภาษานี้ยังไม่รองรับ"),Toast.LENGTH_SHORT).show();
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
        status.setText(HearMeText.t("กำลังเริ่มรับเสียง..."));
        try {
            startForegroundService(intent);
        } catch (RuntimeException e) {
            starting = false;
            showStatusMessage(HearMeText.t("เปิดบริการรับเสียงไม่ได้: ") + e.getClass().getSimpleName());
            refreshButtons();
        }
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == MIC_REQUEST) {
            boolean granted = grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            showStatusMessage(granted ? HearMeText.t("อนุญาตแล้ว กรุณากดเริ่มรับเสียงอีกครั้ง") : HearMeText.t("กรุณาอนุญาตไมโครโฟนก่อนรับเสียง"));
        } else if (requestCode == INTERNAL_MIC_REQUEST || requestCode == INTERNAL_NOTIFICATION_REQUEST) {
            showStatusMessage(HearMeText.t("กรุณากดเริ่มอีกครั้งเพื่อทดสอบเสียงภายในเครื่อง"));
        } else if (requestCode == NOTIFICATION_REQUEST) {
            showStatusMessage(HearMeText.t("กรุณากดเริ่มรับเสียงอีกครั้ง"));
        }
    }

    private void requestInternalAudio() {
        if (service == null || starting || service.isListening() || internalRequestPending || InternalAudioService.isCaptureActive()) {
            showStatusMessage(HearMeText.t("กรุณาหยุดระบบเดิมก่อนเริ่มทดสอบ"));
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
            showStatusMessage(HearMeText.t("Whisper Tiny ยังไม่รองรับภาษาเสียงนี้ กรุณาเลือกภาษาอื่น"));
            return;
        }
        MediaProjectionManager manager = getSystemService(MediaProjectionManager.class);
        internalRequestPending = true;
        refreshButtons();
        try {
            startActivityForResult(manager.createScreenCaptureIntent(), INTERNAL_AUDIO_REQUEST);
        } catch (RuntimeException e) {
            internalRequestPending = false;
            showStatusMessage(HearMeText.t("เปิดหน้าขออนุญาตจับเสียงไม่ได้"));
            refreshButtons();
        }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != INTERNAL_AUDIO_REQUEST) return;
        internalRequestPending = false;
        if (resultCode != RESULT_OK || data == null) {
            showStatusMessage(HearMeText.t("ยกเลิกการทดสอบเสียงภายในเครื่อง"));
            refreshButtons();
            return;
        }
        if (service == null || starting) {
            showStatusMessage(HearMeText.t("ระบบยังไม่พร้อม กรุณากดเริ่มใหม่"));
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
            status.setText(HearMeText.t("กำลังเตรียมจับเสียงภายในเครื่อง..."));
            captions.setText(HearMeText.t("กำลังเตรียม AI ถอดเสียงภายในเครื่อง..."));
            startForegroundService(intent);
        } catch (RuntimeException e) {
            internalStartDeadline = 0;
            showStatusMessage(HearMeText.t("เริ่มทดสอบไม่ได้: ") + e.getClass().getSimpleName());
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
            if (!InternalAudioService.showFloatingCaption()) showStatusMessage(HearMeText.t("เปิดซับลอยไม่ได้ กรุณาเริ่มรับเสียงก่อน"));
            return;
        }
        if (service == null || !service.showFloatingWindow()) {
            showStatusMessage(HearMeText.t("ไม่สามารถเปิดหน้าต่างลอยได้"));
        }
    }

    @Override protected void onSaveInstanceState(Bundle outState) {
        String text = internalMode() ? InternalAudioService.getCaptionText() : (service == null ? savedText : service.getText());
        // Limit the saved UI snapshot to avoid oversized Android state transactions.
        if (text.length() > 50000) text = text.substring(text.length() - 50000);
        outState.putString("saved_transcript", text);
        if (replyInput != null) outState.putString("reply_draft", replyInput.getText().toString());
        outState.putString("reply_last", lastReply);
        outState.putBoolean("typing_open", typingPanel != null && typingPanel.getVisibility() == View.VISIBLE);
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
        activityDestroyed = true;
        if (replyTts != null) { replyTts.stop(); replyTts.shutdown(); replyTts = null; }
        if (service != null) service.clearListener(listener);
        if (bound) { unbindService(connection); bound = false; }
        service = null;
        // Do not stop the active service during rotation or when leaving the screen.
        super.onDestroy();
    }
}

// Localize UI messages only. Never translate recognition results here.
final class HearMeText {
    private static final java.util.Map<String,String[]> TEXT = new java.util.HashMap<>();
    private static final String[] EXTRA_CODES = {"vi", "id", "ms", "es", "fr", "de", "pt", "ru", "it", "tr", "nl", "pl", "uk", "ar", "hi", "bn", "tl", "sv", "ta", "ur"};
    private static final java.util.Map<String,String[]> EXTRA_TEXT = new java.util.HashMap<>();
    private static volatile String appLanguage = "auto";
    static {
        put("แป้นพิมพ์", "Keyboard", "キーボード", "키보드", "键盘");
        put("ปิดแป้นพิมพ์", "Close keyboard", "キーボードを閉じる", "키보드 닫기", "关闭键盘");
        put("พิมพ์ข้อความที่นี่", "Type a message", "メッセージを入力", "메시지 입력", "输入消息");
        put("ส่ง", "Send", "送信", "보내기", "发送");
        put("พูด", "Speak", "読み上げ", "읽어주기", "朗读");
        put("ล้างข้อความ", "Clear message", "消去", "지우기", "清除消息");
        put("ข้อความของคุณ", "Your message", "あなたのメッセージ", "내 메시지", "你的消息");
        put("กรุณาหยุดไมโครโฟนก่อนให้แอปพูด", "Stop the microphone before speaking.", "読み上げる前にマイクを停止してください。", "읽기 전에 마이크를 중지하세요.", "朗读前请停止麦克风。");
        put("ระบบอ่านออกเสียงไม่พร้อม", "Text-to-speech is unavailable.", "読み上げ機能を利用できません。", "음성 읽기를 사용할 수 없습니다.", "语音朗读不可用。");
        put("กรุณาติดตั้งเสียงอ่านภาษานี้ในโทรศัพท์", "Install an offline voice for this language on your phone.", "この言語のオフライン音声をインストールしてください。", "이 언어의 오프라인 음성을 설치하세요.", "请在手机上安装该语言的离线语音。");
        putExtra("แป้นพิมพ์", "Bàn phím", "Papan ketik", "Papan kekunci", "Teclado", "Clavier", "Tastatur", "Teclado", "Клавиатура", "Tastiera", "Klavye", "Toetsenbord", "Klawiatura", "Клавіатура", "لوحة المفاتيح", "कीबोर्ड", "কিবোর্ড", "Keyboard", "Tangentbord", "விசைப்பலகை", "کی بورڈ");
        putExtra("ปิดแป้นพิมพ์", "Đóng bàn phím", "Tutup papan ketik", "Tutup papan kekunci", "Cerrar teclado", "Fermer le clavier", "Tastatur schließen", "Fechar teclado", "Закрыть клавиатуру", "Chiudi tastiera", "Klavyeyi kapat", "Toetsenbord sluiten", "Zamknij klawiaturę", "Закрити клавіатуру", "إغلاق لوحة المفاتيح", "कीबोर्ड बंद करें", "কিবোর্ড বন্ধ করুন", "Isara ang keyboard", "Stäng tangentbordet", "விசைப்பலகையை மூடு", "کی بورڈ بند کریں");
        putExtra("พิมพ์ข้อความที่นี่", "Nhập tin nhắn", "Ketik pesan", "Taip mesej", "Escribe un mensaje", "Écrire un message", "Nachricht eingeben", "Digite uma mensagem", "Введите сообщение", "Scrivi un messaggio", "Mesaj yaz", "Typ een bericht", "Wpisz wiadomość", "Введіть повідомлення", "اكتب رسالة", "संदेश लिखें", "বার্তা লিখুন", "Mag-type ng mensahe", "Skriv ett meddelande", "செய்தியை உள்ளிடவும்", "پیغام لکھیں");
        putExtra("ส่ง", "Gửi", "Kirim", "Hantar", "Enviar", "Envoyer", "Senden", "Enviar", "Отправить", "Invia", "Gönder", "Versturen", "Wyślij", "Надіслати", "إرسال", "भेजें", "পাঠান", "Ipadala", "Skicka", "அனுப்பு", "بھیجیں");
        putExtra("พูด", "Đọc to", "Bacakan", "Baca kuat", "Leer", "Lire", "Vorlesen", "Ler", "Озвучить", "Leggi", "Seslendir", "Voorlezen", "Odczytaj", "Озвучити", "قراءة", "पढ़ें", "পড়ে শোনান", "Basahin", "Läs upp", "படித்துக் காட்டு", "پڑھیں");
        putExtra("ล้างข้อความ", "Xóa tin nhắn", "Hapus pesan", "Padam mesej", "Borrar", "Effacer", "Löschen", "Limpar", "Очистить", "Cancella", "Temizle", "Wissen", "Wyczyść", "Очистити", "مسح الرسالة", "मिटाएँ", "মুছুন", "Burahin", "Rensa", "அழி", "صاف کریں");
        putExtra("ข้อความของคุณ", "Tin nhắn của bạn", "Pesan Anda", "Mesej anda", "Tu mensaje", "Votre message", "Deine Nachricht", "Sua mensagem", "Ваше сообщение", "Il tuo messaggio", "Mesajınız", "Je bericht", "Twoja wiadomość", "Ваше повідомлення", "رسالتك", "आपका संदेश", "আপনার বার্তা", "Iyong mensahe", "Ditt meddelande", "உங்கள் செய்தி", "آپ کا پیغام");
        putExtra("ภาษาแอป", "Ngôn ngữ ứng dụng", "Bahasa aplikasi", "Bahasa aplikasi", "Idioma de la aplicación", "Langue de l’application", "App-Sprache", "Idioma do aplicativo", "Язык приложения", "Lingua dell’app", "Uygulama dili", "App-taal", "Język aplikacji", "Мова застосунку", "لغة التطبيق", "ऐप की भाषा", "অ্যাপের ভাষা", "Wika ng app", "Appspråk", "செயலி மொழி", "ایپ کی زبان");
        putExtra("ตามภาษาของเครื่อง", "Theo hệ thống", "Ikuti sistem", "Ikut sistem", "Predeterminado del sistema", "Langue du système", "Systemsprache", "Idioma do sistema", "Язык системы", "Lingua di sistema", "Sistem dili", "Systeemtaal", "Język systemu", "Мова системи", "لغة النظام", "सिस्टम की भाषा", "সিস্টেমের ভাষা", "Wika ng system", "Systemspråk", "சாதன மொழி", "سسٹم کی زبان");
        putExtra("ตัวช่วยสื่อสารสำหรับทุกคน", "Giao tiếp cho mọi người", "Komunikasi untuk semua", "Komunikasi untuk semua", "Comunicación para todos", "Communication pour tous", "Kommunikation für alle", "Comunicação para todos", "Общение для всех", "Comunicazione per tutti", "Herkes için iletişim", "Communicatie voor iedereen", "Komunikacja dla wszystkich", "Спілкування для всіх", "التواصل للجميع", "सभी के लिए संवाद", "সবার জন্য যোগাযোগ", "Komunikasyon para sa lahat", "Kommunikation för alla", "அனைவருக்கும் தொடர்பு", "سب کے لیے رابطہ");
        putExtra("ตั้งค่า", "Cài đặt", "Pengaturan", "Tetapan", "Ajustes", "Paramètres", "Einstellungen", "Configurações", "Настройки", "Impostazioni", "Ayarlar", "Instellingen", "Ustawienia", "Налаштування", "الإعدادات", "सेटिंग्स", "সেটিংস", "Mga setting", "Inställningar", "அமைப்புகள்", "ترتیبات");
        putExtra("ปิดการตั้งค่า", "Đóng cài đặt", "Tutup pengaturan", "Tutup tetapan", "Cerrar ajustes", "Fermer les paramètres", "Einstellungen schließen", "Fechar configurações", "Закрыть настройки", "Chiudi impostazioni", "Ayarları kapat", "Instellingen sluiten", "Zamknij ustawienia", "Закрити налаштування", "إغلاق الإعدادات", "सेटिंग्स बंद करें", "সেটিংস বন্ধ করুন", "Isara ang mga setting", "Stäng inställningar", "அமைப்புகளை மூடு", "ترتیبات بند کریں");
        putExtra("ไมโครโฟน", "Micrô", "Mikrofon", "Mikrofon", "Micrófono", "Microphone", "Mikrofon", "Microfone", "Микрофон", "Microfono", "Mikrofon", "Microfoon", "Mikrofon", "Мікрофон", "الميكروفون", "माइक्रोफ़ोन", "মাইক্রোফোন", "Mikropono", "Mikrofon", "மைக்ரோஃபோன்", "مائیکروفون");
        putExtra("ภายในเครื่อง", "Âm thanh thiết bị", "Audio perangkat", "Audio peranti", "Audio del dispositivo", "Audio de l’appareil", "Geräteaudio", "Áudio do dispositivo", "Звук устройства", "Audio del dispositivo", "Cihaz sesi", "Apparaataudio", "Dźwięk urządzenia", "Звук пристрою", "صوت الجهاز", "डिवाइस का ऑडियो", "ডিভাইসের অডিও", "Audio ng device", "Enhetsljud", "சாதன ஒலி", "ڈیوائس کی آواز");
        putExtra("แหล่งเสียง", "Nguồn âm thanh", "Sumber audio", "Sumber audio", "Fuente de audio", "Source audio", "Audioquelle", "Fonte de áudio", "Источник звука", "Sorgente audio", "Ses kaynağı", "Audiobron", "Źródło dźwięku", "Джерело звуку", "مصدر الصوت", "ऑडियो स्रोत", "অডিও উৎস", "Pinagmulan ng audio", "Ljudkälla", "ஒலி மூலம்", "آواز کا ذریعہ");
        putExtra("ภาษาเสียง", "Ngôn ngữ nói", "Bahasa lisan", "Bahasa pertuturan", "Idioma hablado", "Langue parlée", "Gesprochene Sprache", "Idioma falado", "Язык речи", "Lingua parlata", "Konuşma dili", "Gesproken taal", "Język mowy", "Мова мовлення", "لغة الكلام", "बोली जाने वाली भाषा", "কথার ভাষা", "Wikang sinasalita", "Talat språk", "பேச்சு மொழி", "بولی جانے والی زبان");
        putExtra("ภาษาซับ", "Ngôn ngữ phụ đề", "Bahasa takarir", "Bahasa sari kata", "Idioma de subtítulos", "Langue des sous-titres", "Untertitelsprache", "Idioma das legendas", "Язык субтитров", "Lingua dei sottotitoli", "Altyazı dili", "Ondertitelingstaal", "Język napisów", "Мова субтитрів", "لغة الترجمة النصية", "उपशीर्षक की भाषा", "সাবটাইটেলের ভাষা", "Wika ng subtitle", "Undertextspråk", "வசன மொழி", "سب ٹائٹل کی زبان");
        putExtra("แสดงต้นฉบับและคำแปล", "Hiện bản gốc và bản dịch", "Tampilkan teks asli dan terjemahan", "Papar teks asal dan terjemahan", "Mostrar original y traducción", "Afficher l’original et la traduction", "Original und Übersetzung anzeigen", "Mostrar original e tradução", "Показать оригинал и перевод", "Mostra originale e traduzione", "Orijinali ve çeviriyi göster", "Toon origineel en vertaling", "Pokaż oryginał i tłumaczenie", "Показати оригінал і переклад", "عرض النص الأصلي والترجمة", "मूल और अनुवाद दिखाएँ", "মূল লেখা ও অনুবাদ দেখান", "Ipakita ang orihinal at salin", "Visa original och översättning", "அசல் மற்றும் மொழிபெயர்ப்பைக் காட்டு", "اصل متن اور ترجمہ دکھائیں");
        putExtra("ขนาดตัวอักษร", "Cỡ chữ", "Ukuran teks", "Saiz teks", "Tamaño del texto", "Taille du texte", "Textgröße", "Tamanho do texto", "Размер текста", "Dimensione testo", "Metin boyutu", "Tekstgrootte", "Rozmiar tekstu", "Розмір тексту", "حجم النص", "टेक्स्ट का आकार", "লেখার আকার", "Laki ng teksto", "Textstorlek", "எழுத்து அளவு", "متن کا سائز");
        putExtra("ข้อความจากเสียงพูด", "Bản chép lời", "Transkrip", "Transkrip", "Transcripción", "Transcription", "Transkript", "Transcrição", "Расшифровка", "Trascrizione", "Konuşma dökümü", "Transcriptie", "Transkrypcja", "Транскрипція", "النص المفرغ", "प्रतिलेख", "কথার লিখিত রূপ", "Transkripsiyon", "Transkription", "பேச்சுப் பதிவு", "تحریری نقل");
        putExtra("ข้อความจากเสียงพูดจะแสดงที่นี่", "Lời nói sẽ hiện ở đây", "Ucapan muncul di sini", "Pertuturan dipaparkan di sini", "El texto aparecerá aquí", "Le texte apparaîtra ici", "Gesprochener Text erscheint hier", "A fala aparecerá aqui", "Речь появится здесь", "Il parlato apparirà qui", "Konuşma burada görünecek", "Spraak verschijnt hier", "Mowa pojawi się tutaj", "Мовлення з’явиться тут", "سيظهر الكلام هنا", "बोली गई बात यहाँ दिखेगी", "কথা এখানে দেখা যাবে", "Lalabas dito ang sinasabi", "Tal visas här", "பேச்சு இங்கே தோன்றும்", "بولی گئی بات یہاں ظاہر ہوگی");
        putExtra("▶  เริ่ม", "▶  Bắt đầu", "▶  Mulai", "▶  Mula", "▶  Iniciar", "▶  Démarrer", "▶  Starten", "▶  Iniciar", "▶  Начать", "▶  Avvia", "▶  Başlat", "▶  Start", "▶  Rozpocznij", "▶  Почати", "▶  بدء", "▶  शुरू करें", "▶  শুরু করুন", "▶  Simulan", "▶  Starta", "▶  தொடங்கு", "▶  شروع کریں");
        putExtra("■  หยุด", "■  Dừng", "■  Berhenti", "■  Henti", "■  Detener", "■  Arrêter", "■  Stoppen", "■  Parar", "■  Остановить", "■  Ferma", "■  Durdur", "■  Stop", "■  Zatrzymaj", "■  Зупинити", "■  إيقاف", "■  रोकें", "■  থামান", "■  Ihinto", "■  Stoppa", "■  நிறுத்து", "■  روکیں");
        putExtra("เปิดซับหน้าจอลอย", "Phụ đề nổi", "Takarir mengambang", "Sari kata terapung", "Subtítulos flotantes", "Sous-titres flottants", "Schwebende Untertitel", "Legendas flutuantes", "Плавающие субтитры", "Sottotitoli mobili", "Yüzen altyazılar", "Zwevende ondertitels", "Pływające napisy", "Плаваючі субтитри", "ترجمة نصية عائمة", "फ़्लोटिंग कैप्शन", "ভাসমান ক্যাপশন", "Lumulutang na caption", "Flytande undertexter", "மிதக்கும் வசனங்கள்", "تیرتے ہوئے کیپشن");
        putExtra("ปิดซับหน้าจอลอย", "Đóng phụ đề nổi", "Tutup takarir mengambang", "Tutup sari kata terapung", "Cerrar subtítulos flotantes", "Fermer les sous-titres flottants", "Schwebende Untertitel schließen", "Fechar legendas flutuantes", "Закрыть плавающие субтитры", "Chiudi sottotitoli mobili", "Yüzen altyazıları kapat", "Sluit zwevende ondertitels", "Zamknij pływające napisy", "Закрити плаваючі субтитри", "إغلاق الترجمة العائمة", "फ़्लोटिंग कैप्शन बंद करें", "ভাসমান ক্যাপশন বন্ধ করুন", "Isara ang lumulutang na caption", "Stäng flytande undertexter", "மிதக்கும் வசனங்களை மூடு", "تیرتے کیپشن بند کریں");
        putExtra("ลากเพื่อย้ายตำแหน่งซับ", "Kéo để di chuyển phụ đề", "Seret untuk memindahkan takarir", "Seret untuk mengalihkan sari kata", "Arrastra para mover los subtítulos", "Faites glisser pour déplacer les sous-titres", "Untertitel zum Verschieben ziehen", "Arraste para mover as legendas", "Перетащите для перемещения субтитров", "Trascina per spostare i sottotitoli", "Altyazıları taşımak için sürükleyin", "Sleep om ondertitels te verplaatsen", "Przeciągnij, aby przesunąć napisy", "Перетягніть, щоб перемістити субтитри", "اسحب لتحريك الترجمة النصية", "कैप्शन खिसकाने के लिए खींचें", "ক্যাপশন সরাতে টানুন", "I-drag para ilipat ang caption", "Dra för att flytta undertexter", "வசனங்களை நகர்த்த இழுக்கவும்", "کیپشن منتقل کرنے کے لیے گھسیٹیں");
        putExtra("ความทึบพื้นหลัง", "Độ mờ nền", "Opasitas latar", "Kelegapan latar", "Opacidad del fondo", "Opacité de l’arrière-plan", "Hintergrunddeckkraft", "Opacidade do fundo", "Непрозрачность фона", "Opacità sfondo", "Arka plan opaklığı", "Achtergronddekking", "Krycie tła", "Непрозорість тла", "عتامة الخلفية", "पृष्ठभूमि की अपारदर्शिता", "পটভূমির অস্বচ্ছতা", "Opacity ng background", "Bakgrundens opacitet", "பின்னணி ஒளிபுகாமை", "پس منظر کی غیر شفافیت");
        putExtra("ยกเลิก", "Hủy", "Batal", "Batal", "Cancelar", "Annuler", "Abbrechen", "Cancelar", "Отмена", "Annulla", "İptal", "Annuleren", "Anuluj", "Скасувати", "إلغاء", "रद्द करें", "বাতিল", "Kanselahin", "Avbryt", "ரத்து செய்", "منسوخ کریں");
        putExtra("เปลี่ยน", "Đổi", "Ubah", "Tukar", "Cambiar", "Modifier", "Ändern", "Alterar", "Изменить", "Cambia", "Değiştir", "Wijzigen", "Zmień", "Змінити", "تغيير", "बदलें", "পরিবর্তন করুন", "Baguhin", "Ändra", "மாற்று", "تبدیل کریں");
        putExtra("กำลังรอเสียงพูด...", "Đang chờ lời nói…", "Menunggu ucapan…", "Menunggu pertuturan…", "Esperando voz…", "En attente de parole…", "Warte auf Sprache…", "Aguardando fala…", "Ожидание речи…", "In attesa del parlato…", "Konuşma bekleniyor…", "Wachten op spraak…", "Oczekiwanie na mowę…", "Очікування мовлення…", "في انتظار الكلام…", "बोलने की प्रतीक्षा…", "কথার অপেক্ষায়…", "Naghihintay ng pagsasalita…", "Väntar på tal…", "பேச்சுக்காகக் காத்திருக்கிறது…", "گفتگو کا انتظار…");
        putExtra("กำลังรอซับ...", "Đang chờ phụ đề…", "Menunggu takarir…", "Menunggu sari kata…", "Esperando subtítulos…", "En attente de sous-titres…", "Warte auf Untertitel…", "Aguardando legendas…", "Ожидание субтитров…", "In attesa dei sottotitoli…", "Altyazılar bekleniyor…", "Wachten op ondertitels…", "Oczekiwanie na napisy…", "Очікування субтитрів…", "في انتظار الترجمة النصية…", "कैप्शन की प्रतीक्षा…", "ক্যাপশনের অপেক্ষায়…", "Naghihintay ng caption…", "Väntar på undertexter…", "வசனங்களுக்காகக் காத்திருக்கிறது…", "کیپشن کا انتظار…");
        putExtra("พร้อมรับเสียงไมโครโฟน", "Micrô sẵn sàng", "Mikrofon siap", "Mikrofon sedia", "Micrófono listo", "Microphone prêt", "Mikrofon bereit", "Microfone pronto", "Микрофон готов", "Microfono pronto", "Mikrofon hazır", "Microfoon gereed", "Mikrofon gotowy", "Мікрофон готовий", "الميكروفون جاهز", "माइक्रोफ़ोन तैयार", "মাইক্রোফোন প্রস্তুত", "Handa ang mikropono", "Mikrofon klar", "மைக்ரோஃபோன் தயார்", "مائیکروفون تیار");
        putExtra("พร้อมรับเสียงภายในเครื่อง", "Âm thanh thiết bị sẵn sàng", "Audio perangkat siap", "Audio peranti sedia", "Audio del dispositivo listo", "Audio de l’appareil prêt", "Geräteaudio bereit", "Áudio do dispositivo pronto", "Звук устройства готов", "Audio del dispositivo pronto", "Cihaz sesi hazır", "Apparaataudio gereed", "Dźwięk urządzenia gotowy", "Звук пристрою готовий", "صوت الجهاز جاهز", "डिवाइस ऑडियो तैयार", "ডিভাইসের অডিও প্রস্তুত", "Handa ang audio ng device", "Enhetsljud klart", "சாதன ஒலி தயார்", "ڈیوائس کی آواز تیار");
        putExtra("กำลังแปลข้อความ...", "Đang dịch…", "Menerjemahkan…", "Menterjemah…", "Traduciendo…", "Traduction en cours…", "Wird übersetzt…", "Traduzindo…", "Перевод…", "Traduzione in corso…", "Çevriliyor…", "Bezig met vertalen…", "Tłumaczenie…", "Переклад…", "جارٍ الترجمة…", "अनुवाद हो रहा है…", "অনুবাদ হচ্ছে…", "Nagsasalin…", "Översätter…", "மொழிபெயர்க்கிறது…", "ترجمہ ہو رہا ہے…");
        putExtra("กำลังเชื่อมต่อระบบรับเสียง...", "Đang kết nối dịch vụ âm thanh…", "Menghubungkan layanan audio…", "Menyambung perkhidmatan audio…", "Conectando con el servicio de audio…", "Connexion au service audio…", "Verbindung zum Audiodienst…", "Conectando ao serviço de áudio…", "Подключение к аудиослужбе…", "Connessione al servizio audio…", "Ses hizmetine bağlanılıyor…", "Verbinden met audioservice…", "Łączenie z usługą audio…", "Підключення до аудіослужби…", "جارٍ الاتصال بخدمة الصوت…", "ऑडियो सेवा से जुड़ रहे हैं…", "অডিও সেবায় সংযোগ হচ্ছে…", "Kumokonekta sa serbisyo ng audio…", "Ansluter till ljudtjänst…", "ஒலி சேவையுடன் இணைகிறது…", "آڈیو سروس سے رابطہ ہو رہا ہے…");
        putExtra("กำลังเริ่มรับเสียง...", "Đang bắt đầu thu âm…", "Memulai perekaman audio…", "Memulakan tangkapan audio…", "Iniciando captura de audio…", "Démarrage de la capture audio…", "Audioaufnahme startet…", "Iniciando captura de áudio…", "Запуск захвата звука…", "Avvio acquisizione audio…", "Ses yakalama başlatılıyor…", "Audio-opname starten…", "Rozpoczynanie przechwytywania dźwięku…", "Запуск захоплення звуку…", "جارٍ بدء التقاط الصوت…", "ऑडियो कैप्चर शुरू हो रहा है…", "অডিও ধারণ শুরু হচ্ছে…", "Sinisimulan ang pagkuha ng audio…", "Startar ljudinsamling…", "ஒலிப் பதிவு தொடங்குகிறது…", "آواز ریکارڈ کرنا شروع ہو رہا ہے…");
        putExtra("หยุดรับเสียง", "Dừng thu âm", "Hentikan audio", "Hentikan audio", "Detener audio", "Arrêter l’audio", "Audio stoppen", "Parar áudio", "Остановить звук", "Ferma audio", "Sesi durdur", "Stop audio", "Zatrzymaj dźwięk", "Зупинити звук", "إيقاف الصوت", "ऑडियो रोकें", "অডিও থামান", "Ihinto ang audio", "Stoppa ljud", "ஒலியை நிறுத்து", "آواز روکیں");
        putExtra("สิ้นสุดการใช้งาน", "Kết thúc phiên", "Akhiri sesi", "Tamatkan sesi", "Finalizar sesión", "Terminer la session", "Sitzung beenden", "Encerrar sessão", "Завершить сеанс", "Termina sessione", "Oturumu sonlandır", "Sessie beëindigen", "Zakończ sesję", "Завершити сеанс", "إنهاء الجلسة", "सत्र समाप्त करें", "সেশন শেষ করুন", "Tapusin ang sesyon", "Avsluta session", "அமர்வை முடி", "سیشن ختم کریں");
        putExtra("ภาษานี้ยังไม่รองรับ", "Ngôn ngữ này chưa được hỗ trợ", "Bahasa ini tidak didukung", "Bahasa ini tidak disokong", "Idioma no compatible", "Langue non prise en charge", "Sprache nicht unterstützt", "Idioma não compatível", "Язык не поддерживается", "Lingua non supportata", "Dil desteklenmiyor", "Taal niet ondersteund", "Język nieobsługiwany", "Мова не підтримується", "اللغة غير مدعومة", "यह भाषा समर्थित नहीं है", "এই ভাষা সমর্থিত নয়", "Hindi suportado ang wika", "Språket stöds inte", "இந்த மொழி ஆதரிக்கப்படவில்லை", "یہ زبان معاونت یافتہ نہیں");
        putExtra("กรุณารอให้ระบบพร้อมก่อน", "Vui lòng chờ hệ thống sẵn sàng", "Tunggu hingga sistem siap", "Tunggu sehingga sistem sedia", "Espera a que el sistema esté listo", "Attendez que le système soit prêt", "Bitte warten, bis das System bereit ist", "Aguarde o sistema ficar pronto", "Дождитесь готовности системы", "Attendi che il sistema sia pronto", "Sistem hazır olana kadar bekleyin", "Wacht tot het systeem klaar is", "Poczekaj na gotowość systemu", "Зачекайте готовності системи", "انتظر حتى يصبح النظام جاهزًا", "सिस्टम तैयार होने तक प्रतीक्षा करें", "সিস্টেম প্রস্তুত হওয়া পর্যন্ত অপেক্ষা করুন", "Hintaying maging handa ang system", "Vänta tills systemet är klart", "அமைப்பு தயாராகும் வரை காத்திருக்கவும்", "سسٹم تیار ہونے تک انتظار کریں");
        put("วิธีใช้งาน", "How to use", "使い方", "사용 방법", "使用指南");
        putExtra("วิธีใช้งาน", "Cách sử dụng", "Cara menggunakan", "Cara penggunaan", "Cómo usar", "Mode d’emploi", "Anleitung", "Como usar", "Как пользоваться", "Come si usa", "Nasıl kullanılır", "Gebruiksaanwijzing", "Jak korzystać", "Як користуватися", "طريقة الاستخدام", "इस्तेमाल करने का तरीका", "ব্যবহারের নিয়ম", "Paano gamitin", "Så använder du appen", "பயன்படுத்தும் முறை", "استعمال کا طریقہ");
        put("เข้าใจแล้ว", "Got it", "わかりました", "알겠습니다", "知道了");
        putExtra("เข้าใจแล้ว", "Đã hiểu", "Mengerti", "Faham", "Entendido", "Compris", "Verstanden", "Entendi", "Понятно", "Ho capito", "Anladım", "Begrepen", "Rozumiem", "Зрозуміло", "فهمت", "समझ गया", "বুঝেছি", "Naintindihan ko", "Jag förstår", "புரிந்தது", "سمجھ گیا");
        put("เลือกแหล่งเสียง: ไมโครโฟน หรือเสียงภายในเครื่อง", "Choose an audio source: microphone or device audio.", "音声ソースを選択：マイクまたは端末音声。", "음원 선택: 마이크 또는 기기 오디오.", "选择音频来源：麦克风或设备音频。");
        putExtra("เลือกแหล่งเสียง: ไมโครโฟน หรือเสียงภายในเครื่อง", "Chọn nguồn âm thanh: micrô hoặc âm thanh thiết bị.", "Pilih sumber audio: mikrofon atau audio perangkat.", "Pilih sumber audio: mikrofon atau audio peranti.", "Elige la fuente de audio: micrófono o audio del dispositivo.", "Choisissez la source audio : microphone ou audio de l’appareil.", "Audioquelle wählen: Mikrofon oder Geräteaudio.", "Escolha a fonte de áudio: microfone ou áudio do dispositivo.", "Выберите источник: микрофон или звук устройства.", "Scegli la sorgente audio: microfono o audio del dispositivo.", "Ses kaynağını seçin: mikrofon veya cihaz sesi.", "Kies de audiobron: microfoon of apparaataudio.", "Wybierz źródło dźwięku: mikrofon lub dźwięk urządzenia.", "Виберіть джерело звуку: мікрофон або звук пристрою.", "اختر مصدر الصوت: الميكروفون أو صوت الجهاز.", "ऑडियो स्रोत चुनें: माइक्रोफ़ोन या डिवाइस का ऑडियो।", "অডিও উৎস বেছে নিন: মাইক্রোফোন অথবা ডিভাইসের অডিও।", "Piliin ang pinagmulan ng audio: mikropono o audio ng device.", "Välj ljudkälla: mikrofon eller enhetsljud.", "ஒலி மூலத்தைத் தேர்வுசெய்யவும்: மைக்ரோஃபோன் அல்லது சாதன ஒலி.", "آواز کا ذریعہ منتخب کریں: مائیکروفون یا ڈیوائس کی آواز۔");
        put("เลือกภาษาเสียงและภาษาซับในการตั้งค่า", "Choose spoken and subtitle languages in Settings.", "設定で音声言語と字幕言語を選びます。", "설정에서 음성 및 자막 언어를 선택하세요.", "在设置中选择语音和字幕语言。");
        putExtra("เลือกภาษาเสียงและภาษาซับในการตั้งค่า", "Chọn ngôn ngữ nói và phụ đề trong Cài đặt.", "Pilih bahasa lisan dan takarir di Pengaturan.", "Pilih bahasa pertuturan dan sari kata dalam Tetapan.", "Elige el idioma hablado y de subtítulos en Ajustes.", "Choisissez les langues parlée et des sous-titres dans les paramètres.", "Gesprochene Sprache und Untertitelsprache in den Einstellungen wählen.", "Escolha os idiomas da fala e das legendas nas configurações.", "Выберите язык речи и субтитров в настройках.", "Scegli la lingua parlata e quella dei sottotitoli nelle impostazioni.", "Ayarlardan konuşma ve altyazı dillerini seçin.", "Kies de gesproken taal en ondertitelingstaal in Instellingen.", "Wybierz język mowy i napisów w ustawieniach.", "Виберіть мови мовлення та субтитрів у налаштуваннях.", "اختر لغة الكلام والترجمة النصية في الإعدادات.", "सेटिंग्स में बोली और उपशीर्षक की भाषाएँ चुनें।", "সেটিংসে কথা ও সাবটাইটেলের ভাষা বেছে নিন।", "Piliin ang wika ng pagsasalita at subtitle sa mga setting.", "Välj tal- och undertextspråk i inställningarna.", "அமைப்புகளில் பேச்சு மற்றும் வசன மொழிகளைத் தேர்வுசெய்யவும்.", "ترتیبات میں بولی اور سب ٹائٹل کی زبانیں منتخب کریں۔");
        put("กดเริ่ม แล้วอนุญาตสิทธิ์ที่จำเป็น", "Tap Start and grant the required permissions.", "開始を押し、必要な権限を許可します。", "시작을 누르고 필요한 권한을 허용하세요.", "点击开始并授予所需权限。");
        putExtra("กดเริ่ม แล้วอนุญาตสิทธิ์ที่จำเป็น", "Nhấn Bắt đầu và cấp quyền cần thiết.", "Ketuk Mulai dan berikan izin yang diperlukan.", "Tekan Mula dan berikan kebenaran yang diperlukan.", "Pulsa Iniciar y concede los permisos necesarios.", "Appuyez sur Démarrer et accordez les autorisations nécessaires.", "Starten antippen und erforderliche Berechtigungen erteilen.", "Toque em Iniciar e conceda as permissões necessárias.", "Нажмите «Начать» и предоставьте необходимые разрешения.", "Tocca Avvia e concedi le autorizzazioni necessarie.", "Başlat’a dokunun ve gerekli izinleri verin.", "Tik op Start en geef de vereiste machtigingen.", "Dotknij Rozpocznij i przyznaj wymagane uprawnienia.", "Натисніть Почати та надайте необхідні дозволи.", "اضغط بدء وامنح الأذونات المطلوبة.", "शुरू करें पर टैप करें और आवश्यक अनुमतियाँ दें।", "শুরু করুন চাপুন এবং প্রয়োজনীয় অনুমতি দিন।", "I-tap ang Simulan at ibigay ang mga kinakailangang pahintulot.", "Tryck på Starta och ge nödvändiga behörigheter.", "தொடங்கு என்பதைத் தட்டி தேவையான அனுமதிகளை வழங்கவும்.", "شروع کریں پر ٹیپ کریں اور ضروری اجازتیں دیں۔");
        put("กดหยุดเพื่อหยุดฟัง หรือเปิดซับหน้าจอลอย", "Tap Stop to stop listening, or open floating captions while listening.", "停止で聞き取りを停止、または聞き取り中にフローティング字幕を開きます。", "중지로 듣기를 멈추거나 듣는 중에 플로팅 자막을 여세요.", "点击停止结束监听，或在监听时打开悬浮字幕。");
        putExtra("กดหยุดเพื่อหยุดฟัง หรือเปิดซับหน้าจอลอย", "Nhấn Dừng để ngừng nghe hoặc mở phụ đề nổi khi đang nghe.", "Ketuk Berhenti untuk berhenti mendengarkan, atau buka takarir mengambang saat mendengarkan.", "Tekan Henti untuk berhenti mendengar atau buka sari kata terapung semasa mendengar.", "Pulsa Detener para dejar de escuchar o abre subtítulos flotantes mientras escuchas.", "Appuyez sur Arrêter pour cesser l’écoute ou ouvrez les sous-titres flottants pendant l’écoute.", "Stoppen beendet das Zuhören; schwebende Untertitel können während des Zuhörens geöffnet werden.", "Toque em Parar para interromper a escuta ou abra legendas flutuantes durante a escuta.", "Нажмите «Остановить» или откройте плавающие субтитры во время прослушивания.", "Tocca Ferma per interrompere l’ascolto oppure apri i sottotitoli mobili durante l’ascolto.", "Dinlemeyi durdurmak için Durdur’a dokunun veya dinlerken yüzen altyazıları açın.", "Tik op Stop om te stoppen met luisteren of open zwevende ondertitels tijdens het luisteren.", "Dotknij Zatrzymaj, aby zakończyć słuchanie, lub otwórz pływające napisy podczas słuchania.", "Натисніть Зупинити або відкрийте плаваючі субтитри під час прослуховування.", "اضغط إيقاف لإيقاف الاستماع أو افتح الترجمة العائمة أثناء الاستماع.", "सुनना बंद करने के लिए रोकें दबाएँ, या सुनते समय फ़्लोटिंग कैप्शन खोलें।", "শোনা থামাতে থামান চাপুন বা শোনার সময় ভাসমান ক্যাপশন খুলুন।", "I-tap ang Ihinto upang tumigil sa pakikinig, o buksan ang lumulutang na caption habang nakikinig.", "Tryck på Stoppa för att sluta lyssna eller öppna flytande undertexter medan du lyssnar.", "கேட்பதை நிறுத்த நிறுத்து என்பதைத் தட்டவும் அல்லது கேட்கும்போது மிதக்கும் வசனங்களைத் திறக்கவும்.", "سننا بند کرنے کے لیے روکیں دبائیں یا سنتے وقت تیرتے کیپشن کھولیں۔");
        put("เสียงภายในเครื่องใช้ได้เฉพาะแอปที่อนุญาตให้จับเสียง", "Device audio works only with apps that allow audio capture.", "端末音声は音声キャプチャを許可するアプリのみ対応します。", "기기 오디오는 오디오 캡처를 허용하는 앱에서만 작동합니다.", "设备音频仅适用于允许音频捕获的应用。");
        putExtra("เสียงภายในเครื่องใช้ได้เฉพาะแอปที่อนุญาตให้จับเสียง", "Âm thanh thiết bị chỉ hoạt động với ứng dụng cho phép thu âm thanh.", "Audio perangkat hanya berfungsi pada aplikasi yang mengizinkan perekaman audio.", "Audio peranti hanya berfungsi dengan aplikasi yang membenarkan tangkapan audio.", "El audio del dispositivo solo funciona con aplicaciones que permiten capturarlo.", "L’audio de l’appareil fonctionne uniquement avec les applications qui autorisent sa capture.", "Geräteaudio funktioniert nur mit Apps, die Audioaufnahme erlauben.", "O áudio do dispositivo funciona apenas com aplicativos que permitem captura de áudio.", "Звук устройства доступен только в приложениях, разрешающих захват звука.", "L’audio del dispositivo funziona solo con le app che consentono la cattura audio.", "Cihaz sesi yalnızca ses yakalamaya izin veren uygulamalarda çalışır.", "Apparaataudio werkt alleen met apps die audio-opname toestaan.", "Dźwięk urządzenia działa tylko w aplikacjach zezwalających na przechwytywanie dźwięku.", "Звук пристрою працює лише в застосунках, які дозволяють захоплення звуку.", "يعمل صوت الجهاز فقط مع التطبيقات التي تسمح بالتقاط الصوت.", "डिवाइस ऑडियो केवल उन ऐप्स में काम करता है जो ऑडियो कैप्चर की अनुमति देते हैं।", "ডিভাইসের অডিও শুধু অডিও ধারণের অনুমতি দেওয়া অ্যাপে কাজ করে।", "Gumagana lamang ang audio ng device sa mga app na nagpapahintulot sa pagkuha ng audio.", "Enhetsljud fungerar endast med appar som tillåter ljudinsamling.", "ஒலிப் பதிவை அனுமதிக்கும் செயலிகளில் மட்டுமே சாதன ஒலி செயல்படும்.", "ڈیوائس کی آواز صرف ان ایپس میں کام کرتی ہے جو آواز ریکارڈ کرنے کی اجازت دیتی ہیں۔");
        put("ภาษาแอป", "App language", "アプリの言語", "앱 언어", "应用语言");
        put("ตามภาษาของเครื่อง", "System default", "システムの言語", "시스템 언어", "跟随系统");
        put("กรุณารอให้ระบบพร้อมก่อน", "Please wait until the audio system is ready.", "音声システムの準備が完了するまでお待ちください。", "오디오 시스템이 준비될 때까지 기다려 주세요.", "请等待音频系统就绪。");
        put("ตัวช่วยสื่อสารสำหรับทุกคน", "Communication for everyone", "すべての人のためのコミュニケーション", "모두를 위한 소통", "为每个人提供沟通帮助");
        put("ตั้งค่า", "Settings", "設定", "설정", "设置");
        put("ปิดการตั้งค่า", "Close settings", "設定を閉じる", "설정 닫기", "关闭设置");
        put("ไมโครโฟน", "Microphone", "マイク", "마이크", "麦克风");
        put("ภายในเครื่อง", "Device audio", "端末の音声", "기기 오디오", "设备音频");
        put("แหล่งเสียง", "Audio source", "音声ソース", "오디오 소스", "音频来源");
        put("ภาษาเสียง", "Spoken language", "音声言語", "음성 언어", "语音语言");
        put("ภาษาซับ", "Subtitle language", "字幕言語", "자막 언어", "字幕语言");
        put("แสดงต้นฉบับและคำแปล", "Show original and translation", "原文と翻訳を表示", "원문 및 번역 표시", "显示原文和译文");
        put("ขนาดตัวอักษร", "Text size", "文字サイズ", "글자 크기", "字体大小");
        put("ข้อความจากเสียงพูด", "Transcript", "文字起こし", "음성 텍스트", "语音转写");
        put("ข้อความจากเสียงพูดจะแสดงที่นี่", "Speech appears here", "音声がここに表示されます", "음성 텍스트가 여기에 표시됩니다", "语音文字将在此显示");
        put("▶  เริ่ม", "▶  Start", "▶  開始", "▶  시작", "▶  开始");
        put("■  หยุด", "■  Stop", "■  停止", "■  중지", "■  停止");
        put("เปิดซับหน้าจอลอย", "Floating captions", "フローティング字幕", "플로팅 자막", "悬浮字幕");
        put("ปิดซับหน้าจอลอย", "Close floating captions", "フローティング字幕を閉じる", "플로팅 자막 닫기", "关闭悬浮字幕");
        put("ลากเพื่อย้ายตำแหน่งซับ", "Drag to move captions", "ドラッグして字幕を移動", "드래그하여 자막 이동", "拖动以移动字幕");
        put("ความทึบพื้นหลัง", "Background opacity", "背景の不透明度", "배경 불투명도", "背景不透明度");
        put("ความทึบพื้นหลัง: ", "Background opacity: ", "背景の不透明度: ", "배경 불투명도: ", "背景不透明度：");
        put("กำลังรอเสียงพูด...", "Waiting for speech...", "音声を待っています…", "음성을 기다리는 중…", "正在等待语音…");
        put("กำลังรอซับ...", "Waiting for captions...", "字幕を待っています…", "자막을 기다리는 중…", "正在等待字幕…");
        put("กำลังรอซับจากเสียงภายในเครื่อง...", "Waiting for device audio captions...", "端末の音声字幕を待っています…", "기기 오디오 자막 대기 중…", "正在等待设备音频字幕…");
        put("กำลังรอซับจากเสียงภายใน...", "Waiting for device audio captions...", "端末の音声字幕を待っています…", "기기 오디오 자막 대기 중…", "正在等待设备音频字幕…");
        put("พร้อมรับเสียงภายในเครื่อง", "Ready for device audio", "端末の音声入力の準備完了", "기기 오디오 준비 완료", "设备音频已就绪");
        put("พร้อมรับเสียงไมโครโฟน", "Microphone ready", "マイクの準備完了", "마이크 준비 완료", "麦克风已就绪");
        put("พร้อมรับเสียง 🎤", "Ready to listen 🎤", "音声入力の準備完了 🎤", "음성 입력 준비 완료 🎤", "语音输入已就绪 🎤");
        put("หยุดรับเสียงแล้ว — สิทธิ์ยังอยู่ กดเริ่มได้เลย", "Paused — tap Start to resume", "一時停止中 — 開始で再開", "일시 중지됨 — 시작을 눌러 재개", "已暂停 — 点击开始继续");
        put("กำลังเปลี่ยนภาษา...", "Changing language...", "言語を変更中…", "언어 변경 중…", "正在切换语言…");
        put("กำลังเปลี่ยนเป็นไมโครโฟน...", "Switching to microphone...", "マイクに切り替え中…", "마이크로 전환 중…", "正在切换到麦克风…");
        put("กำลังเริ่มรับเสียง...", "Starting audio capture...", "音声入力を開始中…", "오디오 입력 시작 중…", "正在启动音频采集…");
        put("ถอดเสียงแล้ว", "Transcribed", "文字起こし完了", "음성 인식 완료", "转写完成");
        put("ถอดเสียงและแปลแล้ว", "Transcribed and translated", "文字起こしと翻訳完了", "음성 인식 및 번역 완료", "转写和翻译完成");
        put("AI กำลังถอดเสียง...", "AI is transcribing...", "AI が文字起こし中…", "AI 음성 인식 중…", "AI 正在转写…");
        put("กำลังแปลข้อความ...", "Translating...", "翻訳中…", "번역 중…", "正在翻译…");
        put("กำลังดาวน์โหลดโมเดลภาษา — ใช้อินเทอร์เน็ต", "Downloading language model — internet required", "言語モデルをダウンロード中 — 要インターネット", "언어 모델 다운로드 중 — 인터넷 필요", "正在下载语言模型 — 需要网络");
        put("ยกเลิก", "Cancel", "キャンセル", "취소", "取消");
        put("เปลี่ยน", "Change", "変更", "변경", "更改");
        put("เปลี่ยนการตั้งค่า", "Change settings", "設定を変更", "설정 변경", "更改设置");
        put("ต้องสิ้นสุดการรับเสียงเดิมก่อน หากใช้เสียงภายใน จะต้องอนุญาตอีกครั้งเมื่อเริ่มใหม่", "The current audio session must end first. Device audio requires permission again when restarted.", "現在の音声セッションを終了する必要があります。端末音声の再開時には再度許可が必要です。", "현재 오디오 세션을 먼저 종료해야 합니다. 기기 오디오를 다시 시작할 때 권한이 필요합니다.", "必须先结束当前音频会话。重新启动设备音频时需要再次授权。");
        put("ภาษานี้ยังไม่รองรับ", "This language is not supported", "この言語には対応していません", "지원하지 않는 언어입니다", "不支持此语言");
        put("ภาษานี้ยังไม่รองรับ หรือเซสชันสิ้นสุดแล้ว", "Language unsupported or session ended", "未対応の言語、またはセッション終了", "지원하지 않는 언어이거나 세션이 종료되었습니다", "不支持该语言或会话已结束");
        put("กรุณาเปิด VoxSila เพื่อเปลี่ยนภาษา", "Open VoxSila to change language", "VoxSila を開いて言語を変更", "VoxSila를 열어 언어 변경", "打开 VoxSila 更改语言");
        put("สิ้นสุดการใช้งาน", "End session", "セッション終了", "세션 종료", "结束会话");
        put("VoxSila - เสียงภายในเครื่อง", "VoxSila - Device audio", "VoxSila - 端末の音声", "VoxSila - 기기 오디오", "VoxSila - 设备音频");
        put("กำลังเชื่อมต่อระบบรับเสียง...", "Connecting to audio service...", "音声サービスに接続中…", "오디오 서비스 연결 중…", "正在连接音频服务…");
        put("กดเริ่มเพื่อถอดเสียงภายในเครื่อง", "Tap Start to transcribe device audio", "開始をタップして端末の音声を文字起こし", "시작을 눌러 기기 오디오 인식", "点击开始转写设备音频");
        put("กำลังรอเสียงพูด", "Waiting for speech", "音声を待っています", "음성 대기 중", "等待语音");
        put("หยุดรับเสียงภายในเครื่องแล้ว", "Device audio stopped", "端末の音声入力を停止しました", "기기 오디오 중지됨", "设备音频已停止");
        put("ยังไม่ได้เริ่มรับเสียงภายในเครื่อง", "Device audio not started", "端末音声は未開始", "기기 오디오 시작 전", "设备音频尚未开始");
        put("หยุดรับเสียงแล้ว — ตั้งค่าภาษาใหม่แล้ว", "Paused — language updated", "一時停止中 — 言語を更新しました", "일시 중지됨 — 언어 변경 완료", "已暂停 — 语言已更新");
        put("กำลังหยุดรับเสียง...", "Pausing audio...", "音声入力を一時停止中…", "오디오 일시 중지 중…", "正在暂停音频…");
        put("กำลังเริ่มรับเสียงต่อ...", "Resuming audio...", "音声入力を再開中…", "오디오 재개 중…", "正在继续音频…");
        put("เซสชันสิ้นสุดแล้ว กรุณากดเริ่มใหม่", "Session ended. Tap Start again.", "セッションが終了しました。再度開始してください。", "세션이 종료되었습니다. 다시 시작하세요.", "会话已结束，请重新开始。");
        put("กดเริ่มเพื่อใช้การตั้งค่าใหม่", "Tap Start to apply settings", "開始をタップして設定を適用", "시작을 눌러 설정 적용", "点击开始应用设置");
        put("สัญญาณเงียบ (0) — ลองเปิดวิดีโอ", "No audio (0) — try playing a video", "無音 (0) — 動画を再生してください", "무음 (0) — 동영상을 재생하세요", "无音频 (0) — 请尝试播放视频");
        put("กำลังโหลด AI ภาษาใหม่...", "Loading speech model...", "音声モデルを読み込み中…", "음성 모델 로딩 중…", "正在加载语音模型…");
        put("กำลังตรวจจับเสียงพูด...", "Detecting speech...", "音声を検出中…", "음성 감지 중…", "正在检测语音…");
        put("กำลังเตรียมจับเสียงภายในเครื่อง...", "Preparing device audio capture...", "端末音声の取得を準備中…", "기기 오디오 캡처 준비 중…", "正在准备采集设备音频…");
        put("กำลังเตรียม AI ถอดเสียงภายในเครื่อง...", "Preparing speech AI...", "音声認識 AI を準備中…", "음성 인식 AI 준비 중…", "正在准备语音识别 AI…");
        put("กำลังเตรียมรับเสียงในเครื่อง", "Preparing device audio", "端末の音声を準備中", "기기 오디오 준비 중", "正在准备设备音频");
        put("⏹ หยุดรับเสียงแล้ว", "⏹ Audio stopped", "⏹ 音声入力停止", "⏹ 오디오 중지됨", "⏹ 音频已停止");
        put("🎤 กำลังฟังเสียง...", "🎤 Listening...", "🎤 音声入力中…", "🎤 듣는 중…", "🎤 正在监听…");
        put("กำลังรับเสียงพูด...", "Listening...", "音声入力中…", "듣는 중…", "正在监听…");
        put("กำลังประมวลผล...", "Processing...", "処理中…", "처리 중…", "正在处理…");
        put("กำลังแปล…", "Translating…", "翻訳中…", "번역 중…", "正在翻译…");
        put("กำลังเตรียมภาษา", "Preparing language", "言語を準備中", "언어 준비 중", "正在准备语言");
        put("กำลังฟังต่อ...", "Continuing to listen...", "音声入力を継続中…", "계속 듣는 중…", "正在继续监听…");
        put("🎤 กำลังรับซับระหว่างพูด", "🎤 Live captions", "🎤 リアルタイム字幕", "🎤 실시간 자막", "🎤 实时字幕");
        put("กำลังเปิดไมโครโฟน...", "Opening microphone...", "マイクを起動中…", "마이크 시작 중…", "正在开启麦克风…");
        put("ขาดการเชื่อมต่อระบบรับเสียง", "Audio service disconnected", "Audio service disconnected", "Audio service disconnected", "Audio service disconnected");
        put("เชื่อมต่อระบบรับเสียงไม่ได้", "Could not connect to audio service", "Could not connect to audio service", "Could not connect to audio service", "Could not connect to audio service");
        put("เปิดบริการรับเสียงไม่ได้: ", "Could not open audio service: ", "Could not open audio service: ", "Could not open audio service: ", "Could not open audio service: ");
        put("อนุญาตแล้ว กรุณากดเริ่มรับเสียงอีกครั้ง", "Permission granted. Tap Start again.", "Permission granted. Tap Start again.", "Permission granted. Tap Start again.", "Permission granted. Tap Start again.");
        put("กรุณาอนุญาตไมโครโฟนก่อนรับเสียง", "Allow microphone access first.", "Allow microphone access first.", "Allow microphone access first.", "Allow microphone access first.");
        put("กรุณากดเริ่มอีกครั้งเพื่อทดสอบเสียงภายในเครื่อง", "Tap Start again to test device audio.", "Tap Start again to test device audio.", "Tap Start again to test device audio.", "Tap Start again to test device audio.");
        put("กรุณากดเริ่มรับเสียงอีกครั้ง", "Tap Start again.", "Tap Start again.", "Tap Start again.", "Tap Start again.");
        put("กรุณาหยุดระบบเดิมก่อนเริ่มทดสอบ", "Stop the current session first.", "Stop the current session first.", "Stop the current session first.", "Stop the current session first.");
        put("Whisper Tiny ยังไม่รองรับภาษาเสียงนี้ กรุณาเลือกภาษาอื่น", "Speech model does not support this language. Select another language.", "Speech model does not support this language. Select another language.", "Speech model does not support this language. Select another language.", "Speech model does not support this language. Select another language.");
        put("เปิดหน้าขออนุญาตจับเสียงไม่ได้", "Could not open capture permission dialog.", "Could not open capture permission dialog.", "Could not open capture permission dialog.", "Could not open capture permission dialog.");
        put("ยกเลิกการทดสอบเสียงภายในเครื่อง", "Device audio capture canceled.", "Device audio capture canceled.", "Device audio capture canceled.", "Device audio capture canceled.");
        put("ระบบยังไม่พร้อม กรุณากดเริ่มใหม่", "Not ready. Tap Start again.", "Not ready. Tap Start again.", "Not ready. Tap Start again.", "Not ready. Tap Start again.");
        put("เริ่มทดสอบไม่ได้: ", "Could not start: ", "Could not start: ", "Could not start: ", "Could not start: ");
        put("เปิดซับลอยไม่ได้ กรุณาเริ่มรับเสียงก่อน", "Start audio before opening floating captions.", "Start audio before opening floating captions.", "Start audio before opening floating captions.", "Start audio before opening floating captions.");
        put("ไม่สามารถเปิดหน้าต่างลอยได้", "Could not open floating captions.", "Could not open floating captions.", "Could not open floating captions.", "Could not open floating captions.");
        put("กำลังโหลด Whisper AI...", "Loading speech AI...", "Loading speech AI...", "Loading speech AI...", "Loading speech AI...");
        put("กำลังเตรียมตัวกรองเสียง", "Preparing audio filters", "Preparing audio filters", "Preparing audio filters", "Preparing audio filters");
        put("GTCRN: เปิด", "GTCRN: On", "GTCRN: On", "GTCRN: On", "GTCRN: On");
        put("GTCRN: ข้าม (ทดสอบ)", "GTCRN: Bypassed (test)", "GTCRN: Bypassed (test)", "GTCRN: Bypassed (test)", "GTCRN: Bypassed (test)");
        put("GTCRN: ไม่พร้อม (", "GTCRN: Unavailable (", "GTCRN: Unavailable (", "GTCRN: Unavailable (", "GTCRN: Unavailable (");
        put("VAD: เปิด", "VAD: On", "VAD: On", "VAD: On", "VAD: On");
        put("VAD: ไม่พร้อม (", "VAD: Unavailable (", "VAD: Unavailable (", "VAD: Unavailable (", "VAD: Unavailable (");
        put("ดาวน์โหลดภาษาไม่ได้ — เปลี่ยนภาษาหรือเช็กอินเทอร์เน็ต", "Language download failed. Change language or check internet.", "Language download failed. Change language or check internet.", "Language download failed. Change language or check internet.", "Language download failed. Change language or check internet.");
        put("แปลไม่ได้ — ตรวจสอบโมเดลภาษา", "Translation failed. Check language model.", "Translation failed. Check language model.", "Translation failed. Check language model.", "Translation failed. Check language model.");
        put("เปิด AI ภาษานี้ไม่ได้ — กรุณาเลือกภาษาอื่น", "Cannot load speech model for this language. Select another language.", "Cannot load speech model for this language. Select another language.", "Cannot load speech model for this language. Select another language.", "Cannot load speech model for this language. Select another language.");
        put("เปิด AI ไม่สำเร็จ: ", "Could not load AI: ", "Could not load AI: ", "Could not load AI: ", "Could not load AI: ");
        put("ยังไม่พร้อม", "Not ready", "Not ready", "Not ready", "Not ready");
        put("การอนุญาตจับเสียงสิ้นสุดแล้ว", "Audio capture permission ended", "Audio capture permission ended", "Audio capture permission ended", "Audio capture permission ended");
        put("โมเดลนี้ยังไม่รองรับภาษาต้นทางหรือภาษาซับที่เลือก", "Selected speech or subtitle language is unsupported.", "Selected speech or subtitle language is unsupported.", "Selected speech or subtitle language is unsupported.", "Selected speech or subtitle language is unsupported.");
        put("ไม่ได้รับอนุญาตให้จับเสียง", "Audio capture permission denied", "Audio capture permission denied", "Audio capture permission denied", "Audio capture permission denied");
        put("เปิดระบบเสียงภายในเครื่องไม่ได้: ", "Could not open device audio: ", "Could not open device audio: ", "Could not open device audio: ", "Could not open device audio: ");
        put("ยังไม่ได้ข้อมูลเสียง", "No audio data yet", "No audio data yet", "No audio data yet", "No audio data yet");
        put("พบสัญญาณเสียง: ", "Audio signal: ", "Audio signal: ", "Audio signal: ", "Audio signal: ");
        put(" (ระดับ ", " (level ", " (level ", " (level ", " (level ");
        put("เครื่องประมวลผลไม่ทัน ข้าม ", "Processing fell behind; skipped ", "Processing fell behind; skipped ", "Processing fell behind; skipped ", "Processing fell behind; skipped ");
        put(" ช่วงเสียง", " audio segments", " audio segments", " audio segments", " audio segments");
        put("อ่านเสียงไม่ได้: ", "Could not read audio: ", "Could not read audio: ", "Could not read audio: ", "Could not read audio: ");
        put("เสียง ", "Audio ", "Audio ", "Audio ", "Audio ");
        put(" วิ ", " s ", " s ", " s ", " s ");
        put("AI ใช้ ", "AI took ", "AI took ", "AI took ", "AI took ");
        put(" วิ", " s", " s", " s", " s");
        put("ไม่มีสิทธิ์ใช้ไมโครโฟน", "Microphone permission missing", "Microphone permission missing", "Microphone permission missing", "Microphone permission missing");
        put("ไม่พบบริการรู้จำเสียง", "Speech recognition unavailable", "Speech recognition unavailable", "Speech recognition unavailable", "Speech recognition unavailable");
        put("ภาษาที่เลือกไม่รองรับ", "Selected language unsupported", "Selected language unsupported", "Selected language unsupported", "Selected language unsupported");
        put("กำลังรับเสียงและสร้างซับ", "Capturing audio and generating captions", "Capturing audio and generating captions", "Capturing audio and generating captions", "Capturing audio and generating captions");
        put("หยุดรับเสียง", "Stop audio", "Stop audio", "Stop audio", "Stop audio");
        put("ดาวน์โหลดภาษาไม่สำเร็จ — ยังถอดเสียงได้", "Language download failed — transcription still available", "Language download failed — transcription still available", "Language download failed — transcription still available", "Language download failed — transcription still available");
        put("เปิดระบบแปลไม่ได้ — ยังถอดเสียงได้", "Translation unavailable — transcription still available", "Translation unavailable — transcription still available", "Translation unavailable — transcription still available", "Translation unavailable — transcription still available");
        put("บางข้อความแปลไม่สำเร็จ", "Some translations failed", "Some translations failed", "Some translations failed", "Some translations failed");
        put("เครื่องนี้ยังไม่รองรับภาษาพูดที่เลือก หรือยังไม่มีโมเดลเสียง (รหัส ", "Speech language or model unavailable on this device (code ", "Speech language or model unavailable on this device (code ", "Speech language or model unavailable on this device (code ", "Speech language or model unavailable on this device (code ");
        put("รับเสียงไม่สำเร็จหลายครั้ง (รหัส ", "Repeated speech recognition errors (code ", "Repeated speech recognition errors (code ", "Repeated speech recognition errors (code ", "Repeated speech recognition errors (code ");
        put(") กรุณากดเริ่มใหม่", ") Tap Start again", ") Tap Start again", ") Tap Start again", ") Tap Start again");
        put("กำลังเริ่มฟังใหม่ (รหัส ", "Restarting speech recognition (code ", "Restarting speech recognition (code ", "Restarting speech recognition (code ", "Restarting speech recognition (code ");
        put("เปิดไมโครโฟนไม่สำเร็จ กรุณากดเริ่มใหม่", "Microphone failed. Tap Start again.", "Microphone failed. Tap Start again.", "Microphone failed. Tap Start again.", "Microphone failed. Tap Start again.");
        put("กำลังลองเปิดไมโครโฟนใหม่...", "Retrying microphone...", "Retrying microphone...", "Retrying microphone...", "Retrying microphone...");
        put("ยังไม่มีคำแปล", "No translation yet", "No translation yet", "No translation yet", "No translation yet");
    }
    private static void put(String key,String... values) { TEXT.put(key,values); }
    private static void putExtra(String key,String... values) { EXTRA_TEXT.put(key,values); }
    private static int extraIndex(String code) {
        for (int i=0;i<EXTRA_CODES.length;i++) if(EXTRA_CODES[i].equals(code)) return i;
        return -1;
    }
    static java.util.Locale deviceLocale() { return java.util.Locale.getDefault(); }
    static String normalizePreference(String code) {
        return "th".equals(code) || "en".equals(code) || "ja".equals(code) ||
                "ko".equals(code) || "zh".equals(code) || extraIndex(code) >= 0 ? code : "auto";
    }
    static void initLanguage(Context context) {
        appLanguage = normalizePreference(context.getSharedPreferences("hearme_ui", Context.MODE_PRIVATE)
                .getString("app_language", "auto"));
    }
    static void setLanguage(Context context, String code) {
        appLanguage = normalizePreference(code);
        context.getSharedPreferences("hearme_ui", Context.MODE_PRIVATE).edit()
                .putString("app_language", appLanguage).apply();
    }
    static String languagePreference() { return appLanguage; }
    static String uiLanguage() {
        String lang = "auto".equals(appLanguage) ? deviceLocale().getLanguage() : appLanguage;
        if ("in".equals(lang)) lang = "id";
        if ("fil".equals(lang)) lang = "tl";
        return ("th".equals(lang)||"ja".equals(lang)||"ko".equals(lang)||"zh".equals(lang)||extraIndex(lang)>=0) ? lang : "en";
    }
    static String t(String text) {
        String lang = uiLanguage();
        if (text == null) return null;
        if ("th".equals(lang)) return text.replace("HearMe", "VoxSila");
        int extra = extraIndex(lang);
        String[] localized = EXTRA_TEXT.get(text);
        if (extra >= 0 && localized != null) return localized[extra];
        // English fallback for diagnostics not yet localized in the extra languages.
        String[] values = TEXT.get(text);
        if (values == null) return text;
        int i = "ja".equals(lang) ? 1 : "ko".equals(lang) ? 2 : "zh".equals(lang) ? 3 : 0;
        return values[i].replace("HearMe", "VoxSila");
    }
    static String languageName(String[] item) {
        if ("th".equals(uiLanguage())) return item[2];
        java.util.Locale display = java.util.Locale.forLanguageTag(uiLanguage());
        java.util.Locale language = java.util.Locale.forLanguageTag(item[1]);
        String name = language.getDisplayLanguage(display);
        if (name == null || name.isEmpty() || name.equals(item[0])) name = language.getDisplayLanguage(java.util.Locale.ENGLISH);
        return name == null || name.isEmpty() ? item[0] : name;
    }
    static int defaultLanguageIndex() {
        String code = deviceLocale().getLanguage();
        if ("in".equals(code)) code="id";
        if ("iw".equals(code)) code="he";
        if ("fil".equals(code)) code="tl";
        if ("nb".equals(code)||"nn".equals(code)) code="no";
        // Preserve list order and avoid defaulting to known unsupported internal models.
        if (!"eo".equals(code) && !"ga".equals(code)) {
            for(int i=0;i<MainActivity.LANGUAGES.length;i++) if(code.equals(MainActivity.LANGUAGES[i][0])) return i;
        }
        return 1; // English fallback.
    }
    static String status(String value) {
        if (value == null || "th".equals(uiLanguage())) return value;
        String[] lines=value.split("\\n",-1);
        for(int i=0;i<lines.length;i++) {
            String s=lines[i];
            // Only service diagnostics are passed to this method, never subtitles.
            if(TEXT.containsKey(s)) { lines[i]=t(s); continue; }
            String translated=s;
            if(s.startsWith("เสียง ") && s.contains("AI ใช้ ")) {
                translated=s.replace("เสียง ","Audio ").replace(" วิ"," s").replace("AI ใช้ ","AI took ");
            } else if(s.startsWith("พบสัญญาณเสียง: ")) {
                translated=s.replace("พบสัญญาณเสียง: ","Audio signal: ").replace("(ระดับ ","(level ");
            } else if(s.startsWith("เครื่องประมวลผลไม่ทัน ข้าม ")) {
                translated=s.replace("เครื่องประมวลผลไม่ทัน ข้าม ","Processing fell behind; skipped ").replace(" ช่วงเสียง"," audio segments");
            } else {
                // Longest known prefix first. Error codes and model names remain unchanged.
                String best="";
                for(String key:TEXT.keySet()) if((key.endsWith(": ")||key.endsWith("(" )||key.endsWith("รหัส ")) && s.startsWith(key) && key.length()>best.length()) best=key;
                if(!best.isEmpty()) translated=t(best)+s.substring(best.length());
                translated=translated.replace("GTCRN: ข้าม (ทดสอบ)","GTCRN: Bypassed (test)").replace("GTCRN: เปิด","GTCRN: On").replace("VAD: เปิด","VAD: On").replace("VAD: ไม่พร้อม (","VAD: Unavailable (").replace("GTCRN: ไม่พร้อม (","GTCRN: Unavailable (").replace(") กรุณากดเริ่มใหม่",") Tap Start again");
            }
            lines[i]=translated;
        }
        return androidJoin(lines);
    }
    private static String androidJoin(String[] lines) { return String.join("\n",lines); }
}
