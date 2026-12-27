package com.hearme.app;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.display.DisplayManager;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

/** HEARME_STEP_66_BLACK_OVERLAY: black subtitles, compact settings, same service API. */
public class FloatingWindowManager {
    private static final int BLUE = 0xFF8D7BF7;
    private final Context context;
    private final WindowManager wm;
    private final DisplayManager displayManager;
    private boolean displayListenerRegistered;
    private final DisplayManager.DisplayListener displayListener = new DisplayManager.DisplayListener() {
        @Override public void onDisplayAdded(int displayId) { }
        @Override public void onDisplayRemoved(int displayId) { }
        @Override public void onDisplayChanged(int displayId) {
            if (root != null && wm != null && displayId == wm.getDefaultDisplay().getDisplayId()) {
                refreshDisplayLayout();
            }
        }
    };
    private LinearLayout root, captionPanel, controls, menuBody;
    private TextView caption, opacityLabel;
    private android.widget.ImageView translationCredit;
    private boolean translationCreditVisible;
    public void setTranslationCredit(boolean visible) {
        translationCreditVisible = visible;
        if (translationCredit != null) translationCredit.setVisibility(visible ? View.VISIBLE : View.GONE);
    }
    private Button arrow;
    private Runnable clipCutAction;
    public void setClipCutAction(Runnable action) { clipCutAction = action; }
    private ScrollView captionScroll, settingsScroll;
    private WindowManager.LayoutParams params;
    private GradientDrawable panelBackground;
    private boolean expanded, anchorNextLayout;
    private int opacity = 100, fontSize = 22;
    private int savedX, savedY;
    private String latest = HearMeText.t("กำลังรอเสียงพูด...");

    // Step 91.4: display scheduling is independent from recognition/history.
    private static final long READING_HOLD_MS = 2000L;
    private static final int MAX_WAITING_LINES = 4;
    private static final int AUTO_WAITING_LINES = 2;
    private boolean lowLatencyReading, foreignLiveReading;
    public void setForeignLiveReading(boolean enabled) { foreignLiveReading = enabled; }
    private long readingHoldMs() {
        return foreignLiveReading ? (readingLines.size() >= 2 ? 850L : 1400L) : READING_HOLD_MS;
    }
    private int waitingLimit() { return lowLatencyReading ? AUTO_WAITING_LINES : MAX_WAITING_LINES; }
    public int getReadingPendingLines() { return readingLines.size(); }
    public void setLowLatencyReading(boolean enabled) { lowLatencyReading = enabled; }

    private final Handler readingHandler = new Handler(Looper.getMainLooper());
    private final java.util.ArrayDeque<String> readingLines = new java.util.ArrayDeque<>();
    private boolean readingMode;
    private long readingShownAt;
    private int readingSkipped;
    private String readingLine = "";
    private final Runnable advanceReading = this::advanceReadingLine;
    public int getReadingSkippedLines() { return readingSkipped; }

    public FloatingWindowManager(Context context) {
        this.context = context;
        wm = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
        displayManager = (DisplayManager) context.getSystemService(Context.DISPLAY_SERVICE);
    }

