package com.hearme.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.SeekBar;

public class FloatingWindowManager {

    private final Context context;
    private final WindowManager wm;
    private final SharedPreferences prefs;

    private LinearLayout box;
    private LinearLayout controls;
    private TextView caption;
    private WindowManager.LayoutParams params;

    private boolean locked = false;
    private boolean bottomMode = false;
    private boolean controlsHidden = false;

    private int fontSize = 20;
    private int opacity = 100;
    private int floatingWidth = 280;
    private int floatingX = 20;
    private int floatingY = 100;

    private String latestCaption =
        "HearMe - ซับหน้าจอลอย";

    public FloatingWindowManager(Context context) {
        this.context = context;
        wm = context.getSystemService(WindowManager.class);

        prefs = context.getSharedPreferences(
            "floating_settings",
            Context.MODE_PRIVATE
        );
    }

    private int dp(int value) {
        return (int) (value *
            context.getResources()
            .getDisplayMetrics().density + 0.5f);
    }

    private Point screenSize() {
        Point size = new Point();
        wm.getDefaultDisplay().getSize(size);
        return size;
    }

    private Button makeButton(String title) {
        Button button = new Button(context);
        button.setText(title);
        button.setTextSize(14);
        return button;
    }

    private LinearLayout makeRow() {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        return row;
    }

    private void addButton(
        LinearLayout row, Button button) {

        row.addView(button,
            new LinearLayout.LayoutParams(
                0, -2, 1f));
    }

    public boolean show() {

        if (box != null) {
            return true;
        }

        if (!Settings.canDrawOverlays(context)) {
            return false;
        }

        fontSize = Math.max(14, Math.min(40,
            prefs.getInt("font_size", 20)));

        opacity = Math.max(30, Math.min(100,
            prefs.getInt("opacity", 100)));

        floatingWidth = prefs.getInt("width", 280);
        floatingX = prefs.getInt("position_x", 20);
        floatingY = prefs.getInt("position_y", 100);

        locked = prefs.getBoolean("locked", false);
        bottomMode = prefs.getBoolean("bottom", false);
        controlsHidden = false;

        box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(10), dp(8), dp(10), dp(8));

        applyBackground();

        caption = new TextView(context);
        caption.setText(latestCaption);
        caption.setTextColor(Color.WHITE);
        caption.setTextSize(fontSize);
        caption.setMaxLines(5);
        caption.setEllipsize(
            android.text.TextUtils.TruncateAt.START);
        caption.setGravity(Gravity.CENTER);

        box.addView(caption);

        Button toggle = makeButton("▲ ซ่อนแผงควบคุม");
        box.addView(toggle);

        controls = new LinearLayout(context);
        controls.setOrientation(LinearLayout.VERTICAL);
        box.addView(controls);

        Button close = makeButton("✕ ปิดหน้าต่าง");
        controls.addView(close);

        close.setOnClickListener(v -> hide());

        params = new WindowManager.LayoutParams(
            dp(floatingWidth),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        );

        applyMode();

        toggle.setOnClickListener(v -> {
            controlsHidden = !controlsHidden;

            controls.setVisibility(controlsHidden
                ? View.GONE : View.VISIBLE);

            toggle.setText(controlsHidden
                ? "▼ แสดงแผงควบคุม"
                : "▲ ซ่อนแผงควบคุม");

            refreshWindow();
        });

        // ปุ่มลูกศร

        LinearLayout arrows = makeRow();

        String[] directions = {
            "↑", "↓", "←", "→"
        };

        int[] moveX = {0, 0, -1, 1};
        int[] moveY = {-1, 1, 0, 0};

        for (int i = 0; i < 4; i++) {

            final int index = i;

            Button arrow =
                makeButton(directions[i]);

            arrow.setTextSize(20);
            arrow.setPadding(0, 0, 0, 0);

            addButton(arrows, arrow);

            arrow.setOnClickListener(v -> {

                if (locked || bottomMode) {
                    return;
                }

                params.x += moveX[index] * dp(30);
                params.y += moveY[index] * dp(30);

                refreshWindow();
                saveSettings();
            });
        }

        // controls.addView(arrows);

        // ล็อกตำแหน่ง

        Button lock = makeButton(locked
            ? "🔒 ปลดล็อกตำแหน่ง"
            : "🔓 ล็อกตำแหน่ง");

        controls.addView(lock);

        lock.setOnClickListener(v -> {

            locked = !locked;

            lock.setText(locked
                ? "🔒 ปลดล็อกตำแหน่ง"
                : "🔓 ล็อกตำแหน่ง");

            saveSettings();
        });

        // ปรับขนาดหน้าต่าง

        LinearLayout resize = makeRow();

        Button smaller = makeButton("− หน้าต่าง");
        Button larger = makeButton("+ หน้าต่าง");

        addButton(resize, smaller);
        addButton(resize, larger);

        controls.addView(resize);

        smaller.setOnClickListener(v ->
            changeWidth(-40));

        larger.setOnClickListener(v ->
            changeWidth(40));

        // ปรับขนาดตัวอักษร

        LinearLayout fonts = makeRow();

        Button smallFont = makeButton("A−");
        Button largeFont = makeButton("A+");

        addButton(fonts, smallFont);
        addButton(fonts, largeFont);

        controls.addView(fonts);

        smallFont.setOnClickListener(v ->
            changeFont(-2));

        largeFont.setOnClickListener(v ->
            changeFont(2));

        // ปรับความโปร่งใส

        TextView opacityLabel =
            new TextView(context);

        opacityLabel.setTextColor(Color.WHITE);
        opacityLabel.setText(
            "ความทึบพื้นหลัง: " + opacity + "%");

