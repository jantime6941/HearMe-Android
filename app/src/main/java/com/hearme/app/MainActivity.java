package com.hearme.app;

import android.Manifest;
import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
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

public class MainActivity extends Activity {
    private static final int MIC_REQUEST = 100;
    private static final int NOTIFICATION_REQUEST = 101;
    private FloatingService service;
    private boolean bound, starting;
    private TextView captions, status;
    private Spinner languageSpinner, translationSpinner;
    private Button start, stop, floatingButton;
    private String savedText = "";

    private final FloatingService.Listener listener = (text, message, listening) -> {
        starting = false;
        savedText = text;
        String visible = text.isEmpty() ? (listening ? "กำลังรอเสียงพูด..."
            : "ข้อความจากเสียงพูดจะแสดงที่นี่") : text;
        if (!visible.contentEquals(captions.getText())) captions.setText(visible);
        status.setText(message);
        if (listening && service != null) {
            int sourceIndex = "th-TH".equals(service.getSource()) ? 0 : 1;
            int targetIndex = "en".equals(service.getTarget()) ? 0 : 1;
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
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(30, 50, 30, 30);
        layout.setBackgroundColor(Color.rgb(12, 20, 40));

        TextView title = new TextView(this);
        title.setText("HearMe");
        title.setTextSize(34);
        title.setTextColor(Color.WHITE);
        title.setGravity(Gravity.CENTER);
        layout.addView(title);

        languageSpinner = makeSpinner(new String[]{"🇹🇭 ภาษาไทย", "🇬🇧 English"});
        translationSpinner = makeSpinner(new String[]{"🇬🇧 แปลเป็นภาษาอังกฤษ", "🇹🇭 แปลเป็นภาษาไทย"});
        layout.addView(languageSpinner);
        layout.addView(translationSpinner);
        if (state != null) {
            languageSpinner.setSelection(state.getInt("source_index", 0));
            translationSpinner.setSelection(state.getInt("target_index", 0));
            savedText = state.getString("saved_transcript", "");
        }

        status = new TextView(this);
        status.setText("กำลังเชื่อมต่อระบบรับเสียง...");
        status.setTextSize(17);
        status.setTextColor(Color.LTGRAY);
        status.setGravity(Gravity.CENTER);
        status.setPadding(0, 20, 0, 20);
        layout.addView(status);

        ScrollView scrollView = new ScrollView(this);
        captions = new TextView(this);
        captions.setText(savedText.isEmpty() ? "ข้อความจากเสียงพูดจะแสดงที่นี่" : savedText);
        captions.setTextSize(22);
        captions.setTextColor(Color.WHITE);
        captions.setPadding(15, 20, 15, 20);
        scrollView.addView(captions);
        layout.addView(scrollView, new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        start = new Button(this);
        start.setText("🎤 เริ่มรับเสียง");
        layout.addView(start);
        stop = new Button(this);
        stop.setText("หยุดรับเสียง");
        layout.addView(stop);
        floatingButton = new Button(this);
        floatingButton.setText("💬 เปิดซับหน้าจอลอย");
        layout.addView(floatingButton);
        start.setOnClickListener(v -> startListening());
        stop.setOnClickListener(v -> { if (service != null) service.stopListening(); });
        floatingButton.setOnClickListener(v -> showFloatingWindow());

        setContentView(layout);
        refreshButtons();
        bound = bindService(new Intent(this, FloatingService.class), connection, Context.BIND_AUTO_CREATE);
        if (!bound) status.setText("เชื่อมต่อระบบรับเสียงไม่ได้");
    }

    private Spinner makeSpinner(String[] items) {
        Spinner spinner = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, items);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        return spinner;
    }

    private void refreshButtons() {
        boolean connected = service != null;
        boolean listening = connected && service.isListening();
        start.setEnabled(connected && !listening && !starting);
        stop.setEnabled(connected && listening);
        floatingButton.setEnabled(connected);
        languageSpinner.setEnabled(connected && !listening && !starting);
        translationSpinner.setEnabled(connected && !listening && !starting);
    }

    private void startListening() {
        if (service == null || service.isListening() || starting) return;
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
        String source = languageSpinner.getSelectedItemPosition() == 0 ? "th-TH" : "en-US";
        String target = translationSpinner.getSelectedItemPosition() == 0 ? "en" : "th";
        Intent intent = new Intent(this, FloatingService.class)
            .setAction(FloatingService.ACTION_START)
            .putExtra(FloatingService.EXTRA_SOURCE, source)
            .putExtra(FloatingService.EXTRA_TARGET, target);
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
        } else if (requestCode == NOTIFICATION_REQUEST) {
            status.setText("กรุณากดเริ่มรับเสียงอีกครั้ง");
        }
    }

    private void showFloatingWindow() {
        if (!Settings.canDrawOverlays(this)) {
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + getPackageName())));
            return;
        }
        if (service == null || !service.showFloatingWindow()) {
            status.setText("ไม่สามารถเปิดหน้าต่างลอยได้");
        }
    }

    @Override protected void onSaveInstanceState(Bundle outState) {
        String text = service == null ? savedText : service.getText();
        // Limit the saved UI snapshot to avoid oversized Android state transactions.
        if (text.length() > 50000) text = text.substring(text.length() - 50000);
        outState.putString("saved_transcript", text);
        outState.putInt("source_index", languageSpinner.getSelectedItemPosition());
        outState.putInt("target_index", translationSpinner.getSelectedItemPosition());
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
