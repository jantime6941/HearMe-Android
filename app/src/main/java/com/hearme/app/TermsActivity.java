package com.hearme.app;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public class TermsActivity extends Activity {
    private static final int TERMS_VERSION = LegalNotice.VERSION;
    private static final String PREF = LegalNotice.PREF;
    private boolean thai;
    private boolean checked;
    private SharedPreferences consent;
    private int dp(float n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private String t(String th, String en) { return thai ? th : en; }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        consent = getSharedPreferences(PREF, MODE_PRIVATE);
        if (consent.getInt("accepted_version", 0) == TERMS_VERSION) {
            enterApp();
            return;
        }
        HearMeText.initLanguage(this);
        thai = state == null ? "th".equals(HearMeText.uiLanguage()) : state.getBoolean("thai");
        checked = state != null && state.getBoolean("checked");
        render();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean("thai", thai);
        state.putBoolean("checked", checked);
    }

    // Membership preview only. Never grant a real trial or simulate a purchase.
    // Keep test builds usable until Play Console products and billing verification are configured.
    private void enterApp() {
        if (consent.getBoolean("membership_preview_seen_v2", false)) {
            openMain();
            return;
        }
        HearMeText.initLanguage(this);
        thai = "th".equals(HearMeText.uiLanguage());
        renderMembershipPreview();
    }

    private void openMain() {
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }

    private void renderMembershipPreview() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(0xFFF8F6FF);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(24), dp(24), dp(24), dp(24));
        scroll.addView(root, new ScrollView.LayoutParams(-1, -2));

        Button language = new Button(this);
        language.setAllCaps(false);
        language.setText(thai ? "English" : "ภาษาไทย");
        language.setOnClickListener(v -> { thai = !thai; renderMembershipPreview(); });
        LinearLayout.LayoutParams lang = new LinearLayout.LayoutParams(-2, -2);
        lang.gravity = Gravity.END;
        root.addView(language, lang);

        TextView brand = label("VoxSila Premium", 18, true);
        brand.setTextColor(0xFF6738D4);
        root.addView(brand);
        TextView trial = label(t("ทดลองใช้ฟรี 7 วัน", "7-day free trial"), 30, true);
        trial.setPadding(0, dp(12), 0, dp(8));
        root.addView(trial);
        root.addView(label(t("สมาชิกทุก 6 เดือน", "Membership every 6 months"), 25, true));
        root.addView(label(t("ราคาฐานประเทศไทย 299 บาท / 6 เดือน • รองรับการขายในประเทศและภูมิภาคที่เปิดให้บริการ", "Thailand reference price: THB 299 / 6 months • Available markets to be configured"), 15, false));

        TextView features = label(t(
            "✓ ซับแบบเรียลไทม์\n✓ แปลหลายภาษา\n✓ หน้าต่างซับลอย\n✓ โหมดสนทนาสองฝั่ง",
            "✓ Real-time captions\n✓ Multilingual translation\n✓ Floating captions\n✓ Face-to-face mode"), 17, false);
        features.setPadding(dp(18), dp(18), dp(18), dp(18));
        features.setBackground(background(0xFFFFFFFF, 0xFFE3DBF7, 18));
        LinearLayout.LayoutParams featureParams = new LinearLayout.LayoutParams(-1, -2);
        featureParams.topMargin = dp(20);
        featureParams.bottomMargin = dp(16);
        root.addView(features, featureParams);

        TextView billing = label(t(
            "แผนสำหรับตลาดทั่วโลก: ผู้มีสิทธิ์ทดลองฟรี 7 วัน จากนั้นต่ออายุอัตโนมัติทุก 6 เดือนจนกว่าจะยกเลิก ราคาและสกุลเงินจริงขึ้นอยู่กับประเทศของบัญชี Google Play และภาษีที่เกี่ยวข้อง โดยจะแสดงก่อนยืนยันสมัคร ยกเลิกก่อนหมดช่วงทดลองผ่าน Google Play > การชำระเงินและการสมัครใช้บริการ > การสมัครใช้บริการ เพื่อหลีกเลี่ยงค่าบริการ ขณะนี้ยังเป็นแผนทดสอบ ไม่เปิดขายจริง",
            "Proposed global plan: Eligible users receive a 7-day free trial, then automatic renewal every 6 months until canceled. Actual price and currency depend on the Google Play account country and applicable taxes and will be shown before purchase. Cancel before the trial ends in Google Play > Payments & subscriptions > Subscriptions to avoid charges. Preview only; sales are not enabled."), 15, false);
        root.addView(billing);

        TextView notice = label(t(
            "ฉบับทดสอบหน้าสมาชิกเท่านั้น — ยังไม่เปิดระบบชำระเงินจริง ไม่เริ่มนับวันทดลอง และไม่มีการเรียกเก็บเงิน",
            "Membership screen preview only — payments are not enabled, no trial starts, and no money is charged."), 15, true);
        notice.setPadding(dp(12), dp(12), dp(12), dp(12));
        notice.setBackground(background(0xFFFFF3DC, 0xFFEAD5A9, 12));
        LinearLayout.LayoutParams noticeParams = new LinearLayout.LayoutParams(-1, -2);
        noticeParams.topMargin = dp(16);
        noticeParams.bottomMargin = dp(16);
        root.addView(notice, noticeParams);

        Button subscribe = new Button(this);
        subscribe.setAllCaps(false);
        subscribe.setText(t("เริ่มทดลองใช้ฟรี 7 วัน (ยังไม่เปิด)", "Start 7-day free trial (not available yet)"));
        subscribe.setEnabled(false);
        subscribe.setMinHeight(dp(52));
        root.addView(subscribe, new LinearLayout.LayoutParams(-1, -2));

        Button proceed = new Button(this);
        proceed.setAllCaps(false);
        proceed.setText(t("เข้าแอปเพื่อทดสอบ", "Continue to test app"));
        proceed.setTextColor(0xFFFFFFFF);
        proceed.setMinHeight(dp(52));
        proceed.setBackground(background(0xFF6738D4, 0xFF6738D4, 14));
        proceed.setOnClickListener(v -> {
            consent.edit().putBoolean("membership_preview_seen_v2", true).apply();
            openMain();
        });
        root.addView(proceed, new LinearLayout.LayoutParams(-1, -2));
        setContentView(scroll);
    }

    private GradientDrawable background(int fill, int stroke, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(radius));
        d.setStroke(dp(1), stroke);
        return d;
    }

    private TextView label(String value, int size, boolean bold) {
        TextView v = new TextView(this);
        v.setText(value);
        v.setTextSize(size);
        v.setTextColor(0xFF192452);
        v.setLineSpacing(dp(4), 1f);
        if (bold) v.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return v;
    }

    private void render() {
        getWindow().setStatusBarColor(0xFFF0E9FF);
        getWindow().setNavigationBarColor(0xFFE4EEFF);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(0xFFF8F6FF);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(22), dp(20), dp(22), dp(24));
        scroll.addView(root, new ScrollView.LayoutParams(-1, -2));

        Button language = new Button(this);
        language.setText(thai ? "English" : "ภาษาไทย");
        language.setAllCaps(false);
        language.setOnClickListener(v -> { thai = !thai; checked = false; render(); });
        LinearLayout.LayoutParams langParams = new LinearLayout.LayoutParams(-2, -2);
        langParams.gravity = Gravity.END;
        root.addView(language, langParams);
        TextView brand = label("VoxSila", 17, true);
        brand.setTextColor(0xFF6738D4);
        root.addView(brand);
        root.addView(label(t("ข้อตกลงการใช้งาน", "Terms of use"), 28, true));
        TextView intro = label(t("โปรดอ่านก่อนเริ่มใช้งาน • ฉบับทดสอบ 3", "Please read before continuing • Test version 3"), 15, false);
        intro.setPadding(0, dp(8), 0, dp(16));
        root.addView(intro);

        TextView body = label(LegalNotice.terms(thai), 16, false);
        body.setPadding(dp(16), dp(16), dp(16), dp(16));
        body.setBackground(background(0xFFFFFFFF, 0xFFE3DBF7, 18));
        root.addView(body, new LinearLayout.LayoutParams(-1, -2));

        Button privacy = new Button(this);
        privacy.setAllCaps(false);
        privacy.setText(t("อ่านนโยบายความเป็นส่วนตัว", "Read privacy notice"));
        privacy.setOnClickListener(v -> new android.app.AlertDialog.Builder(this)
                .setTitle(t("นโยบายความเป็นส่วนตัว", "Privacy notice"))
                .setMessage(LegalNotice.privacy(thai))
                .setPositiveButton(android.R.string.ok, null).show());
        root.addView(privacy, new LinearLayout.LayoutParams(-1, -2));

        CheckBox confirm = new CheckBox(this);
        confirm.setText(t("ฉันได้อ่านและยอมรับข้อตกลงการใช้งาน", "I have read and accept the terms of use"));
        confirm.setTextColor(0xFF192452);
        confirm.setTextSize(16);
        confirm.setMinHeight(dp(56));
        confirm.setChecked(checked);
        root.addView(confirm, new LinearLayout.LayoutParams(-1, -2));

        Button accept = new Button(this);
        accept.setText(t("ยอมรับและเริ่มใช้งาน", "Accept and continue"));
        accept.setAllCaps(false);
        accept.setTextSize(16);
        accept.setMinHeight(dp(52));
        accept.setTextColor(0xFFFFFFFF);
        accept.setEnabled(checked);
        accept.setBackground(background(checked ? 0xFF6738D4 : 0xFF777582, checked ? 0xFF6738D4 : 0xFF777582, 14));
        confirm.setOnCheckedChangeListener((button, value) -> {
            checked = value;
            accept.setEnabled(value);
            accept.setBackground(background(value ? 0xFF6738D4 : 0xFF777582, value ? 0xFF6738D4 : 0xFF777582, 14));
        });
        accept.setOnClickListener(v -> {
            if (!confirm.isChecked()) return;
            boolean saved = consent.edit().putInt("accepted_version", TERMS_VERSION)
                    .putLong("accepted_at", System.currentTimeMillis()).commit();
            if (saved) enterApp();
            else android.widget.Toast.makeText(this, t("บันทึกไม่สำเร็จ โปรดลองอีกครั้ง", "Could not save. Please try again."), android.widget.Toast.LENGTH_LONG).show();
        });
        root.addView(accept, new LinearLayout.LayoutParams(-1, -2));
        Button decline = new Button(this);
        decline.setText(t("ไม่ยอมรับ / ออกจากแอป", "Decline / exit"));
        decline.setAllCaps(false);
        decline.setTextColor(0xFF192452);
        decline.setOnClickListener(v -> finish());
        root.addView(decline, new LinearLayout.LayoutParams(-1, -2));
        setContentView(scroll);
    }
}
