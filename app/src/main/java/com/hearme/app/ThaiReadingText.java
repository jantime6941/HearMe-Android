package com.hearme.app;

import java.util.regex.Pattern;

/** Presentation only: Thai speech chunks do not necessarily end at word boundaries. */
final class ThaiReadingText {
    private static final Pattern KORAT = Pattern.compile("นคร[ \\t]*ราช[ \\t]*(?:สี|ศรี)[ \\t]*มา");
    private ThaiReadingText() {}

    static String normalize(String text) {
        return KORAT.matcher(text).replaceAll("นครราชสีมา");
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
