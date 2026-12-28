package com.hearme.app;

import android.app.Activity;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.android.billingclient.api.BillingClient;
import com.android.billingclient.api.BillingClientStateListener;
import com.android.billingclient.api.BillingResult;
import com.android.billingclient.api.PendingPurchasesParams;
import com.android.billingclient.api.ProductDetails;
import com.android.billingclient.api.QueryProductDetailsParams;
import java.util.Collections;

// Read-only catalog test. No purchase flow, token storage, acknowledgement or entitlement.
public final class BillingPreviewActivity extends Activity {
    private static final String PRODUCT = "voxsila_premium";
    private static final String BASE_PLAN = "six-month-auto";
    private BillingClient client;
    private Button refresh;
    private TextView status;
    private boolean thai;
    private int generation;
    private String t(String th, String en) { return thai ? th : en; }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        HearMeText.initLanguage(this);
        thai = "th".equals(HearMeText.uiLanguage());
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        root.setPadding(pad, pad, pad, pad);
        scroll.addView(root);
        TextView heading = new TextView(this);
        heading.setTextSize(24);
        heading.setText(t("สมาชิก VoxSila — ทดสอบ", "VoxSila membership — test"));
        root.addView(heading);
        TextView notice = new TextView(this);
        notice.setTextSize(16);
        notice.setText(t(
            "ยังไม่เปิดขาย ราคาเป้าหมายในไทย 199 บาท / 6 เดือน ทดลอง 7 วันสำหรับผู้มีสิทธิ์เท่านั้น\n\nเมื่อกดตรวจสอบ แอปจะติดต่อ Google Play เพื่อสอบถามราคาและข้อเสนอที่บัญชีมีสิทธิ์ ไม่มีการเปิดหน้าชำระเงิน ไม่เก็บโทเคนการซื้อ และไม่เริ่มทดลองฟรี การใช้งานเดิมไม่ถูกจำกัด",
            "Not for sale yet. Proposed Thai price: THB 199 / 6 months; 7-day trial for eligible users only.\n\nCheck contacts Google Play for localized prices and eligible offers. No checkout, purchase token storage, trial activation or access restriction."));
        root.addView(notice);
        refresh = new Button(this);
        refresh.setAllCaps(false);
        refresh.setText(t("ตรวจสอบราคาจาก Google Play", "Check Google Play prices"));
        refresh.setOnClickListener(v -> connect());
        root.addView(refresh);
        status = new TextView(this);
        status.setTextSize(16);
        status.setText(t("ยังไม่ได้เชื่อมต่อ", "Not connected"));
        status.setTextIsSelectable(true);
        root.addView(status);
        Button back = new Button(this);
        back.setText(t("กลับ", "Back"));
        back.setOnClickListener(v -> finish());
        root.addView(back);
        setContentView(scroll);
    }

    private void connect() {
        int attempt = ++generation;
        if (client != null) client.endConnection();
        refresh.setEnabled(false);
        status.setText(t("กำลังตรวจสอบรายการสมาชิก…", "Checking subscription catalog…"));
        client = BillingClient.newBuilder(this)
            .setListener((result, purchases) -> { /* no purchase handling in this read-only build */ })
            .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
            .build();
        client.startConnection(new BillingClientStateListener() {
            @Override public void onBillingSetupFinished(BillingResult result) {
                runOnUiThread(() -> {
                    if (!current(attempt)) return;
                    if (result.getResponseCode() != BillingClient.BillingResponseCode.OK) {
                        show(attempt, t("เชื่อมต่อไม่ได้ รหัส ", "Connection unavailable. Code ") + result.getResponseCode());
                        return;
                    }
                    query(attempt);
                });
            }
            @Override public void onBillingServiceDisconnected() {
                show(attempt, t("ขาดการเชื่อมต่อ ลองใหม่ได้", "Disconnected. Please retry."));
            }
        });
        refresh.postDelayed(() -> {
            if (current(attempt) && !refresh.isEnabled()) {
                ++generation;
                if (client != null) { client.endConnection(); client = null; }
                refresh.setEnabled(true);
                status.setText(t("หมดเวลารอ ลองใหม่ได้", "Timed out. Please retry."));
            }
        }, 20000);
    }

    private void query(int attempt) {
        QueryProductDetailsParams.Product product = QueryProductDetailsParams.Product.newBuilder()
            .setProductId(PRODUCT).setProductType(BillingClient.ProductType.SUBS).build();
        QueryProductDetailsParams params = QueryProductDetailsParams.newBuilder()
            .setProductList(Collections.singletonList(product)).build();
        client.queryProductDetailsAsync(params, (result, details) -> {
            if (result.getResponseCode() != BillingClient.BillingResponseCode.OK) {
                show(attempt, t("ยังอ่านรายการไม่ได้ รหัส ", "Catalog unavailable. Code ") + result.getResponseCode());
                return;
            }
            StringBuilder out = new StringBuilder();
            for (ProductDetails item : details.getProductDetailsList()) {
                if (!PRODUCT.equals(item.getProductId()) || item.getSubscriptionOfferDetails() == null) continue;
                for (ProductDetails.SubscriptionOfferDetails offer : item.getSubscriptionOfferDetails()) {
                    if (!BASE_PLAN.equals(offer.getBasePlanId())) continue;
                    out.append(t("ข้อเสนอที่ Google Play ส่งกลับ", "Offer returned by Google Play")).append('\n');
                    for (ProductDetails.PricingPhase phase : offer.getPricingPhases().getPricingPhaseList()) {
                        String period = phase.getBillingPeriod();
                        if ("P6M".equals(period)) period = t("6 เดือน", "6 months");
                        else if ("P7D".equals(period) || "P1W".equals(period)) period = t("7 วัน", "7 days");
                        out.append(phase.getFormattedPrice()).append(" / ").append(period);
                        if (phase.getBillingCycleCount() > 0)
                            out.append(" × ").append(phase.getBillingCycleCount());
                        if (phase.getRecurrenceMode() == ProductDetails.RecurrenceMode.INFINITE_RECURRING)
                            out.append(t(" (ต่ออายุ)", " (recurring)"));
                        out.append('\n');
                    }
                    out.append('\n');
                }
            }
            show(attempt, out.length() == 0 ?
                t("ยังไม่พบแผนสมาชิกที่กำหนด โปรดตรวจรายการสินค้าใน Play Console และบัญชีทดสอบ",
                  "No matching plan. Check the Play Console product and tester account.") :
                out.toString() + t("แสดงข้อมูลเท่านั้น ไม่สามารถซื้อได้", "Read-only information. Purchasing is disabled."));
        });
    }

    private boolean current(int attempt) {
        return attempt == generation && !isFinishing() && !isDestroyed();
    }
    private void show(int attempt, String value) {
        runOnUiThread(() -> {
            if (!current(attempt)) return;
            status.setText(value);
            refresh.setEnabled(true);
        });
    }
    @Override protected void onDestroy() {
        ++generation;
        if (client != null) client.endConnection();
        super.onDestroy();
    }
}
