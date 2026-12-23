package com.hearme.app;

import java.util.regex.Pattern;

/** Remove only explicit Whisper end-of-caption markers, not spoken words,
 * speaker changes, laughter, or arbitrary bracketed text. */
final class LiveCaptionText {
    private static final Pattern END = Pattern.compile(
            "[\\[（(]\\s*(?:끝|끝나는 중|종료|end|the end|終了|終わり|结束|結束)\\s*[\\]）)]",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    static String clean(String text) {
        if (text == null) return "";
        return END.matcher(text).replaceAll(" ").replaceAll("[ \\t]{2,}", " ").trim();
    }
    static boolean canJoin(String a, String b, long gapMs) {
        if (a == null || b == null || a.isEmpty() || b.isEmpty()) return false;
        if (gapMs < -350 || gapMs > 300 || a.length() + b.length() > 160) return false;
        // Avoid combining independent sentences or explicit speaker changes.
        return !a.matches("(?s).*[.!?。！？]$") && !b.matches("^\\s*[-–—].*");
    }
    private LiveCaptionText() {}
}
