package com.hearme.app;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Button;

public class MainActivity extends Activity {

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER);
        layout.setPadding(40, 40, 40, 40);
        layout.setBackgroundColor(Color.parseColor("#0F172A"));

        TextView title = new TextView(this);
        title.setText("HearMe");
        title.setTextSize(42);
        title.setTextColor(Color.WHITE);
        layout.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Real-time Captions & Translation");
        subtitle.setTextSize(16);
        subtitle.setTextColor(Color.LTGRAY);
        subtitle.setGravity(Gravity.CENTER);
        layout.addView(subtitle);

        TextView captions = new TextView(this);
        captions.setText("พร้อมเริ่มใช้งาน");
        captions.setTextSize(26);
        captions.setTextColor(Color.WHITE);
        captions.setGravity(Gravity.CENTER);
        captions.setPadding(0, 80, 0, 80);
        layout.addView(captions);

        Button start = new Button(this);
        start.setText("เริ่มรับเสียง");
        start.setOnClickListener(v ->
            captions.setText("ระบบรับเสียงยังไม่เปิดใช้งาน")
        );
        layout.addView(start);

        Button stop = new Button(this);
        stop.setText("หยุดรับเสียง");
        stop.setOnClickListener(v ->
            captions.setText("หยุดการทำงานแล้ว")
        );
        layout.addView(stop);

        setContentView(layout);
    }
}
