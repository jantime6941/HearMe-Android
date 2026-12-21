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
    private static final int TERMS_VERSION = 1;
    private static final String PREF = "voxsila_terms";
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
        if (consent.getBoolean("membership_preview_seen_v1", false)) {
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
        root.addView(label(t("299 บาท / 6 เดือน", "THB 299 / 6 months"), 25, true));
        root.addView(label(t("เฉลี่ยเดือนละ 49.83 บาท", "Equivalent to THB 49.83 per month"), 15, false));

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
            "แผนที่เสนอ: สำหรับผู้มีสิทธิ์ทดลองใช้ฟรี 7 วัน หลังจากนั้นคิด 299 บาททุก 6 เดือนและต่ออายุอัตโนมัติจนกว่าจะยกเลิก ยกเลิกก่อนช่วงทดลองสิ้นสุดเพื่อหลีกเลี่ยงค่าบริการ ราคาเป็นตัวอย่างสำหรับประเทศไทย",
            "Proposed plan: Eligible users receive a 7-day free trial, then THB 299 every 6 months, automatically renewing until canceled. Cancel before the trial ends to avoid charges. Example price for Thailand."), 15, false);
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
            consent.edit().putBoolean("membership_preview_seen_v1", true).apply();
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
        TextView intro = label(t("โปรดอ่านก่อนเริ่มใช้งาน • ฉบับทดสอบ 1", "Please read before continuing • Test version 1"), 15, false);
        intro.setPadding(0, dp(8), 0, dp(16));
        root.addView(intro);

        TextView body = label(t(
            "1. การใช้งาน\nVoxSila ช่วยแปลงเสียงเป็นข้อความและแปลภาษาเพื่อการสื่อสาร ผลลัพธ์อาจผิดพลาดหรือล่าช้า ไม่ควรใช้เป็นแหล่งข้อมูลเดียวสำหรับเหตุฉุกเฉิน การแพทย์ หรือการตัดสินใจสำคัญ\n\n"
            + "2. การรับเสียงและสิทธิ์\nแอปจะขอสิทธิ์ไมโครโฟน การจับเสียงภายใน หน้าต่างลอย หรือการแจ้งเตือนตามฟังก์ชันที่เลือกใช้ การยอมรับข้อตกลงนี้ไม่ได้เปิดสิทธิ์เหล่านั้นโดยอัตโนมัติ โปรดเคารพความเป็นส่วนตัวของผู้อื่นและขออนุญาตเมื่อจำเป็น\n\n"
            + "3. ข้อมูลและความเป็นส่วนตัว\nเสียงภายในประมวลผลบนเครื่อง บริการรู้จำเสียงของ Android อาจใช้เครือข่ายตามผู้ให้บริการ การแปล ML Kit ทำบนเครื่อง แต่อาจใช้อินเทอร์เน็ตเพื่อดาวน์โหลดโมเดลและ SDK อาจส่งข้อมูลการใช้งานหรือวินิจฉัย โครงการทดสอบนี้ไม่มีเซิร์ฟเวอร์ VoxSila สำหรับรับเสียงหรือข้อความตามการออกแบบปัจจุบัน การตั้งค่าและโมเดลอยู่บนเครื่อง และซับอาจอยู่ในสถานะหน้าจอชั่วคราว\n\n"
            + "4. การยอมรับ\nแอปบันทึกเวอร์ชันและเวลาที่ยอมรับไว้ในเครื่อง หากไม่ยอมรับสามารถออกจากแอปได้ เมื่อมีการเปลี่ยนข้อตกลงเวอร์ชันใหม่อาจต้องยอมรับอีกครั้ง\n\n"
            + "เอกสารนี้เป็นร่างสำหรับทดสอบ ไม่ใช่นโยบายความเป็นส่วนตัวฉบับเผยแพร่",
            "1. Use\nVoxSila provides speech-to-text and translation for communication. Results may be inaccurate or delayed. Do not rely on it alone in emergencies, medical situations or important decisions.\n\n"
            + "2. Audio and permissions\nMicrophone, device audio capture, overlay and notification permissions are requested for the features you select. Accepting these terms does not grant those permissions. Respect others' privacy and obtain permission when required.\n\n"
            + "3. Data and privacy\nDevice audio is processed locally. Android speech recognition may use the network depending on the provider. ML Kit translation runs on-device, but model downloads and SDK usage or diagnostic metrics may use the network. The current test project is designed without a VoxSila server for audio or transcripts. Preferences and models are stored on-device; captions may appear in temporary screen state.\n\n"
            + "4. Acceptance\nThe version and time of acceptance are stored on this device. You may exit if you disagree. A new version of the terms may require acceptance again.\n\n"
            + "This is a test draft, not a published privacy policy."), 16, false);
        body.setPadding(dp(16), dp(16), dp(16), dp(16));
        body.setBackground(background(0xFFFFFFFF, 0xFFE3DBF7, 18));
        root.addView(body, new LinearLayout.LayoutParams(-1, -2));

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
