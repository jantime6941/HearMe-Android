package com.hearme.app;

import android.app.Service;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

public class FloatingService extends Service {

    private static final String CHANNEL_ID =
        "hearme_microphone";

    private static final int NOTIFICATION_ID = 1001;

    @Override
    public void onCreate() {
        super.onCreate();

        NotificationChannel channel =
            new NotificationChannel(
                CHANNEL_ID,
                "HearMe - รับเสียง",
                NotificationManager.IMPORTANCE_LOW
            );

        NotificationManager manager =
            getSystemService(NotificationManager.class);

        manager.createNotificationChannel(channel);
    }

    @Override
    public int onStartCommand(
        Intent intent, int flags, int startId) {

        Intent openApp =
            new Intent(this, MainActivity.class);

        PendingIntent pendingIntent =
            PendingIntent.getActivity(
                this,
                0,
                openApp,
                PendingIntent.FLAG_UPDATE_CURRENT |
                PendingIntent.FLAG_IMMUTABLE
            );

        Notification notification =
            new Notification.Builder(this, CHANNEL_ID)
                .setContentTitle("HearMe")
                .setContentText("เปิดบริการซับเบื้องหลัง")
                .setSmallIcon(
                    android.R.drawable.ic_btn_speak_now)
                .setContentIntent(pendingIntent)
                .setOngoing(true)
                .build();

        if (Build.VERSION.SDK_INT >= 30) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            );
        } else {
            startForeground(
                NOTIFICATION_ID,
                notification
            );
        }

        return START_NOT_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onDestroy() {
        stopForeground(STOP_FOREGROUND_REMOVE);
        super.onDestroy();
    }
}
