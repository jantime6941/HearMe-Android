package com.hearme.app;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Debug;
import android.os.PowerManager;
import android.os.SystemClock;
import java.util.Locale;

/** Session-only resource sampling. No audio, files, analytics upload or wake lock. */
final class DevicePerformanceMonitor {
    private final Context app;
    private volatile boolean running;
    private Thread worker;
    private volatile String report = "กำลังวัดประสิทธิภาพเครื่อง...";
    private static final long INTERVAL_MS = 30000L;
    DevicePerformanceMonitor(Context context) { app = context.getApplicationContext(); }
    synchronized void start() {
        if (running) return;
        running = true;
        worker = new Thread(this::sampleLoop, "VoxSila-DeviceMonitor");
        worker.start();
    }
    synchronized void stop() {
        running = false;
        if (worker != null) worker.interrupt();
        worker = null;
    }
    String report() { return report; }
    private static String mb(long kb) {
        return kb < 0 ? "ไม่พร้อม" : String.format(Locale.US, "%.0f MB", kb / 1024.0);
    }
    private static String temperature(int value) {
        return value == Integer.MIN_VALUE ? "ไม่พร้อม" : String.format(Locale.US, "%.1f °C", value / 10.0);
    }
    private static String thermal(int value) {
        switch(value) {
            case 0: return "ปกติ";
            case 1: return "เล็กน้อย";
            case 2: return "ปานกลาง";
            case 3: return "สูง";
            case 4: return "รุนแรง";
            case 5: return "วิกฤต";
            case 6: return "ปิดเครื่อง";
            default: return "ไม่รองรับ/ไม่พร้อม";
        }
    }
    private void sampleLoop() {
        long start = SystemClock.elapsedRealtime(), previousTime = start;
        long previousCpu = android.os.Process.getElapsedCpuTime();
        long peakPss = -1, minAvailable = -1;
        int startBattery = -1, peakTemp = Integer.MIN_VALUE, peakThermal = -1, samples = 0;
        boolean chargingObserved = false;
        try {
            while (running && !Thread.currentThread().isInterrupted()) {
                try {
                    long now = SystemClock.elapsedRealtime();
                    long cpu = android.os.Process.getElapsedCpuTime();
                    long elapsed = now - previousTime;
                    double cpuPct = elapsed > 0 && samples > 0 ? 100.0 * Math.max(0, cpu - previousCpu) / elapsed : -1;
                    previousTime = now; previousCpu = cpu;
                    long pss = -1, available = -1;
                    boolean low = false;
                    try {
                        Debug.MemoryInfo info = new Debug.MemoryInfo();
                        Debug.getMemoryInfo(info);
                        pss = info.getTotalPss();
                        peakPss = Math.max(peakPss, pss);
                        ActivityManager am = app.getSystemService(ActivityManager.class);
                        if (am != null) {
                            ActivityManager.MemoryInfo memory = new ActivityManager.MemoryInfo();
                            am.getMemoryInfo(memory);
                            available = memory.availMem / 1024;
                            low = memory.lowMemory;
                            minAvailable = minAvailable < 0 ? available : Math.min(minAvailable, available);
                        }
                    } catch (RuntimeException ignored) {}
                    int battery = -1, temp = Integer.MIN_VALUE;
                    boolean charging = false;
                    try {
                        Intent info = app.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
                        if (info != null) {
                            int level = info.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                            int scale = info.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
                            if (level >= 0 && scale > 0) battery = Math.round(100f * level / scale);
                            temp = info.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Integer.MIN_VALUE);
                            charging = info.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
                            chargingObserved |= charging;
                        }
                    } catch (RuntimeException ignored) {}
                    if (startBattery < 0 && battery >= 0) startBattery = battery;
                    if (temp != Integer.MIN_VALUE) peakTemp = Math.max(peakTemp, temp);
                    int thermalStatus = -1;
                    if (Build.VERSION.SDK_INT >= 29) {
                        try {
                            PowerManager power = app.getSystemService(PowerManager.class);
                            if (power != null) thermalStatus = power.getCurrentThermalStatus();
                        } catch (RuntimeException ignored) {}
                    }
                    peakThermal = Math.max(peakThermal, thermalStatus);
                    samples++;
                    StringBuilder out = new StringBuilder("ประสิทธิภาพเครื่อง (ทุก 30 วิ; ตั้งแต่เปิดบริการ)");
                    out.append("\nเครื่อง: ").append(Build.MANUFACTURER).append(" ").append(Build.MODEL);
                    out.append(" | Android ").append(Build.VERSION.RELEASE).append(" (API ").append(Build.VERSION.SDK_INT).append(")");
                    out.append("\nABI: ").append(android.text.TextUtils.join(", ", Build.SUPPORTED_ABIS));
                    out.append(" | CPU cores ").append(Runtime.getRuntime().availableProcessors());
                    out.append(String.format(Locale.US, "\nเวลา %.1f นาที | ตัวอย่าง %d", (now-start)/60000.0, samples));
                    out.append("\nRAM แอป (PSS) ").append(mb(pss)).append(" | สูงสุด ").append(mb(peakPss));
                    out.append("\nRAM เครื่องที่พร้อมใช้ ").append(mb(available)).append(" | ต่ำสุด ").append(mb(minAvailable));
                    if (low) out.append(" | ระบบแจ้งหน่วยความจำต่ำ");
                    out.append("\nCPU แอปล่าสุด: ").append(cpuPct < 0 ? "รอรอบถัดไป" : String.format(Locale.US,"%.0f%% (100%% = 1 แกน)", cpuPct));
                    out.append("\nแบตเตอรี่: ").append(battery < 0 ? "ไม่พร้อม" : battery + "%");
                    if (startBattery >= 0 && battery >= 0) out.append(" | เริ่ม ").append(startBattery).append("%");
                    if (chargingObserved) out.append(" | พบการชาร์จระหว่างทดสอบ");
                    if (charging) out.append(" | กำลังชาร์จ");
                    out.append("\nอุณหภูมิแบตเตอรี่ ").append(temperature(temp)).append(" | สูงสุด ").append(temperature(peakTemp));
                    out.append("\nความร้อนที่ระบบรายงาน: ").append(thermal(thermalStatus)).append(" | สูงสุด ").append(thermal(peakThermal));
                    out.append("\nรวมช่วงพัก/งานอื่นในโปรเซส; แบตเตอรี่รวมทั้งเครื่อง ไม่ใช่เฉพาะ VoxSila");
                    report = out.toString();
                } catch (RuntimeException | LinkageError e) {
                    android.util.Log.w("VoxSilaPerformance", "Resource sample unavailable", e);
                }
                Thread.sleep(INTERVAL_MS);
            }
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }
}