    private int dp(float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
    private DisplayMetrics screen() {
        DisplayMetrics m = new DisplayMetrics();
        wm.getDefaultDisplay().getMetrics(m);
        return m;
    }
    private int panelWidth() { return panelWidth(screen()); }
    private int panelWidth(DisplayMetrics m) {
        int available = Math.max(1, m.widthPixels);
        if (m.widthPixels > m.heightPixels) {
            // Step 85: a full-width panel leaves virtually no horizontal travel.
            // Reserve at least a quarter of a small display or 100dp on larger ones.
            int travel = Math.min(dp(100), available / 4);
            return Math.max(1, Math.min(available - travel,
                    Math.max(dp(240), Math.round(available * 0.65f))));
        }
        return Math.min(available, Math.max(dp(120), available - dp(16)));
    }

    private void refreshDisplayLayout() {
        final LinearLayout panel = root;
        if (panel == null || params == null) return;
        panel.post(() -> {
            if (root != panel || params == null) return;
            if (captionScroll != null) captionScroll.requestLayout();
            if (settingsScroll != null) settingsScroll.requestLayout();
            clampPosition();
        });
    }
    private SharedPreferences prefs() { return context.getSharedPreferences("hearme_ui", Context.MODE_PRIVATE); }
    private SharedPreferences languages() { return context.getSharedPreferences("world_languages", Context.MODE_PRIVATE); }

    public boolean show() {
        if (root != null) return true;
        if (wm == null || !Settings.canDrawOverlays(context)) return false;
        try {
            expanded = false;
            anchorNextLayout = false;
            opacity = 100; // Each newly opened overlay is solid black until adjusted.
            fontSize = Math.max(14, Math.min(42, prefs().getInt("overlay_font", 22)));
            buildPanel();
            params = new WindowManager.LayoutParams(panelWidth(),
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
            params.gravity = Gravity.TOP | Gravity.LEFT;
            savedX = Math.max(0, (screen().widthPixels - panelWidth()) / 2);
            savedY = Math.max(dp(12), (int)(screen().heightPixels * .62f));
            params.x = savedX;
            params.y = savedY;
            wm.addView(root, params);
            if (displayManager != null && !displayListenerRegistered) {
                displayManager.registerDisplayListener(displayListener, new Handler(Looper.getMainLooper()));
                displayListenerRegistered = true;
            }
            android.util.Log.i("HearMeOverlay", "HEARME_STEP_66_BLACK_OVERLAY");
            root.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob) -> {
                if (root != v || params == null) return;
                int oldHeight = ob - ot, newHeight = b - t;
                if (newHeight != oldHeight || r-l != or-ol) {
                    if (oldHeight > 0 && (expanded || anchorNextLayout)) savedY += oldHeight - newHeight;
                    anchorNextLayout = false;
                    clampPosition();
                }
            });
            root.post(this::clampPosition);
            return true;
        } catch (RuntimeException e) {
            hide();
            android.util.Log.w("HearMeOverlay", "Cannot show overlay", e);
            return false;
        }
    }

    public void hide() {
        if (displayManager != null && displayListenerRegistered) {
            displayManager.unregisterDisplayListener(displayListener);
            displayListenerRegistered = false;
        }
        LinearLayout old = root;
        root = null;
        if (old != null && wm != null) {
            try { wm.removeViewImmediate(old); } catch (RuntimeException ignored) { }
        }
        resetReading();
        captionPanel = null; controls = null; menuBody = null; caption = null;
        captionScroll = null; settingsScroll = null; opacityLabel = null;
        translationCredit = null; translationCreditVisible = false;
        arrow = null; params = null; panelBackground = null;
    }

    public void updateCaption(String text) {
        if (text != null) latest = text;
        if (caption == null) return;
        caption.setText(latest.isEmpty() ? HearMeText.t("กำลังรอซับ...") : latest);
        if (captionScroll != null) {
            ScrollView scroll = captionScroll;
            scroll.post(() -> { if (captionScroll == scroll) scroll.fullScroll(View.FOCUS_DOWN); });
        }
    }

