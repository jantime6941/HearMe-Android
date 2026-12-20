package com.hearme.app;

import java.util.regex.Pattern;

/** Remove explicit model-control markers, not ordinary spoken words. */
final class CaptionQuality {
    private static final Pattern MARKER = Pattern.compile(
        "(?i)\\[\\s*(?:blank[_ ]audio|no[_ ]speech|inaudible|silence|end[_ ]of[_ ]text)\\s*\\]"
        + "|<\\|(?:nospeech|endoftext|notimestamps)\\|>");
    private static final Pattern ONLY_STATUS = Pattern.compile(
        "^[\\s\\p{P}]*(?:สิ้นสุด|ไม่ได้ยิน|ไม่มีเสียง|เสียงเงียบ)[\\s\\p{P}]*$");
    private CaptionQuality() {}
    static String clean(String raw) {
        if (raw == null) return "";
        String text = MARKER.matcher(raw).replaceAll(" ").trim();
        // Require actual enclosing brackets to preserve literal spoken Thai.
        if ((text.startsWith("(") && text.endsWith(")"))
                || (text.startsWith("[") && text.endsWith("]"))) {
            if (ONLY_STATUS.matcher(text).matches()) return "";
        }
        return text.replaceAll("[\\t ]{2,}", " ");
    }
    static boolean hasKorean(String text) {
        if (text == null) return false;
        return text.codePoints().anyMatch(c -> Character.UnicodeScript.of(c) == Character.UnicodeScript.HANGUL);
    }
}
