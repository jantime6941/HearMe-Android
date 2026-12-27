package com.hearme.app;

import java.util.regex.Pattern;

/** Presentation only: Thai speech chunks do not necessarily end at word boundaries. */
final class ThaiReadingText {
    private static final Pattern KORAT = Pattern.compile("นคร[ \\t]*ราช[ \\t]*(?:สี|ศรี)[ \\t]*มา");
    private ThaiReadingText() {}

    static String normalize(String text) {
        return KORAT.matcher(text).replaceAll("นครราชสีมา");
    }

    // Narrow corrections for observed ASR errors, not a general spellchecker.
    // Match only clear local context; preserve ambiguous spoken words.
    private static final Pattern CART_BEFORE = Pattern.compile(
            "(กด|ใส่|หยิบ|ลง|เพิ่มลง|เปิด|เลือก|ดู|จาก|ใน|เข้า|ลงใน|ใส่ใน|สินค้าใน|รถเข็น)ตะก้า");
    private static final Pattern CART_AFTER = Pattern.compile("ตะก้า(?=สินค้า|ช้อปปิ้ง|ใส่ของ|ใส่ผ้า)");
    private static final Pattern GARDEN_BEFORE = Pattern.compile(
            "(ปลูก(?:ต้นไม้|ดอกไม้|ผัก|ผลไม้)|รดน้ำต้นไม้|เดินเล่น|เดินชม)([ \\t]*(?:ใน|ที่)[ \\t]*)สวด(?![ \\t]*(?:มนต์|พระ|บท|คาถา|ศพ|อภิธรรม))");
    private static final Pattern GARDEN_AFTER = Pattern.compile(
            "สวด(?=ผลไม้|ดอกไม้|ผัก|หย่อม|สาธารณะ|พฤกษศาสตร์|กล้วยไม้|ทุเรียน|มะม่วง)");
    private static final Pattern GARDEN_ARRANGE = Pattern.compile(
            "(จัด|แต่ง|ทำ)สวด(?=[ \\t]*(?:สวย|หลังบ้าน|หน้าบ้าน|ข้างบ้าน|ด้วยต้นไม้|ด้วยดอกไม้))");
    static String correctSpeech(String text) {
        if (text == null || text.isEmpty()) return text;
        String out = text;
        if (out.contains("ตะก้า")) {
            if (out.trim().equals("ตะก้า")) out = out.replace("ตะก้า", "ตะกร้า");
            out = CART_BEFORE.matcher(out).replaceAll("$1ตะกร้า");
            out = CART_AFTER.matcher(out).replaceAll("ตะกร้า");
        }
        if (out.contains("สวด")) {
            out = GARDEN_BEFORE.matcher(out).replaceAll("$1$2สวน");
            out = GARDEN_AFTER.matcher(out).replaceAll("สวน");
            out = GARDEN_ARRANGE.matcher(out).replaceAll("$1สวน");
        }
        return out;
    }

    private static boolean thaiLetter(int cp) {
        return cp >= 0x0E01 && cp <= 0x0E4E &&
                (Character.isLetter(cp) || Character.getType(cp) == Character.NON_SPACING_MARK ||
                 Character.getType(cp) == Character.COMBINING_SPACING_MARK);
    }

    static String join(String previous, String next) {
        String a = previous.trim(), b = next.trim();
        if (a.isEmpty()) return normalize(b);
        if (b.isEmpty()) return normalize(a);
        int last = a.codePointBefore(a.length()), first = b.codePointAt(0);
        // Do not manufacture a space inside uninterrupted Thai text.
        // Retain spaces already supplied by the recognizer within each chunk.
        String separator = thaiLetter(last) && thaiLetter(first) ? "" : " ";
        return normalize(a + separator + b);
    }
}