    // Only used by internal audio; microphone overlay keeps its existing path.
    public void showReadingCaption(String text) {
        if (!readingMode) updateReadingCaption(text);
    }
    public void updateReadingCaption(String text) {
        if (caption == null || root == null) return;
        if (!readingMode) {
            readingMode = true;
            caption.setSingleLine(true);
            caption.setMaxLines(1);
            caption.setHorizontallyScrolling(false);
            caption.setEllipsize(null);
            readingLine = "";
        }
        if (text == null || text.trim().isEmpty()) {
            readingHandler.removeCallbacks(advanceReading);
            readingLines.clear();
            readingLine = "";
            readingShownAt = 0;
            readingSkipped = 0;
            latest = "";
            caption.setText(HearMeText.t("กำลังรอซับ..."));
            return;
        }
        // Break at the actual font width, preserving all characters. The
        // Android text layout engine finds word/cluster boundaries (Thai too).
        java.util.ArrayList<String> lines = splitReadingLines(text);
        for (String line : lines) {
            if (readingLines.size() >= waitingLimit()) {
                readingLines.removeFirst();
                readingSkipped++;
            }
            readingLines.addLast(line);
        }
        advanceReadingLine();
    }
    // Discard only the pending overlay display, never the saved transcript.
    public void startNewReadingClip() {
        if (caption == null || root == null || !readingMode) return;
        readingHandler.removeCallbacks(advanceReading);
        readingSkipped += readingLines.size();
        readingLines.clear();
        readingLine = "";
        readingShownAt = 0;
        latest = "";
        caption.setText(HearMeText.t("กำลังรอซับ..."));
    }
    private int readingWidth() {
        int width = panelWidth();
        if (captionPanel != null) width -= captionPanel.getPaddingLeft() + captionPanel.getPaddingRight();
        if (caption != null) width -= caption.getPaddingLeft() + caption.getPaddingRight();
        return Math.max(1, width - dp(4));
    }
    private java.util.ArrayList<String> splitReadingLines(String text) {
        java.util.ArrayList<String> lines = new java.util.ArrayList<>();
        String remaining = text.replaceAll("[\\r\\n\\t]+", " ").trim();
        while (!remaining.isEmpty()) {
            android.text.StaticLayout layout = android.text.StaticLayout.Builder.obtain(
                    remaining, 0, remaining.length(), caption.getPaint(), readingWidth())
                    .setBreakStrategy(android.text.Layout.BREAK_STRATEGY_SIMPLE)
                    .setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE)
                    .build();
            int end = layout.getLineEnd(0);
            // Defensive progress for extremely narrow layouts.
            if (end <= 0) end = Character.charCount(remaining.codePointAt(0));
            if (end < remaining.length() && Character.isHighSurrogate(remaining.charAt(end - 1))
                    && Character.isLowSurrogate(remaining.charAt(end))) end++;
            String line = remaining.substring(0, end).trim();
            if (!line.isEmpty()) lines.add(line);
            remaining = remaining.substring(end).trim();
        }
        return lines;
    }
    private void advanceReadingLine() {
        readingHandler.removeCallbacks(advanceReading);
        if (!readingMode || caption == null || root == null || readingLines.isEmpty()) return;
        long now = android.os.SystemClock.elapsedRealtime();
        long wait = readingLine.isEmpty() ? 0L : readingHoldMs() - (now - readingShownAt);
        if (wait > 0) {
            readingHandler.postDelayed(advanceReading, wait);
            return;
        }
        String next = readingLines.removeFirst();
        // The display width or font may have changed while this line waited.
        java.util.ArrayList<String> fit = splitReadingLines(next);
        if (fit.isEmpty()) { advanceReadingLine(); return; }
        for (int i = fit.size() - 1; i > 0; i--) readingLines.addFirst(fit.get(i));
        while (readingLines.size() > waitingLimit()) {
            readingLines.removeLast();
            readingSkipped++;
        }
        readingLine = fit.get(0);
        latest = readingLine;
        caption.setText(readingLine);
        readingShownAt = now;
        if (!readingLines.isEmpty()) readingHandler.postDelayed(advanceReading, readingHoldMs());
    }
    private void reflowReadingLine() {
        if (!readingMode || caption == null || readingLine.isEmpty()) return;
        java.util.ArrayList<String> fit = splitReadingLines(readingLine);
        if (fit.size() <= 1) return;
        for (int i = fit.size() - 1; i > 0; i--) readingLines.addFirst(fit.get(i));
        while (readingLines.size() > waitingLimit()) {
            readingLines.removeLast();
            readingSkipped++;
        }
        readingLine = fit.get(0);
        latest = readingLine;
        caption.setText(readingLine);
        readingShownAt = android.os.SystemClock.elapsedRealtime();
        advanceReadingLine();
    }
    private void resetReading() {
        readingHandler.removeCallbacks(advanceReading);
        readingLines.clear();
        if (readingMode) latest = "";
        readingMode = false;
        readingLine = "";
        readingShownAt = 0;
        readingSkipped = 0;
    }

    private GradientDrawable shape(int color, int radius, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        if (stroke != Color.TRANSPARENT) d.setStroke(Math.max(1, dp(1)), stroke);
        return d;
    }
    private TextView label(String text, float size) {
        TextView t = new TextView(context);
        t.setText(text); t.setTextSize(size); t.setTextColor(Color.WHITE);
        return t;
    }
    private Button button(String text, float size, boolean icon) {
        Button b = new Button(context);
        b.setText(text); b.setAllCaps(false); b.setTextColor(Color.WHITE);
        b.setTextSize(size); b.setGravity(Gravity.CENTER);
        b.setIncludeFontPadding(false);
        b.setMinWidth(0); b.setMinimumWidth(0);
        b.setMinHeight(0); b.setMinimumHeight(0);
        b.setPadding(dp(icon ? 0 : 8), dp(4), dp(icon ? 0 : 8), dp(4));
        b.setBackgroundTintList(null); b.setStateListAnimator(null);
        b.setBackground(icon ? null : shape(0xFF302451, 18, 0xFF7766A3));
        b.setElevation(0);
        if (icon) b.setShadowLayer(dp(2), 0, 0, Color.BLACK);
        return b;
    }
    private void addFull(LinearLayout parent, View child, int margin, int height) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, height < 0 ? height : dp(height));
        lp.topMargin = dp(margin);
        parent.addView(child, lp);
    }
    private void divider(LinearLayout parent) {
        View line = new View(context);
        line.setBackgroundColor(0xFF45395E);
        parent.addView(line, new LinearLayout.LayoutParams(-1, Math.max(1,dp(1))));
    }
    private SeekBar seekBar(int max, int progress, String description) {
        SeekBar b = new SeekBar(context);
        b.setMax(max); b.setProgress(progress);
        b.setProgressTintList(ColorStateList.valueOf(BLUE));
        b.setProgressBackgroundTintList(ColorStateList.valueOf(0xFF575757));
        b.setThumbTintList(ColorStateList.valueOf(Color.WHITE));
        b.setContentDescription(description);
        return b;
    }

    private void updateBackground() {
        if (panelBackground == null) return;
        int alpha = Math.round(opacity * 255f / 100f);
        panelBackground.setColor(Color.argb(alpha,0,0,0));
        panelBackground.setStroke(1, Color.argb(Math.round(alpha * .55f),210,210,210));
    }

    private void buildPanel() {
        root = new LinearLayout(context) {
            @Override protected void onConfigurationChanged(android.content.res.Configuration config) {
                super.onConfigurationChanged(config);
                refreshDisplayLayout();
            }
        };
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.TRANSPARENT);

        // Menu is separate from the caption background. It stays legible at 0% subtitle opacity.
        controls = new LinearLayout(context);
        controls.setOrientation(LinearLayout.VERTICAL);
        controls.setBackground(shape(0xFF19142B, 16, 0xFF7766A3));
        controls.setPadding(dp(10),dp(5),dp(10),dp(5));
        settingsScroll = new ScrollView(context) {
            @Override protected void onMeasure(int w, int h) {
                int max = Math.min(dp(340), screen().heightPixels * 44 / 100);
                super.onMeasure(w, View.MeasureSpec.makeMeasureSpec(max,View.MeasureSpec.AT_MOST));
            }
        };
        menuBody = new LinearLayout(context);
        menuBody.setOrientation(LinearLayout.VERTICAL);
        settingsScroll.addView(menuBody, new ScrollView.LayoutParams(-1,-2));
        addFull(controls, settingsScroll, 0, -2);
        LinearLayout.LayoutParams menuParams = new LinearLayout.LayoutParams(-1,-2);
        menuParams.leftMargin = dp(30); menuParams.bottomMargin = dp(6);
        root.addView(controls,menuParams);
        controls.setVisibility(View.GONE);

        captionPanel = new LinearLayout(context);
        captionPanel.setOrientation(LinearLayout.VERTICAL);
        captionPanel.setPadding(dp(6),0,dp(6),dp(8));
        panelBackground = shape(Color.BLACK, 12, 0xFF888888);
        captionPanel.setBackground(panelBackground);
        addFull(root,captionPanel,0,-2);
        updateBackground();

        LinearLayout header = new LinearLayout(context);
        header.setGravity(Gravity.CENTER_VERTICAL);
        // The upper strip remains draggable, including the non-clickable badge.
        android.widget.FrameLayout dragArea = new android.widget.FrameLayout(context);
        dragArea.setContentDescription(HearMeText.t("ลากเพื่อย้ายตำแหน่งซับ"));
        header.addView(dragArea,new LinearLayout.LayoutParams(0,dp(48),1f));

        // Keep the original compact white Google badge inside the drag strip,
        // separate from caption text and the two right-hand controls.
        translationCredit = new android.widget.ImageView(context);
        translationCredit.setImageResource(R.drawable.google_translate_attribution_white_short);
        translationCredit.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        translationCredit.setContentDescription("Translated by Google");
        translationCredit.setPadding(dp(2), dp(1), dp(2), dp(1));
        translationCredit.setBackgroundColor(Color.BLACK);
        translationCredit.setVisibility(translationCreditVisible ? View.VISIBLE : View.GONE);
        android.widget.FrameLayout.LayoutParams badgeParams =
                new android.widget.FrameLayout.LayoutParams(dp(126), dp(18), Gravity.START | Gravity.CENTER_VERTICAL);
        badgeParams.leftMargin = dp(4);
        dragArea.addView(translationCredit, badgeParams);
        dragArea.addOnLayoutChangeListener((v, l, t, r, bottom, ol, ot, or, ob) -> {
            if (translationCredit == null || translationCredit.getParent() != dragArea) return;
            int available = r - l - dp(4);
            if (available <= 0) return;
            android.view.ViewGroup.LayoutParams p = translationCredit.getLayoutParams();
            int width = Math.min(dp(126), available);
            if (p.width != width) {
                p.width = width;
                translationCredit.setLayoutParams(p);
            }
        });
        if (clipCutAction != null) {
            android.widget.ImageButton cut = new android.widget.ImageButton(context);
            cut.setImageResource(R.drawable.ic_next_clip_outline);
            // Match the visual scale of the close glyph; retain the 48dp touch target.
            cut.setScaleType(android.widget.ImageView.ScaleType.CENTER_INSIDE);
            cut.setPadding(dp(4), dp(4), dp(4), dp(4));
            cut.setBackgroundColor(Color.TRANSPARENT);
            cut.setContentDescription("ตัดซับคลิปเดิม / Clear old clip captions");
            header.addView(cut,new LinearLayout.LayoutParams(dp(48),dp(48)));
            cut.setOnClickListener(v -> { if (clipCutAction != null) clipCutAction.run(); });
        }
        arrow = button("▼", 10, true);
        arrow.setContentDescription(HearMeText.t("ตั้งค่า"));
        header.addView(arrow,new LinearLayout.LayoutParams(dp(48),dp(48)));
        Button close = button("×",20,true);
        close.setContentDescription(HearMeText.t("ปิดซับหน้าจอลอย"));
        header.addView(close,new LinearLayout.LayoutParams(dp(48),dp(48)));
        addFull(captionPanel,header,0,-2);
        arrow.setOnClickListener(v -> setExpanded(!expanded));
        close.setOnClickListener(v -> hide());
        dragArea.setOnTouchListener(new View.OnTouchListener() {
            float x,y; int sx,sy;
            @Override public boolean onTouch(View v, MotionEvent e) {
                if (params == null) return false;
                switch(e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        x=e.getRawX(); y=e.getRawY(); sx=savedX; sy=savedY; return true;
                    case MotionEvent.ACTION_MOVE:
                        savedX=sx+Math.round(e.getRawX()-x); savedY=sy+Math.round(e.getRawY()-y);
                        clampPosition(); return true;
                    case MotionEvent.ACTION_UP: v.performClick(); return true;
                    case MotionEvent.ACTION_CANCEL: return true;
                    default: return false;
                }
            }
        });
        captionScroll = new ScrollView(context) {
            @Override protected void onMeasure(int w, int h) {
                int limit = Math.min(dp(240), screen().heightPixels * (expanded ? 22 : 33) / 100);
                super.onMeasure(w, View.MeasureSpec.makeMeasureSpec(limit,View.MeasureSpec.AT_MOST));
            }
        };
        caption = label(latest, fontSize);
        caption.setGravity(Gravity.CENTER);
        caption.setTypeface(Typeface.DEFAULT, Typeface.NORMAL);
        caption.setBreakStrategy(android.text.Layout.BREAK_STRATEGY_SIMPLE);
        caption.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        caption.setLineSpacing(dp(2), 1f);
        caption.setPadding(dp(6),0,dp(6),dp(4));
        caption.setShadowLayer(dp(2),0,0,Color.BLACK);
        captionScroll.addView(caption,new ScrollView.LayoutParams(-1,-2));
        addFull(captionPanel,captionScroll,0,-2);



    }

    private String[] languageNames() {
        String[] list = new String[MainActivity.LANGUAGES.length];
        for (int i=0; i<list.length; i++) list[i] = HearMeText.languageName(MainActivity.LANGUAGES[i]);
        return list;
    }
    private int currentIndex(String field, int length) {
        InternalAudioService.LanguageConfig cfg = InternalAudioService.getLanguageConfig();
        if (cfg != null && ("source".equals(field) || "target".equals(field))) {
            String code = "source".equals(field) ? cfg.source : cfg.target;
            if ("source".equals(field) && "auto".equals(code)) return MainActivity.internalSourcePosition(MainActivity.AUTO_SOURCE);
            for (int i=0; i<MainActivity.LANGUAGES.length; i++)
                if (MainActivity.LANGUAGES[i][0].equals(code)) return "source".equals(field) ? MainActivity.internalSourcePosition(i) : i;
        }
        int value = "audio_source".equals(field) ? (InternalAudioService.isCaptureActive() ? 1 : 0) : languages().getInt(field,HearMeText.defaultLanguageIndex());
        return Math.max(0,Math.min(length-1,value));
    }
    private void choice(String title, String field, String[] choices) {
        LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(label(title,14),new LinearLayout.LayoutParams(0,-2,1f));
        Button pick = button(choices[currentIndex(field,choices.length)] + "  ▾",14,false);
        pick.setContentDescription(title);
        row.addView(pick,new LinearLayout.LayoutParams(0,dp(42),1.1f));
        pick.setOnClickListener(v -> showChoices(title, field, choices));
        addFull(menuBody,row,3,-2);
    }
    private void showChoices(String title, String field, String[] choices) {
        if (menuBody == null) return;
        menuBody.removeAllViews();
        Button back = button("‹  " + title,15,false);
        back.setOnClickListener(v -> buildSettings());
        addFull(menuBody,back,0,44);
        int current = currentIndex(field,choices.length);
        for (int i=0;i<choices.length;i++) {
            final int selected=i;
            String option = (i==current ? "✓  " : "") + choices[i];
            // The pilot offers only Thai and English, so differing indexes
            // mean that choosing this option enables Google translation.
            if (!MainActivity.AUTO_SOURCE_ENABLED && ("source".equals(field) || "target".equals(field))) {
                String other = "source".equals(field) ? "target" : "source";
                if (i != currentIndex(other, MainActivity.LANGUAGES.length))
                    option += "\nTranslate with Google";
            }
            Button item=button(option,15,false);
            item.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            item.setOnClickListener(v -> {
                if (selected == current) buildSettings();
                else openMainSetting(field, "source".equals(field) && choices.length == MainActivity.LANGUAGES.length + 1 ? MainActivity.internalSourceCodeIndex(selected) : selected);
            });
            addFull(menuBody,item,4,44);
        }
        if (settingsScroll != null) settingsScroll.scrollTo(0,0);
    }
    private void openMainSetting(String field,int value) {
        // Change language directly inside the active internal-audio session.
        if (InternalAudioService.isCaptureActive() && ("source".equals(field) || "target".equals(field))) {
            if (InternalAudioService.changeLanguageIndex(field,value)) {
                languages().edit().putInt("source".equals(field) ? "internal_source_v931" : field,value).apply();
                setExpanded(false);
            } else {
                Toast.makeText(context,HearMeText.t("ภาษานี้ยังไม่รองรับ หรือเซสชันสิ้นสุดแล้ว"),Toast.LENGTH_SHORT).show();
                buildSettings();
            }
            return;
        }
        // Switching audio source or changing microphone settings uses the existing path.
        Intent intent = new Intent(context,MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(MainActivity.EXTRA_SETTING_FIELD,field)
                .putExtra(MainActivity.EXTRA_SETTING_VALUE,value);
        try {
            context.startActivity(intent);
            hide();
        } catch (RuntimeException e) {
            Toast.makeText(context,HearMeText.t("กรุณาเปิด VoxSila เพื่อเปลี่ยนภาษา"),Toast.LENGTH_SHORT).show();
        }
    }
    private void buildSettings() {
        if (menuBody == null) return;
        menuBody.removeAllViews();
        choice(HearMeText.t("แหล่งเสียง"),"audio_source",new String[]{HearMeText.t("ไมโครโฟน"),HearMeText.t("ภายในเครื่อง")});
        String[] sources = languageNames();
        if (InternalAudioService.isCaptureActive()) {
            sources = MainActivity.autoFirst(sources);
        }
        choice(HearMeText.t("ภาษาเสียง"),"source",sources);
        choice(HearMeText.t("ภาษาซับ"),"target",languageNames());
        divider(menuBody);
        LinearLayout sizeRow = new LinearLayout(context);
        sizeRow.setGravity(Gravity.CENTER_VERTICAL);
        sizeRow.addView(label("A",14));
        SeekBar font = seekBar(28,fontSize-14,HearMeText.t("ขนาดตัวอักษร"));
        sizeRow.addView(font,new LinearLayout.LayoutParams(0,dp(48),1f));
        sizeRow.addView(label("A",26));
        addFull(menuBody,sizeRow,0,-2);
        font.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar b,int progress,boolean user) {
                fontSize = progress+14;
                if (caption != null) { caption.setTextSize(fontSize); reflowReadingLine(); }
            }
            @Override public void onStartTrackingTouch(SeekBar b) { }
            @Override public void onStopTrackingTouch(SeekBar b) { prefs().edit().putInt("overlay_font",fontSize).apply(); }
        });
        divider(menuBody);
        opacityLabel=label(HearMeText.t("ความทึบพื้นหลัง: ") + opacity + "%",14);
        addFull(menuBody,opacityLabel,8,-2);
        SeekBar opacityBar=seekBar(100,opacity,HearMeText.t("ความทึบพื้นหลัง"));
        addFull(menuBody,opacityBar,0,44);
        opacityBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar b,int progress,boolean user) {
                opacity=progress;
                if(opacityLabel!=null) opacityLabel.setText(HearMeText.t("ความทึบพื้นหลัง: ")+opacity+"%");
                updateBackground();
            }
            @Override public void onStartTrackingTouch(SeekBar b) { }
            @Override public void onStopTrackingTouch(SeekBar b) { }
        });
        if (settingsScroll != null) settingsScroll.scrollTo(0,0);
    }
    private void setExpanded(boolean value) {
        anchorNextLayout = expanded != value;
        expanded=value;
        if (controls != null) {
            if (value) buildSettings();
            controls.setVisibility(value ? View.VISIBLE : View.GONE);
        }
        if (arrow != null) {
            arrow.setText(value ? "▲" : "▼");
            arrow.setContentDescription(value ? HearMeText.t("ปิดการตั้งค่า") : HearMeText.t("ตั้งค่า"));
        }
        if(captionScroll!=null) captionScroll.requestLayout();
        if(root!=null) root.post(this::clampPosition);
    }
    private void clampPosition() {
        if (root==null || params==null) return;
        DisplayMetrics m=screen();
        int width=panelWidth(m);
        savedX=Math.max(0,Math.min(savedX,Math.max(0,m.widthPixels-width)));
        savedY=Math.max(0,Math.min(savedY,Math.max(0,m.heightPixels-root.getHeight())));
        if(params.x==savedX && params.y==savedY && params.width==width) return;
        boolean widthChanged = params.width != width;
        params.x=savedX; params.y=savedY; params.width=width;
        if (widthChanged) reflowReadingLine();
        try { wm.updateViewLayout(root,params); }
        catch(RuntimeException e) { android.util.Log.w("HearMeOverlay","Cannot move",e); }
    }
}
