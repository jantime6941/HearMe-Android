package com.hearme.app;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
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

/** Colorful floating subtitles. Call from the main thread, as in the existing services. */
public class FloatingWindowManager {
    private static final int INK = Color.rgb(30, 37, 92);
    private static final int PURPLE = Color.rgb(105, 63, 211);
    private static final int BLUE = Color.rgb(34, 141, 236);
    private static final int MIN_OPACITY = 30;
    private final Context context;
    private final WindowManager wm;
    private LinearLayout root, controls;
    private TextView caption, opacityLabel;
    private Button modeButton, gear;
    private ScrollView captionScroll;
    private WindowManager.LayoutParams params;
    private PastelBackground panelBackground;
    private boolean expanded = true, bottomMode = false;
    private int opacity = 100;
    private int savedX = 0, savedY = 0;
    private String latest = "HearMe — ซับหน้าจอลอย";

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
        gear = null;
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
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x227343DF),
                shape(colors, 24, outline), null));
        return b;
    }

    private void addFull(LinearLayout parent, View view, int top, int height) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1,
                height < 0 ? height : dp(height));
        p.topMargin = dp(top);
        parent.addView(view, p);
    }

    private void buildPanel() {
        root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(12), dp(10), dp(12), dp(13));
        panelBackground = new PastelBackground();
        root.setBackground(panelBackground);
        root.setElevation(dp(6));
        panelBackground.setAlpha(Math.round(opacity * 255f / 100f));

        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView logo = label("▥", 23, true);
        logo.setTextColor(Color.WHITE);
        logo.setGravity(Gravity.CENTER);
        logo.setBackground(shape(new int[]{0xFF15C5EE, 0xFF7650F5, 0xFFE66BE9}, 13, 0));
        header.addView(logo, new LinearLayout.LayoutParams(dp(36), dp(36)));
        TextView title = label("HearMe", 23, true);
        title.setPadding(dp(8),0,0,0);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        header.addView(title, new LinearLayout.LayoutParams(0, dp(48), 1f));
        title.setGravity(Gravity.CENTER_VERTICAL);
        int[] iconFill = {0xFFFFFFFF, 0xFFE8E6FC};
        gear = button("⚙", iconFill, 0xFFD6D8FA, 23);
        gear.setContentDescription("ตั้งค่า แสดงหรือซ่อนแผงควบคุม");
        header.addView(gear, new LinearLayout.LayoutParams(dp(48), dp(48)));
        Button close = button("×", iconFill, 0xFFD6D8FA, 25);
        close.setContentDescription("ปิดซับหน้าจอลอย");
        LinearLayout.LayoutParams closeParams = new LinearLayout.LayoutParams(dp(48), dp(48));
        closeParams.leftMargin = dp(4);
        header.addView(close, closeParams);
        addFull(root, header, 0, -2);
        gear.setOnClickListener(v -> setExpanded(!expanded));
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
        title.setOnTouchListener(drag);
        logo.setOnTouchListener(drag);

        // A scrollable caption with a bounded height, not a decorative screenshot.
        captionScroll = new ScrollView(context) {
            @Override protected void onMeasure(int widthSpec, int heightSpec) {
                int limit = Math.min(dp(expanded ? 112 : 160), screen().heightPixels / 4);
                super.onMeasure(widthSpec, View.MeasureSpec.makeMeasureSpec(limit, View.MeasureSpec.AT_MOST));
            }
        };
        captionScroll.setFillViewport(false);
        caption = label(latest, 19, false);
        caption.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        caption.setPadding(dp(7), dp(7), dp(7), dp(7));
        caption.setLineSpacing(dp(3), 1f);
        // Keeps letters legible when the surrounding panel is transparent.
        caption.setShadowLayer(dp(2), 0f, 0f, 0xEEFFFFFF);
        captionScroll.addView(caption, new ScrollView.LayoutParams(-1, -2));
        addFull(root, captionScroll, 4, -2);

        controls = new LinearLayout(context);
        controls.setOrientation(LinearLayout.VERTICAL);
        addFull(root, controls, 6, -2);
        Button collapse = button("ซ่อนแผงควบคุม", new int[]{0xFFFDFBFF,0xFFE9DDFB}, 0xFFC8B6F6, 15);
        collapse.setOnClickListener(v -> setExpanded(false));
        addFull(controls, collapse, 0, -2);

        LinearLayout opacityCard = new LinearLayout(context);
        opacityCard.setOrientation(LinearLayout.VERTICAL);
        opacityCard.setPadding(dp(10), dp(8), dp(10), dp(2));
        opacityCard.setBackground(shape(new int[]{0xCCFFFFFF,0xCCF0EDFF}, 18, 0x66FFFFFF));
        opacityLabel = label("ความทึบพื้นหลัง: " + opacity + "%", 14, true);
        addFull(opacityCard, opacityLabel, 0, -2);
        SeekBar seek = new SeekBar(context);
        seek.setMax(100 - MIN_OPACITY);
        seek.setProgress(opacity - MIN_OPACITY);
        seek.setProgressTintList(ColorStateList.valueOf(PURPLE));
        seek.setProgressBackgroundTintList(ColorStateList.valueOf(0xFFC9D9F5));
        seek.setThumbTintList(ColorStateList.valueOf(BLUE));
        seek.setContentDescription("ปรับความทึบพื้นหลัง");
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int value, boolean user) {
                opacity = value + MIN_OPACITY;
                if (opacityLabel != null) opacityLabel.setText("ความทึบพื้นหลัง: " + opacity + "%");
                if (panelBackground != null) panelBackground.setAlpha(Math.round(opacity*255f/100f));
            }
            @Override public void onStartTrackingTouch(SeekBar s) { }
            @Override public void onStopTrackingTouch(SeekBar s) { }
        });
        addFull(opacityCard, seek, 0, 48);
        addFull(controls, opacityCard, 8, -2);
        modeButton = button(bottomMode ? "▲ โหมดซับลอย" : "▼ โหมดซับด้านล่าง",
                new int[]{0xFFE0F2FF,0xFFE7DAFF},0xFFA0C7F9,15);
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
        if (gear != null) {
            gear.setContentDescription(value ? "ซ่อนแผงควบคุม" : "แสดงแผงควบคุม");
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

    /** Self-contained gradient and wave artwork; no image or resource file required. */
    private final class PastelBackground extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path clip = new Path();
        private int alpha = 255;
        @Override public void draw(Canvas canvas) {
            RectF r = new RectF(getBounds());
            if (r.isEmpty()) return;
            float w = r.width(), h = r.height(), radius = dp(25);
            canvas.save();
            canvas.translate(r.left,r.top);
            RectF b = new RectF(0,0,w,h);
            clip.reset(); clip.addRoundRect(b,radius,radius,Path.Direction.CW);
            canvas.clipPath(clip);
            int layer = canvas.saveLayerAlpha(0,0,w,h,alpha);
            paint.setStyle(Paint.Style.FILL);
            paint.setAlpha(255);
            paint.setShader(new LinearGradient(0,0,w,h,
                    new int[]{0xFFFFFFFF,0xFFF0F8FF,0xFFF4ECFF}, null, Shader.TileMode.CLAMP));
            canvas.drawRect(b,paint);
            paint.setShader(null);
            Path top = new Path();
            top.moveTo(0,0); top.lineTo(w*0.58f,0);
            top.cubicTo(w*0.3f,h*0.13f,w*0.1f,h*0.04f,0,h*0.16f);
            top.close(); paint.setColor(0x66F4B9EF); canvas.drawPath(top,paint);
            float depth = Math.min(dp(42),h*0.23f);
            Path wave = new Path();
            wave.moveTo(0,h-depth*0.55f);
            wave.cubicTo(w*0.25f,h-depth*1.7f,w*0.48f,h+depth*0.2f,w*0.72f,h-depth*0.8f);
            wave.cubicTo(w*0.85f,h-depth*1.2f,w*0.94f,h-depth*0.9f,w,h-depth*0.45f);
            wave.lineTo(w,h); wave.lineTo(0,h); wave.close();
            paint.setAlpha(255);
            paint.setShader(new LinearGradient(0,h-depth,w,h,new int[]{0xFF9BDEF9,0xFFB7B4F5,0xFFE8AEF6},null,Shader.TileMode.CLAMP));
            canvas.drawPath(wave,paint); paint.setShader(null);
            paint.setColor(0xCCFFFFFF);
            for(int i=0;i<5;i++) canvas.drawCircle(dp(13+i*6),h-dp(6+(i%2)*5),dp(1.4f),paint);
            canvas.restoreToCount(layer);
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(dp(1));
            paint.setColor(Color.argb(Math.max(40,alpha),255,255,255));
            canvas.drawRoundRect(b,radius,radius,paint);
            paint.setStyle(Paint.Style.FILL);
            canvas.restore();
        }
        @Override public void setAlpha(int a) { alpha = Math.max(0,Math.min(255,a)); invalidateSelf(); }
        @Override public void setColorFilter(android.graphics.ColorFilter filter) { paint.setColorFilter(filter); invalidateSelf(); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
