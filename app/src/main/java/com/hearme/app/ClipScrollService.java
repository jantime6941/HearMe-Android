package com.hearme.app;

import android.accessibilityservice.AccessibilityService;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityEvent;

/** Optional caption synchronization. Never reads text, nodes, touch coordinates,
 * screenshots, or performs gestures; events are not saved or transmitted. */
public final class ClipScrollService extends AccessibilityService {
    static final String PREF = "clip_scroll_opt_in";
    private long lastCut = -1000L;
    private static final java.util.Set<String> VIDEO_APPS = new java.util.HashSet<>(
            java.util.Arrays.asList("com.zhiliaoapp.musically", "com.ss.android.ugc.trill",
                    "com.zhiliaoapp.musically.go", "com.facebook.katana", "com.facebook.lite",
                    "com.instagram.android", "com.google.android.youtube"));
    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null || event.getEventType() != AccessibilityEvent.TYPE_VIEW_SCROLLED
                || !getSharedPreferences(PREF,MODE_PRIVATE).getBoolean("enabled",false)
                || !InternalAudioService.isCaptureActive() || InternalAudioService.isCapturePaused()) return;
        CharSequence name=event.getPackageName();
        if(name==null || !VIDEO_APPS.contains(name.toString())) return;
        long now=SystemClock.uptimeMillis();
        if(now-event.getEventTime()>700L || now-lastCut<350L) return;
        int dx=event.getScrollDeltaX(), dy=event.getScrollDeltaY();
        // Reject clearly horizontal scrolling. Some pagers omit pixel deltas,
        // but report a visible item index instead.
        boolean vertical=dy!=0 && dy!=-1 && Math.abs((long)dy)>=Math.abs((long)dx);
        boolean pager=(dx==0 || dx==-1) && (dy==0 || dy==-1) && event.getFromIndex()>=0;
        if(!vertical && !pager) return;
        if(InternalAudioService.cutCurrentClip()) lastCut=now;
    }
    @Override public void onInterrupt() {}
}