        controls.addView(opacityLabel);

        SeekBar opacityBar = new SeekBar(context);
        opacityBar.setMax(70);
        opacityBar.setProgress(opacity - 30);

        controls.addView(opacityBar);

        opacityBar.setOnSeekBarChangeListener(
            new SeekBar.OnSeekBarChangeListener() {

                @Override
                public void onProgressChanged(
                    SeekBar bar,
                    int progress,
                    boolean fromUser) {

                    opacity = progress + 30;

                    opacityLabel.setText(
                        "ความทึบพื้นหลัง: "
                        + opacity + "%");

                    applyBackground();
                }

                @Override
                public void onStartTrackingTouch(
                    SeekBar bar) {
                }

                @Override
                public void onStopTrackingTouch(
                    SeekBar bar) {

                    saveSettings();
                }
            }
        );

        // สลับโหมดหน้าต่าง

        Button mode = makeButton(bottomMode
            ? "🪟 โหมดหน้าต่างลอย"
            : "▼ โหมดซับด้านล่าง");

        controls.addView(mode);

        mode.setOnClickListener(v -> {

            if (!bottomMode) {
                floatingX = params.x;
                floatingY = params.y;
            }

            bottomMode = !bottomMode;

            applyMode();
            refreshWindow();

            mode.setText(bottomMode
                ? "🪟 โหมดหน้าต่างลอย"
                : "▼ โหมดซับด้านล่าง");

            saveSettings();
        });

        // คืนค่าเริ่มต้น

        Button reset =
            makeButton("คืนค่าเริ่มต้น");

        controls.addView(reset);

        reset.setOnClickListener(v -> {

            prefs.edit().clear().apply();

            hideWithoutSaving();
            show();
        });

        enableDragging();

        try {

            wm.addView(box, params);
            refreshWindow();
            return true;

        } catch (SecurityException |
                 WindowManager.BadTokenException e) {

            hideWithoutSaving();
            return false;
        }
    }

    private void applyBackground() {

        if (box == null) {
            return;
        }

        box.setBackgroundColor(
            Color.argb(
                opacity * 255 / 100,
                20, 30, 50
            )
        );
    }

    private void applyMode() {

        Point screen = screenSize();

        if (bottomMode) {

            params.gravity =
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;

            params.width = screen.x;
            params.x = 0;
            params.y = dp(10);

        } else {

            params.gravity =
                Gravity.TOP | Gravity.LEFT;

            params.width = Math.min(
                dp(floatingWidth), screen.x);

            params.x = floatingX;
            params.y = floatingY;
        }
    }

    private void refreshWindow() {

        if (box == null || params == null) {
            return;
        }

        if (!bottomMode) {

            Point screen = screenSize();

            params.x = Math.max(0,
                Math.min(params.x,
                    screen.x - params.width));

            params.y = Math.max(0,
                Math.min(params.y,
                    screen.y - box.getHeight()));
        }

        if (box.isAttachedToWindow()) {
            wm.updateViewLayout(box, params);
        }
    }

    private void changeWidth(int amount) {

        if (bottomMode) {
            return;
        }

        floatingWidth = Math.max(200,
            Math.min(480,
                floatingWidth + amount));

        params.width = Math.min(
            dp(floatingWidth), screenSize().x);

        refreshWindow();
        saveSettings();
    }

    private void changeFont(int amount) {

        fontSize = Math.max(14,
            Math.min(40,
                fontSize + amount));

        caption.setTextSize(fontSize);

        refreshWindow();
        saveSettings();
    }

    private void enableDragging() {

        caption.setOnTouchListener(
            new View.OnTouchListener() {

                private int initialX;
                private int initialY;

                private float touchX;
                private float touchY;

                @Override
                public boolean onTouch(
                    View view,
                    MotionEvent event) {

                    if (locked || bottomMode) {
                        return false;
                    }

                    switch (event.getAction()) {

                        case MotionEvent.ACTION_DOWN:

                            initialX = params.x;
                            initialY = params.y;

                            touchX = event.getRawX();
                            touchY = event.getRawY();

                            return true;

                        case MotionEvent.ACTION_MOVE:

                            params.x = initialX + (int)
                                (event.getRawX() - touchX);

                            params.y = initialY + (int)
                                (event.getRawY() - touchY);

                            refreshWindow();

                            return true;

                        case MotionEvent.ACTION_UP:

                            saveSettings();
                            view.performClick();

                            return true;

                        case MotionEvent.ACTION_CANCEL:

                            saveSettings();

                            return true;
                    }

                    return false;
                }
            }
        );
    }

    public void updateCaption(String text) {

        latestCaption = text == null
            ? "" : text;

        if (caption != null) {

            caption.setText(latestCaption);

            refreshWindow();
        }
    }

    private void saveSettings() {

        if (params == null) {
            return;
        }

        if (!bottomMode) {
            floatingX = params.x;
            floatingY = params.y;
        }

        prefs.edit()

            .putInt("position_x", floatingX)
            .putInt("position_y", floatingY)
            .putInt("width", floatingWidth)
            .putInt("font_size", fontSize)
            .putInt("opacity", opacity)

            .putBoolean("locked", locked)
            .putBoolean("bottom", bottomMode)

            .apply();
    }

    public void hide() {

        saveSettings();
        hideWithoutSaving();
    }

    private void hideWithoutSaving() {

        if (box != null) {

            try {
                wm.removeViewImmediate(box);

            } catch (IllegalArgumentException ignored) {
            }
        }

        box = null;
        caption = null;
        controls = null;
        params = null;
    }
}
