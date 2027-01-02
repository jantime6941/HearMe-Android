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
    private ScrollView optionsScroll;
    private static final String PREF_DEVELOPER = "developer_diagnostics_enabled";
    private Button settingsButton;
    private android.widget.FrameLayout splashLayer;
    private boolean guideDeferred;
    private int versionTaps;
    private long lastVersionTap;
    private final Runnable finishSplashTask = this::finishPremiumSplash;
    private boolean switchingToMicrophone;
    private static final int DEFAULT_MAIN_FONT = 16;
    private static final String MAIN_FONT_PREF = "main_font_v116";
    private int mainFontSize = DEFAULT_MAIN_FONT;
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
    private boolean activityVisible;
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
    // Keep the original catalogue and stable order for future releases.
    private static final String[][] WORLD_LANGUAGES = {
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

    // Pilot release: only Thai and English are selectable for speech and captions.
    static final String[][] LANGUAGES = java.util.Arrays.copyOf(WORLD_LANGUAGES, 2);

    private String[] languageLabels(String prefix) {
        String[] labels = new String[LANGUAGES.length];
        for (int i = 0; i < labels.length; i++) {
            labels[i] = prefix + withLanguageFlag(LANGUAGES[i][1], HearMeText.languageName(LANGUAGES[i]));
        }
        return labels;
    }

    // Step 79: display-only flag from the existing recognition locale.
    // Languages without a country (e.g. Esperanto) use a globe.
    private static String withLanguageFlag(String locale, String name) {
        String region = java.util.Locale.forLanguageTag(locale).getCountry();
        String flag = "🌐";
        if (region.length() == 2 && region.charAt(0) >= 'A' && region.charAt(0) <= 'Z'
                && region.charAt(1) >= 'A' && region.charAt(1) <= 'Z') {
            flag = new String(Character.toChars(0x1F1E6 + region.charAt(0) - 'A'))
                    + new String(Character.toChars(0x1F1E6 + region.charAt(1) - 'A'));
        }
        // Keep the flag at the start even for Arabic, Hebrew and Urdu.
        return "\u200E" + flag + "\u00A0 " + name;
    }

    private int languageIndex(String code, int column) {
        for (int i = 0; i < LANGUAGES.length; i++) {
            if (LANGUAGES[i][column].equals(code)) return i;
        }
        return 0;
    }

    static final int AUTO_SOURCE = LANGUAGES.length;
    // Release gate only: keep automatic-language engine and stable saved indexes.
    static final boolean AUTO_SOURCE_ENABLED = false;
    static int internalSourcePosition(int codeIndex) {
        if (!AUTO_SOURCE_ENABLED) return codeIndex >= 0 && codeIndex < LANGUAGES.length
                ? codeIndex : HearMeText.defaultLanguageIndex();
        return codeIndex == AUTO_SOURCE ? 0 : codeIndex + 1;
    }
    static int internalSourceCodeIndex(int position) {
        if (!AUTO_SOURCE_ENABLED) return position >= 0 && position < LANGUAGES.length
                ? position : HearMeText.defaultLanguageIndex();
        return position <= 0 || position > AUTO_SOURCE ? AUTO_SOURCE : position - 1;
    }
    static String[] autoFirst(String[] manual) {
        if (!AUTO_SOURCE_ENABLED) return manual;
        String[] list = new String[manual.length + 1];
        list[0] = HearMeText.t("ตรวจจับภาษาอัตโนมัติ");
        System.arraycopy(manual, 0, list, 1, manual.length);
        return list;
    }
    private boolean sourceMenuInternal;
    private int sourceIndex(String code) {
        return "auto".equals(code) ? AUTO_SOURCE : languageIndex(code, 0);
    }
    private int safeInternalSource(int index) {
        if (!AUTO_SOURCE_ENABLED) return index >= 0 && index < LANGUAGES.length
                ? index : HearMeText.defaultLanguageIndex();
        return index >= 0 && index <= AUTO_SOURCE ? index : AUTO_SOURCE;
    }
    private String selectedInternalSource() {
        int i = internalSourceCodeIndex(languageSpinner.getSelectedItemPosition());
        return i == AUTO_SOURCE ? "auto" : LANGUAGES[i][0];
    }
    // Keep microphone and internal source preferences separate. Auto is only
    // offered for playback capture, not Android SpeechRecognizer.
    private void updateSourceMenu(boolean internal) {
        if (sourceMenuInternal == internal) return;
        sourceMenuInternal = internal;
        android.content.SharedPreferences prefs = getSharedPreferences("world_languages", MODE_PRIVATE);
        String[] labels = languageLabels("");
        if (internal) {
            labels = autoFirst(labels);
        }
        syncingLanguageViews = true;
        try {
            languageSpinner.setAdapter(makeSpinner(labels).getAdapter());
            languageSpinner.setSelection(internal
                    ? internalSourcePosition(safeInternalSource(prefs.getInt("internal_source_v931", AUTO_SOURCE)))
                    : safeIndex(prefs.getInt("source", HearMeText.defaultLanguageIndex())));
        } finally { syncingLanguageViews = false; }
    }
    private int safeIndex(int index) {
        return index >= 0 && index < LANGUAGES.length ? index : 0;
    }
    private IconControl start;
    private Button keyboardButton, floatingButton;
    private String typingDraft = "";
    private LinearLayout typingBar, transcriptBody;
    private Button faceButton;
    private ScrollView oppositeScroll;
    private TextView oppositeText;
    private View splitHandle;
    private boolean faceMode;
    private float faceRatio = .5f;
    private LinearLayout mainLayout, mainControls;
    private TextView versionFooter, translationActionLabel;
    private android.widget.ImageView translationCredit;
    private boolean typedHasTranslation, restoredHasTranslation;
    private final java.util.ArrayList<TextView> typedViews = new java.util.ArrayList<>();
    private final java.util.ArrayList<Long> typedIds = new java.util.ArrayList<>();
    private final java.util.TreeMap<Long, TextView> speechViews = new java.util.TreeMap<>();
    private final java.util.ArrayList<ConversationRow> restoredSpeechRows = new java.util.ArrayList<>();
    private boolean restoredInternal;
    private android.widget.EditText typingInput;
    private ScrollView transcriptScroll;
    private final java.util.ArrayList<String> typedMessages = new java.util.ArrayList<>();
    private final java.util.ArrayDeque<TypedTranslation> typedQueue = new java.util.ArrayDeque<>();
    private TypedTranslation activeTyped;
    private com.google.mlkit.nl.translate.Translator typedTranslator;
    private Runnable typedTimeout;
    private boolean typedDisposed;
    private String typedSource = "", typedTarget = "", draftText = "";
    private com.google.android.gms.tasks.Task<Void> typedModel;
    private com.google.android.gms.tasks.Task<String> draftResult;
    private final Runnable prepareDraftTask = this::prepareTypedDraft;
    private final Runnable releaseTypedIdle = () -> {
        if (activeTyped == null && typedQueue.isEmpty() &&
                (typingBar == null || typingBar.getVisibility() != View.VISIBLE)) closeTypedClient();
    };
    private static final class TypedTranslation {
        final String original, source, target;
        final boolean both;
        final TextView bubble;
        TypedTranslation(String original, String source, String target, boolean both, TextView bubble) {
            this.original = original; this.source = source; this.target = target;
            this.both = both; this.bubble = bubble;
        }
    }
    private String savedText = "";

    // Compact only the displayed transcript; keep original microphone history
    // separators for restoring the last bilingual caption in the floating window.
    private static String compactTranscript(String text) {
        return text.replaceAll("\\n{2,}", "\n");
    }

    private final FloatingService.Listener listener = (text, message, listening) -> {
        starting = false;
        savedText = text;
        // The transcript is for reading speech, not engine diagnostics.
        // Keep detailed messages in the existing status/diagnostics view.
        String visible = text.isEmpty() ? (listening ? HearMeText.t("กำลังรอเสียงพูด...")
            : "") : compactTranscript(text);
        if (!internalMode() || listening) {
            if (service != null) syncSpeechRows(service.getConversationRows(), text.isEmpty() ? visible : "");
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
            service.restoreIdleSnapshot(restoredInternal ? "" : savedText,
                    restoredInternal ? null : restoredSpeechRows);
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
        getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                | android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        // Native views, no external UI libraries or image assets.
        getWindow().setStatusBarColor(0xFFF0E9FF);
        getWindow().setNavigationBarColor(0xFFE4EEFF);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);

        LinearLayout layout = new PastelLayout(this);
        mainLayout = layout;
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(14), dp(12), dp(14), dp(12));

        // Step 81: keep only a compact settings row, reserving the remaining
        // screen height for the transcript. The launcher icon is unchanged.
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

        // Information and usage guide have separate header buttons.
        Button guideButton = new Button(this);
        guideButton.setText("i");
        guideButton.setTextSize(18);
        guideButton.setTypeface(Typeface.create("serif", Typeface.BOLD));
        guideButton.setTextColor(PURPLE);
        guideButton.setAllCaps(false);
        guideButton.setGravity(Gravity.CENTER);
        guideButton.setPadding(0, 0, 0, 0);
        guideButton.setMinWidth(0);
        guideButton.setMinimumWidth(0);
        guideButton.setMinHeight(0);
        guideButton.setMinimumHeight(0);
        guideButton.setBackgroundTintList(null);
        guideButton.setBackground(shape(0xFFFCFAFF, 0xFFD5C9FA, 26));
        guideButton.setElevation(dp(4));
        guideButton.setContentDescription(helpText("ข้อมูล", "Information"));
        guideButton.setOnClickListener(v -> { setSettingsOpen(false); showInfoMenu(); });
        android.widget.FrameLayout.LayoutParams guideParams = new android.widget.FrameLayout.LayoutParams(
                dp(48), dp(48), Gravity.TOP | Gravity.RIGHT);
        guideParams.rightMargin = dp(56);
        header.addView(guideButton, guideParams);

        Button bookButton = new Button(this);
        bookButton.setText("📖");
        bookButton.setTextSize(22);
        bookButton.setAllCaps(false);
        bookButton.setGravity(Gravity.CENTER);
        bookButton.setPadding(0, 0, 0, 0);
        bookButton.setMinWidth(0); bookButton.setMinimumWidth(0);
        bookButton.setMinHeight(0); bookButton.setMinimumHeight(0);
        bookButton.setBackgroundTintList(null);
        bookButton.setBackground(shape(0xFFFCFAFF, 0xFFD5C9FA, 26));
        bookButton.setElevation(dp(4));
        bookButton.setContentDescription(HearMeText.t("วิธีใช้งาน"));
        bookButton.setOnClickListener(v -> { setSettingsOpen(false); showUsageGuide(); });
        android.widget.FrameLayout.LayoutParams bookParams = new android.widget.FrameLayout.LayoutParams(
                dp(48), dp(48), Gravity.TOP | Gravity.RIGHT);
        bookParams.rightMargin = dp(112);
        header.addView(bookButton, bookParams);

        faceButton = new Button(this);
        faceButton.setText("⇅");
        faceButton.setTextSize(25);
        faceButton.setTextColor(PURPLE);
        faceButton.setAllCaps(false);
        faceButton.setGravity(Gravity.CENTER);
        faceButton.setPadding(0,0,0,0);
        faceButton.setMinWidth(0); faceButton.setMinimumWidth(0);
        faceButton.setMinHeight(0); faceButton.setMinimumHeight(0);
        faceButton.setBackgroundTintList(null);
        faceButton.setBackground(shape(0xFFFCFAFF, 0xFFD5C9FA, 26));
        faceButton.setElevation(dp(4));
        faceButton.setContentDescription(HearMeText.t("เปิดโหมดสนทนาสองฝั่ง"));
        faceButton.setOnClickListener(v -> {
            setSettingsOpen(false);
            setFaceMode(!faceMode);
        });
        android.widget.FrameLayout.LayoutParams faceParams = new android.widget.FrameLayout.LayoutParams(
                dp(48), dp(48), Gravity.TOP | Gravity.RIGHT);
        faceParams.rightMargin = dp(168);
        header.addView(faceButton, faceParams);

        layout.addView(header, new LinearLayout.LayoutParams(-1, dp(48)));

        options = card(0xFFFCFAFF, 0xFFD5C9FA, 22);
        options.setPadding(dp(12), dp(4), dp(12), dp(4));
        // Keep settings usable on short screens without squeezing out the transcript.
        optionsScroll = new ScrollView(this) {
            @Override protected void onMeasure(int widthSpec, int heightSpec) {
                int limit = Math.max(dp(96), getResources().getDisplayMetrics().heightPixels / 2);
                if (View.MeasureSpec.getMode(heightSpec) != View.MeasureSpec.UNSPECIFIED)
                    limit = Math.min(limit, View.MeasureSpec.getSize(heightSpec));
                super.onMeasure(widthSpec, View.MeasureSpec.makeMeasureSpec(limit, View.MeasureSpec.AT_MOST));
            }
        };
        optionsScroll.setClipToPadding(false);
        optionsScroll.addView(options, new ScrollView.LayoutParams(-1, -2));
        layout.addView(optionsScroll, fullRow(12));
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
        mainFontSize = Math.max(14, Math.min(42, getSharedPreferences(PREF_UI, MODE_PRIVATE).getInt(MAIN_FONT_PREF, DEFAULT_MAIN_FONT)));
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
                for (TextView child : typedViews) child.setTextSize(mainFontSize);
                for (TextView child : speechViews.values()) child.setTextSize(mainFontSize);
                 if (oppositeText != null) oppositeText.setTextSize(mainFontSize);
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { }
            @Override public void onStopTrackingTouch(SeekBar bar) {
                getSharedPreferences(PREF_UI, MODE_PRIVATE).edit().putInt(MAIN_FONT_PREF, mainFontSize).apply();
            }
        });
        // Help, legal and privacy controls now live in the information menu.
        setSettingsOpen(false);
        settingsButton.setOnClickListener(v -> setSettingsOpen(options.getVisibility() != View.VISIBLE));
        android.content.SharedPreferences choices = getSharedPreferences("world_languages", MODE_PRIVATE);
        // First launch: choose the device language if supported. Preserve existing user choices.
        android.content.SharedPreferences.Editor defaults = choices.edit();
        // Migrate older saved indexes without changing valid Thai/English selections.
        for (String key : new String[]{"source", "target", "internal_source_v931"}) {
            int saved = choices.getInt(key, -1);
            if (saved < 0 || saved >= LANGUAGES.length)
                defaults.putInt(key, HearMeText.defaultLanguageIndex());
        }
        defaults.apply();
        languageSpinner.setSelection(safeIndex(choices.getInt("source", HearMeText.defaultLanguageIndex())));
        translationSpinner.setSelection(safeIndex(choices.getInt("target", HearMeText.defaultLanguageIndex())));
        displaySwitch.setChecked(choices.getBoolean("both", false));
        audioSourceSpinner.setSelection(InternalAudioService.isCaptureActive() ? 1 : (choices.getInt("audio_source", 0) == 1 ? 1 : 0));
        updateSourceMenu(internalMode());
        if (state != null) {
            switchingToMicrophone = state.getBoolean("switching_to_mic", false);
            if (switchingToMicrophone) audioSourceSpinner.setSelection(0);
            else if (!InternalAudioService.isCaptureActive()) audioSourceSpinner.setSelection(state.getInt("audio_source", 0) == 1 ? 1 : 0);
            internalRequestPending = state.getBoolean("internal_pending", false);
            internalStartDeadline = state.getLong("internal_deadline", 0);
            updateSourceMenu(internalMode());
            int restoredSource = state.getInt("world_source_index", internalMode() ? internalSourceCodeIndex(languageSpinner.getSelectedItemPosition()) : languageSpinner.getSelectedItemPosition());
            languageSpinner.setSelection(internalMode() ? internalSourcePosition(safeInternalSource(restoredSource)) : safeIndex(restoredSource));
            translationSpinner.setSelection(safeIndex(state.getInt("world_target_index", translationSpinner.getSelectedItemPosition())));
            displaySwitch.setChecked(state.getBoolean("world_both", displaySwitch.isChecked()));
            savedText = state.getString("saved_transcript", "");
            typedHasTranslation = state.getBoolean("typed_has_translation", false);
            restoredHasTranslation = state.getBoolean("speech_has_translation", false);
            typingDraft = state.getString("typing_draft", "");
            java.util.ArrayList<String> restoredTyped = state.getStringArrayList("typed_messages");
            if (restoredTyped != null) typedMessages.addAll(restoredTyped);
            long[] ids = state.getLongArray("typed_ids");
            if (ids != null) for (long id : ids) ConversationRow.observe(id);
            long[] speechIds = state.getLongArray("speech_ids");
            java.util.ArrayList<String> speechTexts = state.getStringArrayList("speech_rows");
            if (speechIds != null && speechTexts != null && speechIds.length == speechTexts.size()) {
                for (int i=0; i<speechIds.length; i++) {
                    ConversationRow.observe(speechIds[i]);
                    restoredSpeechRows.add(new ConversationRow(speechIds[i], speechTexts.get(i)));
                }
            } else if (!savedText.isEmpty()) {
                restoredSpeechRows.add(new ConversationRow(ConversationRow.nextId(), compactTranscript(savedText)));
            }
            restoredInternal = state.getInt("audio_source",0) == 1;
            for (int i=0; i<typedMessages.size(); i++)
                typedIds.add(ids != null && ids.length == typedMessages.size() ? ids[i] : ConversationRow.nextId());
            setSettingsOpen(state.getBoolean("settings_open", false));
            pendingField = state.getString("pending_field");
            pendingValue = state.getInt("pending_value", 0);
            pendingConfirmed = state.getBoolean("pending_confirmed", false);
        }

        status = label(HearMeText.t("กำลังเชื่อมต่อระบบรับเสียง..."), 14, 0xFF145A47, true);
        // Step 102: diagnostics are now accessible from About after seven version taps.

        LinearLayout transcriptCard = card(0xFFFFFFFF, 0xFFC8BDFF, 24);
        LinearLayout.LayoutParams transcriptParams = new LinearLayout.LayoutParams(-1, 0, 1f);
        transcriptParams.topMargin = dp(4);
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
        translationCredit = new android.widget.ImageView(this);
        translationCredit.setImageResource(R.drawable.google_translate_attribution);
        translationCredit.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        translationCredit.setContentDescription("Powered by Google Translate");
        translationCredit.setBackgroundColor(Color.WHITE);
        translationCredit.setVisibility(View.GONE);
        transcriptScroll = new ScrollView(this);
        transcriptScroll.setFillViewport(true);
        transcriptBody = new LinearLayout(this);
        transcriptBody.setOrientation(LinearLayout.VERTICAL);
        transcriptBody.setPadding(dp(8), dp(4), dp(8), dp(8));
        captions = label("", mainFontSize, INK, false);
        captions.setPadding(0, dp(4), 0, dp(4));
        captions.setVisibility(View.GONE);
        transcriptBody.addView(captions, new LinearLayout.LayoutParams(-1,-2));
        for (int i=0; i<typedMessages.size(); i++) addTypedBubble(typedMessages.get(i), typedIds.get(i));
        syncSpeechRows(restoredSpeechRows, "");
        transcriptScroll.addView(transcriptBody, new ScrollView.LayoutParams(-1,-2));
        createOppositePanel(transcriptCard);
        transcriptCard.addView(transcriptScroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        LinearLayout.LayoutParams creditParams = new LinearLayout.LayoutParams(dp(176), dp(20));
        creditParams.gravity = Gravity.END;
        creditParams.topMargin = dp(2);
        transcriptCard.addView(translationCredit, creditParams);
        if (state != null) {
            faceRatio = Math.max(.2f, Math.min(.8f, state.getFloat("face_ratio", .5f)));
            setFaceMode(state.getBoolean("face_mode", false));
        } else setFaceMode(false);
        // Composer is attached at the bottom of the main layout below.

        // Keep the icon controls; disclose the translation provider before starting or typing.
        translationActionLabel = label("Translate with Google", 12, INK, false);
        translationActionLabel.setGravity(Gravity.CENTER);
        translationActionLabel.setVisibility(View.GONE);
        layout.addView(translationActionLabel, fullRow(2));

        // Three icon-only controls, with accessible names and existing click handlers.
        LinearLayout buttonRow = new LinearLayout(this);
        mainControls = buttonRow;
        buttonRow.setOrientation(LinearLayout.HORIZONTAL);
        buttonRow.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        buttonRow.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
        rowParams.topMargin = dp(12);
        rowParams.bottomMargin = dp(6);
        layout.addView(buttonRow, rowParams);

        int availableDp = Math.max(144, (int)(getResources().getDisplayMetrics().widthPixels /
                getResources().getDisplayMetrics().density) - 28);
        int side = Math.max(48, Math.min(74, (availableDp - 24) / 4));
        int center = Math.min(94, side + 20);
        center = Math.min(center, Math.max(48, (availableDp - 8) / 3));
        floatingButton = new IconControl(this, 0);
        styleIconControl(floatingButton, HearMeText.t("เปิดซับหน้าจอลอย"), side, 0);
        start = new IconControl(this, 1);
        styleIconControl(start, HearMeText.t("▶  เริ่ม"), center, 1);
        keyboardButton = new IconControl(this, 2);
        styleIconControl(keyboardButton, HearMeText.t("แป้นพิมพ์"), side, 2);
        addControl(buttonRow, floatingButton, side);
        addControl(buttonRow, start, center);
        addControl(buttonRow, keyboardButton, side);
        start.setOnClickListener(v -> {
            setSettingsOpen(false);
            if (internalMode()) {
                if (InternalAudioService.isCaptureActive()) {
                    boolean restarting = InternalAudioService.isCapturePaused();
                    boolean ok = restarting ? InternalAudioService.resumeCapture()
                            : InternalAudioService.pauseCapture();
                    if (ok && restarting) resetTypedConversation();
                    if (!ok) status.setText(HearMeText.t("เซสชันสิ้นสุดแล้ว กรุณากดเริ่มใหม่"));
                    refreshButtons();
                } else requestInternalAudio();
            } else if (service != null && service.isListening()) {
                service.stopListening();
                refreshButtons();
            } else startListening();
        });
        keyboardButton.setOnClickListener(v -> toggleTypingBar());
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
                    java.util.List<ConversationRow> rows = InternalAudioService.getConversationRows();
                    if (rows.isEmpty() && restoredInternal && !InternalAudioService.isCaptureActive()
                            && !restoredSpeechRows.isEmpty()) rows = restoredSpeechRows;
                    syncSpeechRows(rows, text.isEmpty() ? HearMeText.t("กดเริ่มเพื่อถอดเสียงภายในเครื่อง") : "");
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

        TextView version = label(packageVersion(), 11, 0xFF635B81, false);
        versionFooter = version;
        version.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        version.setMinHeight(dp(28));
        version.setContentDescription(helpText("เวอร์ชัน ", "Version ") + packageVersion());
        version.setOnClickListener(v -> onVersionTap());
        version.setOnLongClickListener(v -> {
            if (!developerEnabled()) return false;
            new AlertDialog.Builder(this)
                    .setTitle(HearMeText.t("ปิดโหมดนักพัฒนา"))
                    .setNegativeButton(HearMeText.t("ยกเลิก"), null)
                    .setPositiveButton(android.R.string.ok, (d,w) ->
                            getSharedPreferences(PREF_UI, MODE_PRIVATE).edit().putBoolean(PREF_DEVELOPER, false).apply())
                    .show();
            return true;
        });
        layout.addView(version, fullRow(0));
        createTypingBar(layout);
        if (state != null && state.getBoolean("typing_bar_open", false))
            setComposerVisible(true, false);

        android.widget.FrameLayout root = new android.widget.FrameLayout(this);
        root.addView(layout, new android.widget.FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        boolean freshLauncher = state == null && getIntent() != null
                && Intent.ACTION_MAIN.equals(getIntent().getAction())
                && getIntent().hasCategory(Intent.CATEGORY_LAUNCHER)
                && !InternalAudioService.isCaptureActive();
        if (freshLauncher && android.animation.ValueAnimator.areAnimatorsEnabled()) {
            guideDeferred = true;
            showPremiumSplash(root, layout);
        }
        if (state == null) readSettingIntent(getIntent());
        refreshButtons();
        bound = bindService(new Intent(this, FloatingService.class), connection, Context.BIND_AUTO_CREATE);
        if (!bound) showStatusMessage(HearMeText.t("เชื่อมต่อระบบรับเสียงไม่ได้"));
        if (!guideDeferred) showFirstLaunch();
    }

    private android.widget.AdapterView.OnItemSelectedListener languageListener(String field) {
        return new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                if (syncingLanguageViews || parent.getSelectedItemPosition() != position) return;
                scheduleTypedDraft();
                if ("source".equals(field) && internalMode()) position = internalSourceCodeIndex(position);
                InternalAudioService.LanguageConfig cfg = InternalAudioService.getLanguageConfig();
                if (cfg == null) {
                    if ("source".equals(field)) getSharedPreferences("world_languages", MODE_PRIVATE).edit()
                            .putInt(internalMode() ? "internal_source_v931" : "source", position).apply();
                    return;
                }
                if (shownLanguageConfig != cfg) return;
                int index = "source".equals(field) ? sourceIndex(cfg.source) : languageIndex(cfg.target, 0);
                if (position == index) return;
                if (!InternalAudioService.changeLanguageIndex(field, position)) {
                    Toast.makeText(MainActivity.this,helpText("หากยังไม่มีโมเดล ให้สิ้นสุดเซสชันและดาวน์โหลดที่เมนูข้อมูล", "If the model is missing, end the session and download it from Information."),Toast.LENGTH_LONG).show();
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
        int source = sourceIndex(cfg.source), target = languageIndex(cfg.target, 0);
        syncingLanguageViews = true;
        try {
            int sourcePosition = internalSourcePosition(source);
            if (languageSpinner.getSelectedItemPosition() != sourcePosition) languageSpinner.setSelection(sourcePosition);
            if (translationSpinner.getSelectedItemPosition() != target) translationSpinner.setSelection(target);
            getSharedPreferences("world_languages", MODE_PRIVATE).edit().putInt("internal_source_v931",source)
                    .putInt("target",target).apply();
        } finally { syncingLanguageViews = false; }
    }

    private void showStatusMessage(CharSequence message) {
        status.setText(message);
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private void setSettingsOpen(boolean open) {
        if (options != null) options.setVisibility(open ? View.VISIBLE : View.GONE);
        if (optionsScroll != null) optionsScroll.setVisibility(open ? View.VISIBLE : View.GONE);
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
                || (("source".equals(field) || "target".equals(field)) && value >= 0 && value < LANGUAGES.length)
                || (AUTO_SOURCE_ENABLED && "source".equals(field) && value == AUTO_SOURCE && internalMode())) {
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
        else if ("source".equals(field)) languageSpinner.setSelection(internalMode() ? internalSourcePosition(safeInternalSource(value)) : safeIndex(value));
        else if ("target".equals(field)) translationSpinner.setSelection(value);
        getSharedPreferences("world_languages", MODE_PRIVATE).edit()
                .putInt("source".equals(field) && internalMode() ? "internal_source_v931" : field, value).apply();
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
        String[] labels = new String[]{HearMeText.t("ตามภาษาของเครื่อง"), "ไทย", "English", "日本語", "한국어", "简体中文",
                "Tiếng Việt", "Bahasa Indonesia", "Bahasa Melayu", "Español", "Français", "Deutsch", "Português", "Русский",
                "Italiano", "Türkçe", "Nederlands", "Polski", "Українська", "العربية", "हिन्दी", "বাংলা", "Filipino", "Svenska", "தமிழ்", "اردو"};
        for (int i = 0; i < labels.length; i++) {
            String locale = "";
            if (i > 0) {
                for (String[] item : WORLD_LANGUAGES) {
                    if (item[0].equals(APP_LANGUAGE_CODES[i])) {
                        locale = item[1];
                        break;
                    }
                }
            }
            labels[i] = withLanguageFlag(locale, labels[i]);
        }
        return labels;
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

    private void showInfoMenu() {
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16), dp(8), dp(16), dp(12));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(body, new ScrollView.LayoutParams(-1, -2));
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(helpText("ข้อมูล", "Information"))
                .setView(scroll)
                .setPositiveButton(helpText("ปิด", "Close"), null)
                .create();
        addHelpRow(body, "📄 " + helpText("ข้อตกลงการใช้งาน", "Terms of use"),
                () -> { dialog.dismiss(); showLegalTerms(); });
        addHelpRow(body, "🔒 " + helpText("นโยบายความเป็นส่วนตัว", "Privacy notice"),
                () -> { dialog.dismiss(); showPrivacyNotice(); });
        addHelpRow(body, "📚 " + helpText("เครดิตและใบอนุญาต AI", "AI credits and licenses"),
                () -> { dialog.dismiss(); showThirdPartyCredits(); });
        addHelpRow(body, "💳 " + helpText("สมาชิก (ทดสอบราคา)", "Membership (price test)"),
                () -> { dialog.dismiss(); startActivity(new Intent(this, BillingPreviewActivity.class)); });
        addHelpRow(body, "🎤 " + helpText("ถอนการอนุญาตรับเสียง", "Withdraw audio permission"),
                () -> { dialog.dismiss(); withdrawAudioPermission(); });
        addHelpRow(body, "⬇ " + helpText("จัดการโมเดลภาษาเสียง", "Speech model downloads"),
                () -> { dialog.dismiss(); showModelPacks(); });
        addHelpRow(body, "🔎 " + helpText("ตรวจคำแปล", "Compare translation"),
                () -> { dialog.dismiss(); showTranslationComparison(); });
        addHelpRow(body, "⚠️ " + helpText("แจ้งปัญหา", "Report an issue"),
                () -> { dialog.dismiss(); showIssueReport(); });
        dialog.show();
    }

    private String packName(String id) {
        
        if ("zipformer_th".equals(id)) return helpText("ภาษาไทย", "Thai");
        if ("whisper_en".equals(id)) return helpText("อังกฤษ — Small (เดิม)", "English — Small (original)");
        if (ModelPacks.EN_BASE.equals(id)) return helpText("อังกฤษ — Base (ทดลองความเร็ว)", "English — Base (speed pilot)");
        return helpText("หลายภาษา / AI ตรวจซ้ำภาษาไทย (เสริม)", "Multilingual / optional Thai verifier");
    }

    private String packSize(long bytes) {
        return bytes < 0 ? helpText("ไม่ทราบขนาด", "Unknown size")
                : String.format(java.util.Locale.US, "%.1f MB", bytes / 1000000.0);
    }

    private boolean packOperationsAllowed() {
        if (ModelPacks.busy.get()) {
            showStatusMessage(helpText("กำลังจัดการโมเดล กรุณารอให้เสร็จ", "A model operation is in progress"));
            return false;
        }
        if (service != null && service.isListening()) {
            showStatusMessage(helpText("หยุดรับเสียงไมโครโฟนก่อนเปลี่ยนโมเดล", "Stop microphone capture before changing models"));
            return false;
        }
        if (InternalAudioService.isCaptureActive() || internalRequestPending || starting
                || internalStartDeadline > android.os.SystemClock.elapsedRealtime()) {
            new AlertDialog.Builder(this)
                    .setTitle(helpText("ปิดเซสชันรับเสียงก่อน", "End playback capture first"))
                    .setMessage(helpText("ต้องสิ้นสุดเซสชันเสียงภายในก่อนจัดการไฟล์โมเดล จากนั้นเปิดเมนูนี้อีกครั้ง",
                            "End the playback capture session before managing model files, then reopen this menu."))
                    .setNegativeButton(helpText("ยกเลิก", "Cancel"), null)
                    .setPositiveButton(helpText("สิ้นสุดเซสชัน", "End session"), (d,w) -> {
                        stopService(new Intent(this, InternalAudioService.class));
                        refreshButtons();
                    }).show();
            return false;
        }
        return true;
    }

    private void showModelPacks() {
        if (!packOperationsAllowed()) return;
        String[] labels = new String[ModelPacks.GROUPS.length];
        for (int i=0;i<labels.length;i++) {
            String id=ModelPacks.GROUPS[i];
            labels[i]=packName(id)+"\n"+packSize(ModelPacks.size(this,id))+" • "
                    +(ModelPacks.ready(this,id)?helpText("พร้อมใช้งาน", "Installed")
                    :ModelPacks.hasFiles(this,id)?helpText("ต้องดาวน์โหลดใหม่", "Needs update")
                    :helpText("ยังไม่ดาวน์โหลด", "Not downloaded"))
                    +((ModelPacks.isEnglishPack(id) && id.equals(ModelPacks.englishPack(this))) || (ModelPacks.isThaiPack(id) && id.equals(ModelPacks.thaiPack(this)))
                        ? " • "+helpText("เลือกใช้อยู่", "Selected") : "");
        }
        new AlertDialog.Builder(this)
                .setTitle(helpText("จัดการโมเดลภาษาเสียง", "Speech model downloads"))
                .setItems(labels,(d,i)->{
                    String id=ModelPacks.GROUPS[i];
                    if (ModelPacks.ready(this,id) || ModelPacks.hasFiles(this,id)) showPackActions(id);
                    else confirmPackDownload(id);
                })
                .setPositiveButton(helpText("ปิด", "Close"),null).show();
    }

    private void showPackActions(String id) {
        boolean canSelect = (ModelPacks.isEnglishPack(id) || ModelPacks.isThaiPack(id)) && ModelPacks.ready(this,id);
        new AlertDialog.Builder(this).setTitle(packName(id))
                .setMessage(helpText("ลบเฉพาะโมเดลถอดเสียงที่ดาวน์โหลดไว้ ไม่ลบข้อมูลบัญชีหรือโค้ด และดาวน์โหลดใหม่ได้",
                        "Remove downloaded speech model files only. They can be downloaded again."))
                .setNegativeButton(helpText("ยกเลิก", "Cancel"),null)
                .setNeutralButton(canSelect ? helpText("ใช้โมเดลนี้", "Use this model") : helpText("ดาวน์โหลด", "Download"),(d,w)->{
                    if (!canSelect) { confirmPackDownload(id); return; }
                    if (!packOperationsAllowed()) return;
                    WhisperEngine.discardThaiPreload();
                    if (ModelPacks.isThaiPack(id)) ModelPacks.selectThaiPack(this,id);
                    else ModelPacks.selectEnglishPack(this,id);
                    showModelPacks();
                })
                .setPositiveButton(helpText("ลบโมเดล", "Remove model"),(d,w)->{
                    if (!packOperationsAllowed() || !ModelPacks.busy.compareAndSet(false,true)) return;
                    WhisperEngine.discardThaiPreload();
                    try {
                        ModelPacks.remove(this,id);
                        showStatusMessage(helpText("ลบโมเดลแล้ว", "Model removed"));
                    } catch(Exception e) {
                        showStatusMessage(helpText("ลบโมเดลไม่สำเร็จ", "Could not remove model"));
                    } finally { ModelPacks.busy.set(false); }
                    showModelPacks();
                }).show();
    }

    private void confirmPackDownload(String id) {
        if (!packOperationsAllowed()) return;
        if (ModelPacks.ready(this,id)) {
            showStatusMessage(helpText("โมเดลพร้อมใช้งานแล้ว", "Model is already installed"));
            return;
        }
        new AlertDialog.Builder(this).setTitle(packName(id))
                .setMessage(helpText("ดาวน์โหลดไฟล์จากผู้ให้บริการโมเดลผ่านอินเทอร์เน็ต แนะนำ Wi-Fi เมื่อดาวน์โหลดครบแล้วถอดเสียงได้ออฟไลน์ ไม่ส่งเสียงหรือข้อความระหว่างดาวน์โหลด",
                        "Download model files from the model provider. Wi-Fi recommended. Offline recognition after installation. No speech or transcript is uploaded.")
                        +"\n\n"+helpText("ดาวน์โหลด: ", "Download: ")+packSize(ModelPacks.downloadSize(this,id))
                        +"\n"+helpText("พื้นที่หลังติดตั้ง: ", "Installed model: ")+packSize(ModelPacks.size(this,id)))
                .setNegativeButton(helpText("ยกเลิก", "Cancel"),null)
                .setPositiveButton(helpText("ดาวน์โหลด", "Download"),(d,w)->downloadPack(id)).show();
    }

    private void downloadPack(String id) {
        if (!packOperationsAllowed() || !ModelPacks.busy.compareAndSet(false,true)) return;
        WhisperEngine.discardThaiPreload();
        final android.content.Context app=getApplicationContext();
        final java.util.concurrent.atomic.AtomicBoolean cancel=new java.util.concurrent.atomic.AtomicBoolean();
        final java.util.concurrent.atomic.AtomicInteger progressKey=new java.util.concurrent.atomic.AtomicInteger(-1);
        final android.app.ProgressDialog progress=new android.app.ProgressDialog(this);
        progress.setTitle(packName(id));
        progress.setMessage(helpText("กำลังเตรียมดาวน์โหลดโมเดล", "Preparing model download"));
        progress.setProgressStyle(android.app.ProgressDialog.STYLE_HORIZONTAL);
        progress.setMax(100); progress.setCancelable(false);
        progress.setButton(android.content.DialogInterface.BUTTON_NEGATIVE,helpText("ยกเลิก", "Cancel"),(android.content.DialogInterface.OnClickListener)null);
        progress.show();
        progress.getButton(android.content.DialogInterface.BUTTON_NEGATIVE).setOnClickListener(v->{
            cancel.set(true);
            progress.getButton(android.content.DialogInterface.BUTTON_NEGATIVE).setEnabled(false);
            progress.setMessage(helpText("กำลังยกเลิกและล้างไฟล์ชั่วคราว", "Cancelling and cleaning temporary files"));
        });
        new Thread(()->{
            String error=null;
            try {
                ModelPacks.install(app,id,cancel,(phase,done,total)->{
                    int p=(int)Math.min(100,done*100/Math.max(1,total));
                    int key=phase*101+p;
                    if(progressKey.getAndSet(key)!=key) runOnUiThread(()->{
                        if(isDestroyed() || !progress.isShowing() || cancel.get()) return;
                        boolean thai=ModelPacks.usesArchive(app,id);
                        String stage=phase==ModelPacks.DOWNLOAD
                                ? (thai?"1/3 ":"1/2 ")+helpText("ดาวน์โหลดและตรวจสอบไฟล์", "Download and verify")
                                : phase==ModelPacks.EXTRACT
                                ? "2/3 "+helpText("กำลังแตกไฟล์โมเดลในเครื่อง", "Extracting model on device")
                                : (thai?"3/3 ":"2/2 ")+helpText("กำลังตรวจสอบและเปิดใช้งานโมเดล", "Checking and activating model");
                        progress.setMessage(stage);
                        progress.setProgress(p);
                    });
                });
            } catch(Exception | LinkageError e) {
                android.util.Log.w("VoxSilaModels","Model installation failed",e);
                error=cancel.get()?helpText("ยกเลิกแล้ว", "Cancelled")
                        :helpText("ดาวน์โหลดไม่สำเร็จ ตรวจอินเทอร์เน็ตหรือพื้นที่ว่าง", "Download failed. Check internet or free storage.")
                            +" ("+e.getMessage()+")";
            } finally { ModelPacks.busy.set(false); }
            final String message=error;
            runOnUiThread(()->{
                if(isDestroyed() || isFinishing()) return;
                if(progress.isShowing()) progress.dismiss();
                showStatusMessage(message==null?((ModelPacks.isThaiPack(id) || ModelPacks.isEnglishPack(id))?helpText("ดาวน์โหลดสำเร็จ เลือกโมเดลแล้วกดใช้โมเดลนี้", "Installed. Select the model and tap Use this model."):helpText("ดาวน์โหลดสำเร็จ กดเริ่มเพื่อใช้งาน", "Model installed. Tap Start to use it.")):message);
                refreshButtons();
                showModelPacks();
            });
        },"VoxSila-model-download").start();
    }

    // Inspect exactly the recognized input sent to ML Kit and its paired result.
    // No new recognition, network, clipboard, persistent storage or sharing.
    private void showTranslationComparison() {
        final java.util.List<ConversationRow> rows = InternalAudioService.getConversationRows();
        java.util.ArrayList<ConversationRow> pairs = new java.util.ArrayList<>();
        for (ConversationRow row : rows)
            if (row.translationSource != null && !row.translationSource.trim().isEmpty()) pairs.add(row);
        StringBuilder report = new StringBuilder();
        if (!internalMode() || pairs.isEmpty()) {
            report.append(helpText("ยังไม่มีคู่คำแปลจากเสียงภายในเครื่องในรอบนี้ กรุณาเลือกภาษาต่างกัน เริ่มรับเสียง แล้วกลับมาเปิดเมนูนี้ก่อนเริ่มรอบใหม่",
                    "No paired playback translations in this session. Select different speech and caption languages, start capture, and reopen this menu before starting a new session."));
        } else {
            report.append(helpText("ต้นฉบับคือข้อความ AI ที่ส่งเข้าแปล อาจรวมช่วงเสียงติดกันและลดคำเชื่อมซ้ำตรงรอยต่อ ไม่ใช่ข้อความอ้างอิงที่รับรองว่าถูกต้อง ข้อมูลอยู่ในเครื่องและไม่ถูกส่งอัตโนมัติ",
                    "Source is the recognized text sent to translation; adjacent segments may be joined and repeated connectors at their boundary smoothed. It is not verified reference speech. Nothing is shared automatically."));
            int[] counts = InternalAudioService.comparisonCounters();
            if (counts != null) {
                report.append("\n\n").append(helpText("ตรวจการตกหล่น (รอบล่าสุด)", "Latest capture counters"))
                        .append("\n").append(helpText("ข้ามช่วงเสียง: ", "Dropped audio: ")).append(counts[0])
                        .append(" | ").append(helpText("AI ไม่พบคำ: ", "Empty ASR: ")).append(counts[1])
                        .append("\n").append(helpText("แปลข้าม/ผิดพลาด: ", "Dropped/failed translations: ")).append(counts[2])
                        .append("\n").append(helpText("รอถอดเสียง / รอแปล: ", "Queued ASR / translation: "))
                        .append(counts[3]).append(" / ").append(counts[4])
                        .append("\n").append(helpText("สาเหตุข้าม: คิวเต็ม ", "Audio loss: queue full ")).append(counts[5])
                        .append(helpText(" / คิวเก่า ", " / expired ")).append(counts[6])
                        .append("\n").append(helpText("รวมช่วงเสียงอังกฤษที่รอคิว: ", "English backlog joins: ")).append(counts[7]);
            }
            for (int i = Math.max(0, pairs.size() - 12); i < pairs.size(); i++) {
                ConversationRow row = pairs.get(i);
                report.append("\n\n").append(i + 1).append(". ")
                        .append(helpText("AI ได้ยิน: ", "Recognized: ")).append(row.translationSource)
                        .append("\n").append(helpText("คำแปล: ", "Translated: ")).append(row.text);
            }
            report.append("\n\nPowered by Google Translate");
        }
        new AlertDialog.Builder(this)
                .setTitle(helpText("ตรวจคำแปล (เสียงภายในเครื่อง)", "Compare playback translations"))
                .setMessage(report.toString())
                .setPositiveButton(helpText("ปิด", "Close"), null)
                .show();
    }

    // The tutorial never starts capture or requests permissions. The same pages
    // are shown on first launch and whenever the separate book button is tapped.
    private void showUsageGuide() {
        showGuidePage(0);
    }

    private void showGuidePage(int page) {
        if (isFinishing() || isDestroyed()) return;
        final String[][] pages = {
                {"📖", "ยินดีต้อนรับสู่ VoxSila", "Welcome to VoxSila", "อ่านคำพูดเป็นซับและแปลภาษาเพื่อช่วยสื่อสารในชีวิตประจำวัน\n\nเรียนรู้ทีละหน้า หรือกดข้ามเพื่อเริ่มใช้แอป เปิดบทสอนซ้ำได้จากปุ่ม 📖 บนหน้าหลัก", "Read speech as captions and translate to communicate in everyday life.\n\nFollow the short guide or skip it. Tap 📖 on the main screen to return anytime."},
                {"⚙︎  •  🎬", "ดูหนังและ YouTube", "Movies and YouTube", "กด ⚙︎ ตั้งค่า → แหล่งเสียง → ภายในเครื่อง\n\nเหมาะกับหนัง ซีรีส์ YouTube และคลิปในแอปที่อนุญาตให้ Android รับเสียงสื่อ แอปบางแห่งหรือเนื้อหาที่มีการป้องกันอาจไม่รองรับ", "Tap ⚙︎ Settings → Audio source → Internal audio.\n\nUse this for movies, series, YouTube and videos from apps that allow Android playback capture. Some apps or protected content may not work."},
                {"⚙︎  •  🎤", "ฟังเสียงคนรอบตัว", "Listen to people nearby", "กด ⚙︎ ตั้งค่า → แหล่งเสียง → ไมโครโฟน\n\nเหมาะกับการคุยกับคนรอบตัว เรียน ประชุม หรือดูทีวีจริง ควรแจ้งผู้พูดและขออนุญาตเมื่อจำเป็น", "Tap ⚙︎ Settings → Audio source → Microphone.\n\nUse it for conversations, lessons, meetings or a physical TV. Inform speakers and obtain permission where required."},
                {"🌐", "เลือกภาษาเสียงและภาษาซับ", "Choose speech and caption languages", "ใน ⚙︎ ตั้งค่า เลือกภาษาเสียงของผู้พูด และภาษาซับที่อยากอ่าน\n\nไทย → ไทย : ถอดเสียงภาษาไทย\nอังกฤษ → อังกฤษ : ถอดเสียงอังกฤษ\nอังกฤษ → ไทย : แปลเป็นภาษาไทย\nไทย → อังกฤษ : แปลเป็นภาษาอังกฤษ\n\nเลือกภาษาเดียวกันถ้าไม่ต้องการแปล", "In ⚙︎ Settings, select the spoken language and the language you want to read.\n\nThai → Thai: Thai captions\nEnglish → English: English captions\nEnglish → Thai: Thai translation\nThai → English: English translation\n\nUse the same language if you do not want translation."},
                {"▶  /  ■", "เริ่มและหยุดรับเสียง", "Start and stop listening", "กด ▶ ปุ่มกลางเพื่อเริ่ม และอนุญาตสิทธิ์รับเสียงเมื่อระบบถาม\n\nกด ■ ปุ่มเดิมเพื่อหยุด เมื่อเริ่มรอบใหม่ ข้อความเดิมอาจถูกล้าง หากต้องการเก็บข้อความ ให้อ่านหรือคัดลอกก่อนเริ่มรอบใหม่", "Tap the center ▶ button to start and allow audio access when prompted.\n\nTap the same button ■ to stop. Starting a new session may clear previous text; read or copy any text you need first."},
                {"CC", "เปิดหน้าต่างซับลอย", "Open floating captions", "หลังเริ่มรับเสียงแล้ว กดปุ่ม CC ด้านล่างซ้าย\n\nครั้งแรกอาจต้องอนุญาตให้ VoxSila แสดงทับแอปอื่นในหน้าตั้งค่าของ Android แล้วกลับมาแตะ CC อีกครั้ง", "After starting audio capture, tap CC at the bottom left.\n\nOn first use, Android may require permission to display over other apps. Enable it for VoxSila, return, and tap CC again."},
                {"⌂  →  ▶", "ออกไปดูแอปอื่น", "Go to another app", "เมื่อซับลอยเปิดแล้ว กดปุ่ม Home ของมือถือ หรือปัดขึ้นเพื่อกลับหน้าหลักของ Android แล้วเปิด YouTube หรือแอปที่ต้องการ\n\nไม่ต้องกดหยุดรับเสียงหรือบังคับปิด VoxSila ซับลอยจะแสดงระหว่างที่เซสชันยังทำงานและแอปต้นทางอนุญาตให้รับเสียง", "With floating captions open, press your phone's Home button or use the Home gesture, then open YouTube or another app.\n\nDo not stop capture or force-close VoxSila. Captions can remain visible while the session is active and the source permits audio capture."},
                {"clip_cut_icon", "เริ่มรับเสียงคลิปใหม่ทันที", "Switch to a new clip", "เมื่อปัดหน้าจอเปลี่ยนคลิปใน TikTok, Facebook หรือ YouTube Shorts ให้กดปุ่มตามรูปด้านบนที่หน้าต่างซับลอยหลังเปลี่ยนคลิป เพื่อข้ามคิวเสียงเก่าและเริ่มรับเสียงคลิปใหม่โดยไม่ต้องรอคลิปเดิม\n\nปุ่มนี้ใช้กับเสียงภายในเครื่อง ไม่ใช่ปุ่มหยุดรับเสียง", "After swiping to a new clip in TikTok, Facebook or YouTube Shorts, tap the button shown above on the floating captions to discard queued audio from the previous clip and start capturing the new clip without waiting for the old queue.\n\nThis is for internal audio, not the stop button."},
                {"↔  ↕", "ลากซับลอย", "Move floating captions", "แตะค้างบริเวณแถบด้านบนของหน้าต่างซับลอย ทางซ้ายของ ▼ และ × แล้วลากไปตำแหน่งที่อ่านสะดวก เช่น ด้านบนหรือด้านล่างของวิดีโอ", "Touch and hold the top strip of the floating window, to the left of ▼ and ×, then drag it to a comfortable reading position."},
                {"▼  A  A", "ปรับหน้าต่างซับลอย", "Customize floating captions", "กด ▼ เพื่อเปิดตั้งค่าซับลอย เลือกภาษา ปรับแถบ A–A เพื่อเปลี่ยนขนาดตัวอักษร และปรับความทึบพื้นหลัง 0–100%\n\n0% คือพื้นหลังโปร่งใส ส่วน 100% คือพื้นหลังทึบ กด ▲ เพื่อพับเมนู", "Tap ▼ to open floating settings. Select languages, adjust the A–A font-size slider, and change background opacity from 0 to 100%.\n\n0% is transparent; 100% is opaque. Tap ▲ to collapse the menu."},
                {"⌨  ➤", "พิมพ์ข้อความเพื่อสื่อสาร", "Type to communicate", "กดปุ่มแป้นพิมพ์ด้านล่างขวา พิมพ์ข้อความแล้วกด ➤ เพื่อส่งไปแสดงในหน้าสนทนา กด × ที่ช่องพิมพ์เพื่อปิดช่องพิมพ์", "Tap the keyboard button at the bottom right, type a message and tap ➤ to display it in the conversation. Tap × on the composer to close it."},
                {"⇅", "สนทนาสองฝั่ง", "Face-to-face conversation", "กด ⇅ ด้านบนเพื่อเปิดโหมดสนทนาสองฝั่ง ให้คนที่นั่งตรงข้ามอ่านข้อความได้ ลากแถบแบ่งหน้าจอเพื่อปรับพื้นที่ และกด ⇅ อีกครั้งเพื่อกลับหน้าหลัก", "Tap ⇅ at the top for face-to-face mode so the person opposite you can read. Drag the divider to adjust space and tap ⇅ again to return."},
                {"⚙︎  /  i", "ตั้งค่าและความเป็นส่วนตัว", "Settings and privacy", "⚙︎ ใช้เปลี่ยนภาษาแอป แหล่งเสียง ภาษาเสียง ภาษาซับ และขนาดตัวอักษร\n\ni ใช้อ่านข้อตกลง นโยบายความเป็นส่วนตัว ถอนการอนุญาตรับเสียง และแจ้งปัญหา", "⚙︎ changes app language, audio source, speech language, caption language and text size.\n\ni opens terms, privacy notice, audio permission withdrawal and issue reporting."},
                {"×  /  ■", "ปิดซับและสิ้นสุดการใช้งาน", "Close captions and stop", "กด × ที่ซับลอยเพื่อปิดหน้าต่าง การปิดซับลอยอย่างเดียวไม่ได้หยุดรับเสียงเสมอไป\n\nกลับ VoxSila แล้วกด ■ หยุด หรือสิ้นสุดการรับเสียงจากการแจ้งเตือนของ Android หากต้องการถอนสิทธิ์รับเสียง ให้เปิด i → 🎤", "Tap × on floating captions to close the window. Closing the window alone may not stop audio capture.\n\nReturn to VoxSila and tap ■ Stop or end capture from the Android notification. To withdraw audio permission, open i → 🎤."},
                {"✓", "พร้อมเริ่มใช้งาน", "Ready to get started", "เลือกแหล่งเสียงให้เหมาะกับสถานการณ์ เลือกภาษา แล้วกดเริ่มได้เลย\n\nหากต้องการทบทวน กด 📖 ข้างปุ่ม i ได้ทุกเวลา", "Choose an audio source, select languages and start listening.\n\nTap 📖 beside i whenever you want to review this guide."}
        };
        final int index = Math.max(0, Math.min(page, pages.length - 1));
        final boolean thai = "th".equals(HearMeText.uiLanguage());
        final String[] entry = pages[index];
        final boolean last = index == pages.length - 1;
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(20), dp(12), dp(20), dp(16));
        TextView progress = label(helpText("ขั้นตอน ", "Step ") + (index + 1) + " / " + pages.length,
                13, PURPLE, true);
        body.addView(progress, fullRow(0));
        android.widget.ProgressBar bar = new android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(pages.length);
        bar.setProgress(index + 1);
        bar.setProgressTintList(ColorStateList.valueOf(PURPLE));
        body.addView(bar, fullRow(6));
        LinearLayout feature = new LinearLayout(this);
        feature.setOrientation(LinearLayout.VERTICAL);
        feature.setPadding(dp(12), dp(12), dp(12), dp(12));
        feature.setBackground(shape(0xFFF0E9FF, 0xFFD5C9FA, 18));
        LinearLayout icons = new LinearLayout(this);
        icons.setGravity(Gravity.CENTER);
        String[][] marks = {{"book"},{"gear","play"},{"gear","mic"},{"gear","language"},
                {"play","stop"},{"cc"},{"home","play"},{"clip"},{"dragH","dragV"},
                {"down","A","A"},{"keyboard","send"},{"face"},{"gear","info"},
                {"close","stop"},{"check"}};
        for (String mark : marks[index]) addGuideIcon(icons, mark, 52);
        feature.addView(icons, fullRow(0));
        TextView heading = label(entry[thai ? 1 : 2], 22, INK, true);
        feature.addView(heading, fullRow(10));
        String guideCopy = entry[thai ? 3 : 4].replace("📖", helpText("คู่มือ", "Guide"))
                .replace("🎤", helpText("ไมโครโฟน", "Microphone"));
        TextView explanation = label(guideCopy, 17, INK, false);
        explanation.setLineSpacing(dp(4), 1.0f);
        feature.addView(explanation, fullRow(8));
        body.addView(feature, fullRow(16));
        if (index == 8) {
            body.addView(label(helpText("ความหมายของปุ่มสำคัญ", "Key controls"), 18, PURPLE, true), fullRow(12));
            addGuideSummary(body, "play", "เริ่ม / หยุด", "Start / stop", "กดปุ่มกลางเพื่อเริ่ม กดปุ่มสี่เหลี่ยมเพื่อหยุด", "Start with the center button; tap the square to stop.");
            addGuideSummary(body, "cc", "ซับลอย", "Floating captions", "เปิดหน้าต่างซับลอยหลังเริ่มรับเสียง", "Open floating captions after starting capture.");
            addGuideSummary(body, "clip", "เปลี่ยนคลิป", "New clip", "ตัดคิวเสียงเก่าเมื่อปัดไปคลิปใหม่", "Discard old queued audio after swiping to a new clip.");
            addGuideSummary(body, "keyboard", "พิมพ์ตอบ", "Type a reply", "พิมพ์ข้อความเพื่อแสดงในหน้าสนทนา", "Type a message to display in the conversation.");
            addGuideSummary(body, "down", "เลือกภาษา", "Choose language", "เปิดตั้งค่าซับลอยเพื่อเลือกภาษา", "Open floating settings to choose languages.");
            addGuideSummary(body, "close", "ปิดหน้าต่าง", "Close window", "ปิดซับลอย ไม่ได้หยุดรับเสียงเสมอไป", "Close captions; capture may continue.");
        }
        if (index == 3) {
            TextView credit = label(helpText("การแปลข้ามภาษาใช้ Google Translate", "Cross-language translation is powered by Google Translate"), 14, INK, false);
            body.addView(credit, fullRow(12));
            Button learn = new Button(this);
            learn.setAllCaps(false);
            learn.setText("Google Translate / Google Cloud");
            learn.setOnClickListener(v -> openTranslationReference());
            body.addView(learn, fullRow(6));
        }
        ScrollView scroll = new ScrollView(this);
        scroll.addView(body, new ScrollView.LayoutParams(-1, -2));
        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(HearMeText.t("วิธีใช้งาน"))
                .setView(scroll)
                .setCancelable(false)
                .setNegativeButton(helpText("ข้าม", "Skip"), (dialog, which) -> finishUsageGuide())
                .setPositiveButton(last ? helpText("เริ่มใช้งาน", "Get started") : helpText("ถัดไป", "Next"),
                        (dialog, which) -> {
                            if (last) finishUsageGuide();
                            else showGuidePage(index + 1);
                        });
        if (index > 0) builder.setNeutralButton(helpText("ย้อนกลับ", "Back"),
                (dialog, which) -> showGuidePage(index - 1));
        builder.show();
    }

    private void addGuideIcon(LinearLayout row, String mark, int size) {
        View icon;
        if ("play".equals(mark) || "stop".equals(mark) || "cc".equals(mark) || "keyboard".equals(mark)) {
            int kind = "cc".equals(mark) ? 0 : "keyboard".equals(mark) ? 2 : 1;
            IconControl control = new IconControl(this, kind);
            styleIconControl(control, mark, size, kind);
            if ("stop".equals(mark)) control.setStopGlyph(true);
            control.setElevation(0);
            icon = control;
        } else if ("clip".equals(mark)) {
            android.widget.ImageView image = new android.widget.ImageView(this);
            image.setImageResource(R.drawable.ic_next_clip_outline);
            image.setScaleType(android.widget.ImageView.ScaleType.CENTER_INSIDE);
            image.setBackground(controlCircle(new int[]{0xFF9B55ED, 0xFF5324B7}, Color.WHITE));
            icon = image;
        } else {
            String glyph = "gear".equals(mark) ? "⚙︎" : "face".equals(mark) ? "⇅"
                    : "info".equals(mark) ? "i" : "close".equals(mark) ? "×"
                    : "down".equals(mark) ? "▼" : "dragH".equals(mark) ? "↔︎"
                    : "dragV".equals(mark) ? "↕︎" : "home".equals(mark) ? "⌂"
                    : "send".equals(mark) ? "➤" : "check".equals(mark) ? "✓"
                    : "language".equals(mark) ? "A → A" : "mic".equals(mark) ? "MIC"
                    : "book".equals(mark) ? "▤" : "A";
            TextView t = label(glyph, ("language".equals(mark) || "mic".equals(mark)) ? 14 : 26, Color.WHITE, true);
            t.setGravity(Gravity.CENTER);
            t.setBackground(controlCircle(new int[]{0xFF9B55ED, 0xFF5324B7}, Color.WHITE));
            icon = t;
        }
        icon.setClickable(false);
        icon.setFocusable(false);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(size), dp(size));
        p.setMargins(dp(4), dp(2), dp(4), dp(2));
        row.addView(icon, p);
    }

    private void addGuideSummary(LinearLayout parent, String mark, String th, String en, String descTh, String descEn) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(4), dp(6), dp(8), dp(6));
        row.setBackground(shape(0xFFF0E9FF, 0xFFE5DDF7, 12));
        addGuideIcon(row, mark, 44);
        LinearLayout copy = new LinearLayout(this);
        copy.setOrientation(LinearLayout.VERTICAL);
        copy.addView(label(helpText(th,en), 15, PURPLE, true), fullRow(0));
        copy.addView(label(helpText(descTh,descEn), 14, INK, false), fullRow(2));
        row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1f));
        parent.addView(row, fullRow(6));
    }

    private void finishUsageGuide() {
        getSharedPreferences(PREF_UI, MODE_PRIVATE).edit()
                .putBoolean("onboarding_done_v1", true).apply();
    }

    private String helpText(String thai, String english) {
        return "th".equals(HearMeText.uiLanguage()) ? thai : english;
    }

    private void addHelpRow(LinearLayout parent, String title, Runnable action) {
        Button row = new Button(this);
        row.setAllCaps(false);
        row.setText(HearMeText.t(title) + "  ›");
        row.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        row.setTextColor(INK);
        row.setTextSize(15);
        row.setMinHeight(dp(48));
        row.setPadding(dp(8), dp(6), dp(8), dp(6));
        row.setBackgroundTintList(null);
        row.setBackground(shape(0xFFFCFAFF, 0xFFE5DDF7, 12));
        row.setOnClickListener(v -> action.run());
        parent.addView(row, fullRow(4));
    }

    private String packageVersion() {
        try {
            String name = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            return name == null ? "" : "v" + name;
        } catch (PackageManager.NameNotFoundException e) {
            return "";
        }
    }

    private String appVersionLabel() { return packageVersion() + " (Step 145)"; }

    private void onVersionTap() {
        if (developerEnabled()) { showDiagnostics(); return; }
        long now = android.os.SystemClock.elapsedRealtime();
        if (now - lastVersionTap > 3000L) versionTaps = 0;
        lastVersionTap = now;
        if (++versionTaps >= 7) {
            versionTaps = 0;
            getSharedPreferences(PREF_UI, MODE_PRIVATE).edit().putBoolean(PREF_DEVELOPER, true).apply();
            Toast.makeText(this, helpText("เปิดโหมดนักพัฒนาแล้ว", "Developer mode enabled"), Toast.LENGTH_SHORT).show();
            showDiagnostics();
        }
    }

    private void showPremiumSplash(android.widget.FrameLayout root, View content) {
        splashLayer = new android.widget.FrameLayout(this);
        splashLayer.setBackgroundColor(Color.WHITE);
        splashLayer.setClickable(true);
        splashLayer.setFocusable(true);
        content.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        splashLayer.addView(new PremiumSplashView(this), new android.widget.FrameLayout.LayoutParams(-1, -1));
        TextView version = label(packageVersion(), 12, 0xFF480C78, false);
        version.setTypeface(Typeface.create("serif", Typeface.ITALIC));
        android.widget.FrameLayout.LayoutParams vp = new android.widget.FrameLayout.LayoutParams(
                -2, -2, Gravity.BOTTOM | Gravity.RIGHT);
        vp.rightMargin = dp(12);
        vp.bottomMargin = dp(10);
        splashLayer.addView(version, vp);
        root.addView(splashLayer, new android.widget.FrameLayout.LayoutParams(-1, -1));
        getWindow().setStatusBarColor(Color.WHITE);
        getWindow().setNavigationBarColor(Color.WHITE);
        uiHandler.postDelayed(finishSplashTask, 1550L);
    }

    private void finishPremiumSplash() {
        if (splashLayer != null) {
            android.widget.FrameLayout root = (android.widget.FrameLayout) splashLayer.getParent();
            if (root != null) {
                root.removeView(splashLayer);
                if (root.getChildCount() > 0)
                    root.getChildAt(0).setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
            }
            splashLayer = null;
            getWindow().setStatusBarColor(0xFFF0E9FF);
            getWindow().setNavigationBarColor(0xFFE4EEFF);
        }
        if (guideDeferred && activityVisible && !isFinishing() && !isDestroyed()) {
            guideDeferred = false;
            showFirstLaunch();
        }
    }

    private boolean developerEnabled() {
        return getSharedPreferences(PREF_UI, MODE_PRIVATE).getBoolean(PREF_DEVELOPER, false);
    }

    private void showDiagnostics() {
        if (!developerEnabled()) return;
        new AlertDialog.Builder(this)
                .setTitle(helpText("ข้อมูลสำหรับนักพัฒนา", "Developer diagnostics"))
                .setMessage(InternalAudioService.getBenchmarkReport() + "\n\n"
                        + (status == null ? "" : status.getText().toString()))
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    private void showAbout() {
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(24), dp(12), dp(24), dp(16));
        body.addView(label("VoxSila", 24, INK, true), fullRow(0));
        body.addView(label("Translation powered by Google Translate (ML Kit)", 13, INK, false), fullRow(4));
        body.addView(label(helpText("ตัวช่วยอ่านซับและแปลภาษาจากเสียงพูด",
                "Speech captions and translation for everyone"), 16, INK, false), fullRow(8));
        TextView version = label(helpText("เวอร์ชัน ", "Version ") + appVersionLabel(), 16, PURPLE, true);
        version.setMinHeight(dp(48));
        version.setGravity(Gravity.CENTER_VERTICAL);
        body.addView(version, fullRow(8));
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(HearMeText.t("เกี่ยวกับ VoxSila"))
                .setView(body)
                .setPositiveButton(android.R.string.ok, null)
                .create();
        final int[] taps = {0};
        version.setOnClickListener(v -> {
            if (developerEnabled()) {
                dialog.dismiss();
                showDiagnostics();
                return;
            }
            if (++taps[0] == 7) {
                getSharedPreferences(PREF_UI, MODE_PRIVATE).edit().putBoolean(PREF_DEVELOPER, true).apply();
                Toast.makeText(this, helpText("เปิดโหมดนักพัฒนาแล้ว", "Developer mode enabled"), Toast.LENGTH_SHORT).show();
                dialog.dismiss();
                showDiagnostics();
            }
        });
        if (developerEnabled()) {
            addHelpRow(body, "ข้อมูลสำหรับนักพัฒนา", () -> { dialog.dismiss(); showDiagnostics(); });
            addHelpRow(body, "ปิดโหมดนักพัฒนา", () -> {
                getSharedPreferences(PREF_UI, MODE_PRIVATE).edit().putBoolean(PREF_DEVELOPER, false).apply();
                dialog.dismiss();
            });
        }
        dialog.show();
    }

    private void showIssueReport() {
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(20), dp(8), dp(20), dp(8));
        body.addView(label(helpText(
                "อธิบายปัญหาที่พบ แล้วเลือกแอปที่ต้องการใช้ส่งรายงานด้วยตนเอง กรุณาอย่าใส่ข้อมูลส่วนตัวหรือบทสนทนาที่เป็นความลับ",
                "Describe the issue, then choose an app to share the report yourself. Do not include private or confidential conversations."),
                15, INK, false), fullRow(0));
        android.widget.EditText detail = new android.widget.EditText(this);
        detail.setHint(helpText("รายละเอียดปัญหา", "Issue details"));
        detail.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        detail.setMinLines(3);
        detail.setMaxLines(6);
        body.addView(detail, fullRow(8));
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(HearMeText.t("แจ้งปัญหา"))
                .setView(body)
                .setNegativeButton(HearMeText.t("ยกเลิก"), null)
                .setPositiveButton(helpText("แชร์รายงาน", "Share report"), null)
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String description = detail.getText().toString().trim();
            if (description.isEmpty()) {
                detail.setError(helpText("กรุณาระบุปัญหา", "Please describe the issue"));
                return;
            }
            // No audio, transcript, device identifiers, logs or benchmark text are attached.
            String report = "VoxSila " + appVersionLabel() + "\nAndroid " + Build.VERSION.RELEASE
                    + "\n\n" + description;
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType("text/plain");
            share.putExtra(Intent.EXTRA_SUBJECT, "VoxSila issue report");
            share.putExtra(Intent.EXTRA_TEXT, report);
            try {
                startActivity(Intent.createChooser(share, helpText("แชร์รายงานปัญหา", "Share issue report")));
                dialog.dismiss();
            } catch (RuntimeException e) {
                Toast.makeText(this, helpText("ไม่พบแอปสำหรับแชร์", "No sharing app available"), Toast.LENGTH_SHORT).show();
            }
        }));
        dialog.show();
    }

    private boolean legalThai() { return "th".equals(HearMeText.uiLanguage()); }

    private void openTranslationReference() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(LegalNotice.GOOGLE_TRANSLATION_URL)));
        } catch (RuntimeException e) {
            Toast.makeText(this, LegalNotice.GOOGLE_TRANSLATION_URL, Toast.LENGTH_LONG).show();
        }
    }

    private void showThirdPartyCredits() {
        final String title = helpText("เครดิตและใบอนุญาต AI", "AI credits and licenses");
        showLicenseText(title, LegalNotice.thirdPartyCredits(legalThai()), true);
    }

    private void showLicenseText(String title, String contents, boolean summary) {
        ScrollView scroll = new ScrollView(this);
        TextView text = new TextView(this);
        text.setTextColor(INK);
        text.setTextSize(15);
        text.setPadding(dp(18), dp(12), dp(18), dp(16));
        text.setText(contents);
        text.setTextIsSelectable(true);
        // URLs are references only; no network request is made when opening this screen.
        scroll.addView(text, new ScrollView.LayoutParams(-1, -2));
        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(title).setView(scroll)
                .setPositiveButton(helpText("ปิด", "Close"), null);
        if (summary) builder.setNeutralButton(helpText("ใบอนุญาตฉบับเต็ม", "Full license texts"),
                (d,w) -> showBundledLicenseTexts());
        else builder.setNeutralButton(helpText("ย้อนกลับ", "Back"), (d,w) -> showThirdPartyCredits());
        builder.show();
    }

    private void showBundledLicenseTexts() {
        try (java.io.InputStream in = getAssets().open("third-party-licenses.txt");
             java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int count;
            while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
            showLicenseText(helpText("ใบอนุญาตต้นฉบับ (รายการบางส่วน)", "Original licenses (partial inventory)"),
                    out.toString("UTF-8"), false);
        } catch (java.io.IOException e) {
            new AlertDialog.Builder(this).setTitle(helpText("ใบอนุญาต", "Licenses"))
                    .setMessage(helpText("เปิดไฟล์ไม่ได้ กรุณาแจ้งปัญหา", "Unable to read bundled licenses. Please report this issue."))
                    .setPositiveButton(helpText("ปิด", "Close"), null).show();
        }
    }

    private void showLegalTerms() {
        new AlertDialog.Builder(this)
                .setTitle(helpText("ข้อตกลงการใช้งาน", "Terms of use"))
                .setMessage(LegalNotice.terms(legalThai()))
                .setNeutralButton("Google Translate", (d,w) -> openTranslationReference())
                .setPositiveButton(android.R.string.ok, null).show();
    }

    private void showPrivacyNotice() {
        new AlertDialog.Builder(this)
                .setTitle(helpText("นโยบายความเป็นส่วนตัว", "Privacy notice"))
                .setMessage(LegalNotice.privacy(legalThai()))
                .setNeutralButton(helpText("ตั้งค่าสิทธิ์ Android", "Android permissions"), (d,w) ->
                        startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.parse("package:" + getPackageName()))))
                .setPositiveButton(android.R.string.ok, null).show();
    }

    private boolean ensureAudioDisclosure(boolean playback, Runnable continueCapture) {
        if (LegalNotice.audioAllowed(this, playback)) return true;
        if (!LegalNotice.accepted(this)) {
            startActivity(new Intent(this, TermsActivity.class));
            finish();
            return false;
        }
        new AlertDialog.Builder(this)
                .setTitle(playback ? helpText("อนุญาตรับเสียงภายใน", "Allow playback audio")
                        : helpText("อนุญาตไมโครโฟน", "Allow microphone"))
                .setMessage(LegalNotice.audioDisclosure(legalThai(), playback))
                .setNegativeButton(helpText("ไม่อนุญาต", "Decline"), null)
                .setPositiveButton(helpText("อนุญาตและดำเนินการต่อ", "Allow and continue"), (d,w) -> {
                    if (LegalNotice.allowAudio(this, playback)) continueCapture.run();
                }).show();
        return false;
    }

    private void withdrawAudioPermission() {
        new AlertDialog.Builder(this)
                .setTitle(helpText("ถอนการอนุญาตรับเสียง", "Withdraw audio permission"))
                .setMessage(helpText("หยุดรับเสียงทันที และถามการอนุญาตใหม่เมื่อกดเริ่มครั้งต่อไป",
                        "Stop audio capture now and ask again before the next session."))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(helpText("ถอนการอนุญาต", "Withdraw"), (d,w) -> {
                    LegalNotice.revokeAudio(this);
                    if (service != null) { service.stopListening(); service.hideFloatingWindow(); }
                    stopService(new Intent(this, InternalAudioService.class));
                    starting = false;
                    internalStartDeadline = 0;
                    refreshButtons();
                }).show();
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

    // The typed messages are a separate, bounded UI history in the same caption card.
    // Never write user-entered text into recognition or translation service state.
    private void createTypingBar(LinearLayout parent) {
        typingBar = new LinearLayout(this);
        typingBar.setOrientation(LinearLayout.HORIZONTAL);
        typingBar.setGravity(Gravity.CENTER_VERTICAL);
        typingBar.setPadding(dp(2), dp(4), dp(2), dp(4));
        typingBar.setBackground(shape(0xFFF8F5FF, 0xFFD5C9FA, 18));
        typingBar.setVisibility(View.GONE);
        Button close = new Button(this);
        close.setText("×");
        close.setTextSize(25);
        close.setTextColor(PURPLE);
        close.setAllCaps(false);
        close.setPadding(0,0,0,0);
        close.setMinWidth(0); close.setMinimumWidth(0);
        close.setMinHeight(0); close.setMinimumHeight(0);
        close.setBackgroundTintList(null);
        close.setBackground(shape(0xFFF8F5FF, 0xFFF8F5FF, 12));
        close.setContentDescription(HearMeText.t("ปิดช่องพิมพ์"));
        close.setTooltipText(HearMeText.t("ปิดช่องพิมพ์"));
        close.setOnClickListener(v -> setComposerVisible(false, false));
        typingBar.addView(close, new LinearLayout.LayoutParams(dp(48),dp(48)));
        typingInput = new android.widget.EditText(this);
        typingInput.setHint(HearMeText.t("พิมพ์ข้อความ"));
        typingInput.setText(typingDraft);
        typingInput.setTextColor(INK);
        typingInput.setHintTextColor(0xFF776C95);
        typingInput.setTextSize(17);
        typingInput.setBackground(shape(Color.WHITE, 0xFFD5C9FA, 16));
        typingInput.setPadding(dp(12), dp(8), dp(12), dp(8));
        typingInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        typingInput.setMinLines(1);
        typingInput.setMaxLines(3);
        typingInput.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(1000)});
        typingInput.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                scheduleTypedDraft();
            }
            @Override public void afterTextChanged(android.text.Editable s) {}
        });
        LinearLayout.LayoutParams inputParams = new LinearLayout.LayoutParams(0,-2,1f);
        inputParams.setMarginEnd(dp(6));
        typingInput.setMinHeight(dp(48));
        typingBar.addView(typingInput, inputParams);
        Button send = new Button(this);
        send.setText("➤");
        send.setTextColor(Color.WHITE);
        send.setTextSize(21);
        send.setAllCaps(false);
        send.setPadding(0,0,0,0);
        send.setMinWidth(0); send.setMinimumWidth(0);
        send.setMinHeight(0); send.setMinimumHeight(0);
        send.setContentDescription(HearMeText.t("ส่ง"));
        send.setTooltipText(HearMeText.t("ส่ง"));
        send.setBackgroundTintList(null);
        send.setBackground(shape(PURPLE, PURPLE, 24));
        send.setOnClickListener(v -> sendTypedMessage());
        typingBar.addView(send, new LinearLayout.LayoutParams(dp(48),dp(48)));
        parent.addView(typingBar, fullRow(4));
    }

    private void toggleTypingBar() {
        if (typingBar == null) return;
        boolean show = typingBar.getVisibility() != View.VISIBLE;
        setComposerVisible(show, show);
    }

    private void setComposerVisible(boolean show, boolean requestKeyboard) {
        if (typingBar == null) return;
        android.view.inputmethod.InputMethodManager imm =
                (android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);
        if (show) {
            setSettingsOpen(false);
            mainControls.setVisibility(View.GONE);
            versionFooter.setVisibility(View.GONE);
            mainLayout.setPadding(dp(14),dp(12),dp(14),0);
            typingBar.setVisibility(View.VISIBLE);
            uiHandler.removeCallbacks(releaseTypedIdle);
            scheduleTypedDraft();
            if (requestKeyboard) {
                typingInput.requestFocus();
                typingInput.setSelection(typingInput.length());
                typingInput.post(() -> {
                    if (imm != null && typingBar.getVisibility() == View.VISIBLE)
                        imm.showSoftInput(typingInput, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
                });
            }
            scrollTranscriptToEnd();
        } else {
            if (imm != null) imm.hideSoftInputFromWindow(typingInput.getWindowToken(),0);
            typingInput.clearFocus();
            typingBar.setVisibility(View.GONE);
            uiHandler.removeCallbacks(prepareDraftTask);
            scheduleTypedRelease();
            mainControls.setVisibility(View.VISIBLE);
            versionFooter.setVisibility(View.VISIBLE);
            mainLayout.setPadding(dp(14),dp(12),dp(14),dp(12));
        }
    }

    // A new capture session resets both sides of the conversation. Stopping,
    // changing settings and recreating the activity do not call this method.
    private void resetTypedConversation() {
        // Invalidate callbacks before closing the client. A late result must
        // not repopulate a cleared chat or interfere with a subsequent request.
        activeTyped = null;
        typedQueue.clear();
        closeTypedClient();
        for (TextView view : typedViews) transcriptBody.removeView(view);
        typedViews.clear();
        typedIds.clear();
        typedMessages.clear();
        typedHasTranslation = false;
        updateTranslationCredit();
        typingDraft = "";
        if (typingInput != null) typingInput.setText("");
        if (captions != null && speechViews.isEmpty())
            captions.setVisibility(captions.length() == 0 ? View.GONE : View.VISIBLE);
        refreshOppositeText();
    }

    private void sendTypedMessage() {
        String message = typingInput.getText().toString().trim();
        if (message.isEmpty()) return;
        if (typedMessages.size() >= 30) {
            typedMessages.remove(0);
            typedIds.remove(0);
            transcriptBody.removeView(typedViews.remove(0));
        }
        String source = typedSelectedSource();
        String target = typedSelectedTarget();
        boolean both = !internalMode() && displaySwitch.isChecked();
        boolean translate = !source.equals(target);
        String cached = translate && typedPairMatches(source, target) && message.equals(draftText)
                && draftResult != null && draftResult.isSuccessful() ? draftResult.getResult() : null;
        boolean cacheHit = cached != null && !cached.trim().isEmpty();
        String display = !translate ? message : cacheHit
                ? (both ? message + "\n" + cached : cached)
                : message + "\n" + HearMeText.t("กำลังแปลข้อความ...");
        typedMessages.add(display);
        long id = ConversationRow.nextId();
        typedIds.add(id);
        TextView bubble = addTypedBubble(display, id);
        if (cacheHit) typedHasTranslation = true;
        updateTranslationCredit();
        if (translate && !cacheHit) {
            TypedTranslation job = new TypedTranslation(message, source, target, both, bubble);
            if (typedQueue.size() >= 8) updateTypedBubble(job, typedFailure(job, "คิวแปลข้อความเต็ม กรุณาส่งใหม่"));
            else {
                typedQueue.addLast(job);
                drainTypedQueue();
            }
        }
        typingInput.setText("");
        typingDraft = "";
        typingInput.requestFocus();
        // Keep the composer and keyboard open for the next message.
        scrollTranscriptToEnd();
    }

    private TextView addTypedBubble(String message, long id) {
        TextView bubble = label(message, mainFontSize, INK, false);
        bubble.setBackground(shape(0xFFEAE1FF, 0xFFEAE1FF, 16));
        bubble.setPadding(dp(12),dp(8),dp(12),dp(8));
        bubble.setMaxWidth(Math.max(dp(100), getResources().getDisplayMetrics().widthPixels - dp(100)));
        bubble.setTextIsSelectable(true);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2,-2);
        p.gravity = Gravity.RIGHT;
        p.topMargin = dp(6);
        typedViews.add(bubble);
        insertConversationView(bubble, id, p);
        refreshTypedPresentation();
        captions.setVisibility(View.GONE);
        refreshOppositeText();
        return bubble;
    }

    // Face-to-face mode mirrors the latest typed message without piling up
    // bubbles. Keep all saved messages and pending translation jobs intact,
    // and restore ordinary chat history when leaving this mode.
    private void refreshTypedPresentation() {
        for (int i = 0; i < typedViews.size(); i++) {
            TextView view = typedViews.get(i);
            boolean latest = i == typedViews.size() - 1;
            view.setVisibility(!faceMode || latest ? View.VISIBLE : View.GONE);
            LinearLayout.LayoutParams p = (LinearLayout.LayoutParams) view.getLayoutParams();
            p.width = faceMode ? -1 : -2;
            p.gravity = faceMode ? Gravity.START : Gravity.RIGHT;
            p.topMargin = faceMode ? 0 : dp(6);
            view.setLayoutParams(p);
            view.setMaxWidth(faceMode ? Integer.MAX_VALUE
                    : Math.max(dp(100), getResources().getDisplayMetrics().widthPixels - dp(100)));
            view.setBackground(faceMode ? null : shape(0xFFEAE1FF, 0xFFEAE1FF, 16));
            view.setPadding(faceMode ? 0 : dp(12), faceMode ? dp(3) : dp(8),
                    faceMode ? 0 : dp(12), faceMode ? dp(3) : dp(8));
        }
    }

    private String typedFailure(TypedTranslation job, String reason) {
        return job.original + "\n" + HearMeText.t(reason);
    }

    private void updateTypedBubble(TypedTranslation job, String value) {
        if (typedDisposed || transcriptBody == null) return;
        int index = typedViews.indexOf(job.bubble);
        if (index < 0 || index >= typedMessages.size()) return;
        boolean follow = nearTranscriptBottom();
        typedMessages.set(index, value);
        job.bubble.setText(value);
        refreshOppositeText();
        if (follow) scrollTranscriptToEnd();
    }

    private String typedSelectedSource() {
        return internalMode() ? selectedInternalSource()
                : LANGUAGES[safeIndex(languageSpinner.getSelectedItemPosition())][0];
    }

    private String typedSelectedTarget() {
        return LANGUAGES[safeIndex(translationSpinner.getSelectedItemPosition())][0];
    }

    private boolean typedPairMatches(String source, String target) {
        return typedTranslator != null && source.equals(typedSource) && target.equals(typedTarget);
    }

    private boolean typedSupported(String source, String target) {
        return com.google.mlkit.nl.translate.TranslateLanguage.getAllLanguages().contains(source)
                && com.google.mlkit.nl.translate.TranslateLanguage.getAllLanguages().contains(target);
    }

    // One retained client and shared model-readiness task for the chosen pair.
    // No network text translation; ML Kit may download missing model files.
    private com.google.mlkit.nl.translate.Translator ensureTypedClient(String source, String target) {
        if (typedPairMatches(source, target) && typedModel != null
                && (!typedModel.isComplete() || typedModel.isSuccessful())) return typedTranslator;
        closeTypedClient();
        typedTranslator = com.google.mlkit.nl.translate.Translation.getClient(
                new com.google.mlkit.nl.translate.TranslatorOptions.Builder()
                        .setSourceLanguage(source).setTargetLanguage(target).build());
        typedSource = source; typedTarget = target;
        typedModel = typedTranslator.downloadModelIfNeeded();
        return typedTranslator;
    }

    private void scheduleTypedDraft() {
        uiHandler.removeCallbacks(prepareDraftTask);
        if (!typedDisposed && typingBar != null && typingBar.getVisibility() == View.VISIBLE)
            uiHandler.postDelayed(prepareDraftTask, 350L);
    }

    private void scheduleTypedRelease() {
        uiHandler.removeCallbacks(releaseTypedIdle);
        if (!typedDisposed && (typingBar == null || typingBar.getVisibility() != View.VISIBLE))
            uiHandler.postDelayed(releaseTypedIdle, 30000L);
    }

    // At most one speculative translation in flight. Only an exact source,
    // target and text match may be used when the user sends a message.
    private void prepareTypedDraft() {
        if (typedDisposed || activeTyped != null || !typedQueue.isEmpty()
                || typingBar == null || typingBar.getVisibility() != View.VISIBLE) return;
        String source = typedSelectedSource(), target = typedSelectedTarget();
        if (source.equals(target) || !typedSupported(source, target)) {
            closeTypedClient(); return;
        }
        if (draftResult != null && !draftResult.isComplete()) return;
        try {
            final com.google.mlkit.nl.translate.Translator client = ensureTypedClient(source, target);
            final com.google.android.gms.tasks.Task<Void> ready = typedModel;
            if (!ready.isComplete()) {
                // One readiness callback per client, not one per keystroke.
                if (draftWaitingModel != ready) {
                    draftWaitingModel = ready;
                    ready.addOnCompleteListener(task -> {
                        if (typedDisposed || typedTranslator != client || typedModel != ready) return;
                        draftWaitingModel = null;
                        if (task.isSuccessful()) scheduleTypedDraft();
                    });
                }
                return;
            }
            if (!ready.isSuccessful()) return;
            String text = typingInput.getText().toString().trim();
            if (text.isEmpty() || (text.equals(draftText) && draftResult != null)) return;
            draftText = text;
            final com.google.android.gms.tasks.Task<String> result = client.translate(text);
            draftResult = result;
            result.addOnCompleteListener(task -> {
                if (typedDisposed || typedTranslator != client || draftResult != result) return;
                if (!text.equals(typingInput.getText().toString().trim())
                        || !typedPairMatches(typedSelectedSource(), typedSelectedTarget()))
                    scheduleTypedDraft();
            });
        } catch (RuntimeException ex) {
            closeTypedClient();
        }
    }

    private com.google.android.gms.tasks.Task<Void> draftWaitingModel;

    private void drainTypedQueue() {
        if (typedDisposed || activeTyped != null) return;
        uiHandler.removeCallbacks(releaseTypedIdle);
        TypedTranslation job;
        while ((job = typedQueue.pollFirst()) != null) {
            if (!typedViews.contains(job.bubble)) continue;
            final TypedTranslation next = job;
            if (!typedSupported(next.source, next.target)) {
                updateTypedBubble(next, typedFailure(next, "ภาษานี้ยังไม่รองรับ"));
                continue;
            }
            activeTyped = next;
            try {
                final com.google.mlkit.nl.translate.Translator client = ensureTypedClient(next.source, next.target);
                if (typedModel.isSuccessful()) {
                    translateTypedReady(next, client);
                } else {
                    armTypedTimeout(next, "ดาวน์โหลดภาษาไม่ได้ — เปลี่ยนภาษาหรือเช็กอินเทอร์เน็ต", 90000L);
                    typedModel.addOnCompleteListener(task -> {
                        if (!currentTyped(next, client)) return;
                        if (!task.isSuccessful()) {
                            finishTyped(next, typedFailure(next, "ดาวน์โหลดภาษาไม่ได้ — เปลี่ยนภาษาหรือเช็กอินเทอร์เน็ต"), false);
                        } else translateTypedReady(next, client);
                    });
                }
            } catch (RuntimeException ex) {
                finishTyped(next, typedFailure(next, "แปลไม่ได้ — ตรวจสอบโมเดลภาษา"), false);
            }
            return;
        }
        scheduleTypedDraft();
        scheduleTypedRelease();
    }

    private void translateTypedReady(TypedTranslation next, com.google.mlkit.nl.translate.Translator client) {
        if (!currentTyped(next, client)) return;
        armTypedTimeout(next, "แปลไม่ได้ — ตรวจสอบโมเดลภาษา", 15000L);
        try {
            // Reuse even an unfinished draft translation for the exact message.
            com.google.android.gms.tasks.Task<String> result =
                    next.original.equals(draftText) && draftResult != null
                    && (!draftResult.isComplete() || draftResult.isSuccessful())
                    ? draftResult : client.translate(next.original);
            result.addOnCompleteListener(task -> {
                if (!currentTyped(next, client)) return;
                String translated = task.isSuccessful() ? task.getResult() : null;
                if (translated == null || translated.trim().isEmpty()) {
                    finishTyped(next, typedFailure(next, "แปลไม่ได้ — ตรวจสอบโมเดลภาษา"), false);
                } else {
                    finishTyped(next, next.both ? next.original + "\n" + translated : translated, true);
                }
            });
        } catch (RuntimeException ex) {
            finishTyped(next, typedFailure(next, "แปลไม่ได้ — ตรวจสอบโมเดลภาษา"), false);
        }
    }

    private boolean currentTyped(TypedTranslation job, com.google.mlkit.nl.translate.Translator client) {
        return !typedDisposed && activeTyped == job && typedTranslator == client;
    }

    private void armTypedTimeout(TypedTranslation job, String reason, long ms) {
        if (typedTimeout != null) uiHandler.removeCallbacks(typedTimeout);
        typedTimeout = () -> {
            if (!typedDisposed && activeTyped == job) finishTyped(job, typedFailure(job, reason), false);
        };
        uiHandler.postDelayed(typedTimeout, ms);
    }

    private void closeTypedClient() {
        if (typedTimeout != null) { uiHandler.removeCallbacks(typedTimeout); typedTimeout = null; }
        uiHandler.removeCallbacks(prepareDraftTask);
        uiHandler.removeCallbacks(releaseTypedIdle);
        com.google.mlkit.nl.translate.Translator old = typedTranslator;
        typedTranslator = null;
        typedModel = null;
        draftWaitingModel = null;
        draftResult = null;
        draftText = typedSource = typedTarget = "";
        if (old != null) try { old.close(); } catch (RuntimeException ignored) {}
    }

    private void finishTyped(TypedTranslation job, String output, boolean success) {
        if (typedDisposed || activeTyped != job) return;
        activeTyped = null;
        if (typedTimeout != null) { uiHandler.removeCallbacks(typedTimeout); typedTimeout = null; }
        if (!success) closeTypedClient();
        if (success) typedHasTranslation = true;
        updateTypedBubble(job, output);
        updateTranslationCredit();
        drainTypedQueue();
    }

    private java.util.ArrayList<String> typedSnapshot() {
        java.util.ArrayList<String> snapshot = new java.util.ArrayList<>(typedMessages);
        java.util.ArrayList<TypedTranslation> pending = new java.util.ArrayList<>(typedQueue);
        if (activeTyped != null) pending.add(activeTyped);
        for (TypedTranslation job : pending) {
            int index = typedViews.indexOf(job.bubble);
            if (index >= 0 && index < snapshot.size())
                snapshot.set(index, typedFailure(job, "การแปลถูกขัดจังหวะ กรุณาส่งใหม่"));
        }
        return snapshot;
    }

    // One ordered conversation container. Speech revisions update their existing
    // row; a new row uses a new id. No parsing of repeated text or translations.
    private void insertConversationView(TextView view, long id, LinearLayout.LayoutParams p) {
        view.setTag(Long.valueOf(id));
        int index = transcriptBody.getChildCount();
        for (int i=1; i<transcriptBody.getChildCount(); i++) {
            Object tag = transcriptBody.getChildAt(i).getTag();
            if (tag instanceof Long && ((Long)tag) > id) { index=i; break; }
        }
        transcriptBody.addView(view,index,p);
    }

    // Combine consecutive recognition chunks into reading paragraphs.
    // Keep typed chat bubbles in chronological order and bilingual pairs intact.
    private java.util.List<ConversationRow> readingParagraphs(java.util.List<ConversationRow> raw) {
        java.util.ArrayList<ConversationRow> grouped = new java.util.ArrayList<>();
        long previousId = Long.MIN_VALUE;
        for (ConversationRow row : raw) {
            if (row.text == null || row.text.trim().isEmpty()) continue;
            boolean typedBetween = false;
            for (Long typedId : typedIds) {
                if (typedId > previousId && typedId < row.id) { typedBetween = true; break; }
            }
            int lastIndex = grouped.size() - 1;
            ConversationRow last = lastIndex >= 0 ? grouped.get(lastIndex) : null;
            if (last != null && !row.paragraphStart && !typedBetween
                    && row.id > previousId && last.text.indexOf('\n') < 0 && row.text.indexOf('\n') < 0) {
                grouped.set(lastIndex, new ConversationRow(last.id,
                        ThaiReadingText.join(last.text, row.text), true));
            } else {
                grouped.add(new ConversationRow(row.id, ThaiReadingText.normalize(row.text.trim()), true));
            }
            previousId = row.id;
        }
        return grouped;
    }

    private boolean speechHasTranslation() {
        return restoredHasTranslation || (internalMode() ? InternalAudioService.hasTranslatedHistory()
                : service != null && service.hasTranslatedHistory());
    }

    private void updateTranslationCredit() {
        if (translationCredit == null || audioSourceSpinner == null) return;
        boolean show = (!speechViews.isEmpty() && speechHasTranslation())
                || (!typedViews.isEmpty() && typedHasTranslation);
        int visibility = show ? View.VISIBLE : View.GONE;
        if (translationCredit.getVisibility() != visibility) translationCredit.setVisibility(visibility);
    }

    private void syncSpeechRows(java.util.List<ConversationRow> rows, String placeholder) {
        if (transcriptBody == null || captions == null) return;
        rows = readingParagraphs(rows);
        boolean follow = nearTranscriptBottom();
        boolean changed = false;
        java.util.HashSet<Long> keep = new java.util.HashSet<>();
        for (ConversationRow row : rows) keep.add(row.id);
        java.util.Iterator<java.util.Map.Entry<Long,TextView>> it = speechViews.entrySet().iterator();
        while (it.hasNext()) {
            java.util.Map.Entry<Long,TextView> e = it.next();
            if (!keep.contains(e.getKey())) {
                transcriptBody.removeView(e.getValue()); it.remove(); changed=true;
            }
        }
        for (ConversationRow row : rows) {
            TextView view = speechViews.get(row.id);
            if (view == null) {
                view = label(row.text, mainFontSize, INK, false);
                view.setLineSpacing(dp(1),1.0f);
                // Each view is a grouped reading paragraph, not an ASR chunk.
                // Add approximately one blank line after the paragraph.
                view.setPadding(0,dp(3),0,dp(15));
                view.setTextIsSelectable(true);
                speechViews.put(row.id,view);
                insertConversationView(view,row.id,new LinearLayout.LayoutParams(-1,-2));
                changed=true;
            } else if (!row.text.contentEquals(view.getText())) {
                view.setText(row.text); changed=true;
            }
        }
        if (!placeholder.contentEquals(captions.getText())) captions.setText(placeholder);
        int visibility = rows.isEmpty() && typedViews.isEmpty() && !placeholder.isEmpty()
                ? View.VISIBLE : View.GONE;
        if (captions.getVisibility() != visibility) { captions.setVisibility(visibility); changed=true; }
        if (rows.isEmpty()) restoredHasTranslation = false;
        updateTranslationCredit();
        if (changed) refreshOppositeText();
        if (follow && changed) scrollTranscriptToEnd();
    }

    // The opposite reader sees the latest displayed conversation row, rotated
    // as a view (not device orientation). Normal history and capture stay intact.
    private void createOppositePanel(LinearLayout parent) {
        oppositeScroll = new ScrollView(this);
        oppositeScroll.setFillViewport(true);
        oppositeScroll.setRotation(180f);
        oppositeScroll.setBackground(shape(0xFFF9F6FF, 0xFFE1D7FA, 14));
        oppositeText = label("", mainFontSize, INK, false);
        oppositeText.setGravity(Gravity.TOP | Gravity.START);
        oppositeText.setPadding(dp(12),dp(10),dp(12),dp(10));
        oppositeText.setLineSpacing(dp(1),1f);
        oppositeScroll.addView(oppositeText, new ScrollView.LayoutParams(-1,-2));
        parent.addView(oppositeScroll, new LinearLayout.LayoutParams(-1,0,.5f));
        splitHandle = new PremiumSplitHandle(this);
        splitHandle.setFocusable(true);
        splitHandle.setContentDescription(HearMeText.t("ลากเพื่อปรับพื้นที่สนทนา แตะเพื่อแบ่งเท่ากัน"));
        splitHandle.setOnClickListener(v -> { faceRatio=.5f; applyFaceRatio(); });
        splitHandle.setOnTouchListener(new View.OnTouchListener() {
            private float originY, originRatio;
            private boolean moved;
            @Override public boolean onTouch(View v, android.view.MotionEvent event) {
                switch (event.getActionMasked()) {
                    case android.view.MotionEvent.ACTION_DOWN:
                        originY=event.getRawY(); originRatio=faceRatio; moved=false;
                        v.getParent().requestDisallowInterceptTouchEvent(true);
                        return true;
                    case android.view.MotionEvent.ACTION_MOVE:
                        float delta=event.getRawY()-originY;
                        if (Math.abs(delta)>dp(5)) moved=true;
                        int available=oppositeScroll.getHeight()+transcriptScroll.getHeight();
                        if (moved && available>0) {
                            faceRatio=Math.max(.2f,Math.min(.8f,originRatio+delta/available));
                            applyFaceRatio();
                        }
                        return true;
                    case android.view.MotionEvent.ACTION_UP:
                        v.getParent().requestDisallowInterceptTouchEvent(false);
                        if (!moved) v.performClick();
                        return true;
                    case android.view.MotionEvent.ACTION_CANCEL:
                        v.getParent().requestDisallowInterceptTouchEvent(false);
                        return true;
                    default: return true;
                }
            }
        });
        parent.addView(splitHandle, new LinearLayout.LayoutParams(-1,dp(48)));
    }

    // Draw the approved premium divider directly, avoiding system emoji artwork.
    // Keep the entire rail a 48dp touch target, not just the central pill.
    private final class PremiumSplitHandle extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF bounds = new RectF();
        private final Path arrow = new Path();
        PremiumSplitHandle(Context context) { super(context); }
        @Override protected void onDraw(Canvas c) {
            super.onDraw(c);
            float w = getWidth(), h = getHeight(), cx = w/2f, cy = h/2f;
            if (w <= 0 || h <= 0) return;
            float railHalf = dp(3);
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(new LinearGradient(0,cy-railHalf,0,cy+railHalf,
                    new int[]{0xFFEDE5FC,0xFFD4C1F7,0xFFE9DFFC},null,Shader.TileMode.CLAMP));
            bounds.set(dp(3),cy-railHalf,Math.max(dp(3),w-dp(3)),cy+railHalf);
            c.drawRoundRect(bounds,railHalf,railHalf,paint);
            paint.setShader(null);

            float halfW=Math.min(dp(36),w*.42f), halfH=Math.min(dp(14),h*.30f);
            // Soft layered shadow works with hardware acceleration.
            for(int i=4;i>=1;i--){
                paint.setColor(Color.argb(8+(4-i)*5,111,54,208));
                float spread=dp(i*1.4f);
                bounds.set(cx-halfW-spread,cy-halfH-spread+dp(2),
                           cx+halfW+spread,cy+halfH+spread+dp(2));
                c.drawRoundRect(bounds,halfH+spread,halfH+spread,paint);
            }
            bounds.set(cx-halfW,cy-halfH,cx+halfW,cy+halfH);
            paint.setShader(new LinearGradient(bounds.left,bounds.top,bounds.right,bounds.bottom,
                    new int[]{0xFFD6ACFF,0xFF8650E2,0xFF6032CD},
                    new float[]{0f,.48f,1f},Shader.TileMode.CLAMP));
            c.drawRoundRect(bounds,halfH,halfH,paint);
            paint.setShader(null);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(1.2f));
            paint.setColor(0xFFFDF8FF);
            c.drawRoundRect(bounds,halfH,halfH,paint);

            // Thin white line icon, with rounded ends and arrowheads.
            float ah=Math.min(dp(9),halfH*.72f), aw=dp(4.5f);
            arrow.reset();
            arrow.moveTo(cx,cy-ah); arrow.lineTo(cx,cy+ah);
            arrow.moveTo(cx-aw,cy-ah+aw); arrow.lineTo(cx,cy-ah); arrow.lineTo(cx+aw,cy-ah+aw);
            arrow.moveTo(cx-aw,cy+ah-aw); arrow.lineTo(cx,cy+ah); arrow.lineTo(cx+aw,cy+ah-aw);
            paint.setColor(Color.WHITE);
            paint.setStrokeWidth(dp(1.8f));
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            c.drawPath(arrow,paint);
            paint.setStyle(Paint.Style.FILL);
        }
        @Override public CharSequence getAccessibilityClassName() {
            return Button.class.getName();
        }
    }

    private void applyFaceRatio() {
        if (oppositeScroll == null || transcriptScroll == null) return;
        LinearLayout.LayoutParams upper = (LinearLayout.LayoutParams)oppositeScroll.getLayoutParams();
        LinearLayout.LayoutParams lower = (LinearLayout.LayoutParams)transcriptScroll.getLayoutParams();
        upper.weight=faceRatio;
        lower.weight=faceMode ? 1f-faceRatio : 1f;
        oppositeScroll.setLayoutParams(upper);
        transcriptScroll.setLayoutParams(lower);
    }

    private void setFaceMode(boolean enabled) {
        faceMode=enabled;
        if (oppositeScroll == null || splitHandle == null) return;
        oppositeScroll.setVisibility(enabled ? View.VISIBLE : View.GONE);
        splitHandle.setVisibility(enabled ? View.VISIBLE : View.GONE);
        faceButton.setTextColor(enabled ? Color.WHITE : PURPLE);
        faceButton.setBackground(enabled ? shape(PURPLE,PURPLE,26)
                : shape(0xFFFCFAFF,0xFFD5C9FA,26));
        faceButton.setContentDescription(HearMeText.t(enabled
                ? "ปิดโหมดสนทนาสองฝั่ง" : "เปิดโหมดสนทนาสองฝั่ง"));
        faceButton.setSelected(enabled);
        refreshTypedPresentation();
        applyFaceRatio();
        refreshOppositeText();
        scrollTranscriptToEnd();
    }

    private void refreshOppositeText() {
        if (!faceMode || oppositeText == null || transcriptBody == null) return;
        String latest="";
        for (int i=transcriptBody.getChildCount()-1;i>=1;i--) {
            View child=transcriptBody.getChildAt(i);
            if (child instanceof TextView && child.getVisibility() == View.VISIBLE && child.getTag() instanceof Long) {
                latest=((TextView)child).getText().toString(); break;
            }
        }
        if (!latest.contentEquals(oppositeText.getText())) {
            oppositeText.setText(latest);
            oppositeScroll.post(() -> oppositeScroll.scrollTo(0,0));
        }
    }

    private boolean nearTranscriptBottom() {
        return transcriptScroll != null && transcriptBody != null &&
                transcriptBody.getHeight() - transcriptScroll.getHeight() - transcriptScroll.getScrollY() <= dp(48);
    }

    private void scrollTranscriptToEnd() {
        if (transcriptScroll != null && transcriptBody != null)
            transcriptScroll.post(() -> transcriptScroll.scrollTo(0,
                    Math.max(0, transcriptBody.getHeight() - transcriptScroll.getHeight())));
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
        private boolean stopGlyph;
        IconControl(Context context, int kind) { super(context); this.kind = kind; }
        void setStopGlyph(boolean value) {
            if (stopGlyph == value) return;
            stopGlyph = value;
            String description = HearMeText.t(value ? "■  หยุด" : "▶  เริ่ม");
            setContentDescription(description);
            setTooltipText(description);
            invalidate();
        }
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
                if (stopGlyph) c.drawRoundRect(new RectF(34,34,66,66),5,5,ink);
                else {
                    Path p = new Path();
                    p.moveTo(39,29); p.lineTo(72,50); p.lineTo(39,71); p.close();
                    c.drawPath(p,ink);
                }
            } else if (kind == 2) {
                ink.setStyle(Paint.Style.STROKE);
                ink.setStrokeWidth(4);
                c.drawRoundRect(new RectF(19,28,81,72),7,7,ink);
                ink.setStyle(Paint.Style.FILL);
                for (int row=0; row<2; row++) for (int col=0; col<5; col++) {
                    float x=27+col*10, y=36+row*10;
                    c.drawRoundRect(new RectF(x,y,x+6,y+6),1,1,ink);
                }
                c.drawRoundRect(new RectF(36,58,64,64),2,2,ink);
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
                start.setStopGlyph(false);
                start.setEnabled(false);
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
            restoredInternal = false;
            restoredSpeechRows.clear();
            syncSpeechRows(java.util.Collections.emptyList(), "");
        }
        if (internalActive && !internal) {
            audioSourceSpinner.setSelection(1);
            internal = true;
        }
        updateSourceMenu(internal);
        long now = android.os.SystemClock.elapsedRealtime();
        if (internalActive) {
            syncLiveLanguages();
            internalStartDeadline = 0;
            internalWasActive = true;
            String currentStatus = HearMeText.status(InternalAudioService.getCaptureStatus());
            if (!currentStatus.contentEquals(status.getText())) status.setText(currentStatus);
            restoredInternal = false;
            restoredSpeechRows.clear();
            String rawStatus = InternalAudioService.getCaptureStatus();
            String waiting = HearMeText.t("กำลังรอซับจากเสียงภายในเครื่อง...");
            if (rawStatus.startsWith("ระบบถอดเสียงกำลังเริ่มใหม่"))
                waiting = helpText("กำลังเริ่มระบบถอดเสียงใหม่…", "Restarting speech recognition…");
            else if (rawStatus.startsWith("กำลังโหลด AI"))
                waiting = helpText("กำลังโหลดโมเดลภาษา…", "Loading speech model…");
            else if (rawStatus.contains("สัญญาณเงียบ (0)") || rawStatus.contains("ยังไม่ได้ข้อมูลเสียง"))
                waiting = helpText("ยังไม่ได้รับเสียงภายในเครื่อง — ลองเปิดวิดีโอที่รองรับ",
                        "No playback audio yet — try a supported video.");
            syncSpeechRows(InternalAudioService.getConversationRows(), waiting);
        } else if (internal && (internalWasActive || (internalStartDeadline != 0 && now >= internalStartDeadline))) {
            internalWasActive = false;
            internalStartDeadline = 0;
            status.setText(HearMeText.status(InternalAudioService.getCaptureStatus()));
            syncSpeechRows(InternalAudioService.getConversationRows(), "");
        }
        if (!internalActive) shownLanguageConfig = null;
        boolean internalBusy = internalActive || internalRequestPending || internalStartDeadline > now;
        boolean idle = connected && !listening && !starting && !internalBusy;
        // The downloadable-model pilot starts preloading only on explicit Start,
        // so idle model removal cannot race a speculative native load.
        if (activityVisible && idle && !internalRequestPending) WhisperEngine.discardThaiPreload();
        boolean canStop = internal ? (internalActive && !paused) : connected && listening;
        start.setStopGlyph(canStop);
        if (translationActionLabel != null && languageSpinner != null && translationSpinner != null) {
            boolean translating = !typedSelectedSource().equals(typedSelectedTarget());
            translationActionLabel.setVisibility(translating ? View.VISIBLE : View.GONE);
            start.setContentDescription(canStop ? HearMeText.t("หยุด") : translating
                    ? "Translate with Google" : HearMeText.t("▶  เริ่ม"));
        }
        start.setEnabled(canStop || idle || (internal && paused));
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
        activityVisible = true;
        if (guideDeferred && splashLayer == null) finishPremiumSplash();
        uiHandler.removeCallbacks(internalUiTask);
        uiHandler.post(internalUiTask);
    }

    @Override protected void onStop() {
        activityVisible = false;
        uiHandler.removeCallbacks(internalUiTask);
        WhisperEngine.expireThaiPreloadLater();
        super.onStop();
    }

    private void startListening() {
        if (service == null || service.isListening() || starting || InternalAudioService.isCaptureActive()) return;
        if (!ensureAudioDisclosure(false, this::startListening)) return;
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
            resetTypedConversation();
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
            if (granted && !internalMode()) startListening();
            else if (!granted) showStatusMessage(HearMeText.t("กรุณาอนุญาตไมโครโฟนก่อนรับเสียง"));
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
        String sourceCode = selectedInternalSource();
        if (!LiveCaptionText.supportsInternalSource(sourceCode)) {
            new AlertDialog.Builder(this)
                    .setTitle(helpText("ภาษาเสียงภายในยังไม่รองรับ", "Internal audio language unavailable"))
                    .setMessage(helpText("ภาษาไอริชและเอสเปรันโตยังไม่รองรับการถอดเสียงภายในเครื่อง แต่เลือกเป็นภาษาซับสำหรับแปลได้ กรุณาเลือกภาษาเสียงอื่น",
                            "Irish and Esperanto are not available for internal-audio transcription, but remain translation targets. Please select another speech language."))
                    .setPositiveButton(android.R.string.ok, null)
                    .show();
            return;
        }
        if (ModelPacks.busy.get()) { showStatusMessage(helpText("กำลังจัดการโมเดล", "Model operation in progress")); return; }
        String pack = ModelPacks.group(this, sourceCode, false);
        if (!ModelPacks.ready(this, pack)) { confirmPackDownload(pack); return; }
        if (!ensureAudioDisclosure(true, this::requestInternalAudio)) return;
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
        if ("th".equals(sourceCode) || "auto".equals(sourceCode) || "en".equals(sourceCode)) WhisperEngine.prepareLanguage(this, sourceCode);
        else WhisperEngine.discardThaiPreload();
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
        if (resultCode != RESULT_OK || data == null || !LegalNotice.audioAllowed(this, true)) {
            showStatusMessage(HearMeText.t("ยกเลิกการทดสอบเสียงภายในเครื่อง"));
            refreshButtons();
            return;
        }
        if (service == null || starting || ModelPacks.busy.get()
                || !ModelPacks.ready(this, ModelPacks.group(this, selectedInternalSource(), false))) {
            showStatusMessage(HearMeText.t("ระบบยังไม่พร้อม กรุณากดเริ่มใหม่"));
            refreshButtons();
            return;
        }
        if (service.isListening()) service.stopListening();
        service.hideFloatingWindow();
        int sourceIndex = internalSourceCodeIndex(languageSpinner.getSelectedItemPosition());
        int targetIndex = safeIndex(translationSpinner.getSelectedItemPosition());
        getSharedPreferences("world_languages", MODE_PRIVATE).edit()
                .putInt("internal_source_v931", sourceIndex).putInt("target", targetIndex)
                .putInt("audio_source", 1).apply();
        Intent intent = new Intent(this, InternalAudioService.class)
                .putExtra(InternalAudioService.EXTRA_RESULT_CODE, resultCode)
                .putExtra(InternalAudioService.EXTRA_RESULT_DATA, data)
                .putExtra(InternalAudioService.EXTRA_SOURCE, selectedInternalSource())
                .putExtra(InternalAudioService.EXTRA_TARGET, LANGUAGES[targetIndex][0])
                .putExtra(InternalAudioService.EXTRA_BOTH, false);
        try {
            internalStartDeadline = android.os.SystemClock.elapsedRealtime() + 5000;
            status.setText(HearMeText.t("กำลังเตรียมจับเสียงภายในเครื่อง..."));
            restoredInternal = false;
            restoredSpeechRows.clear();
            syncSpeechRows(java.util.Collections.emptyList(), HearMeText.t("กำลังเตรียม AI ถอดเสียงภายในเครื่อง..."));
            startForegroundService(intent);
            resetTypedConversation();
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
        outState.putBoolean("speech_has_translation", speechHasTranslation());
        outState.putBoolean("typed_has_translation", typedHasTranslation);
        outState.putString("typing_draft", typingInput == null ? "" : typingInput.getText().toString());
        outState.putStringArrayList("typed_messages", typedSnapshot());
        long[] ids = new long[typedIds.size()];
        for (int i=0; i<ids.length; i++) ids[i] = typedIds.get(i);
        outState.putLongArray("typed_ids", ids);
        // Bound the combined snapshot size; restore the most recent speech rows.
        java.util.ArrayList<String> speechTexts = new java.util.ArrayList<>();
        java.util.ArrayList<Long> speechIds = new java.util.ArrayList<>();
        int remaining = 50000;
        for (java.util.Map.Entry<Long,TextView> e : speechViews.descendingMap().entrySet()) {
            String value = e.getValue().getText().toString();
            if (value.length() > remaining) break;
            remaining -= value.length();
            speechTexts.add(0,value); speechIds.add(0,e.getKey());
        }
        long[] savedIds = new long[speechIds.size()];
        for (int i=0;i<savedIds.length;i++) savedIds[i]=speechIds.get(i);
        outState.putLongArray("speech_ids",savedIds);
        outState.putStringArrayList("speech_rows",speechTexts);
        outState.putBoolean("typing_bar_open", typingBar != null && typingBar.getVisibility() == View.VISIBLE);
        outState.putBoolean("face_mode", faceMode);
        outState.putFloat("face_ratio", faceRatio);
        outState.putInt("audio_source", internalMode() ? 1 : 0);
        outState.putBoolean("switching_to_mic", switchingToMicrophone);
        outState.putBoolean("internal_pending", internalRequestPending);
        outState.putLong("internal_deadline", internalStartDeadline);
        outState.putInt("world_source_index", internalMode() ? internalSourceCodeIndex(languageSpinner.getSelectedItemPosition()) : languageSpinner.getSelectedItemPosition());
        outState.putInt("world_target_index", translationSpinner.getSelectedItemPosition());
        outState.putBoolean("world_both", displaySwitch.isChecked());
        outState.putBoolean("settings_open", options.getVisibility() == View.VISIBLE);
        outState.putString("pending_field", pendingField);
        outState.putInt("pending_value", pendingValue);
        outState.putBoolean("pending_confirmed", pendingConfirmed);
        super.onSaveInstanceState(outState);
    }

    @Override protected void onDestroy() {
        typedDisposed = true;
        activeTyped = null;
        typedQueue.clear();
        closeTypedClient();
        uiHandler.removeCallbacks(finishSplashTask);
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
        put("แป้นพิมพ์", "Keyboard", "キーボード", "키보드", "键盘");
        put("ส่ง", "Send", "送信", "보내기", "发送");
        put("ปิดช่องพิมพ์", "Close typing", "入力を閉じる", "입력 닫기", "关闭输入");
        put("เปิดโหมดสนทนาสองฝั่ง", "Open face-to-face mode", "対面モードを開く", "대면 모드 열기", "开启面对面模式");
        put("ปิดโหมดสนทนาสองฝั่ง", "Close face-to-face mode", "対面モードを閉じる", "대면 모드 닫기", "关闭面对面模式");
        put("ลากเพื่อปรับพื้นที่สนทนา แตะเพื่อแบ่งเท่ากัน", "Drag to resize, tap for equal halves", "ドラッグで調整、タップで均等分割", "드래그하여 크기 조절, 탭하여 균등 분할", "拖动调整大小，点击均分");
        put("คิวแปลข้อความเต็ม กรุณาส่งใหม่", "Translation queue full. Please resend.", "翻訳キューがいっぱいです。再送してください。", "번역 대기열이 가득 찼습니다. 다시 보내세요.", "翻译队列已满，请重新发送。");
        put("การแปลถูกขัดจังหวะ กรุณาส่งใหม่", "Translation interrupted. Please resend.", "翻訳が中断されました。再送してください。", "번역이 중단되었습니다. 다시 보내세요.", "翻译已中断，请重新发送。");
        put("พิมพ์ข้อความ", "Type a message", "メッセージを入力", "메시지 입력", "输入消息");
        put("แสดงข้อความ", "Show message", "メッセージを表示", "메시지 표시", "显示消息");
        put("แก้ไขข้อความ", "Edit message", "メッセージを編集", "메시지 수정", "编辑消息");
        put("กดหยุดเพื่อหยุดฟัง หรือเปิดซับหน้าจอลอย", "Tap Stop to stop listening, or open floating captions while listening.", "停止で聞き取りを停止、または聞き取り中にフローティング字幕を開きます。", "중지로 듣기를 멈추거나 듣는 중에 플로팅 자막을 여세요.", "点击停止结束监听，或在监听时打开悬浮字幕。");
        putExtra("กดหยุดเพื่อหยุดฟัง หรือเปิดซับหน้าจอลอย", "Nhấn Dừng để ngừng nghe hoặc mở phụ đề nổi khi đang nghe.", "Ketuk Berhenti untuk berhenti mendengarkan, atau buka takarir mengambang saat mendengarkan.", "Tekan Henti untuk berhenti mendengar atau buka sari kata terapung semasa mendengar.", "Pulsa Detener para dejar de escuchar o abre subtítulos flotantes mientras escuchas.", "Appuyez sur Arrêter pour cesser l’écoute ou ouvrez les sous-titres flottants pendant l’écoute.", "Stoppen beendet das Zuhören; schwebende Untertitel können während des Zuhörens geöffnet werden.", "Toque em Parar para interromper a escuta ou abra legendas flutuantes durante a escuta.", "Нажмите «Остановить» или откройте плавающие субтитры во время прослушивания.", "Tocca Ferma per interrompere l’ascolto oppure apri i sottotitoli mobili durante l’ascolto.", "Dinlemeyi durdurmak için Durdur’a dokunun veya dinlerken yüzen altyazıları açın.", "Tik op Stop om te stoppen met luisteren of open zwevende ondertitels tijdens het luisteren.", "Dotknij Zatrzymaj, aby zakończyć słuchanie, lub otwórz pływające napisy podczas słuchania.", "Натисніть Зупинити або відкрийте плаваючі субтитри під час прослуховування.", "اضغط إيقاف لإيقاف الاستماع أو افتح الترجمة العائمة أثناء الاستماع.", "सुनना बंद करने के लिए रोकें दबाएँ, या सुनते समय फ़्लोटिंग कैप्शन खोलें।", "শোনা থামাতে থামান চাপুন বা শোনার সময় ভাসমান ক্যাপশন খুলুন।", "I-tap ang Ihinto upang tumigil sa pakikinig, o buksan ang lumulutang na caption habang nakikinig.", "Tryck på Stoppa för att sluta lyssna eller öppna flytande undertexter medan du lyssnar.", "கேட்பதை நிறுத்த நிறுத்து என்பதைத் தட்டவும் அல்லது கேட்கும்போது மிதக்கும் வசனங்களைத் திறக்கவும்.", "سننا بند کرنے کے لیے روکیں دبائیں یا سنتے وقت تیرتے کیپشن کھولیں۔");
        put("เสียงภายในเครื่องใช้ได้เฉพาะแอปที่อนุญาตให้จับเสียง", "Device audio works only with apps that allow audio capture.", "端末音声は音声キャプチャを許可するアプリのみ対応します。", "기기 오디오는 오디오 캡처를 허용하는 앱에서만 작동합니다.", "设备音频仅适用于允许音频捕获的应用。");
        putExtra("เสียงภายในเครื่องใช้ได้เฉพาะแอปที่อนุญาตให้จับเสียง", "Âm thanh thiết bị chỉ hoạt động với ứng dụng cho phép thu âm thanh.", "Audio perangkat hanya berfungsi pada aplikasi yang mengizinkan perekaman audio.", "Audio peranti hanya berfungsi dengan aplikasi yang membenarkan tangkapan audio.", "El audio del dispositivo solo funciona con aplicaciones que permiten capturarlo.", "L’audio de l’appareil fonctionne uniquement avec les applications qui autorisent sa capture.", "Geräteaudio funktioniert nur mit Apps, die Audioaufnahme erlauben.", "O áudio do dispositivo funciona apenas com aplicativos que permitem captura de áudio.", "Звук устройства доступен только в приложениях, разрешающих захват звука.", "L’audio del dispositivo funziona solo con le app che consentono la cattura audio.", "Cihaz sesi yalnızca ses yakalamaya izin veren uygulamalarda çalışır.", "Apparaataudio werkt alleen met apps die audio-opname toestaan.", "Dźwięk urządzenia działa tylko w aplikacjach zezwalających na przechwytywanie dźwięku.", "Звук пристрою працює лише в застосунках, які дозволяють захоплення звуку.", "يعمل صوت الجهاز فقط مع التطبيقات التي تسمح بالتقاط الصوت.", "डिवाइस ऑडियो केवल उन ऐप्स में काम करता है जो ऑडियो कैप्चर की अनुमति देते हैं।", "ডিভাইসের অডিও শুধু অডিও ধারণের অনুমতি দেওয়া অ্যাপে কাজ করে।", "Gumagana lamang ang audio ng device sa mga app na nagpapahintulot sa pagkuha ng audio.", "Enhetsljud fungerar endast med appar som tillåter ljudinsamling.", "ஒலிப் பதிவை அனுமதிக்கும் செயலிகளில் மட்டுமே சாதன ஒலி செயல்படும்.", "ڈیوائس کی آواز صرف ان ایپس میں کام کرتی ہے جو آواز ریکارڈ کرنے کی اجازت دیتی ہیں۔");
        put("ภาษาแอป", "App language", "アプリの言語", "앱 언어", "应用语言");
        put("ตามภาษาของเครื่อง", "System default", "システムの言語", "시스템 언어", "跟随系统");
        put("กรุณารอให้ระบบพร้อมก่อน", "Please wait until the audio system is ready.", "音声システムの準備が完了するまでお待ちください。", "오디오 시스템이 준비될 때까지 기다려 주세요.", "请等待音频系统就绪。");
        put("ตัวช่วยสื่อสารสำหรับทุกคน", "Communication for everyone", "すべての人のためのコミュニケーション", "모두를 위한 소통", "为每个人提供沟通帮助");
        put("แจ้งปัญหา", "Report a problem", "問題を報告", "문제 신고", "反馈问题");
        put("นโยบายความเป็นส่วนตัว", "Privacy policy", "プライバシーポリシー", "개인정보 처리방침", "隐私政策");
        put("เกี่ยวกับ VoxSila", "About VoxSila", "VoxSilaについて", "VoxSila 정보", "关于 VoxSila");
        put("ข้อมูลสำหรับนักพัฒนา", "Developer diagnostics", "開発者診断", "개발자 진단", "开发者诊断");
        put("ปิดโหมดนักพัฒนา", "Disable developer mode", "開発者モードを無効にする", "개발자 모드 끄기", "关闭开发者模式");
        put("ตั้งค่า", "Settings", "設定", "설정", "设置");
        put("ปิดการตั้งค่า", "Close settings", "設定を閉じる", "설정 닫기", "关闭设置");
        put("ไมโครโฟน", "Microphone", "マイク", "마이크", "麦克风");
        put("ภายในเครื่อง", "Device audio", "端末の音声", "기기 오디오", "设备音频");
        put("แหล่งเสียง", "Audio source", "音声ソース", "오디오 소스", "音频来源");
        put("ตรวจจับภาษาอัตโนมัติ", "Automatic language detection", "言語を自動検出", "언어 자동 감지", "自动检测语言");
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
