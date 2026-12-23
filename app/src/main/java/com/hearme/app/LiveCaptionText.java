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
    // An editorial-looking bracketed fragment is a reason to verify,
    // not proof that the words are invented. Preserve confirmed speech.
    static boolean needsKoreanRecheck(String text) {
        if (text == null) return false;
        String s = text.trim();
        if (!s.startsWith("[")) return false;
        int close = s.indexOf(']');
        return close < 0 || s.substring(close + 1).trim().isEmpty();
    }
    private static String hangul(String value) {
        return value.replaceAll("[^가-힣]", "");
    }
    static boolean preferKoreanAlternative(String original, String alternative) {
        if (!needsKoreanRecheck(original) || alternative == null
                || alternative.trim().isEmpty() || needsKoreanRecheck(alternative)) return false;
        String a = hangul(original), b = hangul(alternative);
        if (b.length() < 4 || b.length() > Math.max(12, a.length() * 2)) return false;
        // Require a shared acoustic-text anchor; never substitute an unrelated guess.
        for (int i = 0; i + 3 <= a.length(); i++) {
            if (b.contains(a.substring(i, i + 3))) return true;
        }
        return false;
    }
    private LiveCaptionText() {}
}
