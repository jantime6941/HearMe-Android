package com.hearme.app;

import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.drawable.Icon;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioPlaybackCaptureConfiguration;
import android.media.AudioRecord;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.widget.Toast;

/** Temporary audio-only diagnostic. PCM is measured in memory and discarded. */
public class InternalAudioService extends Service {
    public static final String EXTRA_RESULT_CODE = "capture_result_code";
    public static final String EXTRA_RESULT_DATA = "capture_result_data";
    private static final String STOP = "com.hearme.app.STOP_INTERNAL_AUDIO";
    private static final String CHANNEL = "hearme_internal_audio";
    private static final int NOTIFICATION_ID = 1002;
    private static final int SAMPLE_RATE = 48000;
    private final Handler main = new Handler(Looper.getMainLooper());
    private MediaProjection projection;
    private volatile boolean running;
    private boolean started;
    private static volatile boolean captureActive;
    private static volatile String captureStatus = "ยังไม่ได้เริ่มทดสอบเสียงภายในเครื่อง";
    private String endMessage = "หยุดทดสอบเสียงภายในเครื่องแล้ว";
    public static boolean isCaptureActive() { return captureActive; }
    public static String getCaptureStatus() { return captureStatus; }
    private long lastUpdate;

    private final MediaProjection.Callback projectionCallback = new MediaProjection.Callback() {
        @Override public void onStop() { endMessage = "การอนุญาตจับเสียงสิ้นสุดแล้ว"; running = false; stopSelf(); }
    };

    @Override public void onCreate() {
        super.onCreate();
        getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel(CHANNEL, "HearMe - ทดสอบเสียงภายในเครื่อง",
                        NotificationManager.IMPORTANCE_LOW));
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null || STOP.equals(intent.getAction())) {
            running = false;
            stopSelf();
            return START_NOT_STICKY;
        }
        if (started) return START_NOT_STICKY;
        started = true;
        captureActive = true;
        captureStatus = "กำลังเตรียมจับเสียงภายในเครื่อง...";
        int resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED);
        Intent resultData = intent.getParcelableExtra(EXTRA_RESULT_DATA);
        if (resultCode != Activity.RESULT_OK || resultData == null) {
            fail("ไม่ได้รับอนุญาตให้จับเสียง");
            return START_NOT_STICKY;
        }
        try {
            startForeground(NOTIFICATION_ID, notification("กำลังเตรียมรับเสียงในเครื่อง", 0),
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
            MediaProjectionManager manager = getSystemService(MediaProjectionManager.class);
            projection = manager.getMediaProjection(resultCode, resultData);
            if (projection == null) throw new IllegalStateException("No projection");
            projection.registerCallback(projectionCallback, main);
            AudioPlaybackCaptureConfiguration config =
                    new AudioPlaybackCaptureConfiguration.Builder(projection)
                            .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                            .addMatchingUsage(AudioAttributes.USAGE_GAME)
                            .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
                            .build();
            running = true;
            new Thread(() -> measure(config), "HearMe-PlaybackAudio").start();
        } catch (RuntimeException e) {
            fail("เปิดระบบเสียงภายในเครื่องไม่ได้: " + e.getClass().getSimpleName());
        }
        return START_NOT_STICKY;
    }

    private Notification notification(String message, int level) {
        PendingIntent open = PendingIntent.getActivity(this, 20,
                new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stop = PendingIntent.getService(this, 21,
                new Intent(this, InternalAudioService.class).setAction(STOP),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CHANNEL)
                .setContentTitle("HearMe - ทดสอบเสียงภายในเครื่อง")
                .setContentText(message)
                .setStyle(new Notification.BigTextStyle().bigText(message))
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setContentIntent(open)
                .setProgress(100, level, false)
                .addAction(new Notification.Action.Builder(Icon.createWithResource(this,
                        android.R.drawable.ic_media_pause), "หยุดทดสอบ", stop).build())
                .setOngoing(true).setOnlyAlertOnce(true).build();
    }

    private void measure(AudioPlaybackCaptureConfiguration config) {
        AudioRecord record = null;
        try {
            int min = AudioRecord.getMinBufferSize(SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_STEREO, AudioFormat.ENCODING_PCM_16BIT);
            if (min <= 0) throw new IllegalStateException("Unsupported audio format");
            record = new AudioRecord.Builder()
                    .setAudioFormat(new AudioFormat.Builder()
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_IN_STEREO)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
                    .setBufferSizeInBytes(Math.max(min * 2, 16384))
                    .setAudioPlaybackCaptureConfig(config).build();
            if (record.getState() != AudioRecord.STATE_INITIALIZED)
                throw new IllegalStateException("AudioRecord initialization failed");
            if (!running) return;
            record.startRecording();
            if (record.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING)
                throw new IllegalStateException("Recording did not start");
            short[] buffer = new short[4096];
            double sum = 0;
            long samples = 0;
            long windowStart = SystemClock.elapsedRealtime();
            while (running) {
                int count = record.read(buffer, 0, buffer.length, AudioRecord.READ_NON_BLOCKING);
                if (count < 0) throw new IllegalStateException("Audio read " + count);
                for (int i = 0; i < count; i++) {
                    double value = buffer[i] / 32768.0;
                    sum += value * value;
                }
                samples += count;
                long now = SystemClock.elapsedRealtime();
                if (now - windowStart >= 1000) {
                    double rms = samples == 0 ? 0 : Math.sqrt(sum / samples);
                    double db = 20 * Math.log10(Math.max(rms, 0.000001));
                    int level = (int) Math.max(0, Math.min(100, (db + 60) * 100 / 60));
                    String message = samples == 0 ? "ยังไม่ได้ข้อมูลเสียง" : rms == 0
                            ? "สัญญาณเงียบ (0) — ลองเปิดวิดีโอ"
                            : String.format(java.util.Locale.US, "พบสัญญาณเสียง: %.1f dBFS (ระดับ %d/100)", db, level);
                    main.post(() -> {
                        if (running && SystemClock.elapsedRealtime() - lastUpdate >= 750) {
                            lastUpdate = SystemClock.elapsedRealtime();
                            captureStatus = message;
                            getSystemService(NotificationManager.class).notify(NOTIFICATION_ID, notification(message, level));
                        }
                    });
                    sum = 0; samples = 0; windowStart = now;
                }
                if (count == 0) SystemClock.sleep(15);
            }
        } catch (RuntimeException e) {
            main.post(() -> { if (running) fail("อ่านเสียงไม่ได้: " + e.getMessage()); });
        } finally {
            if (record != null) {
                try { record.stop(); } catch (RuntimeException ignored) {}
                record.release();
            }
        }
    }

    private void fail(String message) {
        endMessage = message;
        captureStatus = message;
        running = false;
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
        stopSelf();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
    @Override public void onTaskRemoved(Intent rootIntent) { running = false; stopSelf(); }
    @Override public void onDestroy() {
        running = false;
        captureStatus = endMessage;
        captureActive = false;
        if (projection != null) {
            projection.unregisterCallback(projectionCallback);
            projection.stop();
            projection = null;
        }
        main.removeCallbacksAndMessages(null);
        stopForeground(STOP_FOREGROUND_REMOVE);
        super.onDestroy();
    }
}
