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
        params.x = 20;
        params.y = 100;

        enableDragging();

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
