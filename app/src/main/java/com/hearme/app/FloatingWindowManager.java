package com.hearme.app;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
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

/** Transparent floating subtitles. Call from the main thread, as in the existing services. */
public class FloatingWindowManager {
    private static final int INK = Color.BLACK;
    private static final int MIN_OPACITY = 0;
    private final Context context;
    private final WindowManager wm;
    private LinearLayout root, controls;
    private TextView caption, opacityLabel;
    private Button modeButton, arrow;
    private ScrollView captionScroll;
    private WindowManager.LayoutParams params;
    private GradientDrawable panelBackground;
    private boolean expanded = false, bottomMode = false;
    private int opacity = 100;
    private int savedX = 0, savedY = 0;
    private String latest = "กำลังรอเสียงพูด...";

    public FloatingWindowManager(Context context) {
        this.context = context;
        this.wm = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
    }

    private int dp(float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    private DisplayMetrics screen() {
        DisplayMetrics m = new DisplayMetrics();
        wm.getDefaultDisplay().getMetrics(m);
        return m;
    }

    private int panelWidth() {
        int available = Math.max(dp(120), screen().widthPixels - dp(24));
        return bottomMode ? available : Math.min(dp(340), available);
    }

    public boolean show() {
        if (root != null) return true;
        if (wm == null || !Settings.canDrawOverlays(context)) return false;
        try {
            expanded = false;
            opacity = 100; // Start with a solid white background on each new overlay.
            buildPanel();
            params = new WindowManager.LayoutParams(panelWidth(),
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                    PixelFormat.TRANSLUCENT);
            params.gravity = Gravity.TOP | Gravity.LEFT;
            savedX = Math.max(0, (screen().widthPixels - panelWidth()) / 2);
            savedY = Math.max(dp(12), screen().heightPixels / 5);
            applyPosition();
            wm.addView(root, params);
            root.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob) -> {
                if (root != v || params == null || bottomMode) return;
                if (b-t != ob-ot || r-l != or-ol) clampPosition();
            });
            return true;
        } catch (RuntimeException e) {
            hide();
            android.util.Log.w("HearMeOverlay", "Cannot show overlay", e);
            return false;
        }
    }

    public void hide() {
        LinearLayout old = root;
        root = null;
        if (old != null && wm != null) {
            try { wm.removeViewImmediate(old); }
            catch (RuntimeException ignored) { }
        }
        controls = null;
        caption = null;
        captionScroll = null;
        opacityLabel = null;
        modeButton = null;
        arrow = null;
        params = null;
        panelBackground = null;
    }

    public void updateCaption(String text) {
        if (text != null) latest = text;
        if (caption == null) return; // never reopen a window closed by X
        caption.setText(latest.isEmpty() ? "กำลังรอซับ..." : latest);
        if (captionScroll != null) {
            ScrollView s = captionScroll;
            s.post(() -> { if (captionScroll == s) s.fullScroll(View.FOCUS_DOWN); });
        }
    }

    private GradientDrawable shape(int[] colors, float radius, int stroke) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR, colors);
        d.setCornerRadius(dp(radius));
        if (stroke != 0) d.setStroke(dp(1), stroke);
        return d;
    }

    private TextView label(String text, float sp, boolean bold) {
        TextView t = new TextView(context);
        t.setText(text);
        t.setTextSize(sp);
        t.setTextColor(INK);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        t.setShadowLayer(dp(2), 0f, 0f, Color.WHITE);
        return t;
    }

    private Button button(String text, int[] colors, int outline, float size) {
        Button b = new Button(context);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(INK);
        b.setTextSize(size);
        b.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        b.setGravity(Gravity.CENTER);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(dp(48));
        b.setMinimumHeight(dp(48));
        b.setPadding(dp(8), dp(2), dp(8), dp(2));
        b.setBackgroundTintList(null);
        b.setStateListAnimator(null);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22000000),
                shape(colors, 24, outline), null));
        return b;
    }

    private void addFull(LinearLayout parent, View view, int top, int height) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1,
                height < 0 ? height : dp(height));
        p.topMargin = dp(top);
        parent.addView(view, p);
    }

    // Plain transparent hit target: no emoji, circle, ripple, fill or elevation.
    private Button iconButton(String symbol, float size) {
        Button b = new Button(context);
        b.setText(symbol);
        b.setAllCaps(false);
        b.setTextColor(Color.BLACK);
        b.setTextSize(size);
        b.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        b.setGravity(Gravity.CENTER);
        b.setIncludeFontPadding(false);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setPadding(0, 0, 0, 0);
        b.setBackgroundTintList(null);
        b.setStateListAnimator(null);
        b.setBackgroundColor(Color.TRANSPARENT);
        b.setElevation(0);
        b.setShadowLayer(dp(2), 0f, 0f, Color.WHITE);
        return b;
    }

    private void updateBackground() {
        if (panelBackground != null) {
            // 0% = completely transparent. No tint, waves, border or blur.
            panelBackground.setColor(Color.argb(Math.round(opacity * 255f / 100f), 255, 255, 255));
        }
    }

    private void buildPanel() {
        root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(6), dp(2), dp(6), dp(5));
        panelBackground = new GradientDrawable();
        panelBackground.setCornerRadius(dp(18));
        root.setBackground(panelBackground);
        root.setElevation(0);
        updateBackground();

        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        // Invisible drag area replaces the old title and logo.
        View dragArea = new View(context);
        dragArea.setContentDescription("ลากเพื่อย้ายตำแหน่งซับ");
        header.addView(dragArea, new LinearLayout.LayoutParams(0, dp(48), 1f));
        arrow = iconButton("▼", 19);
        arrow.setContentDescription("แสดงตัวเลือกซับ");
        header.addView(arrow, new LinearLayout.LayoutParams(dp(48), dp(48)));
        Button close = iconButton("×", 27);
        close.setContentDescription("ปิดซับหน้าจอลอย");
        header.addView(close, new LinearLayout.LayoutParams(dp(48), dp(48)));
        addFull(root, header, 0, -2);
        arrow.setOnClickListener(v -> setExpanded(!expanded));
        close.setOnClickListener(v -> hide());
        View.OnTouchListener drag = new View.OnTouchListener() {
            float x, y; int startX, startY;
            @Override public boolean onTouch(View v, MotionEvent e) {
                if (params == null || bottomMode) return false;
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        x = e.getRawX(); y = e.getRawY();
                        startX = savedX; startY = savedY; return true;
                    case MotionEvent.ACTION_MOVE:
                        savedX = startX + Math.round(e.getRawX()-x);
                        savedY = startY + Math.round(e.getRawY()-y);
                        clampPosition(); return true;
                    case MotionEvent.ACTION_UP: v.performClick(); return true;
                    case MotionEvent.ACTION_CANCEL: return true;
                    default: return false;
                }
            }
        };
        dragArea.setOnTouchListener(drag);

        // A scrollable caption with a bounded height, not a decorative screenshot.
        captionScroll = new ScrollView(context) {
            @Override protected void onMeasure(int widthSpec, int heightSpec) {
                int limit = Math.min(dp(112), screen().heightPixels / 4);
                super.onMeasure(widthSpec, View.MeasureSpec.makeMeasureSpec(limit, View.MeasureSpec.AT_MOST));
            }
        };
        captionScroll.setFillViewport(false);
        caption = label(latest, 19, false);
        caption.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        caption.setPadding(dp(5), 0, dp(5), dp(4));
        caption.setLineSpacing(dp(3), 1f);
        // Keeps letters legible when the surrounding panel is transparent.
        caption.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        caption.setShadowLayer(dp(2), 0f, 0f, Color.WHITE);
        captionScroll.addView(caption, new ScrollView.LayoutParams(-1, -2));
        addFull(root, captionScroll, 0, -2);

        controls = new LinearLayout(context);
        controls.setOrientation(LinearLayout.VERTICAL);
        addFull(root, controls, 6, -2);

        LinearLayout opacityCard = new LinearLayout(context);
        opacityCard.setOrientation(LinearLayout.VERTICAL);
        opacityCard.setPadding(dp(10), dp(8), dp(10), dp(2));
        opacityLabel = label("ความทึบพื้นหลัง: " + opacity + "%", 14, true);
        addFull(opacityCard, opacityLabel, 0, -2);
        SeekBar seek = new SeekBar(context);
        seek.setMax(100 - MIN_OPACITY);
        seek.setProgress(opacity - MIN_OPACITY);
        seek.setProgressTintList(ColorStateList.valueOf(Color.BLACK));
        seek.setProgressBackgroundTintList(ColorStateList.valueOf(0xFFBDBDBD));
        seek.setThumbTintList(ColorStateList.valueOf(Color.BLACK));
        seek.setContentDescription("ปรับความทึบพื้นหลัง");
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int value, boolean user) {
                opacity = value + MIN_OPACITY;
                if (opacityLabel != null) opacityLabel.setText("ความทึบพื้นหลัง: " + opacity + "%");
                updateBackground();
            }
            @Override public void onStartTrackingTouch(SeekBar s) { }
            @Override public void onStopTrackingTouch(SeekBar s) { }
        });
        addFull(opacityCard, seek, 0, 48);
        addFull(controls, opacityCard, 8, -2);
        modeButton = button(bottomMode ? "▲ โหมดซับลอย" : "▼ โหมดซับด้านล่าง",
                new int[]{Color.TRANSPARENT, Color.TRANSPARENT}, 0,15);
        modeButton.setShadowLayer(dp(2), 0f, 0f, Color.WHITE);
        modeButton.setOnClickListener(v -> {
            bottomMode = !bottomMode;
            modeButton.setText(bottomMode ? "▲ โหมดซับลอย" : "▼ โหมดซับด้านล่าง");
            if (bottomMode) setExpanded(false);
            reposition();
        });
        addFull(controls, modeButton, 8, -2);
        setExpanded(expanded);
    }

    private void setExpanded(boolean value) {
        expanded = value;
        if (controls != null) controls.setVisibility(value ? View.VISIBLE : View.GONE);
        if (arrow != null) {
            arrow.setText(value ? "▲" : "▼");
            arrow.setContentDescription(value ? "ปิดตัวเลือกซับ" : "แสดงตัวเลือกซับ");
        }
        if (captionScroll != null) captionScroll.requestLayout();
    }

    private void applyPosition() {
        if (params == null) return;
        params.width = panelWidth();
        if (bottomMode) {
            params.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
            params.x = 0; params.y = dp(12);
        } else {
            params.gravity = Gravity.TOP | Gravity.LEFT;
            params.x = savedX; params.y = savedY;
        }
    }

    private void reposition() {
        if (root == null || params == null) return;
        applyPosition();
        try { wm.updateViewLayout(root, params); }
        catch (RuntimeException e) { android.util.Log.w("HearMeOverlay", "Cannot reposition", e); }
        if (!bottomMode) root.post(this::clampPosition);
    }

    private void clampPosition() {
        if (root == null || params == null || bottomMode) return;
        DisplayMetrics m = screen();
        savedX = Math.max(0, Math.min(savedX, Math.max(0, m.widthPixels - params.width)));
        savedY = Math.max(0, Math.min(savedY, Math.max(0, m.heightPixels - root.getHeight())));
        if (params.x == savedX && params.y == savedY) return;
        params.x = savedX; params.y = savedY;
        try { wm.updateViewLayout(root, params); }
        catch (RuntimeException e) { android.util.Log.w("HearMeOverlay", "Cannot move", e); }
    }

}
