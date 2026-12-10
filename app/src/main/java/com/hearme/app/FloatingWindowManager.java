package com.hearme.app;

import android.content.Context;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class FloatingWindowManager {

    private final Context context;
    private final WindowManager wm;

    private LinearLayout box;
    private TextView caption;
    private WindowManager.LayoutParams params;

    public FloatingWindowManager(Context context) {
        this.context = context;
        wm = context.getSystemService(WindowManager.class);
    }

    public boolean show() {
        if (box != null) {
            return true;
        }

        if (!Settings.canDrawOverlays(context)) {
            return false;
        }

        box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(Color.rgb(20, 30, 50));
        box.setPadding(20, 15, 20, 15);

        caption = new TextView(context);
        caption.setText("HearMe - ซับหน้าจอลอย");
        caption.setTextColor(Color.WHITE);
        caption.setTextSize(20);
        box.addView(caption);

        Button close = new Button(context);
        close.setText("ปิดหน้าต่าง");
        box.addView(close);
        close.setOnClickListener(v -> hide());

        params = new WindowManager.LayoutParams(
            (int) (280 * context.getResources()
                .getDisplayMetrics().density),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        );

        params.gravity = Gravity.TOP | Gravity.LEFT;
        params.x = context.getSharedPreferences(
    "floating_settings", Context.MODE_PRIVATE
).getInt("position_x", 20);

params.y = context.getSharedPreferences(
    "floating_settings", Context.MODE_PRIVATE
).getInt("position_y", 100);

        enableDragging();
LinearLayout arrows = new LinearLayout(context);
arrows.setOrientation(LinearLayout.HORIZONTAL);

String[] directions = {"↑", "↓", "←", "→"};
int[] moveX = {0, 0, -1, 1};
int[] moveY = {-1, 1, 0, 0};

int step = (int) (30 * context.getResources()
    .getDisplayMetrics().density);

for (int i = 0; i < 4; i++) {
    final int index = i;

    Button arrow = new Button(context);
    arrow.setText(directions[i]);
    arrow.setTextSize(20);
    arrow.setPadding(0, 0, 0, 0);

    arrows.addView(arrow,
        new LinearLayout.LayoutParams(0, -2, 1f));

    arrow.setOnClickListener(v -> {
        android.graphics.Point screen =
            new android.graphics.Point();

        wm.getDefaultDisplay().getSize(screen);

        params.x = Math.max(0, Math.min(
            screen.x - box.getWidth(),
            params.x + moveX[index] * step));

        params.y = Math.max(0, Math.min(
            screen.y - box.getHeight(),
            params.y + moveY[index] * step));

        wm.updateViewLayout(box, params);
savePosition();
    });
}

box.addView(arrows);
        
            Button lock = new Button(context);
lock.setText("🔓 ล็อกตำแหน่ง");
box.addView(lock);

lock.setOnClickListener(v -> {
    boolean locked = !lock.isSelected();
    lock.setSelected(locked);

    if (locked) {
        lock.setText("🔒 ปลดล็อกตำแหน่ง");
        caption.setOnTouchListener(null);
    } else {
        lock.setText("🔓 ล็อกตำแหน่ง");
        enableDragging();
    }

    for (int i = 0; i < arrows.getChildCount(); i++) {
        arrows.getChildAt(i).setEnabled(!locked);
    }
});
        LinearLayout resize = new LinearLayout(context);
resize.setOrientation(LinearLayout.HORIZONTAL);

Button smaller = new Button(context);
smaller.setText("➖ ลดขนาด");

Button larger = new Button(context);
larger.setText("➕ เพิ่มขนาด");

resize.addView(smaller,
    new LinearLayout.LayoutParams(0, -2, 1f));

resize.addView(larger,
    new LinearLayout.LayoutParams(0, -2, 1f));

box.addView(resize);

Button[] sizeButtons = {smaller, larger};

for (int i = 0; i < 2; i++) {
    final int direction = i == 0 ? -1 : 1;

    sizeButtons[i].setOnClickListener(v -> {
        float density = context.getResources()
            .getDisplayMetrics().density;

        android.graphics.Point screen =
            new android.graphics.Point();

        wm.getDefaultDisplay().getSize(screen);

        int maxWidth = Math.min(
            screen.x, (int) (480 * density));

        int minWidth = Math.min(
            maxWidth, (int) (200 * density));

        params.width = Math.max(minWidth,
            Math.min(maxWidth, params.width
                + direction * (int) (40 * density)));

        params.x = Math.max(0, Math.min(
            params.x, screen.x - params.width));

        wm.updateViewLayout(box, params);
        savePosition();
    });
    }
    
            TextView opacityLabel = new TextView(context);
opacityLabel.setText("ความทึบพื้นหลัง: 100%");
opacityLabel.setTextColor(Color.WHITE);
opacityLabel.setTextSize(14);
box.addView(opacityLabel);

android.widget.SeekBar opacity =
    new android.widget.SeekBar(context);

opacity.setMax(70);
opacity.setProgress(70);
box.addView(opacity);

opacity.setOnSeekBarChangeListener(
    new android.widget.SeekBar.OnSeekBarChangeListener() {

        @Override
        public void onProgressChanged(
            android.widget.SeekBar seekBar,
            int progress,
            boolean fromUser) {

            int percent = progress + 30;
            int alpha = percent * 255 / 100;

            box.setBackgroundColor(
                Color.argb(alpha, 20, 30, 50));

            opacityLabel.setText(
                "ความทึบพื้นหลัง: " + percent + "%");
        }

        @Override
        public void onStartTrackingTouch(
            android.widget.SeekBar seekBar) {
        }

        @Override
        public void onStopTrackingTouch(
            android.widget.SeekBar seekBar) {
        }
    }
);
        try {
            wm.addView(box, params);
            return true;
        } catch (SecurityException |
                 WindowManager.BadTokenException e) {
            box = null;
            caption = null;
            return false;
        }
    }

    private void enableDragging() {
        caption.setOnTouchListener(new android.view.View.OnTouchListener() {

            private int initialX;
            private int initialY;
            private float touchX;
            private float touchY;

            @Override
            public boolean onTouch(android.view.View v,
                                   MotionEvent event) {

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
            
                        wm.updateViewLayout(box, params);
                        return true;

                    case MotionEvent.ACTION_UP:
    savePosition();
    v.performClick();
    return true;
                }

                return false;
            }
        });
    }

    public void updateCaption(String text) {
        if (caption != null) {
            caption.setText(text);
        }
    }
private void savePosition() {
    if (params == null) {
        return;
    }

    context.getSharedPreferences(
        "floating_settings", Context.MODE_PRIVATE
    ).edit()
        .putInt("position_x", params.x)
        .putInt("position_y", params.y)
        .apply();
}
    public void hide() {
        if (box != null) {
            try {
                wm.removeViewImmediate(box);
            } catch (IllegalArgumentException ignored) {
            }

            box = null;
            caption = null;
        }
    }
          }
